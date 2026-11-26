// SPDX-License-Identifier: Apache-2.0
package org.sangam.channels.enterprise;

import com.fasterxml.jackson.databind.JsonNode;
import org.sangam.channels.messenger.ProviderTokens;
import org.sangam.core.integration.ConnectorDescriptor;
import org.sangam.core.integration.ConnectorProfile;
import org.sangam.core.integration.ConnectorRequest;
import org.sangam.core.integration.ConnectorResult;
import org.sangam.core.integration.LookupResult;
import org.sangam.core.integration.SangamConnector;
import org.sangam.core.layer.CapabilityClass;
import org.sangam.integration.connector.HttpTransport;
import org.sangam.integration.connector.Json;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * IFMS budget reservation connector (SD-629, SD-632..SD-637). IFMS stays the budget owner: every bill takes an atomic
 * check-and-reserve in the IFMS budget-availability service (contract 2.1.0, {@code POST /reservations}) for the same
 * DDO, financial year and head, and the bill counts as reserved only when IFMS answers with a reservation id.
 *
 * <p>Each money command carries an identity-authz decision taken on behalf of the seat that acted (DDO forward for
 * {@code reserve}; treasury officer for {@code pass}, {@code actual}, {@code release}), requested by this service client.
 *
 * <p>Idempotency: the IFMS Idempotency-Key is derived from tenant, business key, operation and source version, so a
 * retry, a wake-up after a hold or a repeat after a time-out never creates a second reservation (SD-636). Class (a):
 * a lost answer becomes {@link ConnectorResult.OutcomeUnknown}, and {@link #lookup} reads the reservation back by the
 * same key ({@code GET /reservations?idempotencyKey=}); an empty answer means it never took effect.
 *
 * <p>Fail closed: any answer that is not a confirmed reservation id leaves the bill pending (business failure or
 * transient failure), never reserved. Outputs: {@code outcome} (RESERVED, PASSED, ACTUAL, RELEASED, NOT_FOUND,
 * INSUFFICIENT, DENIED, REFUSED), {@code reservationId}, {@code state}, {@code sourceSystem}, {@code idempotencyKey}.
 */
public final class IfmsBudget {

    public static final String TYPE = "ifms-budget";
    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9._:-]{16,128}$");
    private static final Pattern HEAD = Pattern.compile("^[0-9A-Za-z]+(-[0-9A-Za-z]+){5}$");
    private static final Pattern FY = Pattern.compile("^[0-9]{4}-[0-9]{2}$");
    private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9._:-]{1,128}$");

    /** Settings of one tenant's connector (deployment configuration, never per scenario). */
    public record Settings(URI budgetBase, URI identityBase, String sourceSystem, String minorUnitsPerRupee,
                           URI billBase, URI documentBase, URI paymentBase) {
        public Settings(URI budgetBase, URI identityBase, String sourceSystem, String minorUnitsPerRupee) {
            this(budgetBase, identityBase, sourceSystem, minorUnitsPerRupee, null, null, null);
        }

        public Settings {
            if (budgetBase == null || identityBase == null) {
                throw new IllegalArgumentException("budget-base and identity-base are required");
            }
            if (sourceSystem == null || sourceSystem.isBlank()) {
                throw new IllegalArgumentException("source-system is required (e.g. IFMS-RJ or IFMS-RJ-SIMULATED)");
            }
            minorUnitsPerRupee = minorUnitsPerRupee == null || minorUnitsPerRupee.isBlank() ? "100" : minorUnitsPerRupee;
        }
    }

    private IfmsBudget() {
    }

    public static SangamConnector connector(String id, ConnectorProfile profile, Settings s, ProviderTokens.TokenSource token,
                                            HttpTransport transport) {
        ConnectorDescriptor d = new ConnectorDescriptor(id, TYPE, CapabilityClass.A_IDEMPOTENT_WITH_LOOKUP,
                List.of("reserve", "status", "pass", "actual", "release", "mirror", "sign", "submit", "billStatus", "payment"),
                profile);
        return new SangamConnector() {
            @Override
            public ConnectorDescriptor descriptor() {
                return d;
            }

            @Override
            public boolean readOnly(ConnectorRequest r) {
                return "status".equals(r.operation()) || "billStatus".equals(r.operation()) || "payment".equals(r.operation());
            }

            @Override
            public ConnectorResult invoke(ConnectorRequest r) {
                try {
                    return switch (r.operation()) {
                        case "reserve" -> reserve(r);
                        case "status" -> status(r);
                        case "pass", "actual", "release" -> lifecycle(r);
                        case "mirror" -> mirror(r);
                        case "sign" -> sign(r);
                        case "submit" -> submit(r);
                        case "billStatus" -> billStatus(r);
                        case "payment" -> payment(r);
                        default -> ConnectorResult.BusinessFailure.of("UNSUPPORTED_OPERATION", r.operation());
                    };
                } catch (IllegalArgumentException e) {
                    return ConnectorResult.BusinessFailure.of("INVALID_REQUEST", e.getMessage());
                } catch (ProviderTokens.TokenUnavailableException e) {
                    return ConnectorResult.TransientFailure.noEffect("IFMS token unavailable");
                }
            }

            @Override
            public LookupResult lookup(ConnectorRequest r) {
                if (!"reserve".equals(r.operation())) {
                    return new LookupResult.NotSupported();
                }
                try {
                    return switch (find(r, idempotencyKey(r, "reserve"))) {
                        case Found f -> LookupResult.Found.success(reserved(r, f.reservation(), idempotencyKey(r, "reserve")),
                                f.reservation().path("reservationId").asText());
                        case NotFound n -> new LookupResult.NotFound();
                        case Unreadable u -> new LookupResult.Unavailable(u.reason());
                    };
                } catch (IllegalArgumentException | ProviderTokens.TokenUnavailableException e) {
                    return new LookupResult.Unavailable(e.getMessage());
                }
            }

            // ---- reserve ------------------------------------------------------------------------------------------

            private ConnectorResult reserve(ConnectorRequest r) {
                String key = idempotencyKey(r, "reserve");
                // a reservation that already took effect under this key is the answer (retry, wake-up, time-out)
                switch (find(r, key)) {
                    case Found f -> {
                        return new ConnectorResult.Success(reserved(r, f.reservation(), key),
                                f.reservation().path("reservationId").asText(), true);
                    }
                    case Unreadable u -> {
                        return ConnectorResult.TransientFailure.noEffect("status read failed: " + u.reason());
                    }
                    case NotFound n -> {
                        // go on
                    }
                }
                String amount = rupees(r.required("amount"));
                Map<String, Object> source = new LinkedHashMap<>();
                source.put("sourceType", "BILL");
                source.put("sourceId", sourceId(r));
                source.put("sourceVersion", sourceVersion(r));
                Decision decision = decide(r, "budget.reserve", "BILL", sourceId(r), sourceVersion(r), amount,
                        r.str("workflowStage", "SUBMIT"));
                if (decision.refusal() != null) {
                    return decision.refusal();
                }
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("stage", r.str("stage", "SUBMIT"));
                body.put("source", source);
                body.put("position", position(r));
                body.put("amount", amount);
                HttpTransport.Outcome o = send(r, "POST", s.budgetBase().resolve("reservations"), body, key, decision.id());
                return switch (o) {
                    case HttpTransport.Outcome.Response resp when resp.is2xx() -> {
                        JsonNode res = tree(resp);
                        String rid = res.path("reservationId").asText("");
                        // fail closed: no reservation id, no RESERVED
                        yield rid.isBlank() ? ConnectorResult.OutcomeUnknown.of("IFMS answered without a reservation id")
                                : ConnectorResult.Success.of(reserved(r, res, key), rid);
                    }
                    case HttpTransport.Outcome.Response resp when resp.status() == 409
                            && "RESERVATION_EXISTS_USE_ADJUST".equals(code(resp)) ->
                            ConnectorResult.BusinessFailure.of("RESERVATION_EXISTS_USE_ADJUST",
                                    "the bill already holds a live IFMS reservation under another key");
                    case HttpTransport.Outcome.Response resp when resp.status() == 409
                            && "IDEMPOTENCY_IN_PROGRESS".equals(code(resp)) ->
                            ConnectorResult.OutcomeUnknown.of("IFMS is still processing this key");
                    default -> refusalOrUnknown(o, "INSUFFICIENT");
                };
            }

            private Map<String, Object> reserved(ConnectorRequest r, JsonNode res, String key) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("outcome", "RESERVED");
                out.put("reservationId", res.path("reservationId").asText());
                out.put("state", res.path("state").asText(""));
                out.put("sourceSystem", s.sourceSystem());
                out.put("idempotencyKey", key);
                return out;
            }

            // ---- status -------------------------------------------------------------------------------------------

            private ConnectorResult status(ConnectorRequest r) {
                String key = idempotencyKey(r, r.str("forOperation", "reserve"));
                return switch (find(r, key)) {
                    case Found f -> ConnectorResult.Success.of(reserved(r, f.reservation(), key),
                            f.reservation().path("reservationId").asText());
                    case NotFound n -> ConnectorResult.Success.of(Map.of("outcome", "NOT_FOUND", "sourceSystem", s.sourceSystem(),
                            "idempotencyKey", key), null);
                    case Unreadable u -> ConnectorResult.TransientFailure.noEffect("status read failed: " + u.reason());
                };
            }

            // ---- pass / actual / release ---------------------------------------------------------------------------

            private ConnectorResult lifecycle(ConnectorRequest r) {
                String rid = r.required("reservationId");
                if (!SAFE_ID.matcher(rid).matches()) {
                    throw new IllegalArgumentException("reservationId is not a safe id");
                }
                URI resUri = s.budgetBase().resolve("reservations/" + rid);
                HttpTransport.Outcome got = send(r, "GET", resUri, null, null, null);
                if (!(got instanceof HttpTransport.Outcome.Response gr) || !gr.is2xx()) {
                    return refusalOrUnknown(got, "REFUSED");
                }
                JsonNode res = tree(gr);
                // SD-643: budget-availability 2.3.0 Reservation.reservationVersion is the version the decision binds to
                JsonNode rv = res.path("reservationVersion");
                long version = rv.isIntegralNumber() ? rv.asLong() : 0;
                String reservedAmount = res.path("amount").isTextual() ? res.path("amount").asText() : null;
                if (version <= 0 || reservedAmount == null) {
                    // an older provider (2.2.0 and before) publishes no version: the decision cannot be bound, fail closed
                    return ConnectorResult.BusinessFailure.of("RESERVATION_VERSION_UNAVAILABLE",
                            "IFMS reservation carries no version; the decision cannot be bound");
                }
                String op = r.operation();
                Map<String, Object> body = new LinkedHashMap<>();
                String done;
                switch (op) {
                    case "pass" -> {
                        // SD-652: passDecisionId is the identity-authz decision taken below for the passing officer's
                        // seat (never a made-up reference); set once the decision is known
                        body.put("admittedAmount", rupees(r.required("amount")));
                        done = "PASSED";
                    }
                    case "actual" -> {
                        body.put("evidenceId", r.required("evidenceId"));
                        body.put("voucherId", r.required("voucherId"));
                        body.put("amount", rupees(r.required("amount")));
                        done = "ACTUAL";
                    }
                    default -> {
                        body.put("trigger", r.required("trigger").toUpperCase(Locale.ROOT));
                        body.put("triggerRef", r.str("triggerRef", "sangam:" + r.businessKey()));
                        body.put("requestedAmount", rupees(r.required("amount")));
                        done = "RELEASED";
                    }
                }
                // a repeat after a lost answer: the change already took effect, so it is the answer (a new decision
                // would change the body and IFMS would refuse the same key as reused)
                String already = res.path("state").asText("");
                if (("pass".equals(op) && "PASSED".equals(already)) || ("release".equals(op) && "RELEASED".equals(already))) {
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("outcome", done);
                    out.put("reservationId", rid);
                    out.put("state", already);
                    out.put("sourceSystem", s.sourceSystem());
                    out.put("idempotencyKey", idempotencyKey(r, op));
                    return new ConnectorResult.Success(out, rid, true);
                }
                Decision decision = decide(r, "budget." + op, "RESERVATION", rid, version, reservedAmount,
                        r.str("workflowStage", "APPROVE"));
                if (decision.refusal() != null) {
                    return decision.refusal();
                }
                if ("pass".equals(op)) {
                    body.put("passDecisionId", decision.id());
                }
                String key = idempotencyKey(r, op);
                HttpTransport.Outcome o = send(r, "POST", s.budgetBase().resolve("reservations/" + rid + "/" + op), body, key,
                        decision.id());
                if (o instanceof HttpTransport.Outcome.Response resp && resp.is2xx()) {
                    JsonNode after = tree(resp);
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("outcome", done);
                    out.put("reservationId", rid);
                    out.put("state", after.path("state").asText(""));
                    out.put("sourceSystem", s.sourceSystem());
                    out.put("idempotencyKey", key);
                    return ConnectorResult.Success.of(out, rid);
                }
                return refusalOrUnknown(o, "REFUSED");
            }

            // ---- identity-authz on behalf of the seat ------------------------------------------------------------

            private Decision decide(ConnectorRequest r, String action, String objectType, String objectId, long version,
                                    String amount, String stage) {
                String person = r.required("onBehalfOfUserId");
                Map<String, Object> scope = new LinkedHashMap<>();
                if ("budget.reserve".equals(action) || "bill.submit".equals(action)) {
                    // the DDO forwards and submits (SD-657): the DDO office is the seat's scope
                    scope.put("relationshipType", "ADMINISTRATIVE");
                    scope.put("orgId", r.required("ddoCode"));
                } else {
                    // SD-652 (5): pass and release are the treasury seat's acts, decided on that seat's own scope
                    // (profile data), never on the DDO office; no seat scope, no decision (fail closed)
                    scope.put("relationshipType", r.str("seatScopeType", "ADMINISTRATIVE"));
                    String org = r.str("seatScopeOrgId");
                    if (org == null || org.isBlank()) {
                        return new Decision(null, ConnectorResult.BusinessFailure.of("SEAT_SCOPE_MISSING",
                                "no treasury seat scope for " + action + "; the decision is not asked"));
                    }
                    scope.put("orgId", org);
                }
                Map<String, Object> obo = new LinkedHashMap<>();
                obo.put("sourceRef", r.str("sourceRef", "sangam:" + r.tenantId() + ":" + r.businessKey() + ":" + r.operation()));
                obo.put("seatId", r.str("seatId"));
                obo.put("objectVersion", version);
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("userId", person);
                body.put("action", action);
                body.put("objectType", objectType);
                body.put("objectId", objectId);
                body.put("scope", scope);
                body.put("hoa", r.str("headOfAccount"));
                body.put("amount", amount);
                body.put("workflowStage", stage);
                body.put("onBehalfOf", obo);
                HttpTransport.Outcome o = send(r, "POST", s.identityBase().resolve("authz/decide"), body, null, null);
                if (o instanceof HttpTransport.Outcome.Response resp && resp.is2xx()) {
                    JsonNode dn = tree(resp);
                    if (dn.path("allow").asBoolean(false) && !dn.path("decisionId").asText("").isBlank()) {
                        return new Decision(dn.path("decisionId").asText(), null);
                    }
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("outcome", "DENIED");
                    out.put("reasonCodes", Json.MAPPER.convertValue(dn.path("reasonCodes"), Object.class));
                    out.put("sourceSystem", s.sourceSystem());
                    return new Decision(null, new ConnectorResult.BusinessFailure("AUTHZ_DENIED",
                            "identity-authz did not allow " + action + " on behalf of " + person, out));
                }
                if (o instanceof HttpTransport.Outcome.Response resp && resp.status() >= 400 && resp.status() < 500) {
                    return new Decision(null, new ConnectorResult.BusinessFailure("AUTHZ_DENIED",
                            "identity-authz refused the request: HTTP " + resp.status() + " " + code(resp),
                            Map.of("outcome", "DENIED", "sourceSystem", s.sourceSystem())));
                }
                // a decide is read-only: nothing happened, the money command is not sent
                return new Decision(null, ConnectorResult.TransientFailure.noEffect("identity-authz unavailable"));
            }

            // ---- SD-655 / SD-657: the bill is mirrored into IFMS; the IFMS treasury passes it ------------------------

            private URI base(URI b, String name) {
                if (b == null) {
                    throw new IllegalArgumentException(name + " is not configured for this tenant");
                }
                return b;
            }

            /** cde-bill createBill (2.3.0, sourceModule SANGAM), Idempotency-Key derived from the case: one IFMS bill. */
            private ConnectorResult mirror(ConnectorRequest r) {
                Map<String, Object> pos = position(r);
                Map<String, Object> payee = new LinkedHashMap<>();
                payee.put("lineId", "L1");
                payee.put("payeeId", r.required("payeeId"));
                payee.put("claimedAmount", rupees(r.required("amount")));
                payee.put("paymentMode", r.str("paymentMode", "EKUBER"));
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("billTypeCode", r.required("billTypeCode"));
                body.put("ddoCode", r.required("ddoCode"));
                body.put("fy", pos.get("fy"));
                body.put("head", pos.get("head"));
                body.put("periodFrom", r.required("periodFrom"));
                body.put("periodTo", r.required("periodTo"));
                body.put("payees", List.of(payee));
                body.put("sourceModule", "SANGAM");
                body.put("sourceRef", caseKey(r));
                String key = idempotencyKey(r, "mirror");
                HttpTransport.Outcome o = send(r, "POST", base(s.billBase(), "bill-base").resolve("bills"), body, key, null);
                if (o instanceof HttpTransport.Outcome.Response resp && resp.is2xx()) {
                    String id = tree(resp).path("billId").asText("");
                    if (!SAFE_ID.matcher(id).matches()) {
                        return ConnectorResult.OutcomeUnknown.of("IFMS answered without a bill id");
                    }
                    return ConnectorResult.Success.of(Map.of("outcome", "MIRRORED", "ifmsBillId", id,
                            "sourceSystem", s.sourceSystem(), "idempotencyKey", key), id);
                }
                return refusalOrUnknown(o, "REFUSED");
            }

            /**
             * document-dsc: store the bill text and verify the DDO's signature envelope (SD-656: in the local demo the
             * envelope carries the static code; anywhere else a real envelope). Only valid=true yields an envelope id.
             */
            private ConnectorResult sign(ConnectorRequest r) {
                String billId = safe(r.required("ifmsBillId"), "ifmsBillId");
                String signer = r.required("onBehalfOfUserId");
                String text = "IFMS bill " + billId + " v1 amount " + rupees(r.required("amount")) + " case " + caseKey(r);
                byte[] doc = text.getBytes(StandardCharsets.UTF_8);
                String boundary = "sgm" + UUID.randomUUID().toString().replace("-", "");
                StringBuilder mp = new StringBuilder();
                for (String[] f : new String[][] {{"docType", "BILL_SUBMISSION"}, {"objectType", "BILL"}, {"objectId", billId},
                        {"retentionClass", r.str("retentionClass", "BILL")}}) {
                    mp.append("--").append(boundary).append("\r\nContent-Disposition: form-data; name=\"").append(f[0])
                            .append("\"\r\n\r\n").append(f[1]).append("\r\n");
                }
                mp.append("--").append(boundary).append("\r\nContent-Disposition: form-data; name=\"file\"; filename=\"bill.txt\"")
                        .append("\r\nContent-Type: text/plain\r\n\r\n").append(text).append("\r\n--").append(boundary).append("--\r\n");
                URI docs = base(s.documentBase(), "document-base");
                Map<String, String> h = headers(r, idempotencyKey(r, "sign-doc"), null);
                h.put("Content-Type", "multipart/form-data; boundary=" + boundary);
                HttpTransport.Outcome stored = transport.execute(r.tenantId(), new HttpTransport.Call("POST", docs.resolve("documents"), h,
                        mp.toString().getBytes(StandardCharsets.UTF_8), null, true), deadline(r));
                if (!(stored instanceof HttpTransport.Outcome.Response sr && sr.is2xx())) {
                    return refusalOrUnknown(stored, "REFUSED");
                }
                String docId = tree((HttpTransport.Outcome.Response) stored).path("docId").asText("");
                if (!SAFE_ID.matcher(docId).matches()) {
                    return ConnectorResult.OutcomeUnknown.of("document-dsc answered without a docId");
                }
                String envelope = r.str("signatureEnvelopeBase64");
                if (envelope == null || envelope.isBlank()) {
                    String code = r.str("signCode");
                    if (code == null || code.isBlank()) {
                        return ConnectorResult.BusinessFailure.of("SIGNATURE_MISSING", "the DDO did not sign");
                    }
                    // SD-656 demo envelope (accepted only by the demo signer of document-dsc, demo profile + flag)
                    String env = "ONEIFMS-DEMO-SIGN/1\n" + code + "\n" + sha256Hex(doc);
                    envelope = java.util.Base64.getEncoder().encodeToString(env.getBytes(StandardCharsets.UTF_8));
                }
                Map<String, Object> vb = new LinkedHashMap<>();
                vb.put("docId", docId);
                vb.put("envelopeBase64", envelope);
                vb.put("signerUserId", signer);
                HttpTransport.Outcome v = send(r, "POST", docs.resolve("signatures/verify"), vb, idempotencyKey(r, "sign"), null);
                if (v instanceof HttpTransport.Outcome.Response vr && vr.is2xx()) {
                    JsonNode n = tree(vr);
                    String envId = n.path("signatureEnvelopeDocId").asText("");
                    if (!n.path("valid").asBoolean(false) || !SAFE_ID.matcher(envId).matches()) {
                        return ConnectorResult.BusinessFailure.of("SIGNATURE_INVALID", "document-dsc did not verify the signature");
                    }
                    return ConnectorResult.Success.of(Map.of("outcome", "SIGNED", "signatureEnvelopeDocId", envId,
                            "sourceSystem", s.sourceSystem()), envId);
                }
                return refusalOrUnknown(v, "REFUSED");
            }

            /** cde-bill submitBill, decided for the DDO seat, adopting the reservation made at the forward (2.3.0). */
            private ConnectorResult submit(ConnectorRequest r) {
                String billId = safe(r.required("ifmsBillId"), "ifmsBillId");
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("version", 1);
                body.put("signatureEnvelopeDocId", safe(r.required("signatureEnvelopeDocId"), "signatureEnvelopeDocId"));
                body.put("adoptReservationId", safe(r.required("reservationId"), "reservationId"));
                Decision decision = decide(r, "bill.submit", "BILL", billId, 1, rupees(r.required("amount")), "SUBMIT");
                if (decision.refusal() != null) {
                    return decision.refusal();
                }
                String key = idempotencyKey(r, "submit");
                HttpTransport.Outcome o = send(r, "POST", base(s.billBase(), "bill-base").resolve("bills/" + billId + "/submit"),
                        body, key, decision.id());
                if (o instanceof HttpTransport.Outcome.Response resp && resp.is2xx()) {
                    return ConnectorResult.Success.of(Map.of("outcome", "SUBMITTED", "ifmsBillId", billId,
                            "billState", tree(resp).path("status").asText(""), "sourceSystem", s.sourceSystem()), billId);
                }
                return refusalOrUnknown(o, "REFUSED");
            }

            /** cde-bill getBill: the IFMS status of the mirrored bill (read-only). */
            private ConnectorResult billStatus(ConnectorRequest r) {
                String billId = safe(r.required("ifmsBillId"), "ifmsBillId");
                HttpTransport.Outcome o = send(r, "GET", base(s.billBase(), "bill-base").resolve("bills/" + billId), null, null, null);
                if (o instanceof HttpTransport.Outcome.Response resp && resp.is2xx()) {
                    return ConnectorResult.Success.of(Map.of("outcome", "READ", "billState", tree(resp).path("status").asText(""),
                            "sourceSystem", s.sourceSystem()), billId);
                }
                return ConnectorResult.TransientFailure.noEffect("bill read failed");
            }

            /**
             * cde-payment findPayments by bill (read-only): the line state and, for a credit, its evidence. A message
             * only wakes the case; this read is what the case acts on.
             */
            private ConnectorResult payment(ConnectorRequest r) {
                String billId = safe(r.required("ifmsBillId"), "ifmsBillId");
                URI uri = base(s.paymentBase(), "payment-base").resolve("payments?billId=" + URLEncoder.encode(billId, StandardCharsets.UTF_8));
                HttpTransport.Outcome o = send(r, "GET", uri, null, null, null);
                if (!(o instanceof HttpTransport.Outcome.Response resp && resp.is2xx())) {
                    return ConnectorResult.TransientFailure.noEffect("payment read failed");
                }
                JsonNode list = tree(resp);
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("sourceSystem", s.sourceSystem());
                if (!list.isArray() || list.isEmpty()) {
                    out.put("outcome", "NONE");
                    out.put("paymentState", "NONE");
                    return ConnectorResult.Success.of(out, null);
                }
                if (list.size() != 1) {
                    // one payee line per mirrored bill (mirror sends one); anything else is not decided here
                    out.put("outcome", "AMBIGUOUS");
                    out.put("paymentState", "AMBIGUOUS");
                    return ConnectorResult.Success.of(out, null);
                }
                JsonNode p = list.get(0);
                String state = p.path("state").asText("");
                out.put("outcome", "READ");
                out.put("paymentState", state);
                out.put("logicalPaymentId", p.path("logicalPaymentId").asText(""));
                String evidence = "";
                for (JsonNode h : p.path("stateHistory")) {
                    if (state.equals(h.path("toState").asText()) && !h.path("evidenceId").asText("").isBlank()) {
                        evidence = h.path("evidenceId").asText();
                    }
                }
                out.put("evidenceId", evidence);
                out.put("paidAmount", p.path("netAmount").asText(""));
                return ConnectorResult.Success.of(out, p.path("logicalPaymentId").asText(null));
            }

            private Map<String, String> headers(ConnectorRequest r, String idem, String decisionId) {
                Map<String, String> h = new LinkedHashMap<>();
                h.put("Accept", "application/json");
                h.put("Authorization", "Bearer " + token.token(r.tenantId()));
                h.put("X-Correlation-Id", "sgm-" + (r.operationId() == null ? UUID.randomUUID() : r.operationId()));
                if (idem != null) {
                    h.put("Idempotency-Key", idem);
                }
                if (decisionId != null) {
                    h.put("X-Authz-Decision-Id", decisionId);
                }
                return h;
            }

            private long deadline(ConnectorRequest r) {
                return r.deadline() == null ? 0 : r.deadline().toEpochMilli();
            }

            // ---- helpers ------------------------------------------------------------------------------------------

            private FindResult find(ConnectorRequest r, String key) {
                URI uri = s.budgetBase().resolve("reservations?idempotencyKey=" + URLEncoder.encode(key, StandardCharsets.UTF_8));
                HttpTransport.Outcome o = send(r, "GET", uri, null, null, null);
                if (o instanceof HttpTransport.Outcome.Response resp && resp.is2xx()) {
                    JsonNode list = tree(resp);
                    JsonNode first = list.isArray() ? list.path(0) : list.path("items").path(0);
                    return first.isMissingNode() || first.path("reservationId").asText("").isBlank() ? new NotFound()
                            : new Found(first);
                }
                return new Unreadable(o instanceof HttpTransport.Outcome.Response resp ? "HTTP " + resp.status()
                        : o instanceof HttpTransport.Outcome.NoEffect n ? n.reason() : ((HttpTransport.Outcome.Unknown) o).reason());
            }

            private ConnectorResult refusalOrUnknown(HttpTransport.Outcome o, String refusedOutcome) {
                return switch (o) {
                    case HttpTransport.Outcome.Response resp when resp.status() == 422 || resp.status() == 409
                            || resp.status() == 403 || resp.status() == 404 || resp.status() == 400 -> {
                        String code = code(resp);
                        String outcome = resp.status() == 422 && "BUDGET_INSUFFICIENT".equals(code) ? refusedOutcome : "REFUSED";
                        yield new ConnectorResult.BusinessFailure(code.isBlank() ? "HTTP_" + resp.status() : code,
                                "IFMS refused: HTTP " + resp.status(),
                                Map.of("outcome", outcome, "sourceSystem", s.sourceSystem()));
                    }
                    case HttpTransport.Outcome.Response resp when resp.status() == 429 || resp.status() == 401 ->
                            ConnectorResult.TransientFailure.noEffect("IFMS HTTP " + resp.status());
                    case HttpTransport.Outcome.Response resp -> ConnectorResult.OutcomeUnknown.of("IFMS HTTP " + resp.status());
                    case HttpTransport.Outcome.NoEffect n -> ConnectorResult.TransientFailure.noEffect(n.reason());
                    case HttpTransport.Outcome.Unknown u -> ConnectorResult.OutcomeUnknown.of(u.reason());
                };
            }

            private HttpTransport.Outcome send(ConnectorRequest r, String method, URI uri, Object body, String idempotencyKey,
                                               String decisionId) {
                Map<String, String> h = new LinkedHashMap<>();
                h.put("Accept", "application/json");
                h.put("Authorization", "Bearer " + token.token(r.tenantId()));
                h.put("X-Correlation-Id", "sgm-" + (r.operationId() == null ? UUID.randomUUID() : r.operationId()));
                if (body != null) {
                    h.put("Content-Type", "application/json");
                }
                if (idempotencyKey != null) {
                    h.put("Idempotency-Key", idempotencyKey);
                }
                if (decisionId != null) {
                    h.put("X-Authz-Decision-Id", decisionId);
                }
                long deadline = r.deadline() == null ? 0 : r.deadline().toEpochMilli();
                boolean idem = !"POST".equals(method) || idempotencyKey != null || uri.getPath().endsWith("/authz/decide");
                return transport.execute(r.tenantId(), new HttpTransport.Call(method, uri, h,
                        body == null ? null : Json.bytes(body), null, idem), deadline);
            }

            private Map<String, Object> position(ConnectorRequest r) {
                String fy = r.required("fy");
                if (!FY.matcher(fy).matches()) {
                    throw new IllegalArgumentException("fy must look like 2026-27");
                }
                String hoa = r.required("headOfAccount");
                if (!HEAD.matcher(hoa).matches()) {
                    throw new IllegalArgumentException("headOfAccount must have six dash-separated tiers");
                }
                String[] t = hoa.split("-");
                Map<String, Object> head = new LinkedHashMap<>();
                head.put("major", t[0]);
                head.put("subMajor", t[1]);
                head.put("minor", t[2]);
                head.put("subHead", t[3]);
                head.put("detailed", t[4]);
                head.put("object", t[5]);
                head.put("votedCharged", r.str("votedCharged", "VOTED").toUpperCase(Locale.ROOT));
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("fy", fy);
                p.put("scopeType", r.str("scopeType", "DDO_ALLOTMENT"));
                p.put("scopeCode", r.required("ddoCode"));
                p.put("head", head);
                return p;
            }

            /** Minor units (paise) to the contract's rupee amount with two places; fails on a fraction or a non-positive value. */
            private String rupees(String minor) {
                BigDecimal v;
                try {
                    v = new BigDecimal(minor.trim());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("amount must be a number of minor units");
                }
                if (v.signum() <= 0 || v.stripTrailingZeros().scale() > 0) {
                    throw new IllegalArgumentException("amount must be a positive whole number of minor units");
                }
                return v.divide(new BigDecimal(s.minorUnitsPerRupee())).setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString();
            }
        };
    }

    /**
     * The bill's source id in IFMS: the IFMS bill id once the bill is mirrored (SD-657: the reservation is then made for
     * that bill and adopted at submit), else the Sangam business key (SD-636).
     */
    static String sourceId(ConnectorRequest r) {
        String mirrored = r.str("ifmsBillId");
        if (mirrored != null && !mirrored.isBlank()) {
            return safe(mirrored, "ifmsBillId");
        }
        return caseKey(r);
    }

    static String caseKey(ConnectorRequest r) {
        String bk = r.businessKey();
        if (bk == null || bk.isBlank() || !SAFE_ID.matcher(bk).matches()) {
            throw new IllegalArgumentException("the case has no safe business key");
        }
        return bk;
    }

    static long sourceVersion(ConnectorRequest r) {
        String v = r.str("sourceVersion", "1");
        try {
            long n = Long.parseLong(v.trim());
            if (n < 1) {
                throw new IllegalArgumentException("sourceVersion must be at least 1");
            }
            return n;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("sourceVersion must be a whole number");
        }
    }

    /**
     * Deterministic IFMS Idempotency-Key per tenant, bill, operation and source version: the same intent always sends the
     * same key (SD-157 rule: never a new key after a time-out).
     */
    static String idempotencyKey(ConnectorRequest r, String operation) {
        String plain = "sgm:" + r.tenantId() + ":" + caseKey(r) + ":" + operation + ":v" + sourceVersion(r);
        if (KEY.matcher(plain).matches()) {
            return plain;
        }
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(plain.getBytes(StandardCharsets.UTF_8));
            return "sgm-" + HexFormat.of().formatHex(h);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JsonNode tree(HttpTransport.Outcome.Response resp) {
        try {
            return Json.MAPPER.readTree(resp.body());
        } catch (java.io.IOException e) {
            return Json.MAPPER.createObjectNode();
        }
    }

    static String safe(String v, String name) {
        if (v == null || !SAFE_ID.matcher(v).matches()) {
            throw new IllegalArgumentException(name + " is not a safe id");
        }
        return v;
    }

    static String sha256Hex(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String code(HttpTransport.Outcome.Response resp) {
        return tree(resp).path("code").asText("");
    }

    private record Decision(String id, ConnectorResult refusal) {
    }

    private sealed interface FindResult permits Found, NotFound, Unreadable {
    }

    private record Found(JsonNode reservation) implements FindResult {
    }

    private record NotFound() implements FindResult {
    }

    private record Unreadable(String reason) implements FindResult {
    }
}
