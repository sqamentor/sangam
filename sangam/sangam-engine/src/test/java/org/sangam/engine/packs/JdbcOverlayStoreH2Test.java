// SPDX-License-Identifier: Apache-2.0
package org.sangam.engine.packs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.sangam.packs.overlay.InMemoryOverlayStore;
import org.sangam.packs.overlay.LayerModel.ActorKind;
import org.sangam.packs.overlay.LayerModel.ConfigActor;
import org.sangam.packs.overlay.LayerModel.InsertedStep;
import org.sangam.packs.overlay.LayerModel.InsertionPoint;
import org.sangam.packs.overlay.LayerModel.Layer;
import org.sangam.packs.overlay.LayerModel.OverlayChange;
import org.sangam.packs.overlay.LayerModel.ProcessStep;
import org.sangam.packs.overlay.LayerModel.SeatBinding;
import org.sangam.packs.overlay.LayerModel.StateTemplate;
import org.sangam.packs.overlay.LayerModel.StepKind;
import org.sangam.packs.overlay.LayeredProcessService;
import org.sangam.packs.overlay.OverlayRefusal;
import org.sangam.packs.overlay.OverlayStore;
import org.sangam.persistence.SangamSchema;

/**
 * D-23 build step 1 on the product schema (changeset 0051-01, H2): the JDBC store gives the same answers as the
 * in-memory store for drafting, activation, resolution at case start and the frozen in-flight version.
 */
class JdbcOverlayStoreH2Test {

    static final String T = "rj";
    static final String P = "bill.wam";
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-24T05:00:00Z"), ZoneOffset.UTC);
    static final LocalDate TODAY = LocalDate.of(2026, 11, 24);

    static final ConfigActor DDO = new ConfigActor("ddo-1", ActorKind.DDO, "OFF-1");

    private static List<OverlayStore> stores(String name) {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + name + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        SangamSchema.apply(ds);
        return List.of(new JdbcOverlayStore(ds), new InMemoryOverlayStore());
    }

    private static LayeredProcessService withTemplate(OverlayStore store) {
        LayeredProcessService svc = new LayeredProcessService(store, CLOCK);
        StateTemplate t = new StateTemplate(P, List.of(ProcessStep.l0("maker", StepKind.MAKER, "DA"),
                ProcessStep.l0("checker", StepKind.CHECKER, "AAO"), ProcessStep.l0("approve", StepKind.APPROVER, "DDO")),
                List.of(new InsertionPoint("after-check", "checker")), true);
        int v = svc.draftTemplate(T, new ConfigActor("cell-1", ActorKind.STATE_CELL, "S"), t).version();
        svc.activate(T, new ConfigActor("cell-2", ActorKind.STATE_CELL, "S"), P, Layer.L0, "", v, TODAY);
        return svc;
    }

    private static List<String> ids(LayeredProcessService.EffectiveProcess p) {
        return p.steps().stream().map(ProcessStep::id).toList();
    }

    @Test
    void inFlightCaseKeepsOldVersion() {
        for (OverlayStore s : stores("overlayFrozen")) {
            String w = s.getClass().getSimpleName();
            LayeredProcessService svc = withTemplate(s);
            ConfigActor hod = new ConfigActor("hod-1", ActorKind.HOD, "PWD");
            ConfigActor ad = new ConfigActor("ad-1", ActorKind.AD, "PWD");
            int v1 = svc.propose(T, hod, OverlayChange.inserts(P, Layer.L1, "PWD",
                    InsertedStep.check("dept-qc", "after-check", "QC")), null).version();
            svc.activate(T, ad, P, Layer.L1, "PWD", v1, TODAY);
            svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, "OFF-1", "dept-qc", "S-QC-1", true));
            String frozen = svc.resolveAtStart(T, P, "PWD", "OFF-1").fingerprint();
            int v2 = svc.propose(T, hod, OverlayChange.inserts(P, Layer.L1, "PWD",
                    InsertedStep.check("dept-qc", "after-check", "QC"),
                    InsertedStep.check("dept-audit", "after-check", "AUD")), null).version();
            svc.activate(T, ad, P, Layer.L1, "PWD", v2, TODAY);
            assertEquals(OverlayRefusal.STEP_UNSTAFFED, assertThrows(OverlayRefusal.class,
                    () -> svc.resolveAtStart(T, P, "PWD", "OFF-1")).code(), w + ": dept-audit not staffed yet");
            svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, "OFF-1", "dept-audit", "S-AUD-1", true));
            assertEquals(List.of("maker", "checker", "dept-qc", "dept-audit", "approve"),
                    ids(svc.resolveAtStart(T, P, "PWD", "OFF-1")), w);
            assertEquals(List.of("maker", "checker", "dept-qc", "approve"), ids(svc.resolveFrozen(T, P, frozen)), w);
            assertEquals(OverlayRefusal.INVALID, assertThrows(OverlayRefusal.class,
                    () -> s.activate(T, P, Layer.L1, "PWD", v2, "x", Instant.now(), TODAY)).code(), w + ": once only");
            // seat binding read at task creation (SD-572): a rebinding moves the next task of the running case
            assertEquals("S-QC-1", svc.seatForTask(T, P, frozen, "PWD", "OFF-1", "dept-qc").seatId(), w);
            svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, "OFF-1", "dept-qc", "S-QC-1", false));
            svc.bindSeat(T, DDO, "PWD", new SeatBinding(P, "OFF-1", "dept-qc", "S-QC-2", true));
            assertEquals("S-QC-2", svc.seatForTask(T, P, frozen, "PWD", "OFF-1", "dept-qc").seatId(), w);
            assertEquals(2, s.bindings(T, P, "OFF-1").stream().filter(b -> b.active()).count(), w);
        }
    }

    @Test
    void removalOfL0StepRefused() {
        for (OverlayStore s : stores("overlayRemoval")) {
            LayeredProcessService svc = withTemplate(s);
            assertEquals(OverlayRefusal.LOWER_LAYER_LOCKED, assertThrows(OverlayRefusal.class, () -> svc.propose(T,
                    new ConfigActor("ho-1", ActorKind.HO, "OFF-1"), new OverlayChange(P, Layer.L2, "OFF-1", List.of(),
                            List.of("approve"), List.of()), "PWD")).code(), s.getClass().getSimpleName());
            assertEquals(1, s.nextVersion(T, P, Layer.L2, "OFF-1"), "nothing stored");
        }
    }
}
