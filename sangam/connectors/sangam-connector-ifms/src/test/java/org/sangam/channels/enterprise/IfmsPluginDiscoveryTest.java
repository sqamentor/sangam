// SPDX-License-Identifier: Apache-2.0
package org.sangam.channels.enterprise;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.sangam.channels.spi.EnterpriseConnectorTypes;

/** SD-659 step 4: with this plug-in on the class path the core finds type ifms-budget through the SPI alone. */
class IfmsPluginDiscoveryTest {

    @Test
    void thePluginRegistersItsTypeThroughServiceLoader() {
        EnterpriseConnectorTypes t = EnterpriseConnectorTypes.discover(getClass().getClassLoader(), List.of());
        assertTrue(t.types().contains("ifms-budget"), "types " + t.types());
        assertInstanceOf(IfmsBudgetConnectorFactory.class, t.require("ifms-budget"));
    }
}
