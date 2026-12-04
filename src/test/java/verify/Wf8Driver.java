package verify;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.runtime.Execution;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.job.api.Job;
import org.flowable.task.api.Task;

import java.io.ByteArrayInputStream;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Drives the unmodified WF-8 fixtures down the timer-wins path with the plain public API only. */
final class Wf8Driver {

    private Wf8Driver() {}

    static void deploy(ProcessEngine engine, Support.Log log, String dir) {
        byte[] child = Support.fixture(dir + "/e46-wf8-child.bpmn");
        byte[] parent = Support.fixture(dir + "/e46-wf8.bpmn");
        log.line("fixture " + dir + "/e46-wf8-child.bpmn sha256=" + Support.sha256(child));
        log.line("fixture " + dir + "/e46-wf8.bpmn       sha256=" + Support.sha256(parent));
        String dep = engine.getRepositoryService().createDeployment().name("wf8")
                .addInputStream("e46-wf8-child.bpmn", new ByteArrayInputStream(child))
                .addInputStream("e46-wf8.bpmn", new ByteArrayInputStream(parent))
                .deploy().getId();
        log.line("deployment accepted id=" + dep);
    }

    /** Starts WF-8 and completes CHECK, TECH, LEGAL and the child's VERIFY_SANCTION. Returns the instance id. */
    static String startAndReachEventGateway(ProcessEngine engine, Support.Log log, Date ackDue) {
        Map<String, Object> vars = new HashMap<>();
        vars.put("caseId", "SYN-CASE-0001");
        vars.put("needsTech", true);
        vars.put("needsLegal", true);
        vars.put("ackDue", ackDue);
        ProcessInstance pi = engine.getRuntimeService().startProcessInstanceByKey("E46-WF8", vars);
        log.line("started E46-WF8 pi=" + pi.getId() + " vars=" + vars);
        for (String key : List.of("CHECK", "TECH", "LEGAL", "VERIFY_SANCTION")) {
            Task t = engine.getTaskService().createTaskQuery().taskDefinitionKey(key).singleResult();
            if (t == null) throw new IllegalStateException("task not found: " + key);
            engine.getTaskService().complete(t.getId());
            log.line("completed task " + key + " id=" + t.getId() + " (procInst=" + t.getProcessInstanceId() + ")");
        }
        dumpState(engine, log, pi.getId(), "at event-based gateway");
        return pi.getId();
    }

    static void dumpState(ProcessEngine engine, Support.Log log, String piId, String label) {
        log.line("--- state: " + label + " ---");
        ProcessInstance pi = engine.getRuntimeService().createProcessInstanceQuery().processInstanceId(piId).singleResult();
        log.line("process instance active=" + (pi != null));
        for (Execution e : engine.getRuntimeService().createExecutionQuery().list()) {
            log.line("  execution id=" + e.getId() + " parent=" + e.getParentId() + " procInst=" + e.getProcessInstanceId()
                    + " activity=" + e.getActivityId() + " ended=" + e.isEnded());
        }
        for (Job j : engine.getManagementService().createTimerJobQuery().list())
            log.line("  timerJob id=" + j.getId() + " retries=" + j.getRetries() + " due=" + j.getDuedate() + " exc=" + j.getExceptionMessage());
        for (Job j : engine.getManagementService().createJobQuery().list())
            log.line("  job id=" + j.getId() + " retries=" + j.getRetries() + " exc=" + j.getExceptionMessage());
        for (Job j : engine.getManagementService().createDeadLetterJobQuery().list())
            log.line("  deadLetterJob id=" + j.getId() + " exc=" + j.getExceptionMessage());
        for (Task t : engine.getTaskService().createTaskQuery().list())
            log.line("  task key=" + t.getTaskDefinitionKey() + " id=" + t.getId());
        long hist = engine.getHistoryService().createHistoricProcessInstanceQuery().processInstanceId(piId).finished().count();
        log.line("  historic finished=" + (hist == 1) + (hist == 1 ? " endActivity="
                + engine.getHistoryService().createHistoricProcessInstanceQuery().processInstanceId(piId).singleResult().getEndActivityId() : ""));
    }
}
