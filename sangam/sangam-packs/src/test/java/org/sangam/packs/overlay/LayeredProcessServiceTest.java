// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.sangam.packs.overlay.LayerModel.ActorKind;
import org.sangam.packs.overlay.LayerModel.ConfigActor;
import org.sangam.packs.overlay.LayerModel.InsertedStep;
import org.sangam.packs.overlay.LayerModel.InsertionPoint;
import org.sangam.packs.overlay.LayerModel.Layer;
import org.sangam.packs.overlay.LayerModel.Outcome;
import org.sangam.packs.overlay.LayerModel.OverlayChange;
import org.sangam.packs.overlay.LayerModel.ProcessStep;
import org.sangam.packs.overlay.LayerModel.StateTemplate;
import org.sangam.packs.overlay.LayerModel.StepKind;

/**
 * D-23 build step 1 (GAP-PL-03, GAP-PL-05): layer versions, resolution at case start with a frozen fingerprint, and
 * the guards that do not depend on the re-asked SD-571 (Q1-Q8). Held tests (L2 removing an L1 step, single Approver,
 * seat binding, per-office unstaffed block) are added when the owner re-confirms Q2, Q3, Q5 and Q6.
 */
public class LayeredProcessServiceTest {

    static final String T = "rj";
    static final String P = "bill.wam";
    static final ConfigActor CELL_MAKER = new ConfigActor("cell-1", ActorKind.STATE_CELL, "STATE");
    static final ConfigActor CELL_CHECKER = new ConfigActor("cell-2", ActorKind.STATE_CELL, "STATE");
    static final ConfigActor HOD = new ConfigActor("hod-1", ActorKind.HOD, "PWD");
    static final ConfigActor AD = new ConfigActor("ad-1", ActorKind.AD, "PWD");
    static final ConfigActor HO = new ConfigActor("ho-1", ActorKind.HO, "PWD-JPR-2");

    /** Mutable test clock. */
    static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-11-24T05:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    final TestClock clock = new TestClock();
    LayeredProcessService svc;

    /** The store under test; the JDBC test in sangam-engine overrides it. */
    protected OverlayStore newStore() {
        return new InMemoryOverlayStore();
    }

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        svc = new LayeredProcessService(newStore(), clock);
    }

    LocalDate today() {
        return LocalDate.now(clock);
    }

    static StateTemplate template() {
        return new StateTemplate(P, List.of(
                ProcessStep.l0("maker", StepKind.MAKER, "DA"),
                ProcessStep.l0("checker", StepKind.CHECKER, "AAO"),
                ProcessStep.l0("approve", StepKind.APPROVER, "DDO")),
                List.of(new InsertionPoint("after-check", "checker")), true);
    }

    void activeTemplate() {
        int v = svc.draftTemplate(T, CELL_MAKER, template()).version();
        svc.activate(T, CELL_CHECKER, P, Layer.L0, "", v, today());
    }

    int activeL1(String stepId) {
        int v = svc.propose(T, HOD, OverlayChange.inserts(P, Layer.L1, "PWD",
                InsertedStep.check(stepId, "after-check", "QC")), null).version();
        svc.activate(T, AD, P, Layer.L1, "PWD", v, today());
        return v;
    }

    static List<String> ids(LayeredProcessService.EffectiveProcess p) {
        return p.steps().stream().map(ProcessStep::id).toList();
    }

    @Test
    void plantedRemovalOfAnL0StepIsRefused() {
        activeTemplate();
        for (ConfigActor maker : List.of(HOD, HO)) {
            Layer layer = maker == HOD ? Layer.L1 : Layer.L2;
            String scope = maker == HOD ? "PWD" : "PWD-JPR-2";
            OverlayRefusal remove = assertThrows(OverlayRefusal.class, () -> svc.propose(T, maker,
                    new OverlayChange(P, layer, scope, List.of(), List.of("checker"), List.of()), "PWD"));
            assertEquals(OverlayRefusal.LOWER_LAYER_LOCKED, remove.code());
            OverlayRefusal skip = assertThrows(OverlayRefusal.class, () -> svc.propose(T, maker,
                    new OverlayChange(P, layer, scope, List.of(), List.of(), List.of("approve")), "PWD"));
            assertEquals(OverlayRefusal.LOWER_LAYER_LOCKED, skip.code());
        }
    }

    @Test
    void insertedStepIsACheckWithoutDecisionPower() {
        activeTemplate();
        OverlayRefusal approver = assertThrows(OverlayRefusal.class, () -> svc.propose(T, HOD, OverlayChange.inserts(P,
                Layer.L1, "PWD", new InsertedStep("a2", "after-check", "SE", StepKind.APPROVER, null)), null));
        assertEquals(OverlayRefusal.STATE_MINIMUM, approver.code());
        OverlayRefusal outcome = assertThrows(OverlayRefusal.class, () -> svc.propose(T, HOD, OverlayChange.inserts(P,
                Layer.L1, "PWD", new InsertedStep("q", "after-check", "QC", StepKind.CHECK,
                        Set.of(Outcome.FORWARD, Outcome.APPROVE))), null));
        assertEquals(OverlayRefusal.OUTCOME_NOT_ALLOWED, outcome.code());
        OverlayRefusal point = assertThrows(OverlayRefusal.class, () -> svc.propose(T, HOD, OverlayChange.inserts(P,
                Layer.L1, "PWD", InsertedStep.check("q", "before-maker", "QC")), null));
        assertEquals(OverlayRefusal.INSERT_POINT_NOT_ALLOWED, point.code());
    }

    @Test
    void layersComposeInOrder() {
        activeTemplate();
        activeL1("dept-qc");
        int v2 = svc.propose(T, HO, OverlayChange.inserts(P, Layer.L2, "PWD-JPR-2",
                InsertedStep.check("office-check", "after-check", "AEN")), "PWD").version();
        svc.activate(T, HOD, P, Layer.L2, "PWD-JPR-2", v2, today());
        LayeredProcessService.EffectiveProcess p = svc.resolveAtStart(T, P, "PWD", "PWD-JPR-2");
        assertEquals(List.of("maker", "checker", "dept-qc", "office-check", "approve"), ids(p));
        assertEquals(Layer.L1, p.steps().get(2).layer());
        assertEquals(Layer.L2, p.steps().get(3).layer());
        // another office of the department gets the department step only
        assertEquals(List.of("maker", "checker", "dept-qc", "approve"), ids(svc.resolveAtStart(T, P, "PWD", "PWD-AJM-1")));
    }

    @Test
    void inFlightCaseKeepsOldVersionAfterNewOverlayActivates() {
        activeTemplate();
        activeL1("dept-qc");
        LayeredProcessService.EffectiveProcess atStart = svc.resolveAtStart(T, P, "PWD", "PWD-JPR-2");
        String frozen = atStart.fingerprint();

        int v2 = svc.propose(T, HOD, OverlayChange.inserts(P, Layer.L1, "PWD",
                InsertedStep.check("dept-qc", "after-check", "QC"),
                InsertedStep.check("dept-audit", "after-check", "AUD")), null).version();
        svc.activate(T, AD, P, Layer.L1, "PWD", v2, today());

        LayeredProcessService.EffectiveProcess newCase = svc.resolveAtStart(T, P, "PWD", "PWD-JPR-2");
        assertEquals(List.of("maker", "checker", "dept-qc", "dept-audit", "approve"), ids(newCase));
        assertNotEquals(frozen, newCase.fingerprint());
        LayeredProcessService.EffectiveProcess running = svc.resolveFrozen(T, P, frozen);
        assertEquals(ids(atStart), ids(running));
        assertEquals(frozen, running.fingerprint());
    }

    @Test
    void futureEffectiveVersionDoesNotApplyBeforeItsDate() {
        activeTemplate();
        int v = svc.propose(T, HOD, OverlayChange.inserts(P, Layer.L1, "PWD",
                InsertedStep.check("dept-qc", "after-check", "QC")), null).version();
        svc.activate(T, AD, P, Layer.L1, "PWD", v, today().plusDays(7));
        assertEquals(List.of("maker", "checker", "approve"), ids(svc.resolveAtStart(T, P, "PWD", null)));
        clock.now = clock.now.plusSeconds(8 * 86400L);
        assertEquals(List.of("maker", "checker", "dept-qc", "approve"), ids(svc.resolveAtStart(T, P, "PWD", null)));
    }

    @Test
    void makerCheckerApproverDeskAndNoBackDating() {
        activeTemplate();
        int v = svc.propose(T, HOD, OverlayChange.inserts(P, Layer.L1, "PWD",
                InsertedStep.check("dept-qc", "after-check", "QC")), null).version();
        assertEquals(OverlayRefusal.SAME_MAKER_CHECKER, assertThrows(OverlayRefusal.class, () -> svc.activate(T,
                new ConfigActor("hod-1", ActorKind.AD, "PWD"), P, Layer.L1, "PWD", v, today())).code());
        assertEquals(OverlayRefusal.NOT_APPROVER, assertThrows(OverlayRefusal.class, () -> svc.activate(T,
                new ConfigActor("hod-2", ActorKind.HOD, "PWD"), P, Layer.L1, "PWD", v, today())).code());
        assertEquals(OverlayRefusal.BACK_DATED, assertThrows(OverlayRefusal.class, () -> svc.activate(T, AD, P,
                Layer.L1, "PWD", v, today().minusDays(1))).code());
    }

    @Test
    void tamperedFingerprintIsRefused() {
        activeTemplate();
        String fp = svc.resolveAtStart(T, P, null, null).fingerprint();
        String bad = fp.substring(0, fp.length() - 1) + (fp.endsWith("0") ? "1" : "0");
        assertEquals(OverlayRefusal.FINGERPRINT_MISMATCH,
                assertThrows(OverlayRefusal.class, () -> svc.resolveFrozen(T, P, bad)).code());
    }
}
