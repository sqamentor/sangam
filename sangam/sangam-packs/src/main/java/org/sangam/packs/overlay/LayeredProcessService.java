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
import org.sangam.packs.overlay.LayerModel.StepKind;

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
 * <p>Held while SD-571 is re-asked (owner, via coordinator, 2026-11-24) - TODO, not built:
 * <ul>
 *   <li>Q1: who may declare insertion points (state cell only). Today an insert must name an insertion point of the
 *       L0 template because composition needs a place; who may add points is not enforced beyond L0 ownership.</li>
 *   <li>Q2: L2 removing/disabling an L1 step. Until answered such a request is refused as {@code 422 VALIDATION_FAILED
 *       (pending owner decision Q2)}: fail closed, but not yet the final G3 rule.</li>
 *   <li>Q3: single-Approver refusal (G7); Q5: seat binding read at task creation; Q6: per-office STEP_UNSTAFFED (G9).</li>
 *   <li>G5/G6 process ownership and jurisdiction (SD-567) are the next slice (GAP-PL-04).</li>
 * </ul>
 */
public final class LayeredProcessService {

    /** Process variable that holds the frozen fingerprint on the case. */
    public static final String FINGERPRINT_VARIABLE = "processFingerprint";

    private final OverlayStore store;
    private final Clock clock;

    public LayeredProcessService(OverlayStore store, Clock clock) {
        this.store = Objects.requireNonNull(store, "store");
        this.clock = Objects.requireNonNull(clock, "clock");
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
        List<String> touched = new ArrayList<>(change.removeStepIds());
        touched.addAll(change.disableStepIds());
        for (String id : touched) {
            if (l0Ids.contains(id)) {
                // G3 / P5: nobody below the state removes, skips or disables an L0 step
                throw new OverlayRefusal(OverlayRefusal.LOWER_LAYER_LOCKED, change.layer() + " cannot remove, skip or "
                        + "disable state step " + id);
            }
            if (change.layer() == Layer.L2 && l1Ids.contains(id)) {
                // TODO(D-23 Q2, SD-571 on hold): final rule is 409 LOWER_LAYER_LOCKED; until confirmed, fail closed
                throw new OverlayRefusal(OverlayRefusal.INVALID, "L2 cannot remove or disable department step " + id
                        + " (pending owner decision Q2)");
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
            // G1 structural part: an insert needs a place declared in L0.
            // TODO(D-23 Q1, SD-571 on hold): who may declare insertion points (state cell only) is not yet enforced.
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
        // TODO(D-23 Q6, SD-571 on hold): per-office STEP_UNSTAFFED check (G9) of inserted steps goes here.
        return compose(processKey, l0, l1.orElse(null), l2.orElse(null));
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
