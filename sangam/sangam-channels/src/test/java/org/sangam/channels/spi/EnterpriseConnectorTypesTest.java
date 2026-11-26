// SPDX-License-Identifier: Apache-2.0
package org.sangam.channels.spi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.sangam.core.integration.ConnectorProfile;
import org.sangam.core.integration.SangamConnector;

/** SD-659 step 3: connector types come from plug-ins; unknown and duplicate types fail closed. */
class EnterpriseConnectorTypesTest {

    record Fake(String type) implements EnterpriseConnectorFactory {
        @Override
        public SangamConnector create(Context c, String id, ConnectorProfile p, Map<String, String> m) {
            throw new UnsupportedOperationException();
        }
    }

    @Test
    void serviceLoaderFindsTheShippedFactories() {
        EnterpriseConnectorTypes t = EnterpriseConnectorTypes.discover(getClass().getClassLoader(), List.of());
        assertTrue(t.types().containsAll(Set.of("sap-odata", "servicenow", "sap-rfc", "ifms-budget")), "types " + t.types());
    }

    @Test
    void anUnknownTypeIsRefusedAndTheKnownTypesAreNamed() {
        EnterpriseConnectorTypes t = EnterpriseConnectorTypes.of(List.of(new Fake("a"), new Fake("b")));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> t.require("nope"));
        assertEquals("unknown enterprise connector type nope [a, b]", e.getMessage());
    }

    @Test
    void twoFactoriesForOneTypeAreRefused() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> EnterpriseConnectorTypes.of(List.of(new Fake("x"), new Fake("X"))));
        assertTrue(e.getMessage().startsWith("DUPLICATE_CONNECTOR_TYPE x"), e.getMessage());
    }

    @Test
    void aSpringBeanFactoryAddsAType() {
        Fake extra = new Fake("custom-erp");
        EnterpriseConnectorTypes t = EnterpriseConnectorTypes.discover(getClass().getClassLoader(), List.of(extra));
        assertSame(extra, t.require("CUSTOM-ERP"));
    }
}
