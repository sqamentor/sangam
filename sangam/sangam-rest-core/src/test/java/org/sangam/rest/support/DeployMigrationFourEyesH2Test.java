// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.sangam.core.layer.Dialect;
import org.sangam.engine.OperatonEngineAdapter;
import org.sangam.engine.SangamEngineFactory;
import org.sangam.engine.SangamEngineSettings;
import org.sangam.rest.adapter.operaton.OperatonOpsAdapter;
import org.sangam.rest.port.AuditPort;
import org.sangam.rest.port.OpsPort;
import org.sangam.rest.port.Page;
import org.sangam.rest.port.ProcessPort;
import org.sangam.rest.port.RequestContext;

/**
 * D3 and D4 (independent review of slice 2), on the real {@link OperatonOpsAdapter} (batch table, threshold and
 * second-person approval) over a real Operaton engine on H2. The four-eyes threshold counts the running cases of all
 * batches of one MIGRATE decision together: two versions with 2 cases each under a threshold of 3 are 4 cases, so
 * every batch waits for a second approver although each alone is under the threshold.
 */
class DeployMigrationFourEyesH2Test {

    static final RequestContext MAKER = new RequestContext("t1", "deployer", Set.of(), null, null, null, null, null, "OIDC");
    static final RequestContext SECOND = new RequestContext("t1", "approver", Set.of(), null, null, null, null, null, "OIDC");

    OperatonEngineAdapter adapter;
    ProcessEngine engine;
    Connection conn;
    OperatonOpsAdapter ops;
    DeployMigrationChoice glue;
    final List<String> auditTypes = new ArrayList<>();

    @BeforeEach
    void setUp() throws SQLException {
        SangamEngineSettings s = new SangamEngineSettings();
        s.setSystemAuditScope("system:platform");
        s.setAllowMultipleEnginesPerJvm(true);
        s.setEngineSchemaUpdate("true");
        s.setApplyEnvironment(false);
        s.setJobExecutorActivate(false);
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:dme" + UUID.randomUUID().toString().replace("-", "") + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        adapter = SangamEngineFactory.build(ds, s, "h2");
        engine = adapter.processEngine();
        conn = ds.getConnection();
        // the engine factory creates the Sangam tables (PORT_BATCH, PORT_BATCH_ITEM) with the engine schema
        AuditPort audit = (AuditPort) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {AuditPort.class},
                (p, m, a) -> {
                    if (!"record".equals(m.getName())) {
                        throw new UnsupportedOperationException(m.getName());
                    }
                    auditTypes.add((String) a[2]);
                    return "ev-" + auditTypes.size();
                });
        TxSupport tx = new TxSupport(ds, Dialect.POSTGRESQL) {
            @Override
            public <T> T inTxWithStatus(Function<TxStatus, T> work) {
                return work.apply(null);
            }

            @Override
            public <T> T inReadTx(org.sangam.core.api.ReadSupplier<T> work) {
                return work.read();
            }

            @Override
            public <T> T withReadConnection(org.sangam.core.api.ReadWork<T> work) {
                return work.read(connection());
            }

            @Override
            public <T> T inNewTx(Supplier<T> work) {
                return work.get();
            }

            @Override
            public <T> T inNewReadTx(org.sangam.core.api.ReadWork<T> work) {
                return work.read(connection());
            }

            @Override
            public Connection connection() {
                return conn;
            }

            @Override
            public void afterCommit(Runnable work) {
                work.run();
            }
        };
        RestProperties props = new RestProperties();
        props.setBatchFourEyesThreshold(3);
        ops = new OperatonOpsAdapter(engine.getRuntimeService(), engine.getManagementService(),
                engine.getHistoryService(), engine.getRepositoryService(), engine.getExternalTaskService(), tx, audit,
                props, () -> null);
        glue = new DeployMigrationChoice(processPort(), ops, audit);
    }

    @AfterEach
    void tearDown() throws SQLException {
        ops.close();
        conn.close();
        adapter.close();
    }

    ProcessPort.ProcessDefinition view(org.operaton.bpm.engine.repository.ProcessDefinition d) {
        long running = engine.getRuntimeService().createProcessInstanceQuery().processDefinitionId(d.getId()).count();
        return new ProcessPort.ProcessDefinition(d.getId(), d.getKey(), d.getName(), d.getVersion(), d.getDeploymentId(),
                d.getTenantId(), d.getVersionTag(), d.isSuspended(), d.getResourceName(), true, running, 0);
    }

    ProcessPort processPort() {
        return (ProcessPort) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ProcessPort.class},
                (p, m, a) -> switch (m.getName()) {
                    case "definition" -> view(engine.getRepositoryService().createProcessDefinitionQuery()
                            .processDefinitionId((String) a[1]).singleResult());
                    case "definitions" -> Page.slice(engine.getRepositoryService().createProcessDefinitionQuery()
                            .processDefinitionKey(((ProcessPort.DefinitionFilter) a[1]).key()).tenantIdIn("t1").list()
                            .stream().map(this::view).toList(), (Page.PageRequest) a[2], 10_000);
                    default -> throw new UnsupportedOperationException(m.getName());
                });
    }

    String deploy(String extra) {
        adapter.deploy("t1", "d-" + UUID.randomUUID(), Map.of("flow.bpmn",
                DeployMigrationChoiceH2Test.model(extra).getBytes(StandardCharsets.UTF_8)));
        return engine.getRepositoryService().createProcessDefinitionQuery().processDefinitionKey("flow").tenantIdIn("t1")
                .latestVersion().singleResult().getId();
    }

    void start(int n) {
        for (int i = 0; i < n; i++) {
            engine.getRuntimeService().createProcessInstanceByKey("flow").processDefinitionTenantId("t1").execute();
        }
    }

    @Test
    void theThresholdCountsAllBatchesOfOneDecisionAndEachWaitsForASecondApprover() {
        String v1 = deploy(null);
        start(2);
        String v2 = deploy("b");
        start(2);
        String v3 = deploy("c");
        assertTrue(!ops.fourEyesRequired(MAKER, "MIGRATE", 2), "each batch alone is under the threshold");

        DeployMigrationChoice.Decision d = glue.decide(MAKER, v3, DeployMigrationChoice.Choice.MIGRATE, "fix for all");
        assertEquals(DeployMigrationChoice.Outcome.STARTED, d.outcome());
        assertTrue(d.fourEyesRequired(), "4 cases in one decision are above the threshold of 3");
        assertEquals(2, d.batches().size());
        for (OpsPort.Batch b : d.batches()) {
            assertEquals("AWAITING_APPROVAL", b.state(), "batch " + b.id() + " must wait for a second approver");
            assertEquals(2, b.total());
        }
        assertEquals(2, engine.getRuntimeService().createProcessInstanceQuery().processDefinitionId(v1).count(),
                "nothing moves before the second approval");
        assertEquals(2, engine.getRuntimeService().createProcessInstanceQuery().processDefinitionId(v2).count());

        OpsPort.Batch approved = ops.controlBatch(SECOND, d.batches().get(0).id(),
                new OpsPort.BatchControlRequest("approve", "checked"));
        assertTrue(!"AWAITING_APPROVAL".equals(approved.state()), "a second person approves it: " + approved.state());
    }
}
