// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.ProcessEngineException;
import org.operaton.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.operaton.bpm.engine.task.IdentityLink;

import org.sangam.packs.port.PackAuditEvent;
import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.port.SeatHolding;
import org.sangam.packs.sim.InMemorySeatDirectory;
import org.sangam.packs.sim.LoggingAuditSink;

/**
 * EV-M-1501 (owner decision, W-09): a self-service case (a person starts it for himself, on no seat) without an
 * {@code officeId} takes the office of the starter's current posting ({@link PostingOfficeListener}, declared before
 * {@link PackStartListener}), audited as {@code CASE_OFFICE_ASSIGNED}. Every case the rule cannot decide (no posting,
 * postings in two offices, only an additional charge or a delegation, a person named only by a form field) stays
 * without an office, and its first seat step is still refused with {@code 422 SEAT_UNRESOLVED} (fail closed).
 */
class PostingOfficeTest {

    static final String T = "t-posting-office";
    static ProcessEngine engine;
    static int seq;

    static final String BPMN = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                         xmlns:operaton="http://operaton.org/schema/1.0/bpmn" targetNamespace="postingoffice">
              <process id="postingOffice" isExecutable="true" operaton:historyTimeToLive="1">
                <extensionElements>
                  <operaton:executionListener event="start" class="org.sangam.packs.core.PostingOfficeListener"/>
                  <operaton:executionListener event="start" class="org.sangam.packs.core.PackStartListener">
                    <operaton:field name="packId"><operaton:string>test-pack</operaton:string></operaton:field>
                    <operaton:field name="packVersion"><operaton:string>1.0.0</operaton:string></operaton:field>
                  </operaton:executionListener>
                </extensionElements>
                <startEvent id="s" operaton:initiator="initiator"/>
                <sequenceFlow id="f1" sourceRef="s" targetRef="resolve"/>
                <serviceTask id="resolve" operaton:class="org.sangam.packs.core.SeatResolutionDelegate">
                  <extensionElements>
                    <operaton:field name="op"><operaton:string>ROLE</operaton:string></operaton:field>
                    <operaton:field name="role"><operaton:string>HOO</operaton:string></operaton:field>
                    <operaton:field name="targetVar"><operaton:string>seat</operaton:string></operaton:field>
                  </extensionElements>
                </serviceTask>
                <sequenceFlow id="f2" sourceRef="resolve" targetRef="act"/>
                <userTask id="act" operaton:candidateGroups="${seat}"/>
                <sequenceFlow id="f3" sourceRef="act" targetRef="e"/>
                <endEvent id="e"/>
              </process>
            </definitions>
            """;

    @BeforeAll
    static void setUp() {
        PackRuntime.reset();
        StandaloneInMemProcessEngineConfiguration cfg = new StandaloneInMemProcessEngineConfiguration();
        cfg.setJdbcUrl("jdbc:h2:mem:sangam-posting-office;DB_CLOSE_DELAY=-1");
        cfg.setDatabaseSchemaUpdate("create-drop");
        cfg.setJobExecutorActivate(false);
        cfg.setHistory("full");
        org.sangam.packs.PackTestEngines.configure(cfg);
        engine = cfg.buildProcessEngine();
        engine.getRepositoryService().createDeployment().tenantId(T).addString("posting.bpmn", BPMN).deploy();
    }

    @BeforeEach
    void seats() {
        PackRuntime.reset();   // a fresh audit sink and directory per test
        InMemorySeatDirectory dir = (InMemorySeatDirectory) PackRuntime.seats();
        dir.addOffice(T, "DEPT", null);
        dir.addOffice(T, "OFFICE-A", "DEPT");
        dir.addOffice(T, "OFFICE-B", "DEPT");
        dir.addSeat(T, "HOO-A", "HOO", "OFFICE-A", null);
        dir.addSeat(T, "HOO-B", "HOO", "OFFICE-B", null);
        dir.addSeat(T, "CLERK-A", "CLERK", "OFFICE-A", "HOO-A");
        dir.addSeat(T, "CLERK-B", "CLERK", "OFFICE-B", "HOO-B");
        dir.addSeat(T, "CLERK-B2", "CLERK", "OFFICE-B", "HOO-B");
        LocalDate from = LocalDate.of(2026, 1, 1);
        hold(dir, "HOO-A", "hoo-a", SeatHolding.Basis.SUBSTANTIVE, from, null);
        hold(dir, "HOO-B", "hoo-b", SeatHolding.Basis.SUBSTANTIVE, from, null);
        // the employees: one posted in OFFICE-B, one posted in two offices, one only holding an additional charge, one
        // whose posting has ended, one posted to two seats of one office
        hold(dir, "CLERK-B", "emp-b", SeatHolding.Basis.SUBSTANTIVE, from, null);
        hold(dir, "CLERK-A", "emp-two", SeatHolding.Basis.SUBSTANTIVE, from, null);
        hold(dir, "CLERK-B2", "emp-two", SeatHolding.Basis.SUBSTANTIVE, from, null);
        hold(dir, "CLERK-A", "emp-charge", SeatHolding.Basis.ADDITIONAL_CHARGE, from, null);
        hold(dir, "CLERK-A", "emp-ended", SeatHolding.Basis.SUBSTANTIVE, from, LocalDate.of(2026, 1, 31));
        hold(dir, "CLERK-B", "emp-b-twice", SeatHolding.Basis.SUBSTANTIVE, from, null);
        hold(dir, "CLERK-B2", "emp-b-twice", SeatHolding.Basis.SUBSTANTIVE, from, null);
    }

    private static void hold(InMemorySeatDirectory dir, String seat, String person, SeatHolding.Basis basis,
                             LocalDate from, LocalDate to) {
        dir.addHolding(T, new SeatHolding(seat, person, basis, null, from, to));
    }

    @AfterAll
    static void tearDown() {
        engine.close();
        engine = null;
        PackRuntime.reset();
    }

    record Started(String pi, String bk, List<String> groups) {
        Object var(String name) {
            return engine.getRuntimeService().getVariable(pi, name);
        }

        List<PackAuditEvent> assigned() {
            return ((LoggingAuditSink) PackRuntime.audit()).timeline(bk).stream()
                    .filter(e -> e.type().equals("CASE_OFFICE_ASSIGNED")).toList();
        }
    }

    static Started start(String person, Map<String, Object> vars) {
        String bk = "POSTING-" + (++seq);
        // the starter's engine authentication (operaton:initiator), acting in the case's tenant
        engine.getIdentityService().setAuthentication(person, List.of(), List.of(T));
        try {
            String pi = engine.getRuntimeService().createProcessInstanceByKey("postingOffice").businessKey(bk)
                    .processDefinitionTenantId(T).setVariables(new HashMap<>(vars)).execute().getId();
            String task = engine.getTaskService().createTaskQuery().processInstanceId(pi).singleResult().getId();
            List<String> groups = engine.getTaskService().getIdentityLinksForTask(task).stream()
                    .map(IdentityLink::getGroupId).filter(java.util.Objects::nonNull).toList();
            return new Started(pi, bk, groups);
        } finally {
            engine.getIdentityService().clearAuthentication();
        }
    }

    static void refused(String person, Map<String, Object> vars) {
        long before = engine.getRuntimeService().createProcessInstanceQuery().processDefinitionKey("postingOffice")
                .count();
        ProcessEngineException e = assertThrows(ProcessEngineException.class, () -> start(person, vars));
        assertTrue(e.getMessage().contains("422 SEAT_UNRESOLVED"), e.getMessage());
        assertEquals(before, engine.getRuntimeService().createProcessInstanceQuery().processDefinitionKey("postingOffice")
                .count(), "nothing started");
        assertEquals(List.of(), ((LoggingAuditSink) PackRuntime.audit()).timeline("POSTING-" + seq).stream()
                .filter(x -> x.type().equals("CASE_OFFICE_ASSIGNED")).toList(), "no office assigned");
    }

    @Test
    void aSelfServiceCaseTakesTheOfficeOfTheStartersPostingAndIsAudited() {
        Started s = start("emp-b", Map.of("employeeId", "emp-b"));
        assertEquals("OFFICE-B", s.var("officeId"));
        assertEquals(List.of("HOO-B"), s.groups());
        assertEquals(1, s.assigned().size(), s.assigned().toString());
        Map<String, Object> d = s.assigned().get(0).details();
        assertEquals("OFFICE-B", d.get("officeId"));
        assertEquals("CLERK-B", d.get("seat"));
        assertEquals("emp-b", d.get("person"));
        assertEquals(PostingOfficeListener.BASIS, d.get("basis"));
    }

    @Test
    void twoSeatsOfOneOfficeAreOnePosting() {
        Started s = start("emp-b-twice", Map.of());
        assertEquals("OFFICE-B", s.var("officeId"));
        assertEquals(List.of("HOO-B"), s.groups());
    }

    @Test
    void aSuppliedOfficeIsKept() {
        Started s = start("emp-b", Map.of("officeId", "OFFICE-A"));
        assertEquals("OFFICE-A", s.var("officeId"));
        assertEquals(List.of("HOO-A"), s.groups());
        assertEquals(List.of(), s.assigned());
    }

    @Test
    void aStarterActingOnASeatKeepsRuleSeven() {
        // the starter acts on a seat: PackStartListener's starter-seat rule decides, not the person's posting
        Started s = start("emp-b", Map.of("actingSeat", "CLERK-A"));
        assertEquals("OFFICE-A", s.var("officeId"));
        assertEquals(1, s.assigned().size());
        assertEquals("starter seat", s.assigned().get(0).details().get("basis"));
    }

    @Test
    void theFormFieldNeverChoosesTheOffice() {
        // an unposted starter naming a posted employee in the form gets no office from that employee's posting
        refused("nobody", Map.of("employeeId", "emp-b"));
    }

    @Test
    void withoutAnUnambiguousCurrentPostingTheCaseStaysFailClosed() {
        refused("nobody", Map.of());           // no posting at all
        refused("emp-two", Map.of());          // postings in two offices: ambiguous, nothing invented
        refused("emp-charge", Map.of());       // an additional charge is not a posting
        refused("emp-ended", Map.of());        // a posting that has ended
    }

    @Test
    void noStarterAtAllStaysFailClosed() {
        long before = engine.getRuntimeService().createProcessInstanceQuery().processDefinitionKey("postingOffice")
                .count();
        ProcessEngineException e = assertThrows(ProcessEngineException.class, () -> engine.getRuntimeService()
                .createProcessInstanceByKey("postingOffice").businessKey("POSTING-anon")
                .processDefinitionTenantId(T).execute());
        assertTrue(e.getMessage().contains("422 SEAT_UNRESOLVED"), e.getMessage());
        assertNull(engine.getRuntimeService().createProcessInstanceQuery().processInstanceBusinessKey("POSTING-anon")
                .singleResult());
        assertEquals(before, engine.getRuntimeService().createProcessInstanceQuery().processDefinitionKey("postingOffice")
                .count());
    }

    /** EV-M-1501 / EV-M-1519: the packs that take the office of the starter's posting declare the listener first. */
    @Test
    void theSelfServiceAndAccountOpeningStartsDeclareTheListener() throws Exception {
        for (String model : List.of("ifms-gpf/sangam-ifms-gpf.bpmn", "leave/sangam-leave.bpmn",
                "pension/sangam-pension-sanction.bpmn", "sec-bank-account-opening/sangam-sec-bank-account-opening.bpmn")) {
            try (java.io.InputStream in = PostingOfficeTest.class.getResourceAsStream("/packs/" + model)) {
                assertTrue(in != null, model + " on the class path");
                String xml = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                assertTrue(xml.contains("class=\"org.sangam.packs.core.PostingOfficeListener\""), model);
            }
        }
    }
}
