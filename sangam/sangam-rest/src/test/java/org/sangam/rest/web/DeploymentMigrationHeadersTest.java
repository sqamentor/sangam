// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.AuditPort;
import org.sangam.rest.port.DeploymentPort;
import org.sangam.rest.port.OpsPort;
import org.sangam.rest.port.PackagePort;
import org.sangam.rest.port.Page;
import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.ProcessPort;
import org.sangam.rest.port.RequestContext;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Second independent review of slice 2, on {@link DeploymentController} with fake ports: D4 (one four-eyes decision
 * per deployment, over every definition), D3 (a non-{@link ApiProblem} failure of the impact read is a reported
 * migration failure, never a 500 after the deploy is live) and D5 (the problem header carries a stable code and a
 * bounded text, never the raw exception message).
 */
class DeploymentMigrationHeadersTest {

    static final RequestContext CTX = new RequestContext("t1", "deployer", Set.of(), null, null, null, null, null, "OIDC");

    /** Two definitions in one deployment, each with one older version holding 2 running cases; threshold 3. */
    final List<ProcessPort.ProcessDefinition> defs = List.of(
            def("a:1", "a", 1, 2), def("a:2", "a", 2, 0), def("b:1", "b", 1, 2), def("b:2", "b", 2, 0));
    final List<Long> fourEyesAsked = new ArrayList<>();
    final List<Boolean> forced = new ArrayList<>();
    final List<Map<String, Object>> audited = new ArrayList<>();
    String explodeOn; // definition id whose impact read throws a raw RuntimeException
    boolean auditDown; // every audit write throws

    static ProcessPort.ProcessDefinition def(String id, String key, int version, long running) {
        return new ProcessPort.ProcessDefinition(id, key, key, version, "dep", "t1", null, false, key + ".bpmn", true,
                running, 0);
    }

    @SuppressWarnings("unchecked")
    static <T> T proxy(Class<T> type, Function<Object[], Object> byName, String... names) {
        return (T) Proxy.newProxyInstance(DeploymentMigrationHeadersTest.class.getClassLoader(), new Class<?>[] {type},
                (p, m, a) -> {
                    for (String n : names) {
                        if (n.equals(m.getName())) {
                            return byName.apply(new Object[] {m.getName(), a});
                        }
                    }
                    if (m.isDefault()) {
                        return java.lang.reflect.InvocationHandler.invokeDefault(p, m, a);
                    }
                    throw new UnsupportedOperationException(m.getName());
                });
    }

    @SuppressWarnings("unchecked")
    DeploymentController controller() {
        ProcessPort processes = proxy(ProcessPort.class, x -> {
            Object[] a = (Object[]) x[1];
            if ("definition".equals(x[0])) {
                String id = (String) a[1];
                if (id.equals(explodeOn)) {
                    throw new IllegalStateException("internal: jdbc:h2:mem:secret table WF_X at line 42");
                }
                return defs.stream().filter(d -> d.id().equals(id)).findFirst().orElseThrow();
            }
            String key = ((ProcessPort.DefinitionFilter) a[1]).key();
            return Page.of(defs.stream().filter(d -> d.key().equals(key)).toList(), 2, false);
        }, "definition", "definitions");
        OpsPort ops = proxy(OpsPort.class, x -> {
            Object[] a = (Object[]) x[1];
            switch ((String) x[0]) {
                case "planMigration" -> {
                    OpsPort.MigrationPlanRequest r = (OpsPort.MigrationPlanRequest) a[1];
                    return new OpsPort.MigrationPlan(r.sourceDefinitionId(), r.targetDefinitionId(), List.of(), true,
                            List.of(), 2);
                }
                case "fourEyesRequired" -> {
                    fourEyesAsked.add((Long) a[2]);
                    return (Long) a[2] > 3;
                }
                default -> {
                    if (a.length == 3) {
                        forced.add((Boolean) a[2]);
                    }
                    boolean f = a.length == 3 && (Boolean) a[2];
                    return new OpsPort.Batch("batch-" + forced.size(), "MIGRATE", f ? "AWAITING_APPROVAL" : "RUNNING", 2, 0,
                            0, "deployer", null, "r", Instant.EPOCH, null, null, Map.of(), f);
                }
            }
        }, "planMigration", "fourEyesRequired", "executeMigration");
        AuditPort audit = proxy(AuditPort.class, x -> {
            if (auditDown) {
                throw new IllegalStateException("audit store down");
            }
            audited.add((Map<String, Object>) ((Object[]) x[1])[3]);
            return "ev";
        }, "record");
        DeploymentPort deployments = proxy(DeploymentPort.class, x -> new DeploymentPort.Deployment("dep", "n", "s", "t1",
                Instant.EPOCH, List.of(), List.of(new DeploymentPort.DeployedDefinition("a:2", "a", "bpmn", 2, "a"),
                new DeploymentPort.DeployedDefinition("b:2", "b", "bpmn", 2, "b"))), "deploy");
        PermissionPort permissions = proxy(PermissionPort.class, x -> true, "has");
        StaticListableBeanFactory beans = new StaticListableBeanFactory(Map.of("p", processes, "o", ops, "a", audit));
        return new DeploymentController(deployments, proxy(PackagePort.class, x -> null), permissions,
                beans.getBeanProvider(ProcessPort.class), beans.getBeanProvider(OpsPort.class),
                beans.getBeanProvider(AuditPort.class));
    }

    ResponseEntity<DeploymentPort.Deployment> deploy(String choice) throws Exception {
        return controller().deploy(CTX, "n", "s", false, choice, "move them",
                List.of(new MockMultipartFile("files", "a.bpmn", "application/xml", new byte[] {1})));
    }

    @Test
    void oneFourEyesDecisionCountsEveryDefinitionOfTheDeployment() throws Exception { // D4
        ResponseEntity<DeploymentPort.Deployment> r = deploy("MIGRATE");
        assertEquals(201, r.getStatusCode().value());
        assertEquals("STARTED", r.getHeaders().getFirst(DeploymentController.MIGRATION_OUTCOME));
        assertEquals(List.of(4L), fourEyesAsked, "asked once, over 2 + 2 running cases of both definitions");
        assertEquals(List.of(true, true), forced, "each definition alone (2) is under the threshold (3); together not");
        assertEquals("batch-1,batch-2", r.getHeaders().getFirst(DeploymentController.MIGRATION_BATCHES));
    }

    @Test
    void aRawFailureOfTheImpactReadIsAReportedMigrationFailureNotA500() throws Exception { // D3 + D5
        explodeOn = "b:2";
        ResponseEntity<DeploymentPort.Deployment> r = deploy("MIGRATE");
        assertEquals(201, r.getStatusCode().value(), "the deployment is live; the answer stays 201");
        assertEquals("PARTIAL", r.getHeaders().getFirst(DeploymentController.MIGRATION_OUTCOME));
        String problem = r.getHeaders().getFirst(DeploymentController.MIGRATION_PROBLEM);
        assertNotNull(problem);
        assertTrue(problem.startsWith("MIGRATION_FAILED: "), problem);
        assertFalse(problem.contains("secret") || problem.contains("jdbc") || problem.contains("b:2"),
                "no internals in the header: " + problem);
        assertTrue(problem.length() <= DeploymentController.MAX_PROBLEM_HEADER, problem);
        Map<String, Object> failure = audited.stream().filter(m -> "MIGRATION_FAILED".equals(m.get("problemCode")))
                .findFirst().orElseThrow(() -> new AssertionError("failure not audited: " + audited));
        assertEquals("b:2", failure.get("targetDefinitionId"));
        assertTrue(String.valueOf(failure.get("failures")).contains("secret"), "full detail stays in the audit chain");
    }

    @Test
    void anAuditFailureAfterBatchesStartedStillReturnsTheirIds() throws Exception { // review 3, LOW-M
        auditDown = true;
        ResponseEntity<DeploymentPort.Deployment> r = deploy("MIGRATE");
        assertEquals(201, r.getStatusCode().value());
        assertEquals("batch-1,batch-2", r.getHeaders().getFirst(DeploymentController.MIGRATION_BATCHES));
        assertEquals("PARTIAL", r.getHeaders().getFirst(DeploymentController.MIGRATION_OUTCOME));
        String problem = r.getHeaders().getFirst(DeploymentController.MIGRATION_PROBLEM);
        assertNotNull(problem);
        assertTrue(problem.startsWith("MIGRATION_AUDIT_FAILED: "), problem);
    }

    @Test
    void aProblemCodeFromTheServerIsKeptAndTheHeaderIsBounded() throws Exception { // D5
        String h = DeploymentController.problemHeader("batch_too_large", "x".repeat(500) + "\u0001é");
        assertTrue(h.startsWith("BATCH_TOO_LARGE: "), h);
        assertEquals(DeploymentController.MAX_PROBLEM_HEADER, h.length());
        assertTrue(h.chars().allMatch(ch -> ch >= ' ' && ch <= '~'), h);
        assertEquals("MIGRATION_FAILED: t", DeploymentController.problemHeader("a b\nc:" + "Z".repeat(80), "t"));
        assertNull(deploy("KEEP").getHeaders().getFirst(DeploymentController.MIGRATION_PROBLEM));
    }
}
