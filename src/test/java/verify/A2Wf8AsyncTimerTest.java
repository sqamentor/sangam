package verify;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.job.api.Job;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import java.time.Duration;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * A-2: same WF-8 fixtures, async executor ON, real timer firing. The fixture timer is
 * timeDate=${ackDue}; the due time is supplied as a process variable (now + 5 s), so the fixture file needs NO edit:
 * the copy under fixtures/modified is byte-identical to the original and is used to honour the "copy" step.
 */
class A2Wf8AsyncTimerTest {

    static String head(String s) {
        if (s == null) return "null";
        String[] l = s.split("\\R");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(l.length, 25); i++) sb.append(l[i]).append('\n');
        for (String x : l) if (x.startsWith("Caused by")) sb.append(x).append('\n');
        return sb.toString();
    }

    @Test
    void wf8TimerWinsAsyncExecutor() {
        try (Support.Log log = new Support.Log("A2-wf8-async")) {
            ProcessEngineConfiguration cfg = Support.defaultConfig(true);
            log.line(Support.describe(cfg));
            ProcessEngine engine = cfg.buildProcessEngine();
            Wf8Driver.deploy(engine, log, "modified");
            Date due = new Date(System.currentTimeMillis() + 5_000);
            String pi = Wf8Driver.startAndReachEventGateway(engine, log, due);
            log.line("ackDue=" + due + " (real timer, async executor will acquire and fire it)");
            log.flush();

            AtomicReference<String> outcome = new AtomicReference<>("NO_OUTCOME_WITHIN_60S");
            try {
                assertTimeoutPreemptively(Duration.ofSeconds(75), () -> {
                    long end = System.currentTimeMillis() + 60_000;
                    String last = "";
                    while (System.currentTimeMillis() < end) {
                        boolean active = engine.getRuntimeService().createProcessInstanceQuery().processInstanceId(pi).count() == 1;
                        long timers = engine.getManagementService().createTimerJobQuery().processInstanceId(pi).count();
                        long jobs = engine.getManagementService().createJobQuery().processInstanceId(pi).count();
                        long dead = engine.getManagementService().createDeadLetterJobQuery().processInstanceId(pi).count();
                        String exc = "";
                        for (Job j : engine.getManagementService().createTimerJobQuery().processInstanceId(pi).list())
                            if (j.getExceptionMessage() != null) exc = " timerJob.retries=" + j.getRetries() + " exc=" + j.getExceptionMessage();
                        for (Job j : engine.getManagementService().createDeadLetterJobQuery().processInstanceId(pi).list())
                            exc = " deadLetter.exc=" + j.getExceptionMessage() + "\n--- dead-letter stacktrace (head) ---\n"
                                    + head(engine.getManagementService().getDeadLetterJobExceptionStacktrace(j.getId()));
                        long undo = engine.getTaskService().createTaskQuery().taskDefinitionKey("UNDO_SANCTION_CHECK").count();
                        String now = "active=" + active + " timerJobs=" + timers + " execJobs=" + jobs + " deadLetter=" + dead
                                + " undoTask=" + undo + exc;
                        if (!now.equals(last)) {
                            log.line("poll " + new Date() + " " + now);
                            last = now;
                        }
                        if (dead > 0) { outcome.set("DEAD_LETTER" + exc); return; }
                        if (undo > 0) { outcome.set("COMPENSATION_HANDLER_TASK_CREATED (timer path succeeded)"); return; }
                        if (!active) { outcome.set("PROCESS_ENDED"); return; }
                        Thread.sleep(500);
                    }
                });
            } catch (AssertionFailedError timeout) {
                outcome.set("POLL_THREAD_BLOCKED (preemptive timeout) " + timeout.getMessage());
                log.line("--- thread dump at timeout ---\n" + Support.threadDump());
            }
            log.line("RESULT: " + outcome.get());
            log.line("engine log contains ACT_FK_EXE_PARENT=" + Support.takeErr().contains("ACT_FK_EXE_PARENT"));
            log.line("--- async executor thread dump at end ---\n" + Support.threadDump());
            log.line("SUMMARY A2 flowable=" + Support.flowableVersion() + " outcome=" + outcome.get());
            log.flush();
            if (!outcome.get().startsWith("POLL_THREAD_BLOCKED")) {
                try {
                    Wf8Driver.dumpState(engine, log, pi, "end of A-2");
                } catch (RuntimeException e) {
                    log.line("state dump failed: " + e);
                }
            }
            // the engine is not closed: a busy executor thread would block close(); the forked JVM exits instead
        }
    }
}
