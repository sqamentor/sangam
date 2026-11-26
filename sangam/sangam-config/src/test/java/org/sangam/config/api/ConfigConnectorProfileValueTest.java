// SPDX-License-Identifier: Apache-2.0
package org.sangam.config.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.sangam.config.catalogue.NumberSeries;
import org.sangam.config.locale.ProfileBusinessClock;
import org.sangam.config.master.ClassificationRegistry;
import org.sangam.config.master.MasterStore;
import org.sangam.config.profile.InMemoryProfileRepository;
import org.sangam.config.profile.LayerModel;
import org.sangam.config.profile.ProfileDocument;
import org.sangam.config.profile.ProfileRepository;
import org.sangam.config.profile.ProfileResolver;
import org.sangam.core.integration.ConnectorResult;

/**
 * SD-637: {@code profile.value} answers one scalar profile value (the bill's budget owner and wait settings), "" when
 * the profile does not hold the path, and refuses a section or a list (never a value a gateway could misread).
 */
class ConfigConnectorProfileValueTest {

    static ConfigConnector connector() {
        InMemoryProfileRepository repo = new InMemoryProfileRepository();
        repo.save(new ProfileDocument("ZZ", "government", "1", ConfigConnectorPinTest.FROM, null, List.of(), List.of(),
                Map.of(), "test", Map.of(), List.of(), Map.of("budget", Map.of("owner", "IFMS",
                        "wait", Map.of("retryInterval", "PT15M")), "documentTypes", List.of())),
                ProfileRepository.Status.ACTIVE);
        ProfileResolver resolver = new ProfileResolver(repo, LayerModel.open());
        return new ConfigConnector(resolver, new ClassificationRegistry(new MasterStore.InMemory()),
                new NumberSeries.InMemory(), new ProfileBusinessClock(resolver, Clock.systemUTC()),
                (tenant, root) -> Optional.empty());
    }

    static ConnectorResult value(ConfigConnector c, String path) {
        return c.invoke(ConfigConnectorPinTest.request(null, "profile.value", Map.of("path", path)));
    }

    @Test
    void aScalarValueIsAnsweredWithItsBinding() {
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class, value(connector(), "budget.owner"));
        assertEquals("IFMS", s.output().get("value"));
        assertTrue(String.valueOf(s.output().get("binding")).contains("ZZ@1"));
        assertEquals("PT15M", ((ConnectorResult.Success) value(connector(), "budget.wait.retryInterval"))
                .output().get("value"));
    }

    @Test
    void anUnsetPathIsEmptyNeverAGuess() {
        ConnectorResult.Success s = assertInstanceOf(ConnectorResult.Success.class,
                value(connector(), "budget.ifms.lifecycle"));
        assertEquals("", s.output().get("value"));
    }

    @Test
    void aSectionOrAListIsRefused() {
        assertEquals("PROFILE_VALUE_NOT_SCALAR", assertInstanceOf(ConnectorResult.BusinessFailure.class,
                value(connector(), "budget.wait")).code());
        assertEquals("PROFILE_VALUE_NOT_SCALAR", assertInstanceOf(ConnectorResult.BusinessFailure.class,
                value(connector(), "documentTypes")).code());
    }

    @Test
    void aMissingPathIsRefused() {
        ConnectorResult r = connector().invoke(ConfigConnectorPinTest.request(null, "profile.value", Map.of()));
        assertTrue(!(r instanceof ConnectorResult.Success), "no path, no answer: " + r);
    }
}
