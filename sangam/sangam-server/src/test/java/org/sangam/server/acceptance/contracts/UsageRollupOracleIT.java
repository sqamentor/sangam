// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.acceptance.contracts;

import org.junit.jupiter.api.Test;
import org.sangam.ops.metrics.UsageMetrics;
import org.sangam.rest.modules.ops.OpsApi;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SD-684 (L-44): the daily usage roll-up runs on every lane. On Oracle the engine's TENANT_ID_ columns are NVARCHAR2, and
 * {@code COALESCE(TENANT_ID_,'-')} mixed it with a VARCHAR literal (ORA-12704 character set mismatch), so the
 * {@code usage-rollup} ops job failed every night there. Generic workflow operations only (SD-666): history counts per tenant.
 */
class UsageRollupOracleIT extends ContractSupport {

    @Autowired
    OpsApi ops;

    @Test
    void rollupCountsTodaysTenantTasks() {
        String tenant = key("tn-usage");
        String wf = key("usage-wf");
        deploy(tenant, "usage-wf.bpmn", Models.singleTask(wf, "review"));
        engine.startProcess(tenant, wf, key("usage-1"), Map.of());
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        int rows = ops.usage().rollup(today);
        List<UsageMetrics.Metric> mine = ops.usage().read(tenant, today, today);
        assertTrue(rows > 0, "rollup wrote no rows");
        assertTrue(mine.contains(new UsageMetrics.Metric(tenant, today.toString(), "process_instances", 1)), mine::toString);
        assertTrue(mine.contains(new UsageMetrics.Metric(tenant, today.toString(), "tasks", 1)), mine::toString);
    }
}
