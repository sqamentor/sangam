// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.sangam.config.api.PayeeConnector;
import org.sangam.config.api.PayeeDirectory;
import org.sangam.config.profile.InMemoryProfileRepository;
import org.sangam.config.profile.LayerModel;
import org.sangam.config.profile.ProfileDocument;
import org.sangam.config.profile.ProfileResolver;
import org.sangam.core.integration.ConnectorRequest;
import org.sangam.core.integration.ConnectorResult;
import org.sangam.core.time.BusinessClock;

/**
 * SD-611 wiring: the payee connector reads its setting from the tenant's resolved profile (data, maker-checker
 * activated), so one tenant can trust its system of record's party id while another keeps the party registry.
 */
class PayeeExternalValidationWiringTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 25);

    private static ProfileDocument profile(String tenant, Map<String, Object> data) {
        return new ProfileDocument(tenant, "government", "1", LocalDate.of(2026, 4, 1), null, List.of(), List.of(),
                Map.of(), "test", Map.of(), List.of(), data);
    }

    private static final PayeeDirectory REGISTRY = new PayeeDirectory() {
        @Override
        public Resolution resolve(String tenant, Map<String, Object> payee) {
            return new Resolution("PTY-REG", "ACTIVE", true, false, List.of());
        }

        @Override
        public Resolution register(String tenant, Map<String, Object> payee, String operationId, String actor) {
            throw new AssertionError("not used");
        }
    };

    private static ConnectorResult resolve(PayeeConnector c, String tenant, Map<String, Object> input) {
        return c.invoke(new ConnectorRequest(tenant, UUID.randomUUID(), "a", 1, null, null, "payee.resolve", input, null));
    }

    @Test
    void theProfileSettingSwitchesOnlyItsTenant() {
        ProfileResolver resolver = new ProfileResolver(InMemoryProfileRepository.active(List.of(
                profile("ON.T", Map.of("party", Map.of("externalValidation", Map.of("enabled", true)))),
                profile("OFF.T", Map.of("party", Map.of("externalValidation", Map.of("enabled", false)))))),
                LayerModel.open());
        BusinessClock clock = BusinessClock.utc(java.time.Clock.fixed(DAY.atStartOfDay().toInstant(
                java.time.ZoneOffset.UTC), java.time.ZoneOffset.UTC));
        PayeeConnector c = new PayeeConnector(REGISTRY, BillingWiring.payeeSettings(resolver, clock));

        ConnectorResult on = resolve(c, "ON.T", Map.of("partyId", "IFMS-P-1"));
        assertEquals("IFMS-P-1", assertInstanceOf(ConnectorResult.Success.class, on).output().get("partyId"));
        assertEquals(PayeeConnector.NOT_REGISTERED, assertInstanceOf(ConnectorResult.BusinessFailure.class,
                resolve(c, "ON.T", Map.of("payee", "A"))).code(), "no id: refused");

        ConnectorResult off = resolve(c, "OFF.T", Map.of("partyId", "IFMS-P-1"));
        assertEquals("PTY-REG", assertInstanceOf(ConnectorResult.Success.class, off).output().get("partyId"));
        ConnectorResult noProfile = resolve(c, "NONE.T", Map.of("partyId", "IFMS-P-1"));
        assertEquals("PTY-REG", assertInstanceOf(ConnectorResult.Success.class, noProfile).output().get("partyId"),
                "a tenant without a profile keeps the registry path: " + noProfile);
    }

    @Test
    void aProfileWithErrorFindingsCannotSwitchItOn() {
        ProfileDocument broken = new ProfileDocument("BAD.T", "government", "1", LocalDate.of(2026, 4, 1), null,
                List.of("NO.SUCH.PARENT"), List.of(), Map.of(), "test", Map.of(), List.of(),
                Map.of("party", Map.of("externalValidation", Map.of("enabled", true))));
        ProfileResolver resolver = new ProfileResolver(InMemoryProfileRepository.active(List.of(broken)),
                LayerModel.open());
        assertTrue(resolver.resolve("BAD.T", DAY).hasErrors(), "the planted profile really has error findings");
        BusinessClock clock = BusinessClock.utc(java.time.Clock.fixed(DAY.atStartOfDay().toInstant(
                java.time.ZoneOffset.UTC), java.time.ZoneOffset.UTC));
        PayeeConnector c = new PayeeConnector(REGISTRY, BillingWiring.payeeSettings(resolver, clock));
        ConnectorResult r = resolve(c, "BAD.T", Map.of("partyId", "IFMS-P-1"));
        assertEquals(PayeeConnector.SETTINGS_ERROR,
                assertInstanceOf(ConnectorResult.BusinessFailure.class, r, String.valueOf(r)).code());
    }

    @Test
    void withoutResolverOrClockOnlyTheRegistryPath() {
        assertNull(BillingWiring.payeeSettings(null, null));
    }
}
