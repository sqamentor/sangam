package verify;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.job.api.Job;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import java.time.Duration;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * A-1 (and A-4 when run with -Dflowable.version=...): original WF-8 fixtures, unmodified; async executor OFF;
 * timer forced with moveTimerToExecutableJob + executeJob; guarded by a 60 s preemptive timeout.
 * Characterisation test: it records what happens; it fails only if the setup itself breaks.
 */
class A1Wf8SyncTimerTest {

    @Test
    void wf8TimerWinsSyncExecutor() {
        try (Support.Log log = new Support.Log("A1-wf8-sync")) {
            ProcessEngineConfiguration cfg = Support.defaultConfig(false);
            log.line(Support.describe(cfg));
            ProcessEngine engine = cfg.buildProcessEngine();
            Wf8Driver.deploy(engine, log, "original");
            String pi = Wf8Driver.startAndReachEventGateway(engine, log, new Date(System.currentTimeMillis() + 5L * 86_400_000));
            Job timer = engine.getManagementService().createTimerJobQuery().processInstanceId(pi).singleResult();
            log.line("timer job id=" + timer.getId() + " element=" + timer.getElementId() + " handler=" + timer.getJobHandlerType());
            log.flush();

            AtomicReference<Throwable> failure = new AtomicReference<>();
            boolean returned;
            try {
                assertTimeoutPreemptively(Duration.ofSeconds(60), () -> {
                    Job exe = engine.getManagementService().moveTimerToExecutableJob(timer.getId());
                    log.line("moved to executable job id=" + exe.getId());
                    try {
                        engine.getManagementService().executeJob(exe.getId());
                        log.line("executeJob RETURNED NORMALLY");
                    } catch (Throwable t) {
                        failure.set(t);
                        log.line("executeJob THREW " + t.getClass().getName());
                    }
                });
                returned = true;
            } catch (AssertionFailedError timeout) {
                returned = false;
                log.line("RESULT: executeJob DID NOT RETURN within 60 s (preemptive timeout) -> " + timeout.getMessage());
                log.line("--- thread dump at timeout ---\n" + Support.threadDump());
            }

            if (failure.get() != null) {
                log.line("--- cause chain ---\n" + Support.causeChain(failure.get()));
                log.line("--- first exception stack ---\n" + Support.stack(failure.get()));
                boolean fk = Support.causeChain(failure.get()).contains("ACT_FK_EXE_PARENT");
                log.line("RESULT: timer job failed; ACT_FK_EXE_PARENT in cause chain=" + fk);
            }
            if (returned) {
                Wf8Driver.dumpState(engine, log, pi, "after executeJob");
                if (failure.get() == null) {
                    Task undo = engine.getTaskService().createTaskQuery().taskDefinitionKey("UNDO_SANCTION_CHECK").singleResult();
                    if (undo != null) {
                        engine.getTaskService().complete(undo.getId());
                        log.line("completed compensation handler task UNDO_SANCTION_CHECK");
                        Wf8Driver.dumpState(engine, log, pi, "after compensation handler");
                    }
                    log.line("RESULT: timer path executed without exception");
                }
                engine.close();
            } else {
                log.line("engine not closed (a thread is still busy); the forked JVM is ended by surefire");
            }
            boolean loggedFk = Support.takeErr().contains("ACT_FK_EXE_PARENT");
            log.line("engine log (stderr) contains ACT_FK_EXE_PARENT=" + loggedFk);
            log.line("SUMMARY A1 flowable=" + Support.flowableVersion() + " engineLoggedFK=" + loggedFk + " ;" + Support.flowableVersion() + " returned=" + returned
                    + " threw=" + (failure.get() != null)
                    + " fk=" + (failure.get() != null && Support.causeChain(failure.get()).contains("ACT_FK_EXE_PARENT")));
        }
    }
}
