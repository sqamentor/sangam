// SPDX-License-Identifier: Apache-2.0
package org.sangam.channels.enterprise;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.channels.messenger.ProviderTokens;
import org.sangam.core.integration.ConnectorProfile;
import org.sangam.core.integration.ConnectorRequest;
import org.sangam.core.integration.ConnectorResult;
import org.sangam.core.integration.LookupResult;
import org.sangam.core.integration.SangamConnector;
import org.sangam.integration.connector.HttpTransport;
import org.sangam.integration.connector.Json;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SD-629 / SD-637: a bill is RESERVED only when IFMS confirms with a reservation id; everything else keeps it pending;
 * a time-out is reconciled by the same Idempotency-Key; the key is the same for every retry of the same bill.
 */
class IfmsBudgetTest {

    /** A small IFMS host speaking the budget-availability 2.1.0 and identity-authz contracts, with planted faults. */
    static final class FakeIfms implements AutoCloseable {
        final HttpServer srv;
        final Map<String, Map<String, Object>> byKey = new ConcurrentHashMap<>();
        final List<JsonNode> decides = new ArrayList<>();
        final List<Map<String, String>> reserveHeaders = new ArrayList<>();
        final AtomicInteger reserves = new AtomicInteger();
        volatile boolean allow = true;
        volatile boolean dropFirstReserveAnswer;
        volatile boolean noReservationId;
        volatile boolean insufficient;
        volatile boolean findBroken;
        volatile int decideStatus = 200;

        FakeIfms() throws IOException {
            srv = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            srv.createContext("/id/authz/decide", this::decide);
            srv.createContext("/budget/reservations", this::reservations);
            srv.start();
        }

        URI budget() {
            return URI.create("http://127.0.0.1:" + srv.getAddress().getPort() + "/budget/");
        }

        URI identity() {
            return URI.create("http://127.0.0.1:" + srv.getAddress().getPort() + "/id/");
        }

        private void decide(HttpExchange ex) throws IOException {
            JsonNode body = Json.MAPPER.readTree(ex.getRequestBody());
            synchronized (decides) {
                decides.add(body);
            }
            if (decideStatus != 200) {
                send(ex, decideStatus, Map.of("code", "SUBJECT_MISMATCH"));
                return;
            }
            lastDecisionId = "AZD-" + UUID.randomUUID();
            send(ex, 200, Map.of("allow", allow, "decisionId", lastDecisionId,
                    "reasonCodes", List.of(allow ? "ALLOWED" : "CAPABILITY_NOT_GRANTED")));
        }

        /** SD-643: the reservation read (2.3.0 reservationVersion; null = a 2.2.0 provider without it). */
        volatile Long reservationVersion = 3L;
        volatile String reservationState = "RESERVED";
        volatile String lastDecisionId;
        final List<JsonNode> commands = new ArrayList<>();

        private void reservations(HttpExchange ex) throws IOException {
            String key = ex.getRequestHeaders().getFirst("Idempotency-Key");
            String rest = ex.getRequestURI().getPath().substring("/budget/reservations".length());
            if (rest.startsWith("/") && rest.length() > 1) {
                String[] parts = rest.substring(1).split("/");
                if ("GET".equals(ex.getRequestMethod()) && parts.length == 1) {
                    Map<String, Object> r = new java.util.LinkedHashMap<>(Map.of("reservationId", parts[0],
                            "state", reservationState, "amount", "3692.70"));
                    if (reservationVersion != null) {
                        r.put("reservationVersion", reservationVersion);
                    }
                    send(ex, 200, r);
                    return;
                }
                JsonNode body = Json.MAPPER.readTree(ex.getRequestBody());
                synchronized (commands) {
                    commands.add(body);
                }
                String state = "pass".equals(parts[1]) ? "PASSED" : "RELEASED";
                send(ex, 200, Map.of("reservationId", parts[0], "state", state, "amount", "3692.70",
                        "reservationVersion", (reservationVersion == null ? 1 : reservationVersion) + 1));
                return;
            }
            if ("GET".equals(ex.getRequestMethod())) {
                if (findBroken) {
                    send(ex, 503, Map.of("code", "BUDGET_VALIDATION_UNAVAILABLE"));
                    return;
                }
                String q = ex.getRequestURI().getRawQuery();
                String k = q == null ? "" : java.net.URLDecoder.decode(q.replace("idempotencyKey=", ""), StandardCharsets.UTF_8);
                Map<String, Object> found = byKey.get(k);
                send(ex, 200, found == null ? List.of() : List.of(found));
                return;
            }
            Map<String, String> h = new ConcurrentHashMap<>();
            ex.getRequestHeaders().forEach((n, v) -> h.put(n.toLowerCase(), v.get(0)));
            synchronized (reserveHeaders) {
                reserveHeaders.add(h);
            }
            if (key == null || ex.getRequestHeaders().getFirst("X-Authz-Decision-Id") == null) {
                send(ex, 400, Map.of("code", "BAD_REQUEST"));
                return;
            }
            if (insufficient) {
                send(ex, 422, Map.of("code", "BUDGET_INSUFFICIENT"));
                return;
            }
            Map<String, Object> res = byKey.computeIfAbsent(key, k -> {
                reserves.incrementAndGet();
                return Map.of("reservationId", "RES-" + reserves.get(), "state", "RESERVED");
            });
            if (dropFirstReserveAnswer) {
                // every answer under this key is lost (the transport retries an idempotent POST): the effect stays one
                send(ex, 504, Map.of("code", "GATEWAY_TIMEOUT"));   // the effect happened, the answer was lost
                return;
            }
            send(ex, 201, noReservationId ? Map.of("state", "RESERVED") : res);
        }

        private static void send(HttpExchange ex, int status, Object body) throws IOException {
            byte[] b = Json.bytes(body);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        }

        @Override
        public void close() {
            srv.stop(0);
        }
    }

    FakeIfms ifms;
    SangamConnector c;

    @BeforeEach
    void setUp() throws IOException {
        ifms = new FakeIfms();
        c = IfmsBudget.connector("ifms.budgetReservation", ConnectorProfile.SIMULATOR,
                new IfmsBudget.Settings(ifms.budget(), ifms.identity(), "IFMS-RJ-TEST", null), token(), HttpTransport.forSimulator());
    }

    @AfterEach
    void tearDown() {
        ifms.close();
    }

    static ProviderTokens.TokenSource token() {
        return new ProviderTokens.TokenSource() {
            @Override
            public String token(String tenantId) {
                return "test-token";
            }

            @Override
            public void invalidate(String tenantId) {
            }

            @Override
            public boolean refreshable() {
                return false;
            }
        };
    }

    static ConnectorRequest reserve(String businessKey) {
        return new ConnectorRequest("GOI.FIN", UUID.randomUUID(), "a", 1, "root", businessKey, "reserve",
                Map.of("fy", "2026-27", "ddoCode", "PHL-DDO-0442", "headOfAccount", "2202-02-109-02-01-01",
                        "amount", "369270", "onBehalfOfUserId", "mohan.jangid", "seatId", "DDO-PHL-DDO-0442"), null);
    }

    @Test
    void reservedOnlyWithAnIfmsReservationIdAndTheDecisionIsTakenOnBehalfOfTheDdo() {
        ConnectorResult r = c.invoke(reserve("RJ-B-RJ2627-000067-R1"));
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class, r, r::toString);
        assertEquals("RESERVED", s.output().get("outcome"));
        assertEquals("RES-1", s.output().get("reservationId"));
        assertEquals("IFMS-RJ-TEST", s.output().get("sourceSystem"));
        JsonNode d = ifms.decides.get(0);
        assertEquals("mohan.jangid", d.path("userId").asText());
        assertEquals("budget.reserve", d.path("action").asText());
        assertEquals("BILL", d.path("objectType").asText());
        assertEquals("RJ-B-RJ2627-000067-R1", d.path("objectId").asText());
        assertEquals("3692.70", d.path("amount").asText());
        assertEquals(1, d.path("onBehalfOf").path("objectVersion").asLong());
        assertEquals("PHL-DDO-0442", d.path("scope").path("orgId").asText());
        assertEquals("sgm:GOI.FIN:RJ-B-RJ2627-000067-R1:reserve:v1", s.output().get("idempotencyKey"));
    }

    @Test
    void aRepeatOfTheSameBillNeverReservesTwiceAndSendsTheSameKey() {
        c.invoke(reserve("RJ-B-RJ2627-000067-R1"));
        ConnectorResult again = c.invoke(reserve("RJ-B-RJ2627-000067-R1"));   // a new operation id, the same bill
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class, again);
        assertTrue(s.duplicate());
        assertEquals("RES-1", s.output().get("reservationId"));
        assertEquals(1, ifms.reserves.get());
        assertEquals(1, ifms.reserveHeaders.size(), "the second call is answered from the status read, no second POST");
    }

    @Test
    void aLostAnswerIsUnknownAndTheLookupBySameKeyFindsTheReservation() {
        ifms.dropFirstReserveAnswer = true;
        ConnectorRequest r = reserve("RJ-B-RJ2627-000075-R1");
        assertInstanceOf(ConnectorResult.OutcomeUnknown.class, c.invoke(r));
        ifms.dropFirstReserveAnswer = false;
        LookupResult.Found f = assertInstanceOf(LookupResult.Found.class, c.lookup(r));
        assertEquals("RES-1", f.providerRef());
        assertEquals("RESERVED", f.output().get("outcome"));
        assertEquals(1, ifms.reserves.get());
    }

    @Test
    void aLookupBeforeAnyEffectIsNotFoundSoTheSameKeyMayBeRetried() {
        assertInstanceOf(LookupResult.NotFound.class, c.lookup(reserve("RJ-B-NEVER-SENT-01")));
    }

    @Test
    void anAnswerWithoutAReservationIdIsNeverReserved() {
        ifms.noReservationId = true;
        ConnectorResult r = c.invoke(reserve("RJ-B-RJ2627-000078-R1"));
        assertFalse(r instanceof ConnectorResult.Success, r::toString);
    }

    @Test
    void insufficientBudgetIsABusinessFailureMarkedInsufficient() {
        ifms.insufficient = true;
        ConnectorResult.BusinessFailure f = assertInstanceOf(ConnectorResult.BusinessFailure.class,
                c.invoke(reserve("RJ-B-RJ2627-000067-R2")));
        assertEquals("BUDGET_INSUFFICIENT", f.code());
        assertEquals("INSUFFICIENT", f.output().get("outcome"));
    }

    @Test
    void aDeniedOrRefusedDecisionSendsNoReserve() {
        ifms.allow = false;
        ConnectorResult.BusinessFailure f = assertInstanceOf(ConnectorResult.BusinessFailure.class,
                c.invoke(reserve("RJ-B-RJ2627-000067-R3")));
        assertEquals("AUTHZ_DENIED", f.code());
        ifms.allow = true;
        ifms.decideStatus = 403;
        assertInstanceOf(ConnectorResult.BusinessFailure.class, c.invoke(reserve("RJ-B-RJ2627-000067-R4")));
        ifms.decideStatus = 503;
        assertInstanceOf(ConnectorResult.TransientFailure.class, c.invoke(reserve("RJ-B-RJ2627-000067-R5")));
        assertEquals(0, ifms.reserveHeaders.size());
    }

    @Test
    void anUnreadableStatusKeepsTheBillPendingAndSendsNoReserve() {
        ifms.findBroken = true;
        assertInstanceOf(ConnectorResult.TransientFailure.class, c.invoke(reserve("RJ-B-RJ2627-000067-R6")));
        assertEquals(0, ifms.reserveHeaders.size());
    }

    @Test
    void invalidInputIsRefusedBeforeAnyCall() {
        for (Map<String, Object> bad : List.of(
                Map.<String, Object>of("fy", "2026", "ddoCode", "D", "headOfAccount", "2202-02-109-02-01-01", "amount", "1",
                        "onBehalfOfUserId", "u"),
                Map.<String, Object>of("fy", "2026-27", "ddoCode", "D", "headOfAccount", "2202-02-109", "amount", "1",
                        "onBehalfOfUserId", "u"),
                Map.<String, Object>of("fy", "2026-27", "ddoCode", "D", "headOfAccount", "2202-02-109-02-01-01", "amount", "-5",
                        "onBehalfOfUserId", "u"),
                Map.<String, Object>of("fy", "2026-27", "ddoCode", "D", "headOfAccount", "2202-02-109-02-01-01", "amount", "1.5",
                        "onBehalfOfUserId", "u"))) {
            ConnectorRequest r = new ConnectorRequest("GOI.FIN", UUID.randomUUID(), "a", 1, "root", "RJ-B-BAD-000001", "reserve",
                    bad, null);
            assertInstanceOf(ConnectorResult.BusinessFailure.class, c.invoke(r), bad::toString);
        }
        assertEquals(0, ifms.reserveHeaders.size());
    }

    @Test
    void passWithoutAPublishedReservationVersionFailsClosed() {
        // a 2.2.0 provider publishes no reservationVersion; the decision cannot be bound, so nothing is sent
        ifms.reservationVersion = null;
        ConnectorResult.BusinessFailure f = assertInstanceOf(ConnectorResult.BusinessFailure.class, c.invoke(pass()));
        assertEquals("RESERVATION_VERSION_UNAVAILABLE", f.code());
        assertEquals(0, ifms.decides.size(), "no decision asked");
        assertEquals(0, ifms.commands.size(), "nothing sent");
    }

    static ConnectorRequest pass() {
        return new ConnectorRequest("GOI.FIN", UUID.randomUUID(), "a", 1, "root", "RJ-B-RJ2627-000067-R1", "pass",
                Map.of("reservationId", "RES-1", "amount", "369270", "ddoCode", "PHL-DDO-0442",
                        "onBehalfOfUserId", "to.user", "seatId", "TRS-PHL-1", "seatScopeOrgId", "RJ-STATE"), null);
    }

    /** SD-652 (5): pass is decided on the treasury seat's own scope, never on the DDO office. */
    @Test
    void passIsDecidedOnTheTreasurySeatScopeNotTheDdoOffice() {
        assertInstanceOf(ConnectorResult.Success.class, c.invoke(pass()));
        JsonNode scope = ifms.decides.get(0).path("scope");
        assertEquals("RJ-STATE", scope.path("orgId").asText());
        assertEquals("ADMINISTRATIVE", scope.path("relationshipType").asText());
    }

    /** SD-652 (1): the pass carries the identity-authz decision taken for the passing seat, not a made-up reference. */
    @Test
    void thePassDecisionIdIsTheRealIdentityDecision() {
        assertInstanceOf(ConnectorResult.Success.class, c.invoke(pass()));
        assertEquals(ifms.lastDecisionId, ifms.commands.get(0).path("passDecisionId").asText());
        assertFalse(ifms.commands.get(0).path("passDecisionId").asText().startsWith("sangam:"));
    }

    /** A repeat after a lost answer finds the reservation PASSED: no new decision, nothing sent again. */
    @Test
    void aRepeatedPassOfAPassedReservationSendsNothing() {
        ifms.reservationState = "PASSED";
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class, c.invoke(pass()));
        assertTrue(s.duplicate());
        assertEquals(0, ifms.decides.size());
        assertEquals(0, ifms.commands.size());
    }

    /** SD-652 (5) planted gap: no seat scope, no decision and nothing sent. */
    @Test
    void passWithoutASeatScopeFailsClosed() {
        ConnectorRequest r = new ConnectorRequest("GOI.FIN", UUID.randomUUID(), "a", 1, "root", "RJ-B-RJ2627-000067-R1",
                "pass", Map.of("reservationId", "RES-1", "amount", "369270", "ddoCode", "PHL-DDO-0442",
                        "onBehalfOfUserId", "to.user", "seatId", "TRS-PHL-1"), null);
        ConnectorResult.BusinessFailure f = assertInstanceOf(ConnectorResult.BusinessFailure.class, c.invoke(r));
        assertEquals("SEAT_SCOPE_MISSING", f.code());
        assertEquals(0, ifms.decides.size());
        assertEquals(0, ifms.commands.size());
    }

    /** SD-643: the pass decision binds the reservation's published version (2.3.0), never a stale or absent one. */
    @Test
    void passBindsTheDecisionToThePublishedReservationVersion() {
        ifms.reservationVersion = 7L;
        ConnectorResult r = c.invoke(pass());
        assertInstanceOf(ConnectorResult.Success.class, r, r::toString);
        assertEquals(1, ifms.decides.size());
        JsonNode d = ifms.decides.get(0);
        assertEquals("budget.pass", d.path("action").asText());
        assertEquals("RESERVATION", d.path("objectType").asText());
        assertEquals(7L, d.path("onBehalfOf").path("objectVersion").asLong(d.path("objectVersion").asLong()),
                "bound to version 7: " + d);
        assertEquals(1, ifms.commands.size());
    }

    /** SD-643 planted fault: a version that is not a positive integer is never bound. */
    @Test
    void aZeroOrNegativeVersionIsNeverBound() {
        for (long v : new long[] {0L, -1L}) {
            ifms.reservationVersion = v;
            assertInstanceOf(ConnectorResult.BusinessFailure.class, c.invoke(pass()), "version " + v);
        }
        assertEquals(0, ifms.decides.size());
    }

    /** SD-641: a treasury return releases with the contract trigger and the case as reference. */
    @Test
    void releaseSendsTheContractTriggerAndTheCaseReference() {
        ConnectorRequest r = new ConnectorRequest("GOI.FIN", UUID.randomUUID(), "a", 1, "root", "RJ-B-RJ2627-000067-R1",
                "release", Map.of("reservationId", "RES-1", "amount", "369270", "ddoCode", "PHL-DDO-0442",
                        "onBehalfOfUserId", "to.user", "seatId", "TRS-PHL-1", "trigger", "final_rejection",
                        "seatScopeOrgId", "RJ-STATE"), null);
        assertInstanceOf(ConnectorResult.Success.class, c.invoke(r));
        assertEquals("budget.release", ifms.decides.get(0).path("action").asText());
        JsonNode b = ifms.commands.get(0);
        assertEquals("FINAL_REJECTION", b.path("trigger").asText());
        assertEquals("sangam:RJ-B-RJ2627-000067-R1", b.path("triggerRef").asText());
        assertEquals("3692.70", b.path("requestedAmount").asText());
    }

    @Test
    void onlyTheStatusOperationIsReadOnly() {
        assertTrue(c.readOnly(new ConnectorRequest("t", UUID.randomUUID(), "a", 1, "r", "b", "status", Map.of(), null)));
        assertFalse(c.readOnly(reserve("RJ-B-X-0000001")));
    }
}
