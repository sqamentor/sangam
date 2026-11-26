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

    static ConnectorRequest actual(Map<String, String> extra) {
        Map<String, String> in = new java.util.HashMap<>(Map.of("reservationId", "RES-1", "amount", "369270",
                "ddoCode", "PHL-DDO-0442", "onBehalfOfUserId", "ddo.user", "seatId", "DDO-1", "seatScopeOrgId", "PHL-DDO-0442",
                "evidenceId", "EV-1", "voucherId", "V-1"));
        in.putAll(extra);
        return new ConnectorRequest("GOI.FIN", UUID.randomUUID(), "a", 1, "root", "RJ-B-RJ2627-000067-R1", "actual",
                Map.copyOf(in), null);
    }

    /** SD-655 / SD-659 step 5: pass and release happen in IFMS; the connector offers neither and sends nothing. */
    @Test
    void passAndReleaseAreNoLongerOffered() {
        for (String op : new String[] {"pass", "release"}) {
            ConnectorRequest r = new ConnectorRequest("GOI.FIN", UUID.randomUUID(), "a", 1, "root", "RJ-B-RJ2627-000067-R1", op,
                    Map.of("reservationId", "RES-1", "amount", "369270"), null);
            ConnectorResult.BusinessFailure f = assertInstanceOf(ConnectorResult.BusinessFailure.class, c.invoke(r), op);
            assertEquals("UNSUPPORTED_OPERATION", f.code());
            assertFalse(c.descriptor().operations().contains(op), op);
        }
        assertEquals(0, ifms.decides.size());
        assertEquals(0, ifms.commands.size());
    }

    @Test
    void actualWithoutAPublishedReservationVersionFailsClosed() {
        ifms.reservationVersion = null;
        ConnectorResult.BusinessFailure f = assertInstanceOf(ConnectorResult.BusinessFailure.class, c.invoke(actual(Map.of())));
        assertEquals("RESERVATION_VERSION_UNAVAILABLE", f.code());
        assertEquals(0, ifms.decides.size(), "no decision asked");
        assertEquals(0, ifms.commands.size(), "nothing sent");
    }

    /** SD-643: the actual binds the reservation's published version; zero or negative is never bound. */
    @Test
    void actualBindsThePublishedVersionAndNeverAZeroOne() {
        for (long v : new long[] {0L, -1L}) {
            ifms.reservationVersion = v;
            assertInstanceOf(ConnectorResult.BusinessFailure.class, c.invoke(actual(Map.of())), "version " + v);
        }
        assertEquals(0, ifms.decides.size());
        ifms.reservationVersion = 7L;
        ConnectorResult r = c.invoke(actual(Map.of()));
        assertInstanceOf(ConnectorResult.Success.class, r, r::toString);
        JsonNode d = ifms.decides.get(0);
        assertEquals("budget.actual", d.path("action").asText());
        assertEquals(7L, d.path("onBehalfOf").path("objectVersion").asLong());
        JsonNode b = ifms.commands.get(0);
        assertEquals("EV-1", b.path("evidenceId").asText());
        assertEquals("V-1", b.path("voucherId").asText());
        assertEquals("3692.70", b.path("amount").asText());
    }

    /** Planted gap: no scope named, no decision and nothing sent. */
    @Test
    void actualWithoutAScopeFailsClosed() {
        ConnectorResult.BusinessFailure f = assertInstanceOf(ConnectorResult.BusinessFailure.class,
                c.invoke(actual(Map.of("seatScopeOrgId", ""))));
        assertEquals("SEAT_SCOPE_MISSING", f.code());
        assertEquals(0, ifms.commands.size());
    }

    @Test
    void onlyTheStatusOperationIsReadOnly() {
        assertTrue(c.readOnly(new ConnectorRequest("t", UUID.randomUUID(), "a", 1, "r", "b", "status", Map.of(), null)));
        assertFalse(c.readOnly(reserve("RJ-B-X-0000001")));
    }
}
