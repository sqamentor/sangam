// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.overlay;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Data model of the three-layer process model of D-23 section 1 (SD-565, SD-566, SD-567, SD-571; GAP-PL-03/04/05).
 *
 * <pre>
 * L0 state template (state IFMS cell)  -- insert-only -->  L1 department steps (HOD; AD approves)
 *                                        -- insert-only -->  L2 office steps (HO, or DDO for own bill processes; HOD approves)
 * effective process = L0 + L1 inserts + L2 inserts, resolved at case start and frozen for that case (fingerprint)
 * </pre>
 *
 * Common core only: role codes, process keys and insertion points are data of the State's settings pack (Rule 13).
 */
public final class LayerModel {

    private LayerModel() {
    }

    /** The three layers (D-23 section 1.2). */
    public enum Layer { L0, L1, L2 }

    /**
     * Kind of a step. MAKER, CHECKER, APPROVER and RECEIVER are the state minimum (L0 only, G4); an inserted step is
     * always a CHECK (an extra check level between state levels, SD-565 B).
     */
    public enum StepKind { MAKER, CHECKER, APPROVER, RECEIVER, CHECK }

    /** Outcomes of a step; an inserted step may only forward, return or hold (G2). */
    public enum Outcome {
        FORWARD, RETURN, HOLD, APPROVE, REJECT_FINAL;

        public static final Set<Outcome> INSERTABLE = Set.copyOf(EnumSet.of(FORWARD, RETURN, HOLD));
    }

    /** Lifecycle of a layer version (D-23 section 1.5). Only ACTIVE versions take part in resolution. */
    public enum Status { DRAFT, SUBMITTED, APPROVED, ACTIVE, RETIRED }

    /** Who configures (G5, G6): the actor's desk kind and the scope it holds (office, DDO code or department). */
    public enum ActorKind { STATE_CELL, AD, HOD, HO, DDO }

    /** One step of a template or of the effective process. */
    public record ProcessStep(String id, StepKind kind, String roleCode, Layer layer, Set<Outcome> outcomes) {
        public ProcessStep {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(roleCode, "roleCode");
            Objects.requireNonNull(layer, "layer");
            outcomes = outcomes == null ? Set.of() : Set.copyOf(outcomes);
        }

        public static ProcessStep l0(String id, StepKind kind, String roleCode) {
            Set<Outcome> o = kind == StepKind.APPROVER ? Set.of(Outcome.APPROVE, Outcome.RETURN, Outcome.REJECT_FINAL)
                    : Outcome.INSERTABLE;
            return new ProcessStep(id, kind, roleCode, Layer.L0, o);
        }
    }

    /** A state-declared place, directly after L0 step {@code afterStepId}, where overlays may insert (G1, Q1). */
    public record InsertionPoint(String id, String afterStepId) {
        public InsertionPoint {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(afterStepId, "afterStepId");
        }
    }

    /**
     * A step an L1/L2 overlay inserts. {@code kind} and {@code outcomes} are carried as requested so that a request
     * asking for more than a CHECK with forward/return/hold is refused explicitly (G2, G4), never silently narrowed.
     */
    public record InsertedStep(String id, String insertionPointId, String roleCode, StepKind kind, Set<Outcome> outcomes) {
        public InsertedStep {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(insertionPointId, "insertionPointId");
            Objects.requireNonNull(roleCode, "roleCode");
            kind = kind == null ? StepKind.CHECK : kind;
            outcomes = outcomes == null ? Outcome.INSERTABLE : Set.copyOf(outcomes);
        }

        public static InsertedStep check(String id, String insertionPointId, String roleCode) {
            return new InsertedStep(id, insertionPointId, roleCode, StepKind.CHECK, Outcome.INSERTABLE);
        }
    }

    /**
     * Layer 0, the state template. Exactly one APPROVER step (G7, Q3); insertion points follow L0 steps.
     * {@code billProcess} decides the configuring owner (G5, SD-567).
     */
    public record StateTemplate(String processKey, List<ProcessStep> steps, List<InsertionPoint> insertionPoints,
                                boolean billProcess) {
        public StateTemplate {
            Objects.requireNonNull(processKey, "processKey");
            steps = List.copyOf(steps);
            insertionPoints = insertionPoints == null ? List.of() : List.copyOf(insertionPoints);
            Set<String> ids = new HashSet<>();
            for (ProcessStep s : steps) {
                if (s.layer() != Layer.L0) {
                    throw new OverlayRefusal(OverlayRefusal.INVALID, "template step " + s.id() + " is not an L0 step");
                }
                if (!ids.add(s.id())) {
                    throw new OverlayRefusal(OverlayRefusal.INVALID, "duplicate template step " + s.id());
                }
            }
            // TODO(D-23 Q3, SD-571 on hold): single-Approver refusal (G7) once the owner re-confirms Q3.
            Set<String> points = new HashSet<>();
            for (InsertionPoint p : insertionPoints) {
                if (!ids.contains(p.afterStepId())) {
                    throw new OverlayRefusal(OverlayRefusal.INVALID, "insertion point " + p.id()
                            + " follows unknown step " + p.afterStepId());
                }
                if (!points.add(p.id())) {
                    throw new OverlayRefusal(OverlayRefusal.INVALID, "duplicate insertion point " + p.id());
                }
            }
        }

        public boolean hasInsertionPoint(String id) {
            return insertionPoints.stream().anyMatch(p -> p.id().equals(id));
        }
    }

    /**
     * A proposed L1/L2 change: the complete insert set of the new version of that layer for {@code scopeId}
     * (department for L1, office or DDO code for L2), plus any explicit removals or disables a request carries. The
     * guards refuse every removal or disable of a lower-layer step (G3); own-layer steps are dropped simply by leaving
     * them out of {@code inserts}.
     */
    public record OverlayChange(String processKey, Layer layer, String scopeId, List<InsertedStep> inserts,
                                List<String> removeStepIds, List<String> disableStepIds) {
        public OverlayChange {
            Objects.requireNonNull(processKey, "processKey");
            Objects.requireNonNull(layer, "layer");
            Objects.requireNonNull(scopeId, "scopeId");
            inserts = inserts == null ? List.of() : List.copyOf(inserts);
            removeStepIds = removeStepIds == null ? List.of() : List.copyOf(removeStepIds);
            disableStepIds = disableStepIds == null ? List.of() : List.copyOf(disableStepIds);
        }

        public static OverlayChange inserts(String processKey, Layer layer, String scopeId, InsertedStep... steps) {
            return new OverlayChange(processKey, layer, scopeId, List.of(steps), List.of(), List.of());
        }
    }

    /** The configuring actor: person, desk kind and the scope id of that desk (office, DDO code, department). */
    public record ConfigActor(String personId, ActorKind kind, String scopeId) {
        public ConfigActor {
            Objects.requireNonNull(personId, "personId");
            Objects.requireNonNull(kind, "kind");
        }
    }

    /**
     * One stored version of a layer (PROC_LAYER_VERSION). For L0 {@code scopeId} is "" and {@code template} is set;
     * for L1/L2 {@code inserts} holds the complete insert set of that version. Audit: maker, checker, times, content
     * hash (D-23 section 1.6).
     */
    public record LayerVersion(String processKey, Layer layer, String scopeId, int version, Status status,
                               LocalDate effectiveFrom, StateTemplate template, List<InsertedStep> inserts,
                               String contentHash, String makerId, Instant createdAt, String checkerId,
                               Instant approvedAt) {
        public LayerVersion {
            Objects.requireNonNull(processKey, "processKey");
            Objects.requireNonNull(layer, "layer");
            scopeId = scopeId == null ? "" : scopeId;
            inserts = inserts == null ? List.of() : List.copyOf(inserts);
        }

        public LayerVersion activated(String checker, Instant at, LocalDate from) {
            return new LayerVersion(processKey, layer, scopeId, version, Status.ACTIVE, from, template, inserts,
                    contentHash, makerId, createdAt, checker, at);
        }

        /** Key part used in a fingerprint: {@code L1:<scope>@<version>}. */
        public String ref() {
            return layer + ":" + scopeId + "@" + version;
        }
    }

    // TODO(D-23 Q5/Q6, SD-571 on hold): SeatBinding (who sits on an inserted step per office), read at task creation,
    // and the per-office STEP_UNSTAFFED block (G9) are not built until the owner re-confirms Q5 and Q6.
}
