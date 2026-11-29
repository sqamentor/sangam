// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.restadapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.task.IdentityLink;
import org.sangam.core.assignment.NextAssignee;
import org.sangam.core.layer.Jdbc;
import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.port.SeatHolding;
import org.sangam.packs.sim.InMemorySeatDirectory;
import org.sangam.rest.adapter.jdbc.JdbcAuditAdapter;
import org.sangam.rest.adapter.operaton.NextStepPreview;
import org.sangam.rest.adapter.operaton.OperatonTaskAdapter;
import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.port.TaskPort;
import org.sangam.rest.support.RestProperties;

/**
 * EV-M-1425 at the REST adapter: {@code completeTask.nextSeatId} reaches the next step's resolution rule, which
 * re-validates it against the list it recomputes at commit; the preview of that step is the same list; a pick off it
 * is refused with 422 {@code NEXT_SEAT_NOT_ELIGIBLE}; the chosen seat and reason are on {@code TASK_COMPLETED}. A
 * task whose next step has no seat resolution completes exactly as before.
 */
class NextAssigneeCompleteH2Test {

    static final String T = "t1";
    static final RequestContext ANIL = new RequestContext(T, "anil", Set.of("clerks"), null, null, null, null, null,
            "OIDC");

    static final String BPMN = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                         xmlns:operaton="http://operaton.org/schema/1.0/bpmn" targetNamespace="evm1425">
              <process id="evm1425" isExecutable="true" operaton:historyTimeToLive="1">
                <startEvent id="s"/>
                <sequenceFlow id="f0" sourceRef="s" targetRef="send"/>
                <userTask id="send" operaton:candidateGroups="clerks"/>
                <sequenceFlow id="f1" sourceRef="send" targetRef="resolve"/>
                <serviceTask id="resolve" operaton:class="org.sangam.packs.core.SeatResolutionDelegate">
                  <extensionElements>
                    <operaton:field name="op"><operaton:string>CANDIDATES</operaton:string></operaton:field>
                    <operaton:field name="roleVar"><operaton:string>nextRole</operaton:string></operaton:field>
                    <operaton:field name="targetVar"><operaton:string>seat</operaton:string></operaton:field>
                    <operaton:field name="whenSeveral"><operaton:string>choice-required</operaton:string></operaton:field>
                  </extensionElements>
                </serviceTask>
                <sequenceFlow id="f2" sourceRef="resolve" targetRef="act"/>
                <userTask id="act" operaton:candidateGroups="${seat}"/>
                <sequenceFlow id="f3" sourceRef="act" targetRef="e"/>
                <endEvent id="e"/>
              </process>
            </definitions>
            """;

    static RestEngineFixture fx;
    static OperatonTaskAdapter tasks;
    static NextStepPreview preview;

    @BeforeAll
    static void setUp() {
        PackRuntime.reset();
        fx = new RestEngineFixture("evm1425");
        fx.engine.getRepositoryService().createDeployment().tenantId(T).addString("evm1425.bpmn", BPMN)
                .addString("plain.bpmn", TaskReadTransactionsH2Test.BPMN).deploy();
        RestProperties props = new RestProperties();
        JdbcAuditAdapter audit = new JdbcAuditAdapter(fx.tx, fx.engine.getHistoryService(),
                fx.engine.getRuntimeService(), props);
        tasks = new OperatonTaskAdapter(fx.engine.getTaskService(), fx.engine.getRuntimeService(),
                fx.engine.getHistoryService(), fx.engine.getFormService(), fx.tx, audit, props);
        preview = new NextStepPreview(fx.engine.getRepositoryService());
        tasks.setNextStepPreview(preview);
        InMemorySeatDirectory dir = (InMemorySeatDirectory) PackRuntime.seats();
        dir.addOffice(T, "OFFICE", null);
        LocalDate from = LocalDate.of(2026, 1, 1);
        for (String s : List.of("REV-1", "REV-2")) {
            dir.addSeat(T, s, "REVIEWER", "OFFICE", null);
            dir.addHolding(T, new SeatHolding(s, "p." + s, SeatHolding.Basis.SUBSTANTIVE, null, from, null));
        }
    }

    @AfterAll
    static void tearDown() {
        fx.close();
        fx = null;
        tasks = null;
        preview = null;
        PackRuntime.reset();
    }

    static String[] start(String key, String bk) {
        Map<String, Object> v = new HashMap<>();
        v.put("officeId", "OFFICE");
        String pi = fx.engine.getRuntimeService().createProcessInstanceByKey(key).processDefinitionTenantId(T)
                .businessKey(bk).setVariables(v).execute().getId();
        String task = fx.engine.getTaskService().createTaskQuery().processInstanceId(pi).singleResult().getId();
        return new String[] {pi, task};
    }

    static TaskPort.CompleteTaskRequest complete(Map<String, Object> vars, String nextSeat, String reason) {
        return new TaskPort.CompleteTaskRequest(null, null, "FORWARDED", null, null, vars, null, nextSeat, reason);
    }

    static List<String> groupsOfNext(String pi) {
        String next = fx.engine.getTaskService().createTaskQuery().processInstanceId(pi).singleResult().getId();
        return fx.engine.getTaskService().getIdentityLinksForTask(next).stream().map(IdentityLink::getGroupId)
                .filter(java.util.Objects::nonNull).toList();
    }

    static List<String> payloads(String chainId, String type) {
        return fx.tx.withConnection(c -> Jdbc.query(c, "SELECT p.payload FROM AUDIT_EVENT e JOIN AUDIT_PAYLOAD p"
                + " ON p.event_id = e.event_id WHERE e.tenant_id=? AND e.chain_id=? AND e.event_type=?",
                rs -> rs.getString(1), T, chainId, type));
    }

    @Test
    void thePreviewListsTheNextStepsEligibleSeatsOnceTheDataIsThere() {
        String[] c = start("evm1425", "EVM1425-PREVIEW");
        Map<String, Object> vars = new HashMap<>(fx.engine.getTaskService().getVariables(c[1]));
        NextAssignee.Preview before = preview.after(T, defId(c[1]), "send", vars);
        assertEquals(NextAssignee.Status.UNDETERMINED, before.status(), "the role is not submitted yet");
        assertEquals(NextAssignee.DATA_NOT_SUBMITTED, before.reasonCode());
        vars.put("nextRole", "REVIEWER");
        NextAssignee.Preview p = preview.after(T, defId(c[1]), "send", vars);
        assertEquals(NextAssignee.Status.CHOICE, p.status());
        assertEquals("resolve", p.stepId());
        assertEquals(List.of("REV-1", "REV-2"), p.seats());
        assertEquals(NextAssignee.WhenSeveral.CHOICE_REQUIRED, p.whenSeveral());
    }

    @Test
    void thePickIsHonouredAndAuditedOnTaskCompleted() {
        String[] c = start("evm1425", "EVM1425-OK");
        tasks.complete(ANIL, c[1], complete(Map.of("nextRole", "REVIEWER"), "REV-2", "workload"));
        assertEquals(List.of("REV-2"), groupsOfNext(c[0]));
        String p = payloads(c[0], "TASK_COMPLETED").get(0);
        assertTrue(p.contains("\"next_seat_id\":\"REV-2\""), p);
        assertTrue(p.contains("\"next_seat_reason\":\"workload\""), p);
    }

    @Test
    void aPickOffTheListIsRefusedFailClosed() {
        String[] c = start("evm1425", "EVM1425-BAD");
        ApiProblem e = assertThrows(ApiProblem.class,
                () -> tasks.complete(ANIL, c[1], complete(Map.of("nextRole", "REVIEWER"), "NOT-A-SEAT", null)));
        assertEquals(422, e.status());
        assertEquals(NextAssignee.NOT_ELIGIBLE, e.code());
        assertNotNull(fx.engine.getTaskService().createTaskQuery().taskId(c[1]).singleResult(), "still open");
    }

    @Test
    void theStepItselfRefusesWhenThePreviewIsNotBound() {
        String[] c = start("evm1425", "EVM1425-ENGINE");
        tasks.setNextStepPreview(null);
        try {
            ApiProblem e = assertThrows(ApiProblem.class,
                    () -> tasks.complete(ANIL, c[1], complete(Map.of("nextRole", "REVIEWER"), "NOT-A-SEAT", null)));
            assertEquals(422, e.status());
            assertEquals(NextAssignee.NOT_ELIGIBLE, e.code(), "the engine-side check: " + e.getMessage());
        } finally {
            tasks.setNextStepPreview(preview);
        }
    }

    @Test
    void severalEligibleAndNoPickIsRefusedUnderChoiceRequired() {
        String[] c = start("evm1425", "EVM1425-NOPICK");
        ApiProblem e = assertThrows(ApiProblem.class,
                () -> tasks.complete(ANIL, c[1], complete(Map.of("nextRole", "REVIEWER"), null, null)));
        assertEquals(422, e.status());
        assertEquals(NextAssignee.CHOICE_REQUIRED, e.code());
    }

    @Test
    void aTaskWithoutSeatResolutionCompletesAsBefore() {
        String[] c = start(TaskReadTransactionsH2Test.KEY, "EVM1425-PLAIN");
        assertEquals(NextAssignee.Status.NO_NEXT_STEP,
                preview.after(T, defId(c[1]), "review", Map.of()).status());
        TaskPort.CompleteTaskResult r = tasks.complete(ANIL, c[1], complete(Map.of(), "ANY-SEAT", null));
        assertTrue(r.instanceEnded(), "completed exactly as before");
    }

    static String defId(String taskId) {
        return fx.engine.getTaskService().createTaskQuery().taskId(taskId).singleResult().getProcessDefinitionId();
    }
}
