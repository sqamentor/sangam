package verify;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.job.api.Job;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * A-1c (control, added for fairness): does ANY failing job hang managementService.executeJob in the default
 * standalone in-memory configuration? Two trivial processes with no compensation, no call activity, no gateway:
 * (1) timer then a service task whose expression throws; (2) an async service task whose expression throws.
 * If these also hang, the "spin" half of claim A is a property of failed-job handling under this configuration
 * (FailedJobListener running inside the failing command's close on H2), not of the WF-8 pattern.
 */
class A1cControlFailingJobTest {

    static String proc(String id, String body) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
             + "<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" xmlns:flowable=\"http://flowable.org/bpmn\" targetNamespace=\"urn:verify:ctl\">\n"
             + "<process id=\"" + id + "\" isExecutable=\"true\">\n" + body + "</process>\n</definitions>\n";
    }

    static final String TIMER_THEN_THROW = proc("CTL_TIMER", """
        <startEvent id="s"/>
        <intermediateCatchEvent id="t"><timerEventDefinition><timeDuration>PT1H</timeDuration></timerEventDefinition></intermediateCatchEvent>
        <serviceTask id="boom" flowable:expression="${noSuchBean.explode()}"/>
        <endEvent id="e"/>
        <sequenceFlow id="f1" sourceRef="s" targetRef="t"/>
        <sequenceFlow id="f2" sourceRef="t" targetRef="boom"/>
        <sequenceFlow id="f3" sourceRef="boom" targetRef="e"/>
        """);

    static final String ASYNC_THROW = proc("CTL_ASYNC", """
        <startEvent id="s"/>
        <serviceTask id="boom" flowable:async="true" flowable:expression="${noSuchBean.explode()}"/>
        <endEvent id="e"/>
        <sequenceFlow id="f1" sourceRef="s" targetRef="boom"/>
        <sequenceFlow id="f2" sourceRef="boom" targetRef="e"/>
        """);

    @Test
    void failingJobsUnderDefaultConfig() {
        try (Support.Log log = new Support.Log("A1c-control-failing-job")) {
            ProcessEngineConfiguration cfg = Support.defaultConfig(false);
            log.line(Support.describe(cfg));
            ProcessEngine engine = cfg.buildProcessEngine();
            engine.getRepositoryService().createDeployment()
                    .addInputStream("ctl-timer.bpmn", new ByteArrayInputStream(TIMER_THEN_THROW.getBytes(StandardCharsets.UTF_8)))
                    .addInputStream("ctl-async.bpmn", new ByteArrayInputStream(ASYNC_THROW.getBytes(StandardCharsets.UTF_8)))
                    .deploy();
            log.line(TIMER_THEN_THROW);
            log.line(ASYNC_THROW);
            boolean ok1 = run(engine, log, "CTL_ASYNC", false);
            boolean ok2 = ok1 && run(engine, log, "CTL_TIMER", true);
            log.line("SUMMARY A1c flowable=" + Support.flowableVersion() + " asyncJobReturned=" + ok1 + " timerJobReturned=" + (ok1 ? ok2 : "not run"));
            if (ok1 && ok2) engine.close();
        }
    }

    private boolean run(ProcessEngine engine, Support.Log log, String key, boolean timer) {
        String pi = engine.getRuntimeService().startProcessInstanceByKey(key).getId();
        AtomicReference<Throwable> f = new AtomicReference<>();
        try {
            assertTimeoutPreemptively(Duration.ofSeconds(60), () -> {
                String id;
                if (timer) {
                    Job t = engine.getManagementService().createTimerJobQuery().processInstanceId(pi).singleResult();
                    id = engine.getManagementService().moveTimerToExecutableJob(t.getId()).getId();
                } else {
                    id = engine.getManagementService().createJobQuery().processInstanceId(pi).singleResult().getId();
                }
                try {
                    engine.getManagementService().executeJob(id);
                } catch (Throwable t) {
                    f.set(t);
                }
            });
        } catch (AssertionFailedError timeout) {
            log.line("RESULT " + key + ": executeJob DID NOT RETURN within 60 s\n" + Support.threadDump());
            return false;
        }
        log.line("RESULT " + key + ": executeJob returned; threw=" + (f.get() != null)
                + (f.get() != null ? "\n" + Support.causeChain(f.get()) : ""));
        for (Job j : engine.getManagementService().createTimerJobQuery().processInstanceId(pi).list())
            log.line("  after: timerJob retries=" + j.getRetries() + " exc=" + j.getExceptionMessage());
        for (Job j : engine.getManagementService().createJobQuery().processInstanceId(pi).list())
            log.line("  after: job retries=" + j.getRetries() + " exc=" + j.getExceptionMessage());
        return true;
    }
}
