// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.sangam.server.config.StartupSelfCheck.Component;
import org.springframework.boot.diagnostics.FailureAnalysis;

/** SD-659 step 7: a failed start names the failing component (planted causes, one per component). */
class StartupSelfCheckTest {

    static RuntimeException wrapped(Throwable cause) {
        return new IllegalStateException("Error creating bean with name 'x'", new RuntimeException("wrapper", cause));
    }

    @Test
    void eachPlantedCauseNamesItsComponent() {
        assertEquals(Component.PACK, StartupSelfCheck.classify(wrapped(new IllegalArgumentException(
                "PACK_INVALID packs/x/pack.json: missing BPMN packs/x/x.bpmn"))));
        assertEquals(Component.CONNECTOR_PLUGIN, StartupSelfCheck.classify(wrapped(new IllegalStateException(
                "DUPLICATE_CONNECTOR_TYPE sap-odata: a and b"))));
        assertEquals(Component.SCHEMA_MIGRATION, StartupSelfCheck.classify(new RuntimeException(
                "Unable to start web server", new RuntimeException("liquibase.exception.LockException: lock held"))));
        assertEquals(Component.DATABASE, StartupSelfCheck.classify(wrapped(new SQLException("Connection refused"))));
        assertEquals(Component.WEB_SERVER, StartupSelfCheck.classify(new RuntimeException("Unable to start web server",
                new java.net.BindException("Address already in use"))));
        assertEquals(Component.UNKNOWN, StartupSelfCheck.classify(new RuntimeException("boom")));
    }

    @Test
    void theReportStartsWithTheComponentAndKeepsTheDeepestMessage() {
        FailureAnalysis a = new StartupSelfCheck().analyze(wrapped(new SQLException("Connection refused")), null);
        assertTrue(a.getDescription().startsWith("Sangam start-up self-check: failing component = DATABASE"), a.getDescription());
        assertTrue(a.getDescription().contains("SQLException: Connection refused"), a.getDescription());
        assertTrue(a.getAction().contains("datasource"), a.getAction());
    }
}
