// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.operaton.bpm.engine.task.Task;
import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.sim.InMemoryLedgerStore;
import org.sangam.packs.sim.LoggingAuditSink;
import org.sangam.packs.sim.SimulatorConnectorGateway;
import org.sangam.packs.spi.PackDeployer;
import org.sangam.packs.spi.PackRegistry;

/**
 * IFMS fit (owner decision 403, audit IFMS-FIT-AUDIT G9 / G12 / G14 and IFT-1..IFT-4), on H2 with the shipped packs
 * (PackDeployer over PackRegistry, the simulator connectors, the in-memory ledger and the pack audit sink): every case
 * starts from its process key, every task is answered from its form ({@link FormAnswers}) unless the scenario steers
 * it, and the outcome is checked as the case state, the external operations called and the pack audit trail.
 * <ul>
 *   <li>return and rework: budget distribution returned by the approver and reworked at scrutiny, clarification
 *       sought and answered (a new case version), a GPF return reworked at the preparer (IFT-4);</li>
 *   <li>cancellation of a case in flight (authorised cancellation, no ledger effect);</li>
 *   <li>year end: the earned-leave carry-forward cap, the year-end lapse, the year-end and monthly accounts
 *       (IFT-1 / IFT-2 / IFT-3: the approval is bound, the rendition runs, the case closes).</li>
 * </ul>
 */
class IfmsPackScenariosTest {

    static ProcessEngine engine;
    static PackDriver driver;
    static int seq;
    InMemoryLedgerStore ledger;

    @BeforeAll
    static void setUp() {
        PackRuntime.reset();
        StandaloneInMemProcessEngineConfiguration cfg = new StandaloneInMemProcessEngineConfiguration();
        cfg.setJdbcUrl("jdbc:h2:mem:sangam-ifms-scenarios;DB_CLOSE_DELAY=-1");
        cfg.setDatabaseSchemaUpdate("create-drop");
        cfg.setJobExecutorActivate(false);
        cfg.setHistory("full");
        PackTestEngines.configure(cfg); // decisions 138 and FEEL (sangam-feel): as SangamProcessEnginePlugin does
        engine = cfg.buildProcessEngine();
        new PackDeployer(engine, PackRegistry.discover()).deployAll(PackTestTenant.ID);
        driver = new PackDriver(engine).withWorkers();
    }

    @AfterAll
    static void tearDown() {
        engine.close();
        // R8-heap2: a test class stays loaded for the whole run; its statics must not keep a closed engine
        engine = null;
        driver = null;
    }

    /** Each scenario is its own given: no simulator, ledger or audit state from another one. */
    @BeforeEach
    void freshPorts() {
        driver.resetClock();
        ledger = new InMemoryLedgerStore();
        PackRuntime.install(PackRuntime.ports().withGateway(new SimulatorConnectorGateway())
                .withAudit(new LoggingAuditSink()).withLedgers(ledger)
                .withBatches(new org.sangam.packs.sim.InMemoryBatchLedger()).withClock(PackDriver.clock()));
    }

    // ------------------------------------------------------------------ driver

    /** Scenario answers: task key -> occurrence (1-based) -> variables over the form's own answer. */
    static final class Script {
        final Map<String, Map<Integer, Map<String, Object>>> steer = new HashMap<>();
        final Map<String, Integer> seen = new HashMap<>();
        String stopAt;
        int stopAtOccurrence;

        Script at(String task, int n, Object... kv) {
            Map<String, Object> m = new HashMap<>();
            for (int i = 0; i + 1 < kv.length; i += 2) {
                m.put(kv[i].toString(), kv[i + 1]);
            }
            steer.computeIfAbsent(task, k -> new HashMap<>()).put(n, m);
            return this;
        }

        /** Stop (leave the task open) when task {@code task} opens for the n-th time. */
        Script stopAt(String task, int n) {
            stopAt = task;
            stopAtOccurrence = n;
            return this;
        }
    }

    static String start(String key, String prefix, Map<String, Object> extra) {
        String bk = "IFMS/" + prefix + "/" + (++seq);
        Map<String, Object> v = AllPacksSmokeTest.bag();
        v.putAll(extra);
        engine.getRuntimeService().createProcessInstanceByKey(key).businessKey(bk).setVariables(PackStartOffice.apply(key, v))
                .processDefinitionTenantId(PackTestTenant.ID).execute();
        return bk;
    }

    static List<String> run(String bk, Script s) {
        FormAnswers base = new FormAnswers(engine);
        return driver.run(bk, (Task t) -> {
            String tk = t.getTaskDefinitionKey();
            int n = s.seen.getOrDefault(tk, 0) + 1;
            if (tk.equals(s.stopAt) && n == s.stopAtOccurrence) {
                return null;
            }
            s.seen.put(tk, n);
            PackDriver.Answer a = base.answer(t);
            a.vars().putAll(s.steer.getOrDefault(tk, Map.of()).getOrDefault(n, Map.of()));
            return a;
        }, 150);
    }

    static Set<String> audit(String bk) {
        Set<String> types = new LinkedHashSet<>();
        ((LoggingAuditSink) PackRuntime.audit()).timeline(bk).forEach(e -> types.add(e.type()));
        return types;
    }

    static List<String> calls(String bk) {
        List<String> out = new ArrayList<>();
        ((SimulatorConnectorGateway) PackRuntime.gateway()).journal().stream()
                .filter(r -> bk.equals(r.businessKey())).forEach(r -> out.add(r.connector() + "." + r.operation()));
        return out;
    }

    static long count(List<String> calls, String prefix) {
        return calls.stream().filter(c -> c.startsWith(prefix)).count();
    }

    static List<String> open(String bk) {
        return engine.getTaskService().createTaskQuery().processInstanceBusinessKeyLike(bk + "%").list().stream()
                .map(Task::getTaskDefinitionKey).toList();
    }

    static void correlate(String bk, String message, Map<String, Object> vars) {
        var sub = engine.getRuntimeService().createEventSubscriptionQuery().eventType("message").eventName(message).list()
                .stream().filter(x -> x.getProcessInstanceId() != null && engine.getRuntimeService()
                        .createProcessInstanceQuery().processInstanceId(x.getProcessInstanceId())
                        .processInstanceBusinessKey(bk).count() > 0).findFirst()
                .orElseThrow(() -> new AssertionError(bk + " does not wait for " + message));
        engine.getRuntimeService().createMessageCorrelation(message).processInstanceId(sub.getProcessInstanceId())
                .setVariables(vars).correlate();
    }

    static String report(String bk, List<String> done) {
        return bk + ": done " + done + ", open " + open(bk) + ", state " + driver.var(bk, "caseState") + ", audit "
                + audit(bk) + ", calls " + calls(bk);
    }

    static void noIncidents(String bk) {
        Set<String> mine = new java.util.HashSet<>();
        engine.getHistoryService().createHistoricProcessInstanceQuery().processInstanceBusinessKeyLike(bk + "%").list()
                .forEach(p -> mine.add(p.getId()));
        assertEquals(List.of(), engine.getRuntimeService().createIncidentQuery().list().stream()
                .filter(i -> mine.contains(i.getProcessInstanceId()))
                .map(i -> i.getActivityId() + ": " + i.getIncidentMessage()).toList(), bk + ": incidents");
    }

    static void closed(String bk, List<String> done) {
        String r = report(bk, done);
        assertTrue(driver.ended(bk), r + ": ended");
        assertEquals("CLOSED", String.valueOf(driver.var(bk, "caseState")), r);
        assertTrue(audit(bk).contains("CASE_CLOSED"), r + ": CASE_CLOSED audited");
        noIncidents(bk);
    }

    /** The order of {@code expected} is found in {@code done}, other tasks may come between. */
    static void inOrder(List<String> done, List<String> expected, String r) {
        int at = 0;
        for (String t : expected) {
            int i = done.subList(at, done.size()).indexOf(t);
            assertTrue(i >= 0, r + ": " + t + " not completed in order " + expected);
            at += i + 1;
        }
    }

    // ------------------------------------------------------------------ G9 return and rework

    /** Budget distribution: the PAO returns the order; it goes back to scrutiny, is approved and posted once. */
    @Test
    void budgetDistributionReturnedByTheApproverIsReworkedAndPostedOnce() {
        String bk = start("sangam-ifms-budget-allocation", "BA-RET", Map.of());
        List<String> done = run(bk, new Script().at("sn_sanction", 1, "sanctionDecision", "return",
                "returnReason", "Head of account to be corrected"));
        String r = report(bk, done);
        inOrder(done, List.of("sc_scrutiny", "sn_sanction", "sc_scrutiny", "sn_sanction"), r);
        closed(bk, done);
        assertEquals(1, count(calls(bk), "ledger.distribute."), r + ": the limit is posted exactly once");
    }

    /** Scrutiny seeks a clarification; the answer makes a new case version and scrutiny accepts it. */
    @Test
    void budgetDistributionClarificationIsAnsweredAsANewVersion() {
        String bk = start("sangam-ifms-budget-allocation", "BA-CLR", Map.of());
        List<String> done = new ArrayList<>(run(bk, new Script().at("sc_scrutiny", 1, "scrutinyDecision", "clarify")));
        assertEquals("CLARIFICATION_SOUGHT", String.valueOf(driver.var(bk, "caseState")), report(bk, done));
        assertEquals(0, count(calls(bk), "ledger.distribute."), report(bk, done) + ": nothing posted while waiting");
        correlate(bk, "sangam.clarificationReceived", Map.of("remarks", "Order number corrected"));
        done.addAll(run(bk, new Script()));
        String r = report(bk, done);
        inOrder(done, List.of("sc_scrutiny", "sc_scrutiny", "sn_sanction"), r);
        assertEquals("2", String.valueOf(driver.var(bk, "caseVersion")), r + ": new case version");
        closed(bk, done);
        assertEquals(1, count(calls(bk), "ledger.distribute."), r);
    }

    static Map<String, Object> gpf() {
        return Map.of("gpfAccount", "GPF-123", "gpfPurpose", "ADVANCE", "amount", 5_000_000L,
                "gpfBalance", 40_000_000L, "qualifyingService", new BigDecimal("12.0"), "employeeId", "E-1001");
    }

    /**
     * IFT-4 (IFMS answer: Odisha FD 19582 of 11-07-2023 p.15): a GPF return is not a rejection. It goes to the
     * preparer (DDO-1) for rework with its reason, the resubmission is a new version and is sanctioned again; a later
     * rejection is terminal.
     */
    @Test
    void gpfReturnGoesToReworkAtThePreparerAndRejectionStaysTerminal() {
        String bk = start("sangam-ifms-gpf", "GPF-RET", gpf());
        List<String> done = run(bk, new Script()
                .at("sn_sanction", 1, "sanctionDecision", "return", "returnReason", "Attach the purpose document")
                .at("sn_sanction", 2, "sanctionDecision", "reject", "rejectionReasonCodes", "GPF_NOT_ELIGIBLE")
                .at("gp_rework", 1, "reworkDecision", "resubmit", "remarks", "Document attached"));
        String r = report(bk, done);
        inOrder(done, List.of("sn_sanction", "gp_rework", "sn_sanction"), r);
        assertEquals("2", String.valueOf(driver.var(bk, "caseVersion")), r + ": resubmission is a new version");
        assertEquals("DDO-1", String.valueOf(driver.var(bk, "gpfReturnSeat")), r + ": the Head of Office returns to the Operator");
        assertTrue(driver.ended(bk), r);
        assertEquals("REJECTED", String.valueOf(driver.var(bk, "caseState")), r + ": rejection is terminal");
        assertEquals(0, count(calls(bk), "ledger."), r + ": nothing encumbered or paid");
        noIncidents(bk);
    }

    static String returnTarget(String level) {
        Map<String, Object> v = new HashMap<>();
        v.put("competentRole", level);
        return String.valueOf(engine.getDecisionService().evaluateDecisionTableByKey("ifms-gpf-return-target")
                .decisionDefinitionTenantId(PackTestTenant.ID).variables(v).evaluate().getSingleResult()
                .<Object>getEntry("gpfReturnSeat"));
    }

    /** IFT-4 follow-up: the return target by returning level (Odisha FD 19582 p.15; the fallback is inferred). */
    @Test
    void gpfReturnTargetFollowsTheReturningLevel() {
        assertEquals("DDO-1", returnTarget("HOO"), "Head of Office returns to the Operator");
        assertEquals("HOO-1", returnTarget("AG"), "the A.G. returns to the HoO approver (unused in 0.1.0)");
        assertEquals("DDO-1", returnTarget("FA"), "any other internal level returns to the Operator (inferred)");
    }

    /** A return without a reason is not taken: the sanctioning authority is asked again. */
    @Test
    void gpfReturnWithoutAReasonGoesBackToTheAuthority() {
        String bk = start("sangam-ifms-gpf", "GPF-NORSN", gpf());
        List<String> done = run(bk, new Script().at("sn_sanction", 1, "sanctionDecision", "return")
                .stopAt("sn_sanction", 2));
        String r = report(bk, done);
        assertFalse(done.contains("gp_rework"), r + ": no rework without a reason");
        assertEquals(List.of("sn_sanction"), open(bk), r + ": the authority is asked again");
        assertFalse("REJECTED".equals(String.valueOf(driver.var(bk, "caseState"))), r);
    }

    // ------------------------------------------------------------------ G14 cancellation

    /** An authorised cancellation of a distribution waiting for approval ends it CANCELLED with nothing posted. */
    @Test
    void budgetDistributionCancelledInFlightPostsNothing() {
        String bk = start("sangam-ifms-budget-allocation", "BA-CAN", Map.of());
        List<String> done = run(bk, new Script().stopAt("sn_sanction", 1));
        assertEquals(List.of("sn_sanction"), open(bk), report(bk, done));
        correlate(bk, "sangam.cancelCase", Map.of("cancelReason", "Order withdrawn by the Ministry"));
        done = new ArrayList<>(done);
        done.addAll(run(bk, new Script()));
        String r = report(bk, done);
        assertTrue(driver.ended(bk), r);
        assertEquals("CANCELLED", String.valueOf(driver.var(bk, "caseState")), r);
        assertEquals(0, count(calls(bk), "ledger.distribute."), r + ": nothing posted");
        assertEquals(List.of(), open(bk), r);
        noIncidents(bk);
    }

    /** Withdrawal by the applicant of a GPF application waiting for sanction. */
    @Test
    void gpfWithdrawnByTheApplicantBeforeSanction() {
        String bk = start("sangam-ifms-gpf", "GPF-WD", gpf());
        List<String> done = run(bk, new Script().stopAt("sn_sanction", 1));
        correlate(bk, "sangam.withdrawCase", Map.of("cancelReason", "No longer needed"));
        done = new ArrayList<>(done);
        done.addAll(run(bk, new Script()));
        String r = report(bk, done);
        assertTrue(driver.ended(bk), r);
        assertEquals("WITHDRAWN", String.valueOf(driver.var(bk, "caseState")), r);
        assertEquals(0, count(calls(bk), "ledger."), r);
        noIncidents(bk);
    }

    // ------------------------------------------------------------------ G12 year end

    /** Earned leave carries forward up to the 300-day cap (leave-yearend DMN); the credit run closes (IFT-3). */
    @Test
    void earnedLeaveCarriesForwardUpToTheCap() {
        Map<String, BigDecimal> want = Map.of("E-0", new BigDecimal("30"), "E-285", new BigDecimal("300"),
                "E-300", new BigDecimal("300"));
        Map<String, BigDecimal> before = Map.of("E-0", BigDecimal.ZERO, "E-285", new BigDecimal("285"),
                "E-300", new BigDecimal("300"));
        for (var e : before.entrySet()) {
            ledger.open(PackTestTenant.ID, "leave", e.getKey() + ":EL", "DAYS", e.getValue());
            String bk = start("sangam-leave-credit", "LC-" + e.getKey(), Map.of("key", e.getKey()));
            List<String> done = run(bk, new Script());
            String r = report(bk, done);
            assertEquals(0, want.get(e.getKey()).compareTo(ledger.balance(PackTestTenant.ID, "leave", e.getKey() + ":EL")),
                    r + ": balance after the credit " + ledger.balance(PackTestTenant.ID, "leave", e.getKey() + ":EL"));
            assertTrue(driver.ended(bk), r);
            assertEquals("CLOSED", String.valueOf(driver.var(bk, "caseState")), r + ": IFT-3");
            noIncidents(bk);
        }
    }

    /** The year-end lapse closes the period in the ledger, issues the lapse statement and closes (IFT-3). */
    @Test
    void yearEndLapseClosesThePeriodAndTheCase() {
        String bk = start("sangam-ifms-year-end-lapse", "YL", Map.of());
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        assertEquals(1, count(calls(bk), "ledger.closePeriod."), r);
        assertTrue(audit(bk).contains("DOCUMENT_ISSUED"), r + ": lapse statement");
        assertTrue(driver.ended(bk), r);
        assertEquals("CLOSED", String.valueOf(driver.var(bk, "caseState")), r + ": IFT-3");
        noIncidents(bk);
    }

    /** IFT-1 / IFT-2: the CAA's signature is the bound approval, the annual accounts are rendered, the case closes. */
    @Test
    void yearEndClosingRendersTheSignedAccountsAndCloses() {
        String bk = start("sangam-ifms-year-end-closing", "YC", Map.of("fiscalYear", "2025-26"));
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        inOrder(done, List.of("yc_compile", "yc_sign"), r);
        assertFalse(audit(bk).contains("APPROVAL_INVALIDATED"), r + ": IFT-1");
        assertEquals(1, count(calls(bk), "accounts.render."), r + ": IFT-1 the accounts are rendered");
        closed(bk, done);
    }

    /** IFT-1 / IFT-2: the Pr.AO's approval is bound, the monthly account is rendered, the case closes. */
    @Test
    void monthlyAccountsAreRenderedAfterTheApprovalAndClose() {
        String bk = start("sangam-ifms-monthly-accounts", "MA", Map.of());
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        inOrder(done, List.of("ma_compile", "ma_consolidate"), r);
        assertFalse(audit(bk).contains("APPROVAL_INVALIDATED"), r + ": IFT-1");
        assertEquals(1, count(calls(bk), "accounts.render."), r + ": IFT-1 the account is rendered");
        closed(bk, done);
    }

    /** IFT-1: the FA's concurrence is bound, the ATN is submitted, the audit decision settles the para. */
    @Test
    void auditParaAtnIsSubmittedAndTheParaSettled() {
        String bk = start("sangam-ifms-audit-para", "AP", Map.of("paraNo", "PARA-7"));
        List<String> done = new ArrayList<>(run(bk, new Script()));
        String r = report(bk, done);
        assertFalse(audit(bk).contains("APPROVAL_INVALIDATED"), r + ": IFT-1");
        assertEquals(1, count(calls(bk), "audit.apms."), r + ": IFT-1 the ATN is submitted");
        correlate(bk, "sangam.ifms.paraDecision", Map.of());
        done.addAll(run(bk, new Script().at("ap_close", 1, "paraDecision", "settlePara")));
        r = report(bk, done);
        assertTrue(done.contains("ap_close"), r);
        assertTrue(driver.ended(bk), r);
        noIncidents(bk);
    }

    // ------------------------------------------------------------------ uncovered packs: happy paths

    @Test
    void surrenderOfSavingsIsWithdrawnUpTheStagesAndCloses() {
        String bk = start("sangam-ifms-surrender", "SU", Map.of("surrenderAmount", 100_000L));
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        inOrder(done, List.of("su_fa", "sn_sanction"), r);
        assertEquals(1, count(calls(bk), "ledger.withdraw."), r);
        closed(bk, done);
    }

    @Test
    void schemeAppraisalIsApprovedByTheLadderAuthorityAndCloses() {
        String bk = start("sangam-ifms-scheme-appraisal", "SA", Map.of("schemeName", "Rural roads",
                "totalOutlay", 100_000L));
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        inOrder(done, List.of("sa_comments", "sn_sanction"), r);
        assertTrue(audit(bk).contains("APPROVAL_RECORDED"), r);
        closed(bk, done);
    }

    // ------------------------------------------------------------------ bills and the remaining IFMS packs

    /**
     * The answers of the government systems a bill consults, as the simulator's directives (one per connector,
     * SimulatorConnectorGateway): bill type and head valid with a one-signature chain, no duplicate, one payee, funds.
     */
    static Map<String, Object> systemsAnswer() {
        Map<String, Object> v = new HashMap<>();
        v.put("sim_config_documentType", "valid=true;signatures=1");
        v.put("sim_config_classification", "valid=true");
        v.put("sim_ifms_duplicateBill", "duplicate=false");
        v.put("sim_registry_party", "multiple=false");
        v.put("sim_ledger_available", "available=100000000");
        return v;
    }

    static Map<String, Object> bill() {
        Map<String, Object> v = systemsAnswer();
        v.put("billType", "CONTINGENT");
        v.put("headOfAccount", "2054-00-001-01-00-13");
        v.put("amount", 1_500_000L);
        v.put("payee", "A Supplier");
        v.put("payeeAccount", "XXXX2002");
        v.put("ifsc", "SBIN0000001");
        v.put("ddoCode", "DDO-1");
        return v;
    }

    @Test
    void contingentBillIsEncumberedPassedPaidAndClosed() {
        String bk = start("sangam-ifms-bill", "BL", bill());
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        List<String> c = calls(bk);
        assertEquals(1, count(c, "ledger.encumber."), r);
        assertEquals(1, count(c, "ledger.consume."), r + ": paid once");
        closed(bk, done);
    }

    /** G9 on the bill: the PAO returns it, the encumbrance is released, the DDO corrects and resubmits, it is paid once. */
    @Test
    void billReturnedByThePaoIsRevisedResubmittedAndPaidOnce() {
        String bk = start("sangam-ifms-bill", "BL-RET", bill());
        List<String> done = run(bk, new Script().at("pc_pao", 1, "paoDecision", "returnBill", "remarks", "Sanction copy missing")
                .at("bl_revise", 1, "reviseDecision", "resubmit", "remarks", "Sanction copy attached"));
        String r = report(bk, done);
        inOrder(done, List.of("pc_pao", "bl_revise", "pc_pao"), r);
        List<String> c = calls(bk);
        assertEquals(2, count(c, "ledger.encumber."), r + ": encumbered for each version");
        assertEquals(1, count(c, "ledger.release."), r + ": the returned version's encumbrance is released");
        assertEquals(1, count(c, "ledger.consume."), r + ": paid once");
        closed(bk, done);
    }

    /**
     * EV-M-1521 (owner decision; FMEA PAO-1): a PAO decision that binds no approval is refused, never passed. "pass"
     * (the old default) and an unknown value end the chain REFUSED; the bill goes to the DDO's revision, the payment
     * step never runs, and nothing loops back through the chain. The DDO withdraws: nothing is consumed.
     */
    @Test
    void paoDecisionThatBindsNoApprovalIsRefusedAndNeverPaid() {
        for (String decision : List.of("pass", "approve-anything")) {
            String bk = start("sangam-ifms-bill", "BL-NB", bill());
            List<String> done = run(bk, new Script().at("pc_pao", 1, "paoDecision", decision)
                    .at("bl_revise", 1, "reviseDecision", "withdraw", "remarks", "Withdrawn"));
            String r = decision + ": " + report(bk, done);
            assertEquals(1, count(done, "pc_pao"), r + ": the chain ran once, no invalidated-payment loop");
            assertTrue(done.contains("bl_revise"), r + ": the refused bill goes back to the DDO");
            assertEquals("REFUSED", String.valueOf(driver.var(bk, "paoOutcome")), r);
            assertEquals("PAO_DECISION_NOT_BOUND", String.valueOf(driver.var(bk, "paoRefusal")), r);
            assertEquals(0, count(calls(bk), "ledger.consume."), r + ": nothing paid");
            assertFalse(audit(bk).contains("APPROVAL_RECORDED"), r + ": no approval bound");
        }
    }

    /**
     * IFT-6: a pack sub-process of the same case (bill -> PAO chain) must not re-create the case. After the resubmitted
     * bill went through the chain twice, the bill keeps its own caseVersion, packId and packVersion, the case is created
     * once, and every audit row carries the bill's package.
     */
    @Test
    void billKeepsItsOwnCaseIdentityAcrossThePaoChain() {
        String bk = start("sangam-ifms-bill", "BL-IDN", bill());
        List<String> done = run(bk, new Script().at("pc_pao", 1, "paoDecision", "returnBill", "remarks", "Sanction copy missing")
                .at("bl_revise", 1, "reviseDecision", "resubmit", "remarks", "Sanction copy attached"));
        String r = report(bk, done);
        List<org.sangam.packs.port.PackAuditEvent> tl = ((LoggingAuditSink) PackRuntime.audit()).timeline(bk);
        List<org.sangam.packs.port.PackAuditEvent> created = tl.stream().filter(e -> "CASE_CREATED".equals(e.type())).toList();
        assertEquals(1, created.size(), r + ": the case is created once, not again by the PAO chain " + created);
        String pv = created.get(0).packageVersion();
        assertTrue(pv != null && pv.startsWith("gov.ifms.bill@"), r + ": created by the bill, was " + pv);
        assertEquals(pv, String.valueOf(driver.var(bk, "packVersion")), r + ": packVersion after the chain");
        assertEquals(pv.substring(0, pv.indexOf('@')), String.valueOf(driver.var(bk, "packId")), r + ": packId after the chain");
        assertEquals("2", String.valueOf(driver.var(bk, "caseVersion")), r + ": the resubmitted version survives the chain");
        List<String> foreign = tl.stream().filter(e -> e.packageVersion() != null && !pv.equals(e.packageVersion()))
                .map(e -> e.type() + "@" + e.packageVersion()).toList();
        assertTrue(foreign.isEmpty(), r + ": audit rows of this case carry another package " + foreign);
        closed(bk, done);
    }

    /** G14 on the bill: cancelled at the PAO after encumbrance; the encumbrance is released and nothing is paid. */
    @Test
    void billCancelledAtThePaoReleasesItsEncumbranceAndPaysNothing() {
        String bk = start("sangam-ifms-bill", "BL-CAN", bill());
        List<String> done = new ArrayList<>(run(bk, new Script().stopAt("pc_pao", 1)));
        assertEquals(1, count(calls(bk), "ledger.encumber."), report(bk, done));
        correlate(bk, "sangam.cancelCase", Map.of("cancelReason", "Supply order cancelled"));
        done.addAll(run(bk, new Script()));
        String r = report(bk, done);
        assertTrue(driver.ended(bk), r);
        assertEquals("CANCELLED", String.valueOf(driver.var(bk, "caseState")), r);
        assertEquals(1, count(calls(bk), "ledger.release"), r + ": encumbrance released");
        assertEquals(0, count(calls(bk), "ledger.consume."), r + ": nothing paid");
        noIncidents(bk);
    }

    // ------------------------------------------------------------------ SD-637: IFMS owns the budget

    static final String RESERVED = "outcome=RESERVED;reservationId=RSV-SIM-1";

    /** A bill of a tenant whose profile says IFMS owns the budget (budget.owner), with the reservation's answer. */
    static Map<String, Object> ifmsBill(String profile, String reservation) {
        Map<String, Object> v = bill();
        v.put("sim_config_profile", "budget.owner=IFMS;budget.financialYear=2026-27" + profile);
        v.put("sim_ifms_budgetReservation", reservation);
        return v;
    }

    static Script forwarded() {
        return new Script().at("bl_ddoForward", 1, "ddoForwardDecision", "forward", "remarks", "Forwarded to the treasury");
    }

    static String pid(String bk) {
        return engine.getRuntimeService().createProcessInstanceQuery().processInstanceBusinessKey(bk).singleResult().getId();
    }

    /** SD-637: the DDO approver forwards, IFMS reserves on that seat's behalf, the Sangam ledger is never used. */
    @Test
    void ifmsOwnedBillIsForwardedReservedOnBehalfOfTheDdoAndNeverTouchesTheSangamLedger() {
        String bk = start("sangam-ifms-bill", "BL-IFMS", ifmsBill("", RESERVED));
        List<String> done = run(bk, forwarded());
        String r = report(bk, done);
        inOrder(done, List.of("bl_ddoForward", "pc_pao"), r);
        List<String> c = calls(bk);
        assertEquals(1, count(c, "ifms.budgetReservation.reserve"), r + ": reserved once");
        for (String op : List.of("pass", "actual", "release")) {
            assertEquals(0, count(c, "ifms.budgetReservation." + op), r + ": " + op + " stays off (switch unset)");
        }
        for (String l : List.of("ledger.available", "ledger.encumber", "ledger.consume", "ledger.release")) {
            assertEquals(0, count(c, l), r + ": no Sangam ledger call " + l);
        }
        assertTrue(driver.var(bk, "ifmsOboSeat") != null, r + ": the forwarding seat is kept for the reservation");
        assertEquals("RSV-SIM-1", String.valueOf(driver.var(bk, "ifmsResReservationId")), r);
        closed(bk, done);
    }

    /** SD-637: a bill whose budget.owner is unset keeps today's Sangam ledger path and has no DDO forward step. */
    @Test
    void billWithoutABudgetOwnerKeepsTheSangamLedgerPath() {
        String bk = start("sangam-ifms-bill", "BL-SGM", bill());
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        assertFalse(done.contains("bl_ddoForward"), r);
        assertEquals(0, count(calls(bk), "ifms.budgetReservation."), r);
        assertEquals(1, count(calls(bk), "ledger.encumber."), r);
        closed(bk, done);
    }

    /** SD-637: not reserved (insufficient) -> the case waits; the retry timer reserves again; paid once. */
    @Test
    void notReservedWaitsThenTheRetryReservesAndTheBillIsPaid() {
        String bk = start("sangam-ifms-bill", "BL-WAIT", ifmsBill("", "FAILED:BUDGET_INSUFFICIENT"));
        List<String> done = new ArrayList<>(run(bk, forwarded()));
        String r = report(bk, done);
        assertFalse(driver.ended(bk), r + ": waits");
        assertFalse(done.contains("pc_pao"), r + ": never reaches the treasury unreserved");
        assertEquals(1, count(calls(bk), "ifms.budgetReservation.reserve"), r);
        engine.getRuntimeService().setVariable(pid(bk), "sim_ifms_budgetReservation", RESERVED);
        try {
            driver.advance(java.time.Duration.ofMinutes(16));
            done.addAll(run(bk, forwarded()));
        } finally {
            driver.resetClock();
        }
        r = report(bk, done);
        assertEquals(2, count(calls(bk), "ifms.budgetReservation.reserve"), r + ": retried once");
        assertEquals(0, count(calls(bk), "ledger.encumber"), r);
        closed(bk, done);
    }

    /** SD-637: not reserved within the escalation period -> alert and a DDO task; withdraw ends the case. */
    @Test
    void notReservedWithinTheEscalationPeriodGoesToTheDdoWhoMayWithdraw() {
        String bk = start("sangam-ifms-bill", "BL-ESC", ifmsBill(";budget.wait.escalateAfter=PT2H",
                "FAILED:BUDGET_INSUFFICIENT"));
        List<String> done = new ArrayList<>(run(bk, forwarded()));
        try {
            driver.advance(java.time.Duration.ofHours(3));
            done.addAll(run(bk, forwarded().at("bl_ifmsPending", 1, "ifmsPendingDecision", "withdraw",
                    "remarks", "Budget not allotted")));
        } finally {
            driver.resetClock();
        }
        String r = report(bk, done);
        assertTrue(done.contains("bl_ifmsPending"), r + ": the DDO is asked");
        assertTrue(driver.ended(bk), r);
        assertEquals("WITHDRAWN", String.valueOf(driver.var(bk, "caseState")), r);
        assertEquals(0, count(calls(bk), "ledger."), r + ": no Sangam ledger call");
        noIncidents(bk);
    }

    /** SD-637: returned at the DDO forward -> the maker revises; nothing is reserved. */
    @Test
    void billReturnedAtTheDdoForwardIsNeverReserved() {
        String bk = start("sangam-ifms-bill", "BL-FRET", ifmsBill("", RESERVED));
        List<String> done = run(bk, new Script().at("bl_ddoForward", 1, "ddoForwardDecision", "return", "remarks", "Wrong head")
                .at("bl_revise", 1, "reviseDecision", "withdraw", "remarks", "Withdrawn"));
        String r = report(bk, done);
        assertTrue(driver.ended(bk), r);
        assertEquals(0, count(calls(bk), "ifms.budgetReservation."), r);
        noIncidents(bk);
    }

    /** SD-655 / SD-659 step 5: the old lifecycle switch set ON no longer makes Sangam call IFMS pass or release. */
    @Test
    void theRemovedLifecycleSwitchNeverCallsIfmsPassOrRelease() {
        String bk = start("sangam-ifms-bill", "BL-LIFE", ifmsBill(";budget.ifms.lifecycle=ON", RESERVED));
        List<String> done = run(bk, forwarded());
        String r = report(bk, done);
        assertEquals(0, count(calls(bk), "ifms.budgetReservation.pass"), r);
        assertEquals(0, count(calls(bk), "ifms.budgetReservation.release"), r);
        closed(bk, done);
    }

    // ------------------------------------------------------------------ SD-655 / SD-657: IFMS treasury passes

    /** A bill whose profile says the IFMS treasury passes it (budget.ifms.billOwner=IFMS), with each IFMS answer. */
    static Map<String, Object> treasuryBill(String billState, String payment) {
        Map<String, Object> v = ifmsBill(";budget.ifms.billOwner=IFMS", RESERVED);
        v.put("claimPeriodFrom", "2026-04-01");
        v.put("claimPeriodTo", "2026-04-30");
        v.put("sim_ifms_billMirror", "outcome=MIRRORED;ifmsBillId=IFB-1");
        v.put("sim_ifms_billSign", "outcome=SIGNED;signatureEnvelopeDocId=ENV-1");
        v.put("sim_ifms_billSubmit", "outcome=SUBMITTED");
        v.put("sim_ifms_billRead", "outcome=READ;billState=" + billState + ";" + payment);
        return v;
    }

    static final String CREDITED = "paymentState=CREDIT_DEEMED;evidenceId=EVD-1";

    static Script signed() {
        return forwarded().at("bl_ifmsSign", 1, "ifmsSignDecision", "sign", "signCode", "123456");
    }

    static Map<String, Object> payload(String bk, String connectorOp) {
        List<Map<String, Object>> m = ((SimulatorConnectorGateway) PackRuntime.gateway()).journal().stream()
                .filter(r -> bk.equals(r.businessKey()) && connectorOp.equals(r.connector() + "." + r.operation()))
                .map(r -> r.payload()).toList();
        assertFalse(m.isEmpty(), bk + ": no call " + connectorOp);
        return m.get(m.size() - 1);
    }

    /** SD-657: mirrored, reserved for the IFMS bill, signed, submitted adopting the reservation; the IFMS treasury
     *  passes and pays it; the confirmation wakes the case, the read decides, the actual is booked, the case closes.
     *  Sangam never runs its PAO chain or the pass / release for it. */
    @Test
    void ifmsTreasuryPassesTheMirroredBillAndTheConfirmedPaymentBooksTheActual() {
        String bk = start("sangam-ifms-bill", "BL-TRS", treasuryBill("PAID", CREDITED));
        List<String> done = new ArrayList<>(run(bk, signed()));
        String r = report(bk, done);
        assertFalse(driver.ended(bk), r + ": waits for IFMS");
        assertFalse(done.contains("pc_pao"), r + ": no Sangam PAO chain");
        assertEquals("IFB-1", String.valueOf(payload(bk, "ifms.budgetReservation.reserve").get("ifmsBillId")),
                r + ": reserved for the IFMS bill");
        Map<String, Object> sub = payload(bk, "ifms.billSubmit.submit");
        assertEquals("RSV-SIM-1", String.valueOf(sub.get("reservationId")), r + ": submit adopts the reservation");
        assertEquals("ENV-1", String.valueOf(sub.get("signatureEnvelopeDocId")), r);
        assertEquals("123456", String.valueOf(payload(bk, "ifms.billSign.sign").get("signCode")), r);
        assertEquals(null, driver.var(bk, "signCode"), r + ": the code is not kept on the case");
        assertEquals(0, count(calls(bk), "ifms.budgetReservation.actual"), r + ": nothing booked before the payment");
        correlate(bk, "sangam.ifms.paymentConfirmed", Map.of("ifmsEvidenceId", "EVD-1", "ifmsVoucherId", "VCH-1"));
        done.addAll(run(bk, signed()));
        r = report(bk, done);
        List<String> c = calls(bk);
        assertEquals(1, count(c, "ifms.billMirror.mirror"), r);
        assertEquals(1, count(c, "ifms.budgetReservation.reserve"), r + ": reserved once");
        assertEquals(1, count(c, "ifms.billSubmit.submit"), r);
        for (String op : List.of("pass", "release")) {
            assertEquals(0, count(c, "ifms.budgetReservation." + op), r + ": no Sangam " + op);
        }
        assertEquals(1, count(c, "ifms.budgetReservation.actual"), r + ": actual booked once");
        Map<String, Object> act = payload(bk, "ifms.budgetReservation.actual");
        assertEquals("EVD-1", String.valueOf(act.get("evidenceId")), r);
        assertEquals("VCH-1", String.valueOf(act.get("voucherId")), r);
        assertEquals(0, count(c, "ledger."), r + ": no Sangam ledger call");
        closed(bk, done);
    }

    /** SD-657: a confirmation whose evidence the IFMS read does not show books nothing; the case keeps waiting. */
    @Test
    void aConfirmationTheIfmsReadDoesNotBearOutBooksNothing() {
        String bk = start("sangam-ifms-bill", "BL-TRF", treasuryBill("PASSED", "paymentState=DISPATCHED;evidenceId="));
        List<String> done = new ArrayList<>(run(bk, signed()));
        correlate(bk, "sangam.ifms.paymentConfirmed", Map.of("ifmsEvidenceId", "EVD-1", "ifmsVoucherId", "VCH-1"));
        done.addAll(run(bk, signed()));
        String r = report(bk, done);
        assertFalse(driver.ended(bk), r + ": still waits");
        assertEquals(1, count(calls(bk), "ifms.billRead.payment"), r + ": the message made the case read");
        assertEquals(0, count(calls(bk), "ifms.budgetReservation.actual"), r + ": nothing booked");
        noIncidents(bk);
    }

    /** SD-655: an objection in the IFMS treasury returns the case to the maker; nothing is passed in Sangam. */
    @Test
    void anIfmsObjectionReturnsTheCaseToTheMaker() {
        String bk = start("sangam-ifms-bill", "BL-TRO", treasuryBill("OBJECTED", "paymentState=NONE"));
        List<String> done = new ArrayList<>(run(bk, signed()));
        correlate(bk, "sangam.ifms.paymentConfirmed", Map.of("ifmsDedupKey", "x"));
        done.addAll(run(bk, signed().at("bl_revise", 1, "reviseDecision", "withdraw", "remarks", "Withdrawn")));
        String r = report(bk, done);
        assertTrue(done.contains("bl_revise"), r + ": back to the maker");
        assertTrue(driver.ended(bk), r);
        assertEquals("WITHDRAWN", String.valueOf(driver.var(bk, "caseState")), r);
        assertEquals(0, count(calls(bk), "ifms.budgetReservation.release"), r + ": IFMS releases, not Sangam");
        assertEquals(0, count(calls(bk), "ifms.budgetReservation.actual"), r);
        noIncidents(bk);
    }

    /** SD-655: a rejection in the IFMS treasury ends the case as rejected. */
    @Test
    void anIfmsRejectionEndsTheCase() {
        String bk = start("sangam-ifms-bill", "BL-TRR", treasuryBill("REJECTED", "paymentState=NONE"));
        List<String> done = new ArrayList<>(run(bk, signed()));
        driver.advance(java.time.Duration.ofMinutes(16));
        try {
            done.addAll(run(bk, signed()));
        } finally {
            driver.resetClock();
        }
        String r = report(bk, done);
        assertTrue(driver.ended(bk), r + ": the timer re-read found the rejection");
        assertEquals("REJECTED", String.valueOf(driver.var(bk, "caseState")), r);
        assertEquals(0, count(calls(bk), "ifms.budgetReservation.actual"), r);
        noIncidents(bk);
    }

    /** SD-656: a signature that IFMS does not verify is never submitted; the DDO signs again. */
    @Test
    void anUnverifiedSignatureIsNeverSubmitted() {
        Map<String, Object> v = treasuryBill("PAID", CREDITED);
        v.put("sim_ifms_billSign", "FAILED:SIGNATURE_INVALID");
        String bk = start("sangam-ifms-bill", "BL-TRS2", v);
        List<String> done = run(bk, signed().stopAt("bl_ifmsSign", 2));
        String r = report(bk, done);
        assertEquals(1, engine.getTaskService().createTaskQuery().processInstanceId(pid(bk))
                .taskDefinitionKey("bl_ifmsSign").count(), r + ": asked to sign again");
        assertEquals(0, count(calls(bk), "ifms.billSubmit."), r + ": not submitted");
        assertEquals(null, driver.var(bk, "signCode"), r + ": the code is not kept");
    }

    /** SD-657 / EV-M-1413: a mirror that IFMS did not confirm reserves nothing; it is asked again on the retry timer
     *  and, still not confirmed at the budget wait deadline, holds the case for a person. */
    @Test
    void anUnconfirmedMirrorIsAskedAgainThenHoldsAndReservesNothing() {
        Map<String, Object> v = treasuryBill("PAID", CREDITED);
        v.put("sim_ifms_billMirror", "UNKNOWN");
        String bk = start("sangam-ifms-bill", "BL-TRM", v);
        List<String> done = new ArrayList<>(run(bk, forwarded().stopAt("bl_ifmsMirHold", 1)));
        String r = report(bk, done);
        assertEquals(1, count(calls(bk), "ifms.billMirror.mirror"), r + ": asked once so far");
        assertFalse(open(bk).contains("bl_ifmsMirHold"), r + ": not held before asking again");
        try {
            driver.advance(java.time.Duration.ofMinutes(16));
            done.addAll(run(bk, forwarded().stopAt("bl_ifmsMirHold", 1)));
            r = report(bk, done);
            assertEquals(2, count(calls(bk), "ifms.billMirror.mirror"), r + ": asked again on the retry timer");
            assertFalse(open(bk).contains("bl_ifmsMirHold"), r + ": still within the wait period");
            driver.advance(java.time.Duration.ofHours(25));
            done.addAll(run(bk, forwarded().stopAt("bl_ifmsMirHold", 1)));
        } finally {
            driver.resetClock();
        }
        r = report(bk, done);
        assertEquals(1, engine.getTaskService().createTaskQuery().processInstanceId(pid(bk))
                .taskDefinitionKey("bl_ifmsMirHold").count(), r + ": held after the wait period");
        assertEquals(0, count(calls(bk), "ifms.budgetReservation."), r + ": nothing reserved");
        assertEquals(0, count(calls(bk), "ifms.billSign."), r + ": never signed");
    }

    /** EV-M-1413: a signature IFMS did not confirm is asked again (the DDO signs again, signAskMax times), then held;
     *  nothing is submitted. */
    @Test
    void anUnconfirmedSignatureIsAskedAgainThenHoldsAndIsNeverSubmitted() {
        Map<String, Object> v = treasuryBill("PAID", CREDITED);
        v.put("sim_ifms_billSign", "UNKNOWN");
        String bk = start("sangam-ifms-bill", "BL-TRSU", v);
        // the same signing code each time: the call keeps its operation id and payload, so each re-ask is the same
        // operation asked again (a different code under the same operation id is refused as a payload mismatch)
        List<String> done = run(bk, signed().at("bl_ifmsSign", 2, "ifmsSignDecision", "sign", "signCode", "123456")
                .at("bl_ifmsSign", 3, "ifmsSignDecision", "sign", "signCode", "123456").stopAt("bl_ifmsSigHold", 1));
        String r = report(bk, done);
        assertEquals(3, done.stream().filter("bl_ifmsSign"::equals).count(), r + ": signed, then asked again twice");
        assertEquals(3, count(calls(bk), "ifms.billSign.sign"), r);
        assertEquals(List.of("bl_ifmsSigHold"), open(bk), r + ": held for a person");
        assertEquals(0, count(calls(bk), "ifms.billSubmit."), r + ": not submitted");
        assertEquals(null, driver.var(bk, "signCode"), r + ": the code is not kept");
    }

    /** EV-M-1413: a submission IFMS did not confirm never advances to the payment wait; it holds for a person. */
    @Test
    void anUnconfirmedSubmissionHoldsAndNeverWaitsForPayment() {
        Map<String, Object> v = treasuryBill("PAID", CREDITED);
        v.put("sim_ifms_billSubmit", "UNKNOWN");
        String bk = start("sangam-ifms-bill", "BL-TRSB", v);
        List<String> done = run(bk, signed().stopAt("bl_ifmsSubHold", 1));
        String r = report(bk, done);
        assertEquals(List.of("bl_ifmsSubHold"), open(bk), r + ": held");
        assertEquals(0, count(calls(bk), "ifms.billRead."), r + ": the payment is never awaited");
        assertEquals(0, count(calls(bk), "ifms.budgetReservation.actual"), r + ": nothing booked");
    }

    /** EV-M-1413: a credit IFMS reads back without its evidence is not a confirmed payment: the case holds at the
     *  DDO's payment follow-up and never books the actual. */
    @Test
    void aPaymentReadWithoutEvidenceHoldsAndNeverBooks() {
        String bk = start("sangam-ifms-bill", "BL-TRPE", treasuryBill("PAID", "paymentState=CREDIT_DEEMED;evidenceId="));
        List<String> done = new ArrayList<>(run(bk, signed()));
        correlate(bk, "sangam.ifms.paymentConfirmed", Map.of("ifmsEvidenceId", "EVD-1", "ifmsVoucherId", "VCH-1"));
        done.addAll(run(bk, signed().stopAt("bl_ifmsPayPending", 1)));
        String r = report(bk, done);
        assertEquals(List.of("bl_ifmsPayPending"), open(bk), r + ": held for the DDO");
        assertEquals(1, count(calls(bk), "ifms.billRead.payment"), r);
        assertEquals(0, count(calls(bk), "ifms.budgetReservation.actual"), r + ": nothing booked");
        assertFalse(driver.ended(bk), r);
    }

    /** EV-M-1413: a booking IFMS did not confirm never closes the case; it holds for a person (no closure step). */
    @Test
    void anUnconfirmedBookingHoldsAndNeverCloses() {
        String bk = start("sangam-ifms-bill", "BL-TRBK", treasuryBill("PAID", CREDITED));
        List<String> done = new ArrayList<>(run(bk, signed()));
        // the reservation was confirmed; the actual booking (same connector) now answers without an outcome
        engine.getRuntimeService().setVariable(pid(bk), "sim_ifms_budgetReservation", "UNKNOWN");
        correlate(bk, "sangam.ifms.paymentConfirmed", Map.of("ifmsEvidenceId", "EVD-1", "ifmsVoucherId", "VCH-1"));
        done.addAll(run(bk, signed().stopAt("bl_ifmsBookHold", 1)));
        String r = report(bk, done);
        assertEquals(1, count(calls(bk), "ifms.budgetReservation.actual"), r + ": asked once");
        assertEquals(List.of("bl_ifmsBookHold"), open(bk), r + ": held");
        assertFalse(driver.ended(bk), r);
        assertFalse("CLOSED".equals(String.valueOf(driver.var(bk, "caseState"))), r + ": not closed");
        assertFalse(audit(bk).contains("CASE_CLOSED"), r + ": no closure");
    }

    /** EV-M-1413: a reservation IFMS did not confirm is asked again on the retry timer, never reaches the treasury,
     *  and after the escalation period goes to the DDO's pending task. */
    @Test
    void anUnconfirmedReservationIsAskedAgainThenHeldForTheDdo() {
        String bk = start("sangam-ifms-bill", "BL-RSU", ifmsBill(";budget.wait.escalateAfter=PT2H", "UNKNOWN"));
        List<String> done = new ArrayList<>(run(bk, forwarded().stopAt("bl_ifmsPending", 1)));
        try {
            driver.advance(java.time.Duration.ofMinutes(16));
            done.addAll(run(bk, forwarded().stopAt("bl_ifmsPending", 1)));
            assertEquals(2, count(calls(bk), "ifms.budgetReservation.reserve"), report(bk, done) + ": asked again");
            driver.advance(java.time.Duration.ofHours(3));
            done.addAll(run(bk, forwarded().stopAt("bl_ifmsPending", 1)));
        } finally {
            driver.resetClock();
        }
        String r = report(bk, done);
        assertTrue(open(bk).contains("bl_ifmsPending"), r + ": held for the DDO");
        assertFalse(done.contains("pc_pao"), r + ": never reaches the treasury unreserved");
        assertEquals(0, count(calls(bk), "ledger."), r);
    }

    @Test
    void grantInAidReleaseIsSanctionedPaidAndClosed() {
        Map<String, Object> v = systemsAnswer();
        v.putAll(Map.of("grantee", "District Health Society", "granteeType", "INSTITUTION", "amount", 2_000_000L,
                "headOfAccount", "2210-00-101-01-00-31", "payee", "District Health Society", "payeeAccount", "XXXX3003",
                "ifsc", "SBIN0000001"));
        String bk = start("sangam-ifms-gia-release", "GIA", v);
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        assertEquals(1, count(calls(bk), "ledger.consume."), r);
        closed(bk, done);
    }

    @Test
    void employeeAdvanceIsSanctionedPaidAndClosed() {
        Map<String, Object> v = systemsAnswer();
        v.putAll(Map.of("advanceKind", "COMPUTER", "amount", 5_000_000L, "instalments", 10, "basicPay", 5_600_000L,
                "headOfAccount", "7610-00-202-01-00-55", "payee", "A Subscriber", "payeeAccount", "XXXX1001",
                "ifsc", "SBIN0000001"));
        String bk = start("sangam-ifms-advance", "ADV", v);
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        assertEquals(1, count(calls(bk), "ledger.consume."), r);
        closed(bk, done);
    }

    @Test
    void snaSparshReleaseIsSentToTheRbiAndClosed() {
        Map<String, Object> v = systemsAnswer();
        v.putAll(Map.of("slsCode", "SLS-0101", "motherSanctionNo", "MS-2026-17", "amount", 1_000_000L,
                "centreShare", 600_000L, "stateShare", 400_000L));
        String bk = start("sangam-ifms-sna-sparsh-release", "SNA", v);
        List<String> done = run(bk, new Script());
        String r = report(bk, done);
        assertEquals(1, count(calls(bk), "rail.ekuber."), r);
        closed(bk, done);
    }

    @Test
    void receiptChallanIsPaidAndAccounted() {
        String bk = start("sangam-ifms-receipt", "RC", Map.of("receiptHead", "0070-01-800-00", "amount", 250_000L,
                "payee", "A Depositor"));
        List<String> done = new ArrayList<>(run(bk, new Script()));
        correlate(bk, "sangam.ifms.challanPaid", Map.of("bankRef", "BRN-778812"));
        done.addAll(run(bk, new Script()));
        String r = report(bk, done);
        assertTrue(driver.ended(bk), r);
        noIncidents(bk);
    }

    @Test
    void supplementaryDemandIsConcurredByFinanceAndClosed() {
        Map<String, Object> v = systemsAnswer();
        v.putAll(Map.of("fiscalYear", "2026-27", "headOfAccount", "2052-00-090-01", "amount", 1_000_000L,
                "supplementaryKind", "CASH", "justification", "Unforeseen election expenditure"));
        String bk = start("sangam-ifms-supplementary", "SD", v);
        List<String> done = new ArrayList<>(run(bk, new Script()));
        correlate(bk, "sangam.referralReply", Map.of("referralDecision", "faConcur", "remarks", "Concurred"));
        done.addAll(run(bk, new Script()));
        String r = report(bk, done);
        closed(bk, done);
    }

    @Test
    void utilisationCertificateIsReceivedAndClosed() {
        String bk = start("sangam-ifms-uc", "UC", Map.of("grantee", "District Health Society"));
        List<String> done = new ArrayList<>(run(bk, new Script()));
        correlate(bk, "sangam.ifms.ucSubmitted", Map.of("ucAmount", 2_000_000L));
        done.addAll(run(bk, new Script()));
        String r = report(bk, done);
        assertTrue(driver.ended(bk), r);
        noIncidents(bk);
    }
}
