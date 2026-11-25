// SPDX-License-Identifier: Apache-2.0
package org.sangam.config.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.sangam.core.integration.ConnectorRequest;
import org.sangam.core.integration.ConnectorResult;

/**
 * SD-611: a tenant whose profile says parties are validated by an external system of record. The payee check then
 * answers from the case's party id only (never the party registry, nothing stored); a missing or blank id is refused;
 * with the setting off or absent the registry path is exactly as before.
 */
class PayeeConnectorExternalValidationTest {

    /** A registry that counts its calls and holds one party. */
    static final class CountingDirectory implements PayeeDirectory {
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public Resolution resolve(String tenant, Map<String, Object> payee) {
            calls.incrementAndGet();
            return new Resolution("PTY-REG", "ACTIVE", true, false, List.of());
        }

        @Override
        public Resolution register(String tenant, Map<String, Object> payee, String operationId, String actor) {
            calls.incrementAndGet();
            return new Resolution("PTY-NEW", "ACTIVE", false, false, List.of());
        }
    }

    private static PayeeConnector.Settings settings(Map<String, Object> values) {
        return (tenant, path) -> "T1".equals(tenant) ? values.get(path) : null;
    }

    private static ConnectorRequest call(String tenant, String op, Map<String, Object> input) {
        return new ConnectorRequest(tenant, UUID.randomUUID(), "a1", 1, null, null, op, input, null);
    }

    private static Map<String, Object> bill(Object partyId) {
        Map<String, Object> m = new HashMap<>();
        m.put("payee", "A");
        m.put("payeeAccount", "00004207100101");
        m.put("ifsc", "ZXRJ9JPR001");
        if (partyId != null) {
            m.put("partyId", partyId);
        }
        return m;
    }

    @Test
    void onTheCaseIdIsAnsweredWithoutTheRegistry() {
        CountingDirectory dir = new CountingDirectory();
        ConnectorResult r = new PayeeConnector(dir, settings(Map.of(PayeeConnector.EXTERNAL_ENABLED, true)))
                .invoke(call("T1", "payee.resolve", bill(" PAYEE-0042 ")));
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class, r, String.valueOf(r));
        assertEquals(Map.of("partyId", "PAYEE-0042", "partyStatus", PayeeConnector.EXTERNAL_STATUS, "verified", true,
                "multiple", false, "matchCount", 1), s.output(), "only the id is answered; no bank data");
        assertEquals(0, dir.calls.get(), "the party registry is never asked");
    }

    @Test
    void onAMissingOrBlankIdIsRefused() {
        CountingDirectory dir = new CountingDirectory();
        PayeeConnector c = new PayeeConnector(dir, settings(Map.of(PayeeConnector.EXTERNAL_ENABLED, "true"))); // literal
        for (Object id : new Object[]{null, "", "   "}) {
            ConnectorResult r = c.invoke(call("T1", "payee.resolve", bill(id)));
            assertEquals(PayeeConnector.NOT_REGISTERED,
                    assertInstanceOf(ConnectorResult.BusinessFailure.class, r, String.valueOf(r)).code(), "id " + id);
        }
        assertEquals(0, dir.calls.get(), "a missing id never falls back to the registry");
    }

    @Test
    void onTheIdAndMultipleInputsAreConfigurable() {
        PayeeConnector c = new PayeeConnector(new CountingDirectory(), settings(Map.of(
                PayeeConnector.EXTERNAL_ENABLED, true, PayeeConnector.EXTERNAL_ID_INPUT, "vendorCode",
                PayeeConnector.EXTERNAL_MULTIPLE_INPUT, "sharedAccount")));
        ConnectorResult r = c.invoke(call("T1", "payee.resolve",
                Map.of("vendorCode", "V-7", "sharedAccount", true, "partyId", "ignored")));
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class, r, String.valueOf(r));
        assertEquals("V-7", s.output().get("partyId"));
        assertEquals(true, s.output().get("multiple"));
        assertEquals(PayeeConnector.NOT_REGISTERED, assertInstanceOf(ConnectorResult.BusinessFailure.class,
                c.invoke(call("T1", "payee.resolve", Map.of("partyId", "P-1")))).code(),
                "the configured id input is required, not partyId");
    }

    @Test
    void onRegistrationIsRefused() {
        CountingDirectory dir = new CountingDirectory();
        ConnectorResult r = new PayeeConnector(dir, settings(Map.of(PayeeConnector.EXTERNAL_ENABLED, true)))
                .invoke(call("T1", "payee.register", bill("P-1")));
        assertEquals(PayeeConnector.EXTERNAL_ONLY, assertInstanceOf(ConnectorResult.BusinessFailure.class, r).code());
        assertEquals(0, dir.calls.get());
    }

    @Test
    void offOrAbsentOrOtherTenantKeepsTheRegistryPath() {
        for (Object off : new Object[]{null, false, "false", "yes", 1, "TRUE", " true ", "True"}) {
            CountingDirectory dir = new CountingDirectory();
            Map<String, Object> v = new HashMap<>();
            v.put(PayeeConnector.EXTERNAL_ENABLED, off);
            ConnectorResult r = new PayeeConnector(dir, settings(v)).invoke(call("T1", "payee.resolve", bill("X")));
            assertEquals("PTY-REG", assertInstanceOf(ConnectorResult.Success.class, r).output().get("partyId"),
                    "setting " + off);
            assertEquals(1, dir.calls.get());
        }
        CountingDirectory dir = new CountingDirectory();
        ConnectorResult other = new PayeeConnector(dir, settings(Map.of(PayeeConnector.EXTERNAL_ENABLED, true)))
                .invoke(call("T2", "payee.resolve", bill("X")));
        assertEquals("PTY-REG", assertInstanceOf(ConnectorResult.Success.class, other).output().get("partyId"));
        ConnectorResult none = new PayeeConnector(new CountingDirectory()).invoke(call("T1", "payee.resolve", bill(null)));
        assertEquals("PTY-REG", assertInstanceOf(ConnectorResult.Success.class, none).output().get("partyId"));
    }

    @Test
    void unreadableSettingsAreRefusedNotGuessed() {
        CountingDirectory dir = new CountingDirectory();
        ConnectorResult r = new PayeeConnector(dir, (t, p) -> {
            throw new IllegalStateException("profile store down");
        }).invoke(call("T1", "payee.resolve", bill("P-1")));
        ConnectorResult.BusinessFailure f = assertInstanceOf(ConnectorResult.BusinessFailure.class, r);
        assertEquals("PAYEE_SETTINGS_ERROR", f.code());
        assertEquals(PayeeConnector.SETTINGS_ERROR_MESSAGE, f.message(), "a fixed message, never the exception text");
        assertTrue(!f.message().contains("profile store down"));
        assertTrue(dir.calls.get() == 0);
    }

    @Test
    void aBankFieldAsTheIdInputIsRefused() {
        for (String bad : new String[]{"payeeAccount", "accountNo", "account", "ifsc", "payeeIfsc", "bankAccount",
                "BankCode", "ACCOUNT_NUMBER"}) {
            CountingDirectory dir = new CountingDirectory();
            ConnectorResult r = new PayeeConnector(dir, settings(Map.of(PayeeConnector.EXTERNAL_ENABLED, true,
                    PayeeConnector.EXTERNAL_ID_INPUT, bad))).invoke(call("T1", "payee.resolve", bill("P-1")));
            ConnectorResult.BusinessFailure f = assertInstanceOf(ConnectorResult.BusinessFailure.class, r, bad);
            assertEquals(PayeeConnector.SETTINGS_ERROR, f.code(), bad);
            assertEquals(0, dir.calls.get());
        }
        assertTrue(!PayeeConnector.bankField("partyId") && !PayeeConnector.bankField("vendorCode")
                && !PayeeConnector.bankField("payeeId"));
    }

    @Test
    void anUnknownOperationIsRefusedWhenOn() {
        CountingDirectory dir = new CountingDirectory();
        ConnectorResult r = new PayeeConnector(dir, settings(Map.of(PayeeConnector.EXTERNAL_ENABLED, true)))
                .invoke(call("T1", "payee.delete", bill("P-1")));
        assertEquals(PayeeConnector.EXTERNAL_ONLY, assertInstanceOf(ConnectorResult.BusinessFailure.class, r).code());
        assertEquals(0, dir.calls.get());
    }
}
