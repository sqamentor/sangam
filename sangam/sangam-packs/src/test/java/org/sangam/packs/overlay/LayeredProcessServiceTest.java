// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.packs.overlay.LayerModel.ActorKind;
import org.sangam.packs.overlay.LayerModel.ConfigActor;
import org.sangam.packs.overlay.LayerModel.InsertedStep;
import org.sangam.packs.overlay.LayerModel.InsertionPoint;
import org.sangam.packs.overlay.LayerModel.Layer;
import org.sangam.packs.overlay.LayerModel.Outcome;
import org.sangam.packs.overlay.LayerModel.OverlayChange;
import org.sangam.packs.overlay.LayerModel.ProcessStep;
import org.sangam.packs.overlay.LayerModel.SeatBinding;
import org.sangam.packs.overlay.LayerModel.StateTemplate;
import org.sangam.packs.overlay.LayerModel.StepKind;
import org.sangam.packs.overlay.LayerModel.UnstaffedAlert;
import org.sangam.packs.port.SeatHolding;
import org.sangam.packs.sim.InMemorySeatDirectory;

/**
 * D-23 build step 1 (GAP-PL-03/04/05): layer versions, resolution at case start with a frozen fingerprint, and the
 * guards G1-G9 with the owner's answers to Q1-Q6 (SD-572, SD-573, SD-574, SD-576).
 */
public class LayeredProcessServiceTest {

    static final String T = "rj";
    static final String P = "bill.wam";
    static final String OFFICE = "PWD-JPR-2";
    static final String OTHER = "PWD-AJM-1";
    static final ConfigActor CELL_MAKER = new ConfigActor("cell-1", ActorKind.STATE_CELL, "STATE");
    static final ConfigActor CELL_CHECKER = new ConfigActor("cell-2", ActorKind.STATE_CELL, "STATE");
    static final ConfigActor HOD = new ConfigActor("hod-1", ActorKind.HOD, "PWD");
    static final ConfigActor AD = new ConfigActor("ad-1", ActorKind.AD, "PWD");
    static final ConfigActor HO = new ConfigActor("ho-1", ActorKind.HO, OFFICE);
    /** bill.wam is a bill process: its configuring owner is the DDO of the office (SD-567). */
    static final ConfigActor DDO = new ConfigActor("ddo-1", ActorKind.DDO, OFFICE);
    static final ConfigActor DDO_OTHER = new ConfigActor("ddo-2", ActorKind.DDO, OTHER);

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
    final List<UnstaffedAlert> alerts = new ArrayList<>();
    InMemorySeatDirectory seats;
    LayeredProcessService svc;

    @BeforeEach
    void setUp() {
        seats = new InMemorySeatDirectory();
        alerts.clear();
        svc = new LayeredProcessService(new InMemoryOverlayStore(), clock, seats, alerts::add);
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

    /** A seat in {@code office} held by {@code person} from {@code from} to {@code to}, bound to {@code step}. */
    void staff(ConfigActor owner, String office, String step, String seat, String person) {
        seats.addSeat(T, seat, "QC", office, null);
        seats.addHolding(T, new SeatHolding(seat, person, SeatHolding.Basis.SUBSTANTIVE, "posting-" + seat,
                LocalDate.of(2026, 1, 1), null));
        svc.bindSeat(T, owner, "PWD", new SeatBinding(P, office, step, seat, true));
    }

    static List<String> ids(LayeredProcessService.EffectiveProcess p) {
        return p.steps().stream().map(ProcessStep::id).toList();
    }

    // ------------------------------------------------------------------ G3: L0 and L1 steps are locked

    @Test
    void plantedRemovalOfAnL0StepIsRefused() {
        activeTemplate();
        for (ConfigActor maker : List.of(HOD, HO)) {
            Layer layer = maker == HOD ? Layer.L1 : Layer.L2;
            String scope = maker == HOD ? "PWD" : OFFICE;
            OverlayRefusal remove = assertThrows(OverlayRefusal.class, () -> svc.propose(T, maker,
                    new OverlayChange(P, layer, scope, List.of(), List.of("checker"), List.of()), "PWD"));
            assertEquals(OverlayRefusal.LOWER_LAYER_LOCKED, remove.code());
            OverlayRefusal skip = assertThrows(OverlayRefusal.class, () -> svc.propose(T, maker,
                    new OverlayChange(P, layer, scope, List.of(), List.of(), List.of("approve")), "PWD"));
            assertEquals(OverlayRefusal.LOWER_LAYER_LOCKED, skip.code());
        }
    }

    /** SD-572 (Q2): the HO cannot remove or disable an HOD step. */
    @Test
    void l2RemovingOrDisablingAnL1StepIsRefused() {
        activeTemplate();
        activeL1("dept-qc");
        assertEquals(OverlayRefusal.LOWER_LAYER_LOCKED, assertThrows(OverlayRefusal.class, () -> svc.propose(T, HO,
                new OverlayChange(P, Layer.L2, OFFICE, List.of(), List.of("dept-qc"), List.of()), "PWD")).code());
        assertEquals(OverlayRefusal.LOWER_LAYER_LOCKED, assertThrows(OverlayRefusal.class, () -> svc.propose(T, HO,
                new OverlayChange(P, Layer.L2, OFFICE, List.of(), List.of(), List.of("dept-qc")), "PWD")).code());
    }

    // ------------------------------------------------------------------ G1, G2, G4

    /** SD-573 (Q1): insertion points come only with the state template. */
    @Test
    void overlayDeclaringAnInsertionPointIsRefused() {
        activeTemplate();
        for (ConfigActor maker : List.of(HOD, HO)) {
            Layer layer = maker == HOD ? Layer.L1 : Layer.L2;
            String scope = maker == HOD ? "PWD" : OFFICE;
            OverlayRefusal r = assertThrows(OverlayRefusal.class, () -> svc.propose(T, maker, new OverlayChange(P,
                    layer, scope, List.of(InsertedStep.check("q", "before-maker", "QC")), List.of(), List.of(),
                    List.of(new InsertionPoint("before-maker", "maker"))), "PWD"));
            assertEquals(OverlayRefusal.INSERT_POINT_NOT_ALLOWED, r.code());
        }
        // a state template is drafted only by the state IFMS cell
        assertEquals(OverlayRefusal.NOT_PROCESS_OWNER,
                assertThrows(OverlayRefusal.class, () -> svc.draftTemplate(T, HOD, template())).code());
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

    // ------------------------------------------------------------------ G7: single Approver, Receivers warn (SD-574)

    @Test
    void secondApproverIsRefusedAndSeveralReceiversWarn() {
        OverlayRefusal twoInTemplate = assertThrows(OverlayRefusal.class, () -> new StateTemplate(P, List.of(
                ProcessStep.l0("maker", StepKind.MAKER, "DA"), ProcessStep.l0("a1", StepKind.APPROVER, "DDO"),
                ProcessStep.l0("a2", StepKind.APPROVER, "EE")), List.of(), true));
        assertEquals(OverlayRefusal.SINGLE_HOLDER_ROLE, twoInTemplate.code());

        StateTemplate withReceiver = new StateTemplate(P, List.of(ProcessStep.l0("receive", StepKind.RECEIVER, "RC"),
                ProcessStep.l0("maker", StepKind.MAKER, "DA"), ProcessStep.l0("approve", StepKind.APPROVER, "DDO")),
                List.of(), true);
        int v = svc.draftTemplate(T, CELL_MAKER, withReceiver).version();
        svc.activate(T, CELL_CHECKER, P, Layer.L0, "", v, today());
        for (String s : List.of("S-DDO-1", "S-DDO-2", "S-RC-1", "S-RC-2")) {
            seats.addSeat(T, s, "X", OFFICE, null);
        }
        assertTrue(svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, OFFICE, "approve", "S-DDO-1", true)).warnings().isEmpty());
        OverlayRefusal second = assertThrows(OverlayRefusal.class, () -> svc.bindSeat(T, DDO, "PWD",
                new SeatBinding(P, OFFICE, "approve", "S-DDO-2", true)));
        assertEquals(OverlayRefusal.SINGLE_HOLDER_ROLE, second.code());
        // replacing the Approver: deactivate the first, then bind the second
        svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, OFFICE, "approve", "S-DDO-1", false));
        assertTrue(svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, OFFICE, "approve", "S-DDO-2", true)).warnings().isEmpty());

        assertTrue(svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, OFFICE, "receive", "S-RC-1", true)).warnings().isEmpty());
        List<String> w = svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, OFFICE, "receive", "S-RC-2", true)).warnings();
        assertEquals(1, w.size());
        assertTrue(w.get(0).startsWith("RECEIVER_MULTIPLE"), w.get(0));
    }

    /** G5/G6 (SD-567): the DDO configures a bill process, only with seats of the own office. */
    @Test
    void seatBindingOwnerAndJurisdiction() {
        activeTemplate();
        seats.addSeat(T, "S-OWN", "AAO", OFFICE, null);
        seats.addSeat(T, "S-FOREIGN", "AAO", OTHER, null);
        assertEquals(OverlayRefusal.NOT_PROCESS_OWNER, assertThrows(OverlayRefusal.class, () -> svc.bindSeat(T, HO,
                "PWD", new SeatBinding(P, OFFICE, "checker", "S-OWN", true))).code());
        assertEquals(OverlayRefusal.OUT_OF_JURISDICTION, assertThrows(OverlayRefusal.class, () -> svc.bindSeat(T,
                DDO_OTHER, "PWD", new SeatBinding(P, OFFICE, "checker", "S-OWN", true))).code());
        assertEquals(OverlayRefusal.OUT_OF_JURISDICTION, assertThrows(OverlayRefusal.class, () -> svc.bindSeat(T, DDO,
                "PWD", new SeatBinding(P, OFFICE, "checker", "S-FOREIGN", true))).code());
    }

    // ------------------------------------------------------------------ composition and versions

    @Test
    void layersComposeInOrder() {
        activeTemplate();
        activeL1("dept-qc");
        int v2 = svc.propose(T, HO, OverlayChange.inserts(P, Layer.L2, OFFICE,
                InsertedStep.check("office-check", "after-check", "AEN")), "PWD").version();
        svc.activate(T, HOD, P, Layer.L2, OFFICE, v2, today());
        staff(DDO, OFFICE, "dept-qc", "S-QC-1", "p-qc-1");
        staff(DDO, OFFICE, "office-check", "S-AEN-1", "p-aen-1");
        staff(DDO_OTHER, OTHER, "dept-qc", "S-QC-9", "p-qc-9");
        LayeredProcessService.EffectiveProcess p = svc.resolveAtStart(T, P, "PWD", OFFICE);
        assertEquals(List.of("maker", "checker", "dept-qc", "office-check", "approve"), ids(p));
        assertEquals(Layer.L1, p.steps().get(2).layer());
        assertEquals(Layer.L2, p.steps().get(3).layer());
        assertEquals(List.of("maker", "checker", "dept-qc", "approve"), ids(svc.resolveAtStart(T, P, "PWD", OTHER)));
    }

    @Test
    void inFlightCaseKeepsOldVersionAfterNewOverlayActivates() {
        activeTemplate();
        activeL1("dept-qc");
        staff(DDO, OFFICE, "dept-qc", "S-QC-1", "p-qc-1");
        LayeredProcessService.EffectiveProcess atStart = svc.resolveAtStart(T, P, "PWD", OFFICE);
        String frozen = atStart.fingerprint();

        int v2 = svc.propose(T, HOD, OverlayChange.inserts(P, Layer.L1, "PWD",
                InsertedStep.check("dept-qc", "after-check", "QC"),
                InsertedStep.check("dept-audit", "after-check", "AUD")), null).version();
        svc.activate(T, AD, P, Layer.L1, "PWD", v2, today());
        staff(DDO, OFFICE, "dept-audit", "S-AUD-1", "p-aud-1");

        LayeredProcessService.EffectiveProcess newCase = svc.resolveAtStart(T, P, "PWD", OFFICE);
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

    // ------------------------------------------------------------------ Q5: seat binding read at task creation

    /** SD-572: the inserted step's task goes to the seat bound now and to its holder now (after a transfer). */
    @Test
    void insertedStepResolvesToCurrentSeatAndHolderAtTaskCreation() {
        activeTemplate();
        activeL1("dept-qc");
        seats.addSeat(T, "S-QC-1", "QC", OFFICE, null);
        seats.addHolding(T, new SeatHolding("S-QC-1", "p-old", SeatHolding.Basis.SUBSTANTIVE, "posting-1",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 11, 25)));
        seats.addHolding(T, new SeatHolding("S-QC-1", "p-new", SeatHolding.Basis.SUBSTANTIVE, "posting-2",
                LocalDate.of(2026, 11, 26), null));
        svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, OFFICE, "dept-qc", "S-QC-1", true));
        String fp = svc.resolveAtStart(T, P, "PWD", OFFICE).fingerprint();
        assertEquals(new LayeredProcessService.TaskSeat("S-QC-1", "p-old"),
                svc.seatForTask(T, P, fp, "PWD", OFFICE, "dept-qc"));

        clock.now = clock.now.plusSeconds(2 * 86400L); // transfer: p-new holds the seat from 26 Nov
        assertEquals(new LayeredProcessService.TaskSeat("S-QC-1", "p-new"),
                svc.seatForTask(T, P, fp, "PWD", OFFICE, "dept-qc"), "current holder gets the task");

        // the DDO moves the step to another seat while the case runs: the next task follows the binding
        seats.addSeat(T, "S-QC-2", "QC", OFFICE, null);
        seats.addHolding(T, new SeatHolding("S-QC-2", "p-two", SeatHolding.Basis.SUBSTANTIVE, "posting-3",
                LocalDate.of(2026, 1, 1), null));
        svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, OFFICE, "dept-qc", "S-QC-1", false));
        svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, OFFICE, "dept-qc", "S-QC-2", true));
        assertEquals(new LayeredProcessService.TaskSeat("S-QC-2", "p-two"),
                svc.seatForTask(T, P, fp, "PWD", OFFICE, "dept-qc"));
    }

    // ------------------------------------------------------------------ Q6: unstaffed inserted step, per office

    /** SD-576: office B without a staffed seat on the department step waits, with an HO/HOD alert; office A runs. */
    @Test
    void unstaffedInsertedStepBlocksOnlyThatOffice() {
        activeTemplate();
        activeL1("dept-qc");
        staff(DDO, OFFICE, "dept-qc", "S-QC-1", "p-qc-1");
        seats.addSeat(T, "S-QC-9", "QC", OTHER, null); // bound but vacant: not staffed
        svc.bindSeat(T, DDO_OTHER, "PWD", new SeatBinding(P, OTHER, "dept-qc", "S-QC-9", true));

        assertEquals(List.of("maker", "checker", "dept-qc", "approve"), ids(svc.resolveAtStart(T, P, "PWD", OFFICE)));
        assertTrue(alerts.isEmpty());
        OverlayRefusal r = assertThrows(OverlayRefusal.class, () -> svc.resolveAtStart(T, P, "PWD", OTHER));
        assertEquals(OverlayRefusal.STEP_UNSTAFFED, r.code());
        assertEquals(List.of(new UnstaffedAlert(T, P, "PWD", OTHER, "dept-qc", List.of(ActorKind.HO, ActorKind.HOD))),
                alerts);
        // the first office is still unaffected
        assertEquals(List.of("maker", "checker", "dept-qc", "approve"), ids(svc.resolveAtStart(T, P, "PWD", OFFICE)));
    }
}
