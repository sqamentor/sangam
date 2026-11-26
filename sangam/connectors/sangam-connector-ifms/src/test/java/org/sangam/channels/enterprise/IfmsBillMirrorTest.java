// SPDX-License-Identifier: Apache-2.0
package org.sangam.channels.enterprise;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.core.integration.ConnectorProfile;
import org.sangam.core.integration.ConnectorRequest;
import org.sangam.core.integration.ConnectorResult;
import org.sangam.core.integration.SangamConnector;
import org.sangam.integration.connector.HttpTransport;
import org.sangam.integration.connector.Json;

/**
 * SD-655 / SD-657: the bill is mirrored into IFMS (cde-bill 2.3.0), signed through document-dsc (SD-656 demo
 * envelope), submitted adopting the reservation made at the DDO forward, and its payment is read back. The IFMS
 * treasury passes it; Sangam never passes or pays an IFMS-owned bill.
 */
class IfmsBillMirrorTest {

    static final class FakeIfms implements AutoCloseable {
        final HttpServer srv;
        final Map<String, String> billByKey = new ConcurrentHashMap<>();
        final List<JsonNode> creates = new ArrayList<>();
        final List<JsonNode> verifies = new ArrayList<>();
        final List<JsonNode> submits = new ArrayList<>();
        final List<Map<String, String>> submitHeaders = new ArrayList<>();
        final List<JsonNode> decides = new ArrayList<>();
        final AtomicInteger bills = new AtomicInteger();
        volatile boolean allow = true;
        volatile boolean signatureValid = true;
        volatile List<Object> payments = List.of();

        FakeIfms() throws IOException {
            srv = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            srv.createContext("/id/authz/decide", this::decide);
            srv.createContext("/bill/bills", this::bills);
            srv.createContext("/doc/documents", ex -> {
                ex.getRequestBody().readAllBytes();
                send(ex, 201, Map.of("docId", "DOC-1"));
            });
            srv.createContext("/doc/signatures/verify", ex -> {
                JsonNode b = Json.MAPPER.readTree(ex.getRequestBody());
                synchronized (verifies) {
                    verifies.add(b);
                }
                send(ex, 200, signatureValid
                        ? Map.of("valid", true, "signatureEnvelopeDocId", "ENV-1")
                        : Map.of("valid", false, "reason", "SIGNER_CODE_INVALID", "signatureEnvelopeDocId", "ENV-X"));
            });
            srv.createContext("/pay/payments", ex -> send(ex, 200, payments));
            srv.start();
        }

        URI at(String p) {
            return URI.create("http://127.0.0.1:" + srv.getAddress().getPort() + "/" + p + "/");
        }

        private void decide(HttpExchange ex) throws IOException {
            JsonNode body = Json.MAPPER.readTree(ex.getRequestBody());
            synchronized (decides) {
                decides.add(body);
            }
            send(ex, 200, Map.of("allow", allow, "decisionId", "AZD-" + decides.size(),
                    "reasonCodes", List.of(allow ? "ALLOWED" : "CAPABILITY_NOT_GRANTED")));
        }

        private void bills(HttpExchange ex) throws IOException {
            String rest = ex.getRequestURI().getPath().substring("/bill/bills".length());
            if ("POST".equals(ex.getRequestMethod()) && rest.isEmpty()) {
                JsonNode b = Json.MAPPER.readTree(ex.getRequestBody());
                synchronized (creates) {
                    creates.add(b);
                }
                String key = ex.getRequestHeaders().getFirst("Idempotency-Key");
                String id = billByKey.computeIfAbsent(key == null ? UUID.randomUUID().toString() : key,
                        k -> "BILL-" + bills.incrementAndGet());
                send(ex, 201, Map.of("billId", id, "status", "DRAFT"));
                return;
            }
            if ("POST".equals(ex.getRequestMethod()) && rest.endsWith("/submit")) {
                JsonNode b = Json.MAPPER.readTree(ex.getRequestBody());
                Map<String, String> h = new HashMap<>();
                ex.getRequestHeaders().forEach((n, v) -> h.put(n.toLowerCase(), v.get(0)));
                synchronized (submits) {
                    submits.add(b);
                    submitHeaders.add(h);
                }
                send(ex, 200, Map.of("billId", rest.substring(1, rest.length() - "/submit".length()), "status", "SUBMITTED"));
                return;
            }
            send(ex, 200, Map.of("billId", rest.substring(1), "status", "PASSED"));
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
                new IfmsBudget.Settings(ifms.at("budget"), ifms.at("id"), "IFMS-RJ-TEST", null,
                        ifms.at("bill"), ifms.at("doc"), ifms.at("pay")),
                IfmsBudgetTest.token(), HttpTransport.forSimulator());
    }

    @AfterEach
    void tearDown() {
        ifms.close();
    }

    static ConnectorRequest op(String op, Map<String, Object> extra) {
        Map<String, Object> in = new HashMap<>(Map.of("fy", "2026-27", "ddoCode", "PHL-DDO-0442",
                "headOfAccount", "2202-02-109-02-01-01", "amount", "369270", "onBehalfOfUserId", "mohan.jangid",
                "seatId", "DDO-PHL-DDO-0442"));
        in.putAll(extra);
        return new ConnectorRequest("GOI.FIN", UUID.randomUUID(), "a", 1, "root", "RJ-B-RJ2627-000067-R1", op, in, null);
    }

    static ConnectorRequest mirror() {
        return op("mirror", Map.of("payeeId", "PAYEE-1", "billTypeCode", "CONTINGENT", "periodFrom", "2026-04-01",
                "periodTo", "2026-04-30"));
    }

    @Test
    void theMirrorIsOneSangamSourcedBillPerCase() {
        ConnectorResult.Success a = assertInstanceOf(ConnectorResult.Success.class, c.invoke(mirror()));
        ConnectorResult.Success b = assertInstanceOf(ConnectorResult.Success.class, c.invoke(mirror()));
        assertEquals("BILL-1", a.output().get("ifmsBillId"));
        assertEquals("BILL-1", b.output().get("ifmsBillId"), "a repeat of the case yields the same IFMS bill");
        assertEquals(1, ifms.bills.get());
        JsonNode body = ifms.creates.get(0);
        assertEquals("SANGAM", body.path("sourceModule").asText());
        assertEquals("RJ-B-RJ2627-000067-R1", body.path("sourceRef").asText());
        assertEquals("3692.70", body.path("payees").get(0).path("claimedAmount").asText());
    }

    @Test
    void theReservationIsForTheIfmsBillButItsKeyStaysWithTheCase() {
        ConnectorRequest r = op("reserve", Map.of("ifmsBillId", "BILL-7"));
        assertEquals("BILL-7", IfmsBudget.sourceId(r));
        assertEquals(IfmsBudget.idempotencyKey(op("reserve", Map.of()), "reserve"), IfmsBudget.idempotencyKey(r, "reserve"));
    }

    @Test
    void theDdoSignsWithTheDemoEnvelopeAndOnlyAValidSignatureYieldsAnEnvelope() {
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class,
                c.invoke(op("sign", Map.of("ifmsBillId", "BILL-1", "signCode", "123456"))));
        assertEquals("ENV-1", s.output().get("signatureEnvelopeDocId"));
        JsonNode v = ifms.verifies.get(0);
        assertEquals("DOC-1", v.path("docId").asText());
        assertEquals("mohan.jangid", v.path("signerUserId").asText());
        String env = new String(Base64.getDecoder().decode(v.path("envelopeBase64").asText()), StandardCharsets.UTF_8);
        assertTrue(env.startsWith("ONEIFMS-DEMO-SIGN/1\n123456\n"), env);

        ifms.signatureValid = false;
        ConnectorResult.BusinessFailure bad = assertInstanceOf(ConnectorResult.BusinessFailure.class,
                c.invoke(op("sign", Map.of("ifmsBillId", "BILL-1", "signCode", "000000"))));
        assertEquals("SIGNATURE_INVALID", bad.code());

        ConnectorResult.BusinessFailure none = assertInstanceOf(ConnectorResult.BusinessFailure.class,
                c.invoke(op("sign", Map.of("ifmsBillId", "BILL-1"))));
        assertEquals("SIGNATURE_MISSING", none.code());
    }

    static ConnectorRequest submit() {
        return op("submit", Map.of("ifmsBillId", "BILL-1", "signatureEnvelopeDocId", "ENV-1", "reservationId", "RES-1"));
    }

    @Test
    void submitAdoptsTheReservationAndIsDecidedForTheDdo() {
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class, c.invoke(submit()));
        assertEquals("SUBMITTED", s.output().get("outcome"));
        JsonNode b = ifms.submits.get(0);
        assertEquals("RES-1", b.path("adoptReservationId").asText());
        assertEquals("ENV-1", b.path("signatureEnvelopeDocId").asText());
        JsonNode d = ifms.decides.get(0);
        assertEquals("bill.submit", d.path("action").asText());
        assertEquals("BILL-1", d.path("objectId").asText());
        assertEquals("mohan.jangid", d.path("userId").asText());
        assertEquals("PHL-DDO-0442", d.path("scope").path("orgId").asText(), "the DDO's act, on the DDO office");
        assertEquals("AZD-1", ifms.submitHeaders.get(0).get("x-authz-decision-id"));
    }

    @Test
    void aDeniedSubmitDecisionSendsNoSubmit() {
        ifms.allow = false;
        assertFalse(c.invoke(submit()) instanceof ConnectorResult.Success);
        assertTrue(ifms.submits.isEmpty());
    }

    @Test
    void thePaymentReadCarriesTheCreditEvidenceAndRefusesToGuessBetweenLines() {
        ifms.payments = List.of(Map.of("logicalPaymentId", "LP-1", "state", "CREDIT_DEEMED", "netAmount", "3692.70",
                "stateHistory", List.of(Map.of("toState", "DISPATCHED"),
                        Map.of("toState", "CREDIT_DEEMED", "evidenceId", "EVD-1"))));
        ConnectorRequest r = op("payment", Map.of("ifmsBillId", "BILL-1"));
        assertTrue(c.readOnly(r));
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class, c.invoke(r));
        assertEquals("CREDIT_DEEMED", s.output().get("paymentState"));
        assertEquals("EVD-1", s.output().get("evidenceId"));

        ifms.payments = List.of(Map.of("logicalPaymentId", "LP-1", "state", "DISPATCHED"),
                Map.of("logicalPaymentId", "LP-2", "state", "DISPATCHED"));
        ConnectorResult.Success two = assertInstanceOf(ConnectorResult.Success.class, c.invoke(r));
        assertEquals("AMBIGUOUS", two.output().get("paymentState"));
    }

    @Test
    void anUnsafeBillIdIsRefusedBeforeAnyCall() {
        assertFalse(c.invoke(op("submit", Map.of("ifmsBillId", "../x", "signatureEnvelopeDocId", "ENV-1",
                "reservationId", "RES-1"))) instanceof ConnectorResult.Success);
        assertTrue(ifms.submits.isEmpty());
        assertTrue(ifms.decides.isEmpty());
    }
}
