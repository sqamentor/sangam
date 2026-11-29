// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.ProcessEngineException;
import org.operaton.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.operaton.bpm.engine.task.IdentityLink;

import org.sangam.core.assignment.NextAssignee;
import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.port.SeatHolding;
import org.sangam.packs.sim.InMemorySeatDirectory;

/**
 * EV-M-1425 (contract C-1): the actor of a step chooses who gets the next step. The pick travels in
 * {@code sangamNextSeatId} (REST {@code nextSeatId}; alias {@code selectedSeat}) and is re-validated by the
 * {@code CANDIDATES} step against the list it recomputes in the completing transaction; the preview rule returns the
 * same list.
 */
class NextAssigneeSelectionTest {

    static final String T = "t-next-assignee";
    static ProcessEngine engine;
    static InMemorySeatDirectory dir;

    static final String BPMN = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                         xmlns:operaton="http://operaton.org/schema/1.0/bpmn" targetNamespace="nextassignee">
              <process id="%s" isExecutable="true" operaton:historyTimeToLive="1">
                <startEvent id="s"/>
                <sequenceFlow id="f0" sourceRef="s" targetRef="send"/>
                <userTask id="send" operaton:candidateGroups="SENDER"/>
                <sequenceFlow id="f1" sourceRef="send" targetRef="resolve"/>
                <serviceTask id="resolve" operaton:class="org.sangam.packs.core.SeatResolutionDelegate">
                  <extensionElements>
                    <operaton:field name="op"><operaton:string>CANDIDATES</operaton:string></operaton:field>
                    <operaton:field name="role"><operaton:string>%s</operaton:string></operaton:field>
                    <operaton:field name="targetVar"><operaton:string>seat</operaton:string></operaton:field>
                    %s
                  </extensionElements>
                </serviceTask>
                <sequenceFlow id="f2" sourceRef="resolve" targetRef="act"/>
                <userTask id="act" operaton:candidateGroups="${seat}"/>
                <sequenceFlow id="f3" sourceRef="act" targetRef="e"/>
                <endEvent id="e"/>
              </process>
            </definitions>
            """;

    static final String CHOICE_REQUIRED =
            "<operaton:field name=\"whenSeveral\"><operaton:string>choice-required</operaton:string></operaton:field>";

    @BeforeAll
    static void setUp() {
        PackRuntime.reset();
        StandaloneInMemProcessEngineConfiguration cfg = new StandaloneInMemProcessEngineConfiguration();
        cfg.setJdbcUrl("jdbc:h2:mem:sangam-next-assignee;DB_CLOSE_DELAY=-1");
        cfg.setDatabaseSchemaUpdate("create-drop");
        cfg.setJobExecutorActivate(false);
        cfg.setHistory("full");
        engine = cfg.buildProcessEngine();
        engine.getRepositoryService().createDeployment().tenantId(T)
                .addString("first.bpmn", BPMN.formatted("naFirst", "SO", ""))
                .addString("required.bpmn", BPMN.formatted("naRequired", "SO", CHOICE_REQUIRED))
                .addString("single.bpmn", BPMN.formatted("naSingle", "AO", CHOICE_REQUIRED)).deploy();
        dir = (InMemorySeatDirectory) PackRuntime.seats();
        dir.addOffice(T, "OFFICE", null);
        dir.addSeat(T, "SO-1", "SO", "OFFICE", null);
        dir.addSeat(T, "SO-2", "SO", "OFFICE", null);
        dir.addSeat(T, "SO-3", "SO", "OFFICE", null);
        dir.addSeat(T, "AO-1", "AO", "OFFICE", null);
        LocalDate from = LocalDate.of(2026, 1, 1);
        dir.addHolding(T, new SeatHolding("SO-1", "maker", SeatHolding.Basis.SUBSTANTIVE, null, from, null));
        dir.addHolding(T, new SeatHolding("SO-2", "so.2", SeatHolding.Basis.SUBSTANTIVE, null, from, null));
        dir.addHolding(T, new SeatHolding("SO-3", "so.3", SeatHolding.Basis.SUBSTANTIVE, null, from, null));
        dir.addHolding(T, new SeatHolding("AO-1", "ao.1", SeatHolding.Basis.SUBSTANTIVE, null, from, null));
    }

    @AfterAll
    static void tearDown() {
        engine.close();
        engine = null;
        dir = null;
        PackRuntime.reset();
        NextAssignee.setDefaultWhenSeveral(null);
    }

    /** Starts a case (initiator holds SO-1) and returns the process instance and the sender's task. */
    static String[] start(String key, Map<String, Object> vars) {
        Map<String, Object> v = new HashMap<>(vars);
        v.put("officeId", "OFFICE");
        v.put(Vars.INITIATOR_PERSON, "maker");
        v.put(Vars.INITIATOR_SEAT, "SO-1");
        String pi = engine.getRuntimeService().createProcessInstanceByKey(key).processDefinitionTenantId(T)
                .setVariables(v).execute().getId();
        String task = engine.getTaskService().createTaskQuery().processInstanceId(pi).singleResult().getId();
        return new String[] {pi, task};
    }

    /** Completes the sender's task with {@code submit} and returns the next task's candidate groups. */
    static List<String> send(String[] c, Map<String, Object> submit) {
        engine.getTaskService().complete(c[1], new HashMap<>(submit));
        String next = engine.getTaskService().createTaskQuery().processInstanceId(c[0]).singleResult().getId();
        return engine.getTaskService().getIdentityLinksForTask(next).stream().map(IdentityLink::getGroupId)
                .filter(java.util.Objects::nonNull).toList();
    }

    static Map<String, Object> pick(String seat) {
        Map<String, Object> m = new HashMap<>();
        m.put(NextAssignee.PICK, seat);
        return m;
    }

    @Test
    void thePickIsHonouredAndConsumed() {
        String[] c = start("naRequired", Map.of());
        assertEquals(List.of("SO-3"), send(c, pick("SO-3")));
        assertEquals("explicit selection", engine.getRuntimeService().getVariable(c[0], "assignmentBasis"));
        assertFalse(engine.getRuntimeService().getVariables(c[0]).containsKey(NextAssignee.PICK),
                "the pick never reaches a later step");
    }

    @Test
    void selectedSeatStaysAnAliasAndTheCarrierWins() {
        assertEquals(List.of("SO-2"), send(start("naRequired", Map.of()), Map.of(NextAssignee.LEGACY_PICK, "SO-2")));
        Map<String, Object> both = pick("SO-3");
        both.put(NextAssignee.LEGACY_PICK, "SO-2");
        assertEquals(List.of("SO-3"), send(start("naRequired", Map.of()), both));
    }

    @Test
    void aPickOffTheListIsRefusedAtCommit() {
        String[] c = start("naFirst", Map.of());
        ProcessEngineException e = assertThrows(ProcessEngineException.class, () -> send(c, pick("AO-1")));
        assertTrue(e.getMessage().contains("422 NEXT_SEAT_NOT_ELIGIBLE"), e.getMessage());
        assertNotNull(engine.getTaskService().createTaskQuery().taskId(c[1]).singleResult(),
                "rolled back: the sender's task still waits");
    }

    @Test
    void theInitiatorsOwnSeatStaysASegregationOfDutiesRefusal() {
        ProcessEngineException e = assertThrows(ProcessEngineException.class,
                () -> send(start("naFirst", Map.of()), pick("SO-1")));
        assertTrue(e.getMessage().contains("422 SOD_VIOLATION"), e.getMessage());
    }

    @Test
    void oneCandidateIsAssignedWithoutAPickEvenWhenAChoiceIsRequired() {
        String[] c = start("naSingle", Map.of());
        assertEquals(List.of("AO-1"), send(c, Map.of()));
        assertEquals("only eligible", engine.getRuntimeService().getVariable(c[0], "assignmentBasis"));
    }

    @Test
    void severalWithoutAPickAreRefusedUnderChoiceRequired() {
        String[] c = start("naRequired", Map.of());
        ProcessEngineException e = assertThrows(ProcessEngineException.class, () -> send(c, Map.of()));
        assertTrue(e.getMessage().contains("422 NEXT_SEAT_CHOICE_REQUIRED"), e.getMessage());
    }

    @Test
    void severalWithoutAPickTakeTheFirstUnderTheDefault() {
        String[] c = start("naFirst", Map.of());
        assertEquals(List.of("SO-2"), send(c, Map.of()));
        assertEquals("first eligible", engine.getRuntimeService().getVariable(c[0], "assignmentBasis"));
    }

    @Test
    void thePlatformSettingAppliesWhenTheStepNamesNone() {
        NextAssignee.setDefaultWhenSeveral(NextAssignee.WhenSeveral.CHOICE_REQUIRED);
        try {
            ProcessEngineException e = assertThrows(ProcessEngineException.class,
                    () -> send(start("naFirst", Map.of()), Map.of()));
            assertTrue(e.getMessage().contains("422 NEXT_SEAT_CHOICE_REQUIRED"), e.getMessage());
        } finally {
            NextAssignee.setDefaultWhenSeveral(null);
        }
    }

    @Test
    void thePreviewIsTheListTheStepComputes() {
        NextAssignee.Rule rule = new SeatResolutionPreviewRule();
        Map<String, String> fields = Map.of("op", "CANDIDATES", "role", "SO", "targetVar", "seat",
                "whenSeveral", "choice-required");
        assertTrue(rule.handles(SeatResolutionDelegate.class.getName(), fields));
        assertFalse(rule.handles(SeatResolutionDelegate.class.getName(), Map.of("op", "EXCLUDE_ACTORS")));
        assertFalse(rule.handles("some.other.Delegate", fields));
        Map<String, Object> vars = Map.of("officeId", "OFFICE", Vars.INITIATOR_PERSON, "maker",
                Vars.INITIATOR_SEAT, "SO-1");
        NextAssignee.Preview p = rule.preview(T, "resolve", fields, vars);
        assertEquals(NextAssignee.Status.CHOICE, p.status());
        assertEquals(NextAssignee.WhenSeveral.CHOICE_REQUIRED, p.whenSeveral());
        String[] c = start("naFirst", Map.of());
        send(c, pick("SO-2"));
        assertEquals(String.join(",", p.seats()), engine.getRuntimeService().getVariable(c[0], "seatCandidates"),
                "the preview equals the list the step computed at commit");
        assertEquals(List.of("SO-2", "SO-3"), p.seats(), "the initiator's seat is excluded");
        NextAssignee.Preview none = rule.preview(T, "resolve", Map.of("op", "CANDIDATES", "roleVar", "notSet"), vars);
        assertEquals(NextAssignee.Status.UNDETERMINED, none.status());
        assertEquals(NextAssignee.DATA_NOT_SUBMITTED, none.reasonCode());
        assertTrue(NextAssignee.ruleFor(SeatResolutionDelegate.class.getName(), fields).isPresent(),
                "found through ServiceLoader");
    }
}
