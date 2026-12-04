package verify;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.engine.runtime.Execution;
import org.flowable.job.api.Job;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * A-3: minimal BPMN written here from the BPMN 2.0 spec (no OneIFMS fixture), plus a bisection over its elements.
 * Each variant gets its own engine built from the default standalone in-memory configuration; the ONLY change is a
 * distinct in-memory database name per variant (jdbc:h2:mem:a3_&lt;variant&gt;), so a stuck variant cannot hold
 * locks for the next one. Async executor OFF; timer forced with moveTimerToExecutableJob + executeJob.
 */
class A3MinimalPatternTest {

    record Variant(String id, String sub, String handler, boolean ebg, boolean throwComp, boolean inclusive,
                   String winner, String note, String throwDef, boolean compAsEnd) {
        Variant(String id, String sub, String handler, boolean ebg, boolean throwComp, boolean inclusive, String winner, String note) {
            this(id, sub, handler, ebg, throwComp, inclusive, winner, note, "<compensateEventDefinition/>", false);
        }
    }

    static final List<Variant> VARIANTS = List.of(
        new Variant("V0", "call", "user", true, true, false, "timer", "suspected pattern: call activity + comp boundary (user-task handler) + EBG, timer wins, throw compensation"),
        new Variant("V1", "call", "service", true, true, false, "timer", "V0 with a service-task (expression) handler instead of a user task"),
        new Variant("V2", "call", "user", true, false, false, "timer", "V0 without the compensation throw"),
        new Variant("V3", "user", "user", true, true, false, "timer", "V0 with a user task in place of the call activity"),
        new Variant("V4", "call", "user", false, true, false, "timer", "V0 without the event-based gateway (plain timer catch)"),
        new Variant("V5", "call", "user", true, true, false, "message", "V0 but the MESSAGE wins, then compensation"),
        new Variant("V6", "call", "none", true, true, false, "timer", "V0 without boundary/handler (nothing to compensate)"),
        new Variant("V7", "call", "user", true, true, true, "timer", "V0 plus inclusive fork/join before the call activity (closest to WF-8)"),
        new Variant("V8", "user", "user", false, true, false, "timer", "user task + plain timer + compensation (no call activity, no EBG)"),
        new Variant("V9", "call", "service", false, true, false, "timer", "call activity + plain timer + compensation with service-task handler"),
        new Variant("V10", "user", "user", false, true, false, "none", "NO timer, NO gateway, NO call activity: user task (comp boundary, user-task handler) -> throw compensation"),
        new Variant("V11", "user", "service", false, true, false, "none", "V10 with a service-task handler"),
        new Variant("V12", "user", "user", false, true, false, "none", "V10 with waitForCompletion=false on the throw", "<compensateEventDefinition waitForCompletion=\"false\"/>", false),
        new Variant("V13", "user", "user", false, true, false, "none", "V10 but compensation thrown by an END event (compensate end event)", "<compensateEventDefinition/>", true)
    );

    static String bpmn(Variant v) {
        String key = "A3_" + v.id();
        StringBuilder p = new StringBuilder();
        p.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
         .append("<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" xmlns:flowable=\"http://flowable.org/bpmn\"")
         .append(" targetNamespace=\"urn:verify:a3\">\n")
         .append("  <message id=\"msgAck\" name=\"A3_ACK\"/>\n")
         .append("  <process id=\"").append(key).append("\" isExecutable=\"true\">\n")
         .append("    <startEvent id=\"start\"/>\n");
        String beforeSub = "start";
        if (v.inclusive()) {
            p.append("    <inclusiveGateway id=\"incFork\" default=\"fNone\"/>\n")
             .append("    <userTask id=\"T1\"/>\n    <userTask id=\"T2\"/>\n")
             .append("    <inclusiveGateway id=\"incJoin\"/>\n")
             .append("    <sequenceFlow id=\"i0\" sourceRef=\"start\" targetRef=\"incFork\"/>\n")
             .append("    <sequenceFlow id=\"i1\" sourceRef=\"incFork\" targetRef=\"T1\"><conditionExpression>${true}</conditionExpression></sequenceFlow>\n")
             .append("    <sequenceFlow id=\"i2\" sourceRef=\"incFork\" targetRef=\"T2\"><conditionExpression>${true}</conditionExpression></sequenceFlow>\n")
             .append("    <sequenceFlow id=\"fNone\" sourceRef=\"incFork\" targetRef=\"incJoin\"/>\n")
             .append("    <sequenceFlow id=\"i3\" sourceRef=\"T1\" targetRef=\"incJoin\"/>\n")
             .append("    <sequenceFlow id=\"i4\" sourceRef=\"T2\" targetRef=\"incJoin\"/>\n");
            beforeSub = "incJoin";
        }
        if (v.sub().equals("call")) p.append("    <callActivity id=\"SUB\" calledElement=\"A3_CHILD\"/>\n");
        else p.append("    <userTask id=\"SUB\"/>\n");
        p.append("    <sequenceFlow id=\"s0\" sourceRef=\"").append(beforeSub).append("\" targetRef=\"SUB\"/>\n");
        if (!v.handler().equals("none")) {
            p.append("    <boundaryEvent id=\"SUB_COMP\" attachedToRef=\"SUB\"><compensateEventDefinition/></boundaryEvent>\n");
            if (v.handler().equals("user")) p.append("    <userTask id=\"UNDO\" isForCompensation=\"true\"/>\n");
            else p.append("    <serviceTask id=\"UNDO\" isForCompensation=\"true\" flowable:expression=\"${execution.setVariable('undone', true)}\"/>\n");
        }
        if (!v.winner().equals("none")) p.append("    <intermediateCatchEvent id=\"TO\"><timerEventDefinition><timeDuration>PT1H</timeDuration></timerEventDefinition></intermediateCatchEvent>\n");
        p.append("    <endEvent id=\"END_A\"/>\n    <endEvent id=\"END_R\"/>\n");
        if (v.ebg()) {
            p.append("    <eventBasedGateway id=\"G\"/>\n")
             .append("    <intermediateCatchEvent id=\"ACK\"><messageEventDefinition messageRef=\"msgAck\"/></intermediateCatchEvent>\n")
             .append("    <sequenceFlow id=\"g0\" sourceRef=\"SUB\" targetRef=\"G\"/>\n")
             .append("    <sequenceFlow id=\"g1\" sourceRef=\"G\" targetRef=\"ACK\"/>\n")
             .append("    <sequenceFlow id=\"g2\" sourceRef=\"G\" targetRef=\"TO\"/>\n");
        } else if (!v.winner().equals("none")) {
            p.append("    <sequenceFlow id=\"g0\" sourceRef=\"SUB\" targetRef=\"TO\"/>\n");
        }
        String winnerEl = v.winner().equals("timer") ? "TO" : v.winner().equals("none") ? "SUB" : "ACK";
        String loserEl = v.winner().equals("timer") ? "ACK" : "TO";
        if (v.throwComp() && v.compAsEnd()) {
            p.append("    <endEvent id=\"COMP\">").append(v.throwDef()).append("</endEvent>\n")
             .append("    <sequenceFlow id=\"w0\" sourceRef=\"").append(winnerEl).append("\" targetRef=\"COMP\"/>\n");
        } else if (v.throwComp()) {
            p.append("    <intermediateThrowEvent id=\"COMP\">").append(v.throwDef()).append("</intermediateThrowEvent>\n")
             .append("    <sequenceFlow id=\"w0\" sourceRef=\"").append(winnerEl).append("\" targetRef=\"COMP\"/>\n")
             .append("    <sequenceFlow id=\"w1\" sourceRef=\"COMP\" targetRef=\"END_R\"/>\n");
        } else {
            p.append("    <sequenceFlow id=\"w0\" sourceRef=\"").append(winnerEl).append("\" targetRef=\"END_R\"/>\n");
        }
        if (v.ebg()) p.append("    <sequenceFlow id=\"l0\" sourceRef=\"").append(loserEl).append("\" targetRef=\"END_A\"/>\n");
        if (!v.handler().equals("none"))
            p.append("    <association id=\"aComp\" sourceRef=\"SUB_COMP\" targetRef=\"UNDO\" associationDirection=\"One\"/>\n");
        p.append("  </process>\n</definitions>\n");
        return p.toString();
    }

    static final String CHILD = """
        <?xml version="1.0" encoding="UTF-8"?>
        <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" targetNamespace="urn:verify:a3child">
          <process id="A3_CHILD" isExecutable="true">
            <startEvent id="cs"/>
            <userTask id="CT"/>
            <endEvent id="ce"/>
            <sequenceFlow id="c1" sourceRef="cs" targetRef="CT"/>
            <sequenceFlow id="c2" sourceRef="CT" targetRef="ce"/>
          </process>
        </definitions>
        """;

    @Test
    void bisect() {
        try (Support.Log log = new Support.Log("A3-minimal")) {
            List<String> table = new ArrayList<>();
            for (Variant v : VARIANTS) {
                String r = run(v, log);
                table.add(v.id() + " | " + r + " | " + v.note());
                log.flush();
            }
            log.line("=== A-3 RESULT TABLE (variant | outcome | description) ===");
            table.forEach(log::line);
        }
    }

    private String run(Variant v, Support.Log log) {
        log.line("\n##### variant " + v + " #####");
        Support.takeErr();
        String xml = bpmn(v);
        log.line(xml);
        ProcessEngineConfiguration cfg = Support.defaultConfig(false);
        cfg.setJdbcUrl("jdbc:h2:mem:a3_" + v.id() + ";DB_CLOSE_DELAY=1000");
        cfg.setEngineName("a3_" + v.id());
        log.line(Support.describe(cfg));
        ProcessEngine engine = cfg.buildProcessEngine();
        engine.getRepositoryService().createDeployment()
                .addInputStream("a3-child.bpmn", new ByteArrayInputStream(CHILD.getBytes(StandardCharsets.UTF_8)))
                .addInputStream("a3-" + v.id() + ".bpmn", new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))
                .deploy();
        String pi = engine.getRuntimeService().startProcessInstanceByKey("A3_" + v.id()).getId();
        for (String k : List.of("T1", "T2", "CT")) {
            Task t = engine.getTaskService().createTaskQuery().taskDefinitionKey(k).singleResult();
            if (t != null) { engine.getTaskService().complete(t.getId()); log.line("completed " + k); }
        }
        Task subTask = engine.getTaskService().createTaskQuery().taskDefinitionKey("SUB").singleResult();
        if (subTask != null && !v.winner().equals("none")) { engine.getTaskService().complete(subTask.getId()); log.line("completed SUB"); }
        for (Execution e : engine.getRuntimeService().createExecutionQuery().list())
            log.line("  execution id=" + e.getId() + " parent=" + e.getParentId() + " activity=" + e.getActivityId());

        AtomicReference<Throwable> failure = new AtomicReference<>();
        try {
            assertTimeoutPreemptively(Duration.ofSeconds(60), () -> {
                try {
                    if (v.winner().equals("none")) {
                        engine.getTaskService().complete(subTask.getId());
                    } else if (v.winner().equals("timer")) {
                        Job timer = engine.getManagementService().createTimerJobQuery().processInstanceId(pi).singleResult();
                        Job exe = engine.getManagementService().moveTimerToExecutableJob(timer.getId());
                        engine.getManagementService().executeJob(exe.getId());
                    } else {
                        Execution ex = engine.getRuntimeService().createExecutionQuery().processInstanceId(pi)
                                .messageEventSubscriptionName("A3_ACK").singleResult();
                        engine.getRuntimeService().messageEventReceived("A3_ACK", ex.getId());
                    }
                } catch (Throwable t) {
                    failure.set(t);
                }
            });
        } catch (AssertionFailedError timeout) {
            String fk = Support.takeErr().contains("ACT_FK_EXE_PARENT") ? " engineLogged=ACT_FK_EXE_PARENT" : " engineLogged=no FK";
            log.line("DID NOT RETURN within 60 s" + fk + "\n" + Support.threadDump());
            return "HANG (did not return in 60 s; see engine log for the first error)" + fk;
        }
        if (failure.get() != null) {
            log.line("THREW\n" + Support.causeChain(failure.get()) + " engineLoggedFK=" + Support.takeErr().contains("ACT_FK_EXE_PARENT"));
            return "THREW " + rootMsg(failure.get());
        }
        Task undo = engine.getTaskService().createTaskQuery().taskDefinitionKey("UNDO").singleResult();
        boolean handlerRan = undo != null;
        if (undo != null) engine.getTaskService().complete(undo.getId());
        Object undone = null;
        var hv = engine.getHistoryService().createHistoricVariableInstanceQuery().processInstanceId(pi).variableName("undone").singleResult();
        if (hv != null) { undone = hv.getValue(); handlerRan = true; }
        var hpi = engine.getHistoryService().createHistoricProcessInstanceQuery().processInstanceId(pi).singleResult();
        String r = "OK ended=" + (hpi.getEndTime() != null) + " end=" + hpi.getEndActivityId() + " handlerRan=" + handlerRan
                + (undone != null ? " undone=" + undone : "");
        log.line(r);
        engine.close();
        return r;
    }

    private static String rootMsg(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null) c = c.getCause();
        String m = String.valueOf(c.getMessage());
        return c.getClass().getSimpleName() + ": " + (m.length() > 160 ? m.substring(0, 160) : m);
    }
}
