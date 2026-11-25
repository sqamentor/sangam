// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import org.sangam.ports.batch.ProductBatchService;
import org.sangam.ports.support.EngineTx;
import org.sangam.rest.adapter.operaton.OperatonOpsAdapter;
import org.sangam.rest.port.AuditPort;
import org.sangam.rest.port.OpsPort;
import org.sangam.rest.port.ProcessPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.support.RestProperties;
import org.sangam.rest.support.TxSupport;

/**
 * Second independent review of slice 2: the server's batch runner ({@link PortsOpsBridge} over
 * {@link ProductBatchService}) answers {@code fourEyesRequired} from the tenant's four-eyes policy, and a MIGRATE
 * batch started with four-eyes forced waits for a second person although it alone is under the threshold.
 */
class PortsOpsBridgeFourEyesH2Test {

    static final RequestContext CTX = new RequestContext("t1", "deployer", Set.of(), null, null, null, null, null, "OIDC");

    OperatonEngineAdapter adapter;
    ProcessEngine engine;
    Connection conn;
    OperatonOpsAdapter defaults;
    PortsOpsBridge bridge;
    final List<String> audited = new ArrayList<>();

    @BeforeEach
    void setUp() throws SQLException {
        SangamEngineSettings s = new SangamEngineSettings();
        s.setSystemAuditScope("system:platform");
        s.setAllowMultipleEnginesPerJvm(true);
        s.setEngineSchemaUpdate("true");
        s.setApplyEnvironment(false);
        s.setJobExecutorActivate(false);
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:pfe" + UUID.randomUUID().toString().replace("-", "") + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        adapter = SangamEngineFactory.build(ds, s, "h2");
        engine = adapter.processEngine();
        conn = ds.getConnection();
        AuditPort audit = (AuditPort) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {AuditPort.class},
                (p, m, a) -> {
                    if (!"record".equals(m.getName())) {
                        throw new UnsupportedOperationException(m.getName());
                    }
                    audited.add((String) a[2]);
                    return "ev-" + audited.size();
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
        defaults = new OperatonOpsAdapter(engine.getRuntimeService(), engine.getManagementService(),
                engine.getHistoryService(), engine.getRepositoryService(), engine.getExternalTaskService(), tx, audit,
                props, () -> null);
        ProductBatchService batches = new ProductBatchService(Dialect.POSTGRESQL, EngineTx.transactions(engine), 3,
                ProductBatchService.FourEyesPolicy.of(Set.of(), 3));
        ProcessPort none = (ProcessPort) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {ProcessPort.class}, (p, m, a) -> {
                    throw new UnsupportedOperationException(m.getName());
                });
        bridge = new PortsOpsBridge(batches, defaults, engine, none, audit, props);
    }

    @AfterEach
    void tearDown() throws SQLException {
        bridge.close();
        defaults.close();
        conn.close();
        adapter.close();
    }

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

    String deploy(String extra) {
        adapter.deploy("t1", "d-" + UUID.randomUUID(), Map.of("flow.bpmn", model(extra).getBytes(StandardCharsets.UTF_8)));
        return engine.getRepositoryService().createProcessDefinitionQuery().processDefinitionKey("flow").tenantIdIn("t1")
                .latestVersion().singleResult().getId();
    }

    String start() {
        return engine.getRuntimeService().createProcessInstanceByKey("flow").processDefinitionTenantId("t1").execute()
                .getId();
    }

    OpsPort.MigrationExecuteRequest migrate(String from, String to, String instance) {
        return new OpsPort.MigrationExecuteRequest(new OpsPort.MigrationPlanRequest(from, to, true, null, null, null),
                List.of(instance), null, false, false, "move them");
    }

    @Test
    void fourEyesRequiredFollowsTheTenantPolicy() {
        assertFalse(bridge.fourEyesRequired(CTX, "MIGRATE", 3), "at the threshold: one person is enough");
        assertTrue(bridge.fourEyesRequired(CTX, "MIGRATE", 4), "above the threshold: a second person approves");
        assertTrue(bridge.fourEyesRequired(CTX, "MIGRATE", Long.MAX_VALUE), "a huge count is not wrapped to a small one");
    }

    @Test
    void aForcedMigrateBatchWaitsForASecondPersonAlthoughItIsSmall() {
        String v1 = deploy(null);
        String i1 = start();
        String i2 = start();
        String v2 = deploy("b");

        OpsPort.Batch plain = bridge.executeMigration(CTX, migrate(v1, v2, i1), false);
        assertFalse(plain.fourEyesRequired(), "1 item, not forced: no second person");

        OpsPort.Batch forced = bridge.executeMigration(CTX, migrate(v1, v2, i2), true);
        assertTrue(forced.fourEyesRequired(), "forced: a second person approves even 1 item");
        assertEquals("AWAITING_APPROVAL", forced.state());
        assertEquals(1, forced.total());
        assertTrue(audited.contains("BATCH_CREATED"), String.valueOf(audited));
        assertEquals(1, engine.getRuntimeService().createProcessInstanceQuery().processDefinitionId(v1)
                .processInstanceId(i2).count(), "nothing moves before the second approval");
    }
}
