// SPDX-License-Identifier: Apache-2.0
package org.sangam.engine.deploy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.sangam.engine.OperatonEngineAdapter;
import org.sangam.engine.SangamEngineFactory;
import org.sangam.engine.SangamEngineSettings;

/** SD-669 F2: a second definition with an existing (key, versionTag) in the same tenant is refused at deploy. */
class VersionTagUniquenessTest {

    private static byte[] model(String tag, String taskName) {
        return ("""
                <?xml version="1.0" encoding="UTF-8"?>
                <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                             xmlns:operaton="http://operaton.org/schema/1.0/bpmn" targetNamespace="t">
                  <process id="f2chain" isExecutable="true" operaton:versionTag="%s">
                    <startEvent id="s"/><sequenceFlow id="f1" sourceRef="s" targetRef="w"/>
                    <manualTask id="w" name="%s"/><sequenceFlow id="f2" sourceRef="w" targetRef="e"/><endEvent id="e"/>
                  </process>
                </definitions>
                """.formatted(tag, taskName)).getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void aSecondDefinitionWithTheSameVersionTagIsRefused() {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:f2" + UUID.randomUUID().toString().replace("-", "") + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        SangamEngineSettings s = new SangamEngineSettings();
        s.setSystemAuditScope("system:platform");
        s.setAllowMultipleEnginesPerJvm(true);
        s.setEngineSchemaUpdate("true");
        s.setApplyEnvironment(false);
        try (OperatonEngineAdapter a = SangamEngineFactory.build(ds, s, "h2")) {
            assertDoesNotThrow(() -> a.deploy("t1", "first", Map.of("c.bpmn", model("1.0.4", "a"))));
            RuntimeException e = assertThrows(RuntimeException.class,
                    () -> a.deploy("t1", "second", Map.of("c.bpmn", model("1.0.4", "b"))));
            Throwable t = e;
            while (t != null && (t.getMessage() == null || !t.getMessage().contains(VersionTagUniqueness.CODE))) {
                t = t.getCause();
            }
            assertTrue(t != null, "refused with " + VersionTagUniqueness.CODE + ": " + e);
            var repo = a.processEngine().getRepositoryService();
            assertEquals(1, repo.createProcessDefinitionQuery().processDefinitionKey("f2chain").versionTag("1.0.4").count(),
                    "the refused deployment stored no second definition");
            assertDoesNotThrow(() -> a.deploy("t1", "bumped", Map.of("c.bpmn", model("1.0.5", "b"))), "a new tag deploys");
            assertDoesNotThrow(() -> a.deploy("t2", "other", Map.of("c.bpmn", model("1.0.4", "a"))),
                    "the same tag in another tenant is its own scope");
        }
    }
}
