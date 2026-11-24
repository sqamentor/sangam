// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.overlay;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

import org.sangam.packs.overlay.LayerModel.ActorKind;
import org.sangam.packs.overlay.LayerModel.ConfigActor;
import org.sangam.packs.overlay.LayerModel.InsertedStep;
import org.sangam.packs.overlay.LayerModel.InsertionPoint;
import org.sangam.packs.overlay.LayerModel.Layer;
import org.sangam.packs.overlay.LayerModel.LayerVersion;
import org.sangam.packs.overlay.LayerModel.Outcome;
import org.sangam.packs.overlay.LayerModel.OverlayChange;
import org.sangam.packs.overlay.LayerModel.ProcessStep;
import org.sangam.packs.overlay.LayerModel.StateTemplate;
import org.sangam.packs.overlay.LayerModel.Status;
import org.sangam.packs.overlay.LayerModel.SeatBinding;
import org.sangam.packs.overlay.LayerModel.StepKind;
import org.sangam.packs.overlay.LayerModel.UnstaffedAlert;
import org.sangam.packs.port.SeatDirectory;

/**
 * Server-side service of the three-layer process model (D-23 sections 1.2-1.5; GAP-PL-03, GAP-PL-05): stores layer
 * versions (maker-checker, effective-dated), guards every overlay change (fail closed), and resolves L0 + L1 + L2 into
 * the effective process at case start, returning a fingerprint that the case keeps to its end.
 *
 * <p>Built now (decided, not dependent on D-23 Q1-Q8): insert-only overlays; refusal of any removal, skip or disable
 * of an L0 step (G3 "L1 cannot touch L0", and L2 likewise; P5, SD-565, SD-566); an inserted step is a CHECK with
 * forward/return/hold only (G2, G4); maker != checker and the layer's approver (D-23 section 1.4); no back-dated
 * effective date; in-flight cases keep the version they started on.
 *
 * <p>Owner decisions on D-23 Q1-Q6 (2026-11-24):
 * <ul>
 *   <li>Q1, SD-573: insertion points are declared only with the L0 template by the state IFMS cell; an L1/L2 change
 *       that declares or changes one is refused ({@code 422 INSERT_POINT_NOT_ALLOWED}).</li>
 *   <li>Q2, SD-572: L2 removing or disabling an L1 step is refused ({@code 409 LOWER_LAYER_LOCKED}), as for L0.</li>
 *   <li>Q3, SD-574: one Approver per process (template) and one active Approver seat per office
 *       ({@code 422 SINGLE_HOLDER_ROLE}); several Receivers are allowed with a warning.</li>
 *   <li>Q5, SD-572: seat binding is read at task creation ({@link #seatForTask}): the current binding and the seat's
 *       current holder get the task.</li>
 *   <li>Q6, SD-576: an inserted step without a staffed seat in an office refuses new cases of that office only
 *       ({@code 422 STEP_UNSTAFFED}) and raises an {@link UnstaffedAlert} for the HO and HOD; other offices proceed.</li>
 * </ul>
 * Seat binding checks owner and jurisdiction (G5/G6, SD-567): HO of the office, or the DDO for bill processes.
 */
public final class LayeredProcessService {

    /** Process variable that holds the frozen fingerprint on the case. */
    public static final String FINGERPRINT_VARIABLE = "processFingerprint";

    private final OverlayStore store;
    private final Clock clock;
    private final SeatDirectory seats;
    private final Consumer<UnstaffedAlert> alerts;

    public LayeredProcessService(OverlayStore store, Clock clock) {
        this(store, clock, null, a -> { });
    }

    /**
     * @param seats  seat directory for office and holder checks (null: an active binding alone counts as staffed)
     * @param alerts sink of the HO/HOD alerts of SD-576 (the server routes them to inbox and notifications)
     */
    public LayeredProcessService(OverlayStore store, Clock clock, SeatDirectory seats, Consumer<UnstaffedAlert> alerts) {
        this.store = Objects.requireNonNull(store, "store");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.seats = seats;
        this.alerts = Objects.requireNonNull(alerts, "alerts");
    }

    /** Result of a seat binding: stored, with warnings (several Receivers, SD-574). */
    public record BindResult(List<String> warnings) {
        public BindResult {
            warnings = List.copyOf(warnings);
        }
    }

    /** The seat and its holder a task of a step goes to, read at task creation (SD-572). */
    public record TaskSeat(String seatId, String holderPersonId) {
    }

    /** The effective process of one case and its fingerprint (versions of L0/L1/L2 + content hash). */
    public record EffectiveProcess(String processKey, List<ProcessStep> steps, String fingerprint) {
        public EffectiveProcess {
            steps = List.copyOf(steps);
        }
    }

    // ------------------------------------------------------------------------------------------ drafting

    /** L0: the state IFMS cell drafts a template version (DRAFT). */
    public LayerVersion draftTemplate(String tenantId, ConfigActor maker, StateTemplate template) {
        requireKind(maker, ActorKind.STATE_CELL, "draft a state template");
        int v = store.nextVersion(tenantId, template.processKey(), Layer.L0, "");
        LayerVersion lv = new LayerVersion(template.processKey(), Layer.L0, "", v, Status.DRAFT, null, template,
                List.of(), hash(canonical(template.steps()) + "|" + template.insertionPoints() + "|"
                        + template.billProcess()), maker.personId(), clock.instant(), null, null);
        store.insert(tenantId, lv);
        return lv;
    }

    /**
     * L1 (HOD, department) or L2 (HO / DDO, office) proposes the complete insert set of a new version. Guarded against
     * the L0 template (and for L2 the L1 of {@code departmentId}) in force today. Stored as DRAFT.
     */
    public LayerVersion propose(String tenantId, ConfigActor maker, OverlayChange change, String departmentId) {
        if (change.layer() == Layer.L0) {
            throw new OverlayRefusal(OverlayRefusal.INVALID, "L0 is changed only as a state template version");
        }
        requireKind(maker, change.layer() == Layer.L1 ? ActorKind.HOD : null, "propose an L1 overlay");
        if (change.layer() == Layer.L2 && maker.kind() != ActorKind.HO && maker.kind() != ActorKind.DDO) {
            throw new OverlayRefusal(OverlayRefusal.NOT_PROCESS_OWNER, "an L2 overlay is proposed by an HO or DDO desk");
        }
        LocalDate today = LocalDate.now(clock);
        StateTemplate t = template(tenantId, change.processKey(), today);
        List<InsertedStep> l1 = change.layer() == Layer.L2 && departmentId != null
                ? store.inForce(tenantId, change.processKey(), Layer.L1, departmentId, today)
                        .map(LayerVersion::inserts).orElse(List.of())
                : List.of();
        guard(t, l1, change);
        int v = store.nextVersion(tenantId, change.processKey(), change.layer(), change.scopeId());
        LayerVersion lv = new LayerVersion(change.processKey(), change.layer(), change.scopeId(), v, Status.DRAFT, null,
                null, change.inserts(), hash(change.inserts().toString()), maker.personId(), clock.instant(), null,
                null);
        store.insert(tenantId, lv);
        return lv;
    }

    /**
     * Approves and activates a stored version from {@code effectiveFrom} (D-23 sections 1.4, 1.5): checker != maker;
     * approver desk L0 = state cell, L1 = Administrative Department, L2 = HOD; effective date not in the past.
     */
    public LayerVersion activate(String tenantId, ConfigActor checker, String processKey, Layer layer, String scopeId,
                                 int version, LocalDate effectiveFrom) {
        LayerVersion v = store.find(tenantId, processKey, layer, scopeId, version).orElseThrow(() ->
                new OverlayRefusal(OverlayRefusal.INVALID, "no such version " + layer + ":" + scopeId + "@" + version));
        if (v.status() != Status.DRAFT) {
            throw new OverlayRefusal(OverlayRefusal.INVALID, v.ref() + " is " + v.status() + ", not DRAFT");
        }
        if (checker.personId().equals(v.makerId())) {
            throw new OverlayRefusal(OverlayRefusal.SAME_MAKER_CHECKER, "the maker of " + v.ref() + " cannot approve it");
        }
        ActorKind need = switch (layer) {
            case L0 -> ActorKind.STATE_CELL;
            case L1 -> ActorKind.AD;
            case L2 -> ActorKind.HOD;
        };
        if (checker.kind() != need) {
            throw new OverlayRefusal(OverlayRefusal.NOT_APPROVER, layer + " changes are approved by " + need);
        }
        LocalDate today = LocalDate.now(clock);
        if (effectiveFrom == null || effectiveFrom.isBefore(today)) {
            throw new OverlayRefusal(OverlayRefusal.BACK_DATED, "effective date " + effectiveFrom + " is before "
                    + today);
        }
        if (layer != Layer.L0) {
            // re-check against the template that will be in force on the effective date
            guard(template(tenantId, processKey, effectiveFrom), List.of(),
                    new OverlayChange(processKey, layer, scopeId, v.inserts(), List.of(), List.of()));
        }
        store.activate(tenantId, processKey, layer, scopeId, version, checker.personId(), clock.instant(),
                effectiveFrom);
        return store.find(tenantId, processKey, layer, scopeId, version).orElseThrow();
    }

    // ------------------------------------------------------------------------------------------ guards

    /**
     * Guards of an overlay change against the template and (for L2) the L1 inserts. Pure; fail closed.
     */
    static void guard(StateTemplate t, List<InsertedStep> l1, OverlayChange change) {
        Set<String> l0Ids = new HashSet<>();
        for (ProcessStep s : t.steps()) {
            l0Ids.add(s.id());
        }
        Set<String> l1Ids = new HashSet<>();
        for (InsertedStep s : l1) {
            l1Ids.add(s.id());
        }
        if (!change.insertionPoints().isEmpty()) {
            // G1 / SD-573: insertion points are declared only with the L0 template by the state IFMS cell
            throw new OverlayRefusal(OverlayRefusal.INSERT_POINT_NOT_ALLOWED, change.layer() + " cannot declare or "
                    + "change insertion points; they come only with the state template");
        }
        List<String> touched = new ArrayList<>(change.removeStepIds());
        touched.addAll(change.disableStepIds());
        for (String id : touched) {
            if (l0Ids.contains(id)) {
                // G3 / P5: nobody below the state removes, skips or disables an L0 step
                throw new OverlayRefusal(OverlayRefusal.LOWER_LAYER_LOCKED, change.layer() + " cannot remove, skip or "
                        + "disable state step " + id);
            }
            if (change.layer() == Layer.L2 && l1Ids.contains(id)) {
                // G3 / SD-572 (D-23 Q2): the HO cannot remove or disable an HOD step
                throw new OverlayRefusal(OverlayRefusal.LOWER_LAYER_LOCKED, "L2 cannot remove or disable department "
                        + "step " + id);
            }
            throw new OverlayRefusal(OverlayRefusal.INVALID, "unknown step " + id + "; an own-layer step is dropped by "
                    + "leaving it out of the inserts");
        }
        Set<String> ids = new HashSet<>(l0Ids);
        ids.addAll(l1Ids);
        for (InsertedStep s : change.inserts()) {
            if (s.kind() != StepKind.CHECK) {
                // G4: Maker, Checker, Approver and Receiver steps are the state minimum
                throw new OverlayRefusal(OverlayRefusal.STATE_MINIMUM, "inserted step " + s.id() + " is " + s.kind()
                        + "; overlays insert CHECK steps only");
            }
            if (!Outcome.INSERTABLE.containsAll(s.outcomes())) {
                throw new OverlayRefusal(OverlayRefusal.OUTCOME_NOT_ALLOWED, "inserted step " + s.id() + " may only "
                        + "forward, return or hold, not " + s.outcomes());
            }
            // G1: an insert needs a place the state template declares (SD-573)
            if (!t.hasInsertionPoint(s.insertionPointId())) {
                throw new OverlayRefusal(OverlayRefusal.INSERT_POINT_NOT_ALLOWED, "the state template declares no "
                        + "insertion point " + s.insertionPointId());
            }
            if (!ids.add(s.id())) {
                throw new OverlayRefusal(OverlayRefusal.INVALID, "step id " + s.id() + " is already used");
            }
        }
    }

    // ------------------------------------------------------------------------------------------ resolution

    /**
     * Resolves the effective process for a case started now in {@code officeId} of {@code departmentId} (either may
     * be null: no overlay of that layer). The returned fingerprint is stored on the case and never re-resolved.
     */
    public EffectiveProcess resolveAtStart(String tenantId, String processKey, String departmentId, String officeId) {
        LocalDate today = LocalDate.now(clock);
        LayerVersion l0 = store.inForce(tenantId, processKey, Layer.L0, "", today).orElseThrow(() ->
                new OverlayRefusal(OverlayRefusal.NO_TEMPLATE, "no active state template for " + processKey));
        Optional<LayerVersion> l1 = departmentId == null ? Optional.empty()
                : store.inForce(tenantId, processKey, Layer.L1, departmentId, today);
        Optional<LayerVersion> l2 = officeId == null ? Optional.empty()
                : store.inForce(tenantId, processKey, Layer.L2, officeId, today);
        EffectiveProcess p = compose(processKey, l0, l1.orElse(null), l2.orElse(null));
        if (officeId != null) {
            // G9 / SD-576 (D-23 Q6): every inserted step needs a staffed seat in this office; blocks this office only
            for (ProcessStep s : p.steps()) {
                if (s.layer() != Layer.L0 && staffedSeat(tenantId, processKey, officeId, s.id(), today).isEmpty()) {
                    alerts.accept(new UnstaffedAlert(tenantId, processKey, departmentId, officeId, s.id(),
                            List.of(ActorKind.HO, ActorKind.HOD)));
                    throw new OverlayRefusal(OverlayRefusal.STEP_UNSTAFFED, "inserted step " + s.id() + " has no "
                            + "staffed seat in office " + officeId + "; new cases of this office wait until it is staffed");
                }
            }
        }
        return p;
    }

    // ------------------------------------------------------------------------------------------ seat binding

    /**
     * The configuring owner binds (or unbinds, {@code active=false}) a seat of the own office to a step of the
     * effective process of that office (G5, G6, SD-567). One active seat on the APPROVER step (G7, SD-574); several
     * active seats on a RECEIVER step are stored with a warning.
     */
    public BindResult bindSeat(String tenantId, ConfigActor owner, String departmentId, SeatBinding b) {
        LocalDate today = LocalDate.now(clock);
        StateTemplate t = template(tenantId, b.processKey(), today);
        ActorKind ownerKind = t.billProcess() ? ActorKind.DDO : ActorKind.HO;
        if (owner.kind() != ownerKind) {
            throw new OverlayRefusal(OverlayRefusal.NOT_PROCESS_OWNER, b.processKey() + " is configured by the "
                    + ownerKind + " (SD-567), not " + owner.kind());
        }
        if (!b.officeId().equals(owner.scopeId())) {
            throw new OverlayRefusal(OverlayRefusal.OUT_OF_JURISDICTION, owner.kind() + " of " + owner.scopeId()
                    + " cannot bind seats of " + b.officeId());
        }
        if (seats != null && !b.officeId().equals(seats.officeOf(tenantId, b.seatId()).orElse(null))) {
            throw new OverlayRefusal(OverlayRefusal.OUT_OF_JURISDICTION, "seat " + b.seatId() + " is not a seat of "
                    + b.officeId());
        }
        ProcessStep step = unstaffedProcess(tenantId, b.processKey(), departmentId, b.officeId(), today).steps()
                .stream().filter(s -> s.id().equals(b.stepId())).findFirst().orElseThrow(() ->
                        new OverlayRefusal(OverlayRefusal.INVALID, "no step " + b.stepId() + " in the process of "
                                + b.officeId()));
        List<String> warnings = new ArrayList<>();
        if (b.active()) {
            long others = store.bindings(tenantId, b.processKey(), b.officeId()).stream()
                    .filter(x -> x.active() && x.stepId().equals(b.stepId()) && !x.seatId().equals(b.seatId())).count();
            if (others > 0 && step.kind() == StepKind.APPROVER) {
                throw new OverlayRefusal(OverlayRefusal.SINGLE_HOLDER_ROLE, "step " + b.stepId() + " already has an "
                        + "active Approver seat in " + b.officeId() + " (one Approver per process, SD-574)");
            }
            if (others > 0 && step.kind() == StepKind.RECEIVER) {
                warnings.add("RECEIVER_MULTIPLE: step " + b.stepId() + " now has " + (others + 1)
                        + " active Receiver seats in " + b.officeId());
            }
        }
        store.putBinding(tenantId, b, owner.personId(), clock.instant());
        return new BindResult(warnings);
    }

    /**
     * Seat and holder for a new task of {@code stepId} of a running case, read now (SD-572, D-23 Q5): the current
     * active binding of the case's office and the seat's current holder. A step whose seat is no longer staffed is
     * refused ({@code 422 STEP_UNSTAFFED}) with an alert.
     */
    public TaskSeat seatForTask(String tenantId, String processKey, String fingerprint, String departmentId,
                                String officeId, String stepId) {
        EffectiveProcess p = resolveFrozen(tenantId, processKey, fingerprint);
        if (p.steps().stream().noneMatch(s -> s.id().equals(stepId))) {
            throw new OverlayRefusal(OverlayRefusal.INVALID, "step " + stepId + " is not in the case's process");
        }
        LocalDate today = LocalDate.now(clock);
        return staffedSeat(tenantId, processKey, officeId, stepId, today).orElseThrow(() -> {
            alerts.accept(new UnstaffedAlert(tenantId, processKey, departmentId, officeId, stepId,
                    List.of(ActorKind.HO, ActorKind.HOD)));
            return new OverlayRefusal(OverlayRefusal.STEP_UNSTAFFED, "step " + stepId + " has no staffed seat in "
                    + officeId);
        });
    }

    /** First active binding of the step whose seat has a holder on the day (any active binding without a directory). */
    private Optional<TaskSeat> staffedSeat(String tenantId, String processKey, String officeId, String stepId,
                                           LocalDate day) {
        for (SeatBinding b : store.bindings(tenantId, processKey, officeId)) {
            if (!b.active() || !b.stepId().equals(stepId)) {
                continue;
            }
            if (seats == null) {
                return Optional.of(new TaskSeat(b.seatId(), null));
            }
            Optional<String> holder = seats.holderOf(tenantId, b.seatId(), day);
            if (holder.isPresent()) {
                return Optional.of(new TaskSeat(b.seatId(), holder.get()));
            }
        }
        return Optional.empty();
    }

    private EffectiveProcess unstaffedProcess(String tenantId, String processKey, String departmentId, String officeId,
                                              LocalDate day) {
        LayerVersion l0 = store.inForce(tenantId, processKey, Layer.L0, "", day).orElseThrow(() ->
                new OverlayRefusal(OverlayRefusal.NO_TEMPLATE, "no active state template for " + processKey));
        return compose(processKey, l0,
                departmentId == null ? null : store.inForce(tenantId, processKey, Layer.L1, departmentId, day).orElse(null),
                store.inForce(tenantId, processKey, Layer.L2, officeId, day).orElse(null));
    }

    /**
     * The effective process of a running case from its frozen fingerprint: exactly the versions it started on, even
     * after newer versions became active. The content hash is re-checked (tampering refused).
     */
    public EffectiveProcess resolveFrozen(String tenantId, String processKey, String fingerprint) {
        int hashAt = fingerprint == null ? -1 : fingerprint.lastIndexOf('#');
        if (hashAt < 0) {
            throw new OverlayRefusal(OverlayRefusal.FINGERPRINT_MISMATCH, "malformed fingerprint");
        }
        LayerVersion[] parts = new LayerVersion[3];
        for (String ref : fingerprint.substring(0, hashAt).split(";")) {
            int colon = ref.indexOf(':');
            int at = ref.lastIndexOf('@');
            if (colon < 0 || at < colon) {
                throw new OverlayRefusal(OverlayRefusal.FINGERPRINT_MISMATCH, "malformed fingerprint part " + ref);
            }
            Layer layer = Layer.valueOf(ref.substring(0, colon));
            String scope = ref.substring(colon + 1, at);
            int version = Integer.parseInt(ref.substring(at + 1));
            parts[layer.ordinal()] = store.find(tenantId, processKey, layer, scope, version).orElseThrow(() ->
                    new OverlayRefusal(OverlayRefusal.FINGERPRINT_MISMATCH, "stored version missing: " + ref));
        }
        if (parts[0] == null) {
            throw new OverlayRefusal(OverlayRefusal.FINGERPRINT_MISMATCH, "fingerprint names no L0 version");
        }
        EffectiveProcess p = compose(processKey, parts[0], parts[1], parts[2]);
        if (!p.fingerprint().equals(fingerprint)) {
            throw new OverlayRefusal(OverlayRefusal.FINGERPRINT_MISMATCH, "stored versions no longer match " + fingerprint);
        }
        return p;
    }

    /** L0 steps in order; after each L0 step, the L1 inserts at its insertion points, then the L2 inserts. */
    static EffectiveProcess compose(String processKey, LayerVersion l0, LayerVersion l1, LayerVersion l2) {
        StateTemplate t = l0.template();
        List<ProcessStep> out = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (ProcessStep s : t.steps()) {
            add(out, ids, s);
            for (InsertionPoint p : t.insertionPoints()) {
                if (!p.afterStepId().equals(s.id())) {
                    continue;
                }
                for (LayerVersion lv : new LayerVersion[] {l1, l2}) {
                    if (lv == null) {
                        continue;
                    }
                    for (InsertedStep i : lv.inserts()) {
                        if (i.insertionPointId().equals(p.id())) {
                            add(out, ids, new ProcessStep(i.id(), i.kind(), i.roleCode(), lv.layer(), i.outcomes()));
                        }
                    }
                }
            }
        }
        for (LayerVersion lv : new LayerVersion[] {l1, l2}) {
            if (lv != null) {
                for (InsertedStep i : lv.inserts()) {
                    if (!ids.contains(i.id())) {
                        // the template in force no longer declares the point: refuse rather than drop a step
                        throw new OverlayRefusal(OverlayRefusal.INSERT_POINT_NOT_ALLOWED, lv.ref() + " step " + i.id()
                                + " has no insertion point " + i.insertionPointId() + " in " + l0.ref());
                    }
                }
            }
        }
        StringBuilder fp = new StringBuilder(l0.ref());
        if (l1 != null) {
            fp.append(';').append(l1.ref());
        }
        if (l2 != null) {
            fp.append(';').append(l2.ref());
        }
        fp.append('#').append(hash(canonical(out)).substring(0, 16));
        return new EffectiveProcess(processKey, out, fp.toString());
    }

    private static void add(List<ProcessStep> out, Set<String> ids, ProcessStep s) {
        if (!ids.add(s.id())) {
            throw new OverlayRefusal(OverlayRefusal.INVALID, "step id " + s.id() + " occurs twice in the effective process");
        }
        out.add(s);
    }

    // ------------------------------------------------------------------------------------------ helpers

    private StateTemplate template(String tenantId, String processKey, LocalDate date) {
        return store.inForce(tenantId, processKey, Layer.L0, "", date).map(LayerVersion::template).orElseThrow(() ->
                new OverlayRefusal(OverlayRefusal.NO_TEMPLATE, "no active state template for " + processKey
                        + " on " + date));
    }

    private static void requireKind(ConfigActor a, ActorKind kind, String what) {
        if (kind != null && a.kind() != kind) {
            throw new OverlayRefusal(OverlayRefusal.NOT_PROCESS_OWNER, a.kind() + " cannot " + what);
        }
    }

    static String canonical(List<ProcessStep> steps) {
        StringBuilder b = new StringBuilder();
        for (ProcessStep s : steps) {
            b.append(s.id()).append('|').append(s.kind()).append('|').append(s.roleCode()).append('|')
                    .append(s.layer()).append('|').append(new TreeSet<>(s.outcomes())).append('\n');
        }
        return b.toString();
    }

    static String hash(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
