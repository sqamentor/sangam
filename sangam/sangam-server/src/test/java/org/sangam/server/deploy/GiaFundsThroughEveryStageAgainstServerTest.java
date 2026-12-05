// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.deploy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.history.HistoricActivityInstance;
import org.operaton.bpm.engine.history.HistoricVariableInstance;
import org.operaton.bpm.engine.runtime.Incident;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Register L-2: GIA-0001 (Rs 25 lakh on head 2210-00-101-01-00-31) must not end at {@code bl_hold} of the bill once
 * the funds are distributed through every stage. On a server started from the demo fragment's settings in production
 * mode, with the packs of GOI.FIN deployed, seeded and funded exactly as the live sequence does (step 3a of
 * {@link DemoLoaderSequenceAgainstServerTest}: ALLOCATE at the first stage, then DISTRIBUTE through every stage to
 * DDO-1 at the consuming stage), the funds step of the shipped bill model is run with the values GIA-0001 brings to
 * it: {@code bl_funds} asks {@code ledger.available} (bound to the tenant's real ledger, no simulator in production
 * mode) with {@code ledgerId, headOfAccount, ddoCode}, and the gateway {@code bl_fundsGw} decides between
 * {@code bl_hold} ({@code fundsAvailable < amount}), the rejection (availability not confirmed) and
 * {@code bl_encumber}.
 * <p>
 * The instance is started at {@code bl_funds_clear}, the step before the funds query, because on this code the
 * whole journey cannot reach it yet: the sanction of the GIA case waits for seat CAA, which no persona holds, and
 * the bill stops earlier at the duplicate check (register E-26, lane SANDBOX-BILL). The variables are those of the
 * data set's case plus the three defaults {@code bl_defaults} gives a bill that does not carry them
 * ({@code ledgerId=BUDGET}, {@code ddoCode=DDO-1}; the GIA case names no DDO code).
 * <p>
 * The control shows the test can tell: the same step for a head on which nothing was distributed does not reach
 * {@code bl_encumber}.
 */
class GiaFundsThroughEveryStageAgainstServerTest {

    private static final String TENANT = "GOI.FIN";
    private static final Path DATA = Path.of("..", "deploy", "presentation", "data", "ifms-jaipur-fy2026-27.json").toAbsolutePath().normalize();
    private static final ObjectMapper JSON = new ObjectMapper();

    @TempDir
    Path dir;

    @AfterAll
    static void releaseRealm() {
        DemoComposeFragmentStartupTest.RealmIdp.release();
    }

    @Test
    void aGrantFundedThroughEveryStagePassesTheFundsCheckOfTheBill() throws Exception {
        DemoComposeFragmentStartupTest.Keys keys = new DemoComposeFragmentStartupTest.Keys(dir);
        Map<String, String> bootstrap = Map.of("SANGAM_KEYS_BOOTSTRAP", "true",
                "SANGAM_KEYS_FINGERPRINT_EXPORT", dir.resolve("key-fingerprints.txt").toString(),
                "SANGAM_KEYS_ATTESTATION", "", "SANGAM_KEYS_CUSTODIAN_PUBLIC_KEY", "");
        List<String> settings = new ArrayList<>(DemoLoaderSequenceAgainstServerTest.PACKS_AT_START);
        settings.add("--sangam.compliance.log-archive.root=" + dir.resolve("compliance-logs"));
        try (ConfigurableApplicationContext ctx = DemoComposeFragmentStartupTest.start(keys, bootstrap, settings, "h2", "oidc")) {
            DemoLoaderSequenceAgainstServerTest.sequence(ctx, "L-2: seed and funds", List.of("2c seed", "3a funds"));
            ProcessEngine engine = ctx.getBean(ProcessEngine.class);
            List<String> held = holdEverythingAfterTheFundsQuery(engine);

            JsonNode gia = caseOf("GIA-0001");
            Map<String, Object> funded = variables(gia);
            funded.putIfAbsent("ledgerId", "BUDGET");
            funded.putIfAbsent("ddoCode", "DDO-1");
            Outcome grant = fundsStep(engine, "LOADER-WALK/L-2/GIA-0001", funded);
            System.out.println("LOADER-WALK | L-2 | GIA-0001 head " + funded.get("headOfAccount") + " holder " + funded.get("ddoCode")
                    + " amount " + funded.get("amount") + " | " + grant);
            assertEquals("COMPLETED", grant.fundsStatus, "ledger.available answered: " + grant);
            assertFalse(grant.reached.contains("bl_hold"), "GIA-0001 is not held for budget: " + grant);
            assertEquals("bl_encumber", grant.decided, "GIA-0001 goes on to the encumbrance: " + grant);

            // control: the same amount on a head of the same ledger on which nothing was allocated or distributed
            Map<String, Object> unfunded = new LinkedHashMap<>(funded);
            unfunded.put("headOfAccount", "2210-00-101-01-00-99");
            Outcome control = fundsStep(engine, "LOADER-WALK/L-2/control", unfunded);
            System.out.println("LOADER-WALK | L-2 | control head " + unfunded.get("headOfAccount") + " holder " + unfunded.get("ddoCode")
                    + " amount " + unfunded.get("amount") + " | " + control);
            assertTrue(!"bl_encumber".equals(control.decided) && !"undecided".equals(control.decided),
                    "a head without funds does not pass the funds check: " + control);

            // for the record, not asserted: a contingent bill of the data set as it is (its own head and DDO code)
            Map<String, Object> bill = variables(caseOf("BILL-0001"));
            bill.putIfAbsent("ledgerId", "BUDGET");
            bill.putIfAbsent("ddoCode", "DDO-1");
            Outcome contingent = fundsStep(engine, "LOADER-WALK/L-2/BILL-0001", bill);
            System.out.println("LOADER-WALK | L-2 | INFO BILL-0001 head " + bill.get("headOfAccount") + " holder " + bill.get("ddoCode")
                    + " amount " + bill.get("amount") + " | " + contingent);
            release(engine, held);
        } finally {
            org.sangam.packs.sim.DemoSandbox.install(java.util.Set.of());
        }
    }

    /** {@code decided}: where the gateway sent the case (bl_hold, bl_rjFunds_code, bl_encumber), or "undecided". */
    private record Outcome(String fundsStatus, Object fundsAvailable, Object reasonCode, String decided, TreeSet<String> reached,
                           List<String> incidents) {
    }

    /**
     * Starts the shipped bill at the step before its funds query, waits until the gateway after the query has decided
     * (or the step failed), reads what happened from the engine and removes the instance again. The decision is where
     * the case stands after the gateway: {@code bl_encumber} is entered behind an asynchronous point, so the case
     * standing there (or a job that failed there: the instance did not run the bill's earlier steps, so the
     * encumbrance itself is not this test's subject and is not waited for) is the "funds available" branch.
     */
    private static Outcome fundsStep(ProcessEngine engine, String businessKey, Map<String, Object> variables) throws Exception {
        ProcessInstance pi = engine.getRuntimeService().createProcessInstanceByKey("sangam-ifms-bill")
                .processDefinitionTenantId(TENANT).businessKey(businessKey).setVariables(variables)
                .startBeforeActivity("bl_funds_clear").execute();
        TreeSet<String> reached = new TreeSet<>();
        List<String> incidents = new ArrayList<>();
        String decided = "undecided";
        long until = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < until) {
            reached.clear();
            for (HistoricActivityInstance a : engine.getHistoryService().createHistoricActivityInstanceQuery()
                    .processInstanceId(pi.getId()).list()) {
                reached.add(a.getActivityId());
            }
            incidents.clear();
            for (Incident i : engine.getRuntimeService().createIncidentQuery().processInstanceId(pi.getId()).list()) {
                incidents.add(i.getActivityId() + ": " + i.getIncidentMessage());
            }
            List<String> stands = engine.getRuntimeService().createProcessInstanceQuery().processInstanceId(pi.getId()).count() > 0
                    ? engine.getRuntimeService().getActiveActivityIds(pi.getId()) : List.of();
            if (reached.contains("bl_hold")) {
                decided = "bl_hold";
            } else if (reached.contains("bl_rjFunds_code")) {
                decided = "bl_rjFunds_code";
            } else if (reached.contains("bl_encumber") || stands.contains("bl_encumber")
                    || incidents.stream().anyMatch(i -> i.startsWith("bl_encumber:"))) {
                decided = "bl_encumber";
            }
            if (!"undecided".equals(decided) || !incidents.isEmpty()) {
                break;
            }
            Thread.sleep(500);
        }
        Outcome out = new Outcome(String.valueOf(variable(engine, pi.getId(), "fundsStatus")), variable(engine, pi.getId(), "fundsAvailable"),
                variable(engine, pi.getId(), "fundsReasonCode"), decided, new TreeSet<>(reached), List.copyOf(incidents));
        // nothing of the case runs any more: every job after the funds query was created suspended (see
        // holdEverythingAfterTheFundsQuery), so no executor thread writes to the case while it is removed
        if (engine.getRuntimeService().createProcessInstanceQuery().processInstanceId(pi.getId()).count() > 0) {
            engine.getRuntimeService().deleteProcessInstance(pi.getId(), "L-2 funds check of the test", true, true);
        }
        return out;
    }

    /**
     * Register W-24: the steps after the funds gateway are not this test's subject, but they are asynchronous jobs of
     * the shipped bill ({@code bl_encumber}, then {@code bl_rail} and on), and the server's job executor ran them, and
     * retried their failures, while the test removed the case: the delete then failed with ENGINE-03005 (the job's
     * transaction had updated the same execution). The test therefore holds, before it starts any case, every job
     * definition of the bill except the funds query's own: a job created under a suspended job definition is created
     * suspended and is never acquired, so each case stops at the first asynchronous point after the gateway and stands
     * there until the test removes it. Returns the held definitions, which {@link #release} activates again.
     */
    private static List<String> holdEverythingAfterTheFundsQuery(ProcessEngine engine) {
        String definition = engine.getRepositoryService().createProcessDefinitionQuery().processDefinitionKey("sangam-ifms-bill")
                .tenantIdIn(TENANT).latestVersion().singleResult().getId();
        List<String> held = new ArrayList<>();
        for (org.operaton.bpm.engine.management.JobDefinition d : engine.getManagementService().createJobDefinitionQuery()
                .processDefinitionId(definition).active().list()) {
            if (!"bl_funds".equals(d.getActivityId())) {
                engine.getManagementService().suspendJobDefinitionById(d.getId(), true);
                held.add(d.getId());
            }
        }
        assertFalse(held.isEmpty(), "the bill has asynchronous steps after the funds query to hold");
        return held;
    }

    private static void release(ProcessEngine engine, List<String> held) {
        for (String d : held) {
            engine.getManagementService().activateJobDefinitionById(d, true);
        }
    }

    private static Object variable(ProcessEngine engine, String instance, String name) {
        HistoricVariableInstance v = engine.getHistoryService().createHistoricVariableInstanceQuery()
                .processInstanceId(instance).variableName(name).singleResult();
        return v == null ? null : v.getValue();
    }

    private static JsonNode caseOf(String id) throws Exception {
        for (JsonNode c : JSON.readTree(DATA.toFile()).path("cases")) {
            if (id.equals(c.path("id").asText())) {
                return c;
            }
        }
        throw new AssertionError("no case " + id + " in the data set");
    }

    private static Map<String, Object> variables(JsonNode c) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> e : c.path("variables").properties()) {
            JsonNode v = e.getValue();
            out.put(e.getKey(), v.isIntegralNumber() ? (Object) v.longValue() : v.isBoolean() ? (Object) v.booleanValue() : v.asText());
        }
        return out;
    }
}
