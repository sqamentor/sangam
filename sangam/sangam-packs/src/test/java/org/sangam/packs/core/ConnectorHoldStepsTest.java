// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.operaton.bpm.engine.runtime.Job;
import org.sangam.packs.PackTestEngines;
import org.sangam.core.layer.CapabilityClass;
import org.sangam.packs.port.ConnectorGateway;
import org.sangam.packs.port.ConnectorRequest;
import org.sangam.packs.port.ConnectorResult;
import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.port.ReconciliationRequest;

/**
 * SD-670 for the document, signature and batch steps: a missing connector holds the case at the step (failed job,
 * then incident) with no business outcome recorded; once the connector answers, retrying the job resumes it.
 */
class ConnectorHoldStepsTest {

    static ProcessEngine engine;
    static volatile boolean configured;

    static final class Gateway implements ConnectorGateway {
        private ConnectorResult answer(ConnectorRequest r) {
            if (!configured) {
                return ConnectorResult.failed(ConnectorHold.CODE, "no integration connector bound to " + r.connector());
            }
            return ConnectorResult.completed("REF-1", Map.of("documentNo", "DOC-1", "items", List.of(Map.of("key", "A"))));
        }
        @Override public ConnectorResult query(ConnectorRequest r) { return answer(r); }
        @Override public ConnectorResult submit(ConnectorRequest r) { return answer(r); }
        @Override public ConnectorResult lookup(String t, String c, String id) { return ConnectorResult.pending(null); }
        @Override public ConnectorResult cancel(String t, String c, String id, String reason) { return ConnectorResult.pending(null); }
        @Override public String openReconciliation(ReconciliationRequest r) { return "R-1"; }
        @Override public CapabilityClass capabilityOf(String c) { return CapabilityClass.values()[0]; }
    }

    private static String model(String id, String cls, String fields) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                             xmlns:operaton="http://operaton.org/schema/1.0/bpmn" targetNamespace="t">
                  <process id="%s" isExecutable="true" operaton:historyTimeToLive="P1D">
                    <startEvent id="s"/><sequenceFlow id="f1" sourceRef="s" targetRef="step"/>
                    <serviceTask id="step" operaton:asyncBefore="true" operaton:class="%s">
                      <extensionElements>%s</extensionElements>
                    </serviceTask>
                    <sequenceFlow id="f2" sourceRef="step" targetRef="w"/><userTask id="w"/>
                    <sequenceFlow id="f3" sourceRef="w" targetRef="e"/><endEvent id="e"/>
                  </process>
                </definitions>
                """.formatted(id, cls, fields);
    }

    private static String field(String name, String value) {
        return "<operaton:field name=\"" + name + "\" stringValue=\"" + value + "\"/>";
    }

    @BeforeAll
    static void engine() {
        StandaloneInMemProcessEngineConfiguration cfg = new StandaloneInMemProcessEngineConfiguration();
        cfg.setJdbcUrl("jdbc:h2:mem:sd670-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        cfg.setDatabaseSchemaUpdate("create-drop");
        cfg.setJobExecutorActivate(false);
        cfg.setHistory("full");
        PackTestEngines.configure(cfg);
        engine = cfg.buildProcessEngine();
        engine.getRepositoryService().createDeployment().tenantId(org.sangam.packs.PackTestTenant.ID)
                .addString("doc.bpmn", model("sd670doc", DocumentDelegate.class.getName(),
                        field("template", "generic-order") + field("resultVar", "orderNo")))
                .addString("sign.bpmn", model("sd670sign", SignatureDelegate.class.getName(), field("op", "REQUEST")))
                .addString("batch.bpmn", model("sd670batch", BatchDelegate.class.getName(),
                        field("op", "LOAD") + field("connector", "erp.items") + field("itemsVar", "items")))
                .deploy();
    }

    @AfterAll
    static void close() {
        engine.close();
        engine = null;
        PackRuntime.reset();
    }

    @BeforeEach
    void notConfigured() {
        PackRuntime.reset();
        PackRuntime.install(PackRuntime.ports().withGateway(new Gateway()));
        configured = false;
    }

    private void heldThenResumed(String key, String connector, String outcomeVar) {
        String pi = engine.getRuntimeService().createProcessInstanceByKey(key).businessKey("BK-" + key).processDefinitionTenantId(org.sangam.packs.PackTestTenant.ID).execute().getId();
        Job job = engine.getManagementService().createJobQuery().processInstanceId(pi).singleResult();
        RuntimeException e = assertThrows(RuntimeException.class, () -> engine.getManagementService().executeJob(job.getId()));
        assertTrue(String.valueOf(e.getMessage()).contains(ConnectorHold.HOLD + ": connector '" + connector + "'"), e.toString());
        assertNull(engine.getRuntimeService().getVariable(pi, outcomeVar), "no business outcome for a configuration gap");
        assertEquals(0, engine.getTaskService().createTaskQuery().processInstanceId(pi).count(), "held at the step");
        assertFalse(engine.getRuntimeService().createProcessInstanceQuery().processInstanceId(pi).list().isEmpty(),
                "the case is held, not ended");
        configured = true; // the admin binds the connector, then retries the incident
        engine.getManagementService().executeJob(job.getId());
        assertEquals(1, engine.getTaskService().createTaskQuery().processInstanceId(pi).count(), "resumed past the step");
    }

    @Test
    void theDocumentStepHolds() {
        heldThenResumed("sd670doc", "docs.issue", "orderNo");
    }

    @Test
    void theSignatureStepHolds() {
        heldThenResumed("sd670sign", "esign.sign", "signatureStatus");
    }

    @Test
    void theBatchLoadHoldsInsteadOfSynthesisingItems() {
        heldThenResumed("sd670batch", "erp.items", "items");
    }
}
