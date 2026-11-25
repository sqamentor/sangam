// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.repository.ProcessDefinition;
import org.sangam.engine.OperatonEngineAdapter;
import org.sangam.engine.SangamEngineFactory;
import org.sangam.engine.SangamEngineSettings;
import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.AuditPort;
import org.sangam.rest.port.OpsPort;
import org.sangam.rest.port.Page;
import org.sangam.rest.port.ProcessPort;
import org.sangam.rest.port.RequestContext;

/**
 * Slice 2 item 4 (SD-581): after a new definition version is deployed, the impact lists running cases per older version
 * with a dry run of the migration plan; KEEP moves nothing, MIGRATE moves the running cases through the migration
 * execute port. Real Operaton engine on H2; the ports are thin proxies over that engine (the production adapters add
 * the batch table and its four-eyes approval around the same engine calls).
 */
class DeployMigrationChoiceH2Test {

    static final RequestContext CTX = new RequestContext("t1", "deployer", Set.of(), null, null, null, null, null, "OIDC");

    static String model(String extraTask) {
        return """
                <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                             xmlns:operaton="http://operaton.org/schema/1.0/bpmn" targetNamespace="t">
                  <process id="flow" isExecutable="true" operaton:historyTimeToLive="30">
                    <startEvent id="s"/><sequenceFlow id="f1" sourceRef="s" targetRef="a"/>
                    <userTask id="a"/><sequenceFlow id="f2" sourceRef="a" targetRef="%s"/>
                    %s<endEvent id="e"/>
                  </process>
                </definitions>""".formatted(extraTask == null ? "e" : extraTask,
                extraTask == null ? "" : "<userTask id=\"" + extraTask + "\"/><sequenceFlow id=\"f3\" sourceRef=\""
                        + extraTask + "\" targetRef=\"e\"/>");
    }

    record Audited(String chain, String type, Map<String, ?> payload) {
    }

    OperatonEngineAdapter adapter;
    ProcessEngine engine;
    final List<Audited> audited = new ArrayList<>();
    final List<String> executed = new ArrayList<>();
    final Set<String> invalidSources = new java.util.HashSet<>(); // dry run says invalid for these sources
    final Set<String> failingSources = new java.util.HashSet<>(); // batch start fails for these sources
    DeployMigrationChoice glue;

    @BeforeEach
    void setUp() {
        SangamEngineSettings s = new SangamEngineSettings();
        s.setSystemAuditScope("system:platform");
        s.setAllowMultipleEnginesPerJvm(true);
        s.setEngineSchemaUpdate("true");
        s.setApplyEnvironment(false);
        s.setJobExecutorActivate(false);
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:dmc" + UUID.randomUUID().toString().replace("-", "") + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        adapter = SangamEngineFactory.build(ds, s, "h2");
        engine = adapter.processEngine();
        glue = new DeployMigrationChoice(processPort(), opsPort(), auditPort());
    }

    @AfterEach
    void tearDown() {
        adapter.close();
    }

    ProcessPort.ProcessDefinition view(ProcessDefinition d) {
        long running = engine.getRuntimeService().createProcessInstanceQuery().processDefinitionId(d.getId()).count();
        return new ProcessPort.ProcessDefinition(d.getId(), d.getKey(), d.getName(), d.getVersion(), d.getDeploymentId(),
                d.getTenantId(), d.getVersionTag(), d.isSuspended(), d.getResourceName(), true, running, 0);
    }

    ProcessPort processPort() {
        return (ProcessPort) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ProcessPort.class},
                (p, m, a) -> switch (m.getName()) {
                    case "definition" -> view(engine.getRepositoryService().createProcessDefinitionQuery()
                            .processDefinitionId((String) a[1]).singleResult());
                    case "definitions" -> {
                        String key = ((ProcessPort.DefinitionFilter) a[1]).key();
                        List<ProcessPort.ProcessDefinition> all = engine.getRepositoryService()
                                .createProcessDefinitionQuery().processDefinitionKey(key).tenantIdIn("t1").list()
                                .stream().map(this::view).toList();
                        yield Page.slice(all, (Page.PageRequest) a[2], 10_000);
                    }
                    default -> throw new UnsupportedOperationException(m.getName());
                });
    }

    OpsPort opsPort() {
        return (OpsPort) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {OpsPort.class},
                (p, m, a) -> switch (m.getName()) {
                    case "planMigration" -> {
                        OpsPort.MigrationPlanRequest r = (OpsPort.MigrationPlanRequest) a[1];
                        long n = engine.getRuntimeService().createProcessInstanceQuery()
                                .processDefinitionId(r.sourceDefinitionId()).count();
                        if (invalidSources.contains(r.sourceDefinitionId())) {
                            yield new OpsPort.MigrationPlan(r.sourceDefinitionId(), r.targetDefinitionId(), List.of(),
                                    false, List.of("activity a has no counterpart"), n);
                        }
                        try {
                            engine.getRuntimeService().createMigrationPlan(r.sourceDefinitionId(), r.targetDefinitionId())
                                    .mapEqualActivities().build();
                            yield new OpsPort.MigrationPlan(r.sourceDefinitionId(), r.targetDefinitionId(), List.of(),
                                    true, List.of(), n);
                        } catch (RuntimeException e) {
                            yield new OpsPort.MigrationPlan(r.sourceDefinitionId(), r.targetDefinitionId(), List.of(),
                                    false, List.of(String.valueOf(e.getMessage())), n);
                        }
                    }
                    case "executeMigration" -> {
                        OpsPort.MigrationExecuteRequest r = (OpsPort.MigrationExecuteRequest) a[1];
                        if (failingSources.contains(r.plan().sourceDefinitionId())) {
                            throw ApiProblem.unprocessable("BATCH_TOO_LARGE", "planted start failure");
                        }
                        var plan = engine.getRuntimeService().createMigrationPlan(r.plan().sourceDefinitionId(),
                                r.plan().targetDefinitionId()).mapEqualActivities().build();
                        var q = engine.getRuntimeService().createProcessInstanceQuery()
                                .processDefinitionId(r.plan().sourceDefinitionId());
                        long n = q.count();
                        engine.getRuntimeService().newMigration(plan).processInstanceQuery(q).execute();
                        String id = UUID.randomUUID().toString();
                        executed.add(r.plan().sourceDefinitionId());
                        yield new OpsPort.Batch(id, "MIGRATE", "COMPLETED", n, n, 0, ((RequestContext) a[0]).principalId(),
                                null, r.reason(), Instant.now(), Instant.now(), null, Map.of(), false);
                    }
                    case "fourEyesRequired" -> false;
                    default -> throw new UnsupportedOperationException(m.getName());
                });
    }

    AuditPort auditPort() {
        return (AuditPort) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {AuditPort.class},
                (p, m, a) -> {
                    if (!"record".equals(m.getName())) {
                        throw new UnsupportedOperationException(m.getName());
                    }
                    @SuppressWarnings("unchecked")
                    Map<String, ?> payload = (Map<String, ?>) a[3];
                    audited.add(new Audited((String) a[1], (String) a[2], payload));
                    return "ev-" + audited.size();
                });
    }

    String deploy(String extra) {
        adapter.deploy("t1", "d-" + UUID.randomUUID(), Map.of("flow.bpmn", model(extra).getBytes(StandardCharsets.UTF_8)));
        return engine.getRepositoryService().createProcessDefinitionQuery().processDefinitionKey("flow").tenantIdIn("t1")
                .latestVersion().singleResult().getId();
    }

    void start(int n) {
        for (int i = 0; i < n; i++) {
            engine.getRuntimeService().createProcessInstanceByKey("flow").processDefinitionTenantId("t1").execute();
        }
    }

    long runningOn(String definitionId) {
        return engine.getRuntimeService().createProcessInstanceQuery().processDefinitionId(definitionId).count();
    }

    @Test
    void impactListsRunningCasesPerOlderVersionWithADryRun() {
        String v1 = deploy(null);
        start(2);
        String v2 = deploy("b");
        start(1);
        String v3 = deploy("c");
        DeployMigrationChoice.Impact i = glue.impact(CTX, v3);
        assertEquals(3, i.targetVersion());
        assertEquals(3, i.runningOnOlderVersions());
        assertEquals(List.of(v1, v2), i.olderVersions().stream().map(DeployMigrationChoice.VersionImpact::definitionId).toList());
        assertEquals(List.of(2L, 1L), i.olderVersions().stream().map(DeployMigrationChoice.VersionImpact::runningInstances).toList());
        assertTrue(i.olderVersions().stream().allMatch(v -> v.dryRun().valid() && v.dryRun().targetDefinitionId().equals(v3)));
        assertEquals(List.of(), executed, "the impact is a dry run only");
    }

    @Test
    void keepIsTheDefaultAndMovesNothing() {
        String v1 = deploy(null);
        start(2);
        String v2 = deploy("b");
        DeployMigrationChoice.Decision d = glue.decide(CTX, v2, DeployMigrationChoice.choice(null), "new rule from April");
        assertEquals(DeployMigrationChoice.Choice.KEEP, d.choice());
        assertEquals(List.of(), d.batches());
        assertEquals(2, runningOn(v1), "old cases stay on their version");
        start(1);
        assertEquals(1, runningOn(v2), "new cases start on the new version");
        assertEquals(1, audited.size());
        assertEquals(DeployMigrationChoice.EVENT, audited.get(0).type());
        assertEquals("KEEP", audited.get(0).payload().get("choice"));
        assertEquals("sec:t1", audited.get(0).chain());

        // a later "migrate now" is still possible
        DeployMigrationChoice.Decision later = glue.decide(CTX, v2, DeployMigrationChoice.Choice.MIGRATE, "migrate now");
        assertEquals(1, later.batches().size());
        assertEquals(0, runningOn(v1));
        assertEquals(3, runningOn(v2));
    }

    @Test
    void migrateMovesRunningCasesOfEveryOlderVersion() {
        String v1 = deploy(null);
        start(2);
        String v2 = deploy("b");
        start(1);
        String v3 = deploy("c");
        DeployMigrationChoice.Decision d = glue.decide(CTX, v3, DeployMigrationChoice.choice("migrate"), "fix applies to all");
        assertEquals(DeployMigrationChoice.Choice.MIGRATE, d.choice());
        assertEquals(2, d.batches().size());
        assertEquals(List.of(v1, v2), executed);
        assertEquals(0, runningOn(v1));
        assertEquals(0, runningOn(v2));
        assertEquals(3, runningOn(v3));
        assertEquals("MIGRATE", audited.get(0).payload().get("choice"));
        assertEquals(d.batches().stream().map(OpsPort.Batch::id).toList(), audited.get(0).payload().get("batchIds"));
    }

    @Test
    void refusals() {
        String v1 = deploy(null);
        assertEquals("REASON_REQUIRED", assertThrows(ApiProblem.class,
                () -> glue.decide(CTX, v1, DeployMigrationChoice.Choice.KEEP, " ")).code());
        assertEquals("VALIDATION_FAILED", assertThrows(ApiProblem.class, () -> DeployMigrationChoice.choice("later")).code());
        assertEquals(List.of(), audited);
    }

    @Test
    void anInvalidDryRunStartsNothingAndIsAudited() { // D3: MIGRATION_PLAN_INVALID
        String v1 = deploy(null);
        start(2);
        String v2 = deploy("b");
        start(1);
        String v3 = deploy("c");
        invalidSources.add(v2);
        ApiProblem e = assertThrows(ApiProblem.class,
                () -> glue.decide(CTX, v3, DeployMigrationChoice.Choice.MIGRATE, "fix applies to all"));
        assertEquals("MIGRATION_PLAN_INVALID", e.code());
        assertEquals(List.of(), executed, "no batch starts when any dry run is invalid");
        assertEquals(2, runningOn(v1));
        assertEquals(1, runningOn(v2));
        assertEquals(1, audited.size(), "the refusal is audited");
        assertEquals("REFUSED", audited.get(0).payload().get("outcome"));
    }

    @Test
    void aBatchThatFailsToStartIsReportedAsPartialAndAudited() { // D2
        String v1 = deploy(null);
        start(2);
        String v2 = deploy("b");
        start(1);
        String v3 = deploy("c");
        failingSources.add(v2);
        DeployMigrationChoice.Decision d = glue.decide(CTX, v3, DeployMigrationChoice.Choice.MIGRATE, "fix");
        assertEquals(DeployMigrationChoice.Outcome.PARTIAL, d.outcome());
        assertEquals(1, d.batches().size());
        assertEquals(1, d.failures().size());
        assertTrue(d.failures().get(0).startsWith(v2 + ": BATCH_TOO_LARGE"), d.failures().toString());
        assertEquals(0, runningOn(v1));
        assertEquals(1, runningOn(v2), "the failed version's cases did not move");
        assertEquals(1, audited.size());
        assertEquals("PARTIAL", audited.get(0).payload().get("outcome"));
        assertEquals(d.batches().stream().map(OpsPort.Batch::id).toList(), audited.get(0).payload().get("batchIds"));
        assertEquals(d.failures(), audited.get(0).payload().get("failures"));

        failingSources.add(v1);
        start(0);
        DeployMigrationChoice.Decision none = glue.decide(CTX, v3, DeployMigrationChoice.Choice.MIGRATE, "again");
        assertEquals(DeployMigrationChoice.Outcome.FAILED, none.outcome());
        assertEquals("FAILED", audited.get(1).payload().get("outcome"));
    }

    @Test
    void anAuditFailureAfterBatchesStartedKeepsTheirIdsAndReportsPartial() { // review 3, LOW-M
        String v1 = deploy(null);
        start(2);
        String v2 = deploy("b");
        AuditPort broken = (AuditPort) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {AuditPort.class},
                (p, m, a) -> {
                    throw new IllegalStateException("audit store down");
                });
        DeployMigrationChoice g = new DeployMigrationChoice(processPort(), opsPort(), broken);
        DeployMigrationChoice.Decision d = g.decide(CTX, v2, DeployMigrationChoice.Choice.MIGRATE, "fix");
        assertEquals(1, d.batches().size(), "the started batch is never dropped");
        assertEquals(List.of(v1), executed);
        assertEquals(0, runningOn(v1));
        assertTrue(d.auditFailed());
        assertEquals(DeployMigrationChoice.Outcome.PARTIAL, d.outcome());
        assertTrue(d.failures().stream().anyMatch(f -> f.startsWith(DeployMigrationChoice.AUDIT_FAILED)), d.failures().toString());

        // nothing started: the audit failure still propagates as before
        assertThrows(IllegalStateException.class, () -> g.decide(CTX, v2, DeployMigrationChoice.Choice.KEEP, "keep"));
    }
}
