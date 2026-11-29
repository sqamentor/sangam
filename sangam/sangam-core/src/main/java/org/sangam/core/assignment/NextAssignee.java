// SPDX-License-Identifier: Apache-2.0
package org.sangam.core.assignment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Choosing who gets the next step (EV-M-1425, contract C-1). Sector-neutral: core knows only "the candidate list the
 * model's own resolution rule computes" and "the assignee the actor chose"; which roles, offices or stages make up
 * the list stays in the model and its data.
 *
 * <h2>One carrier</h2>
 * The actor's pick travels in the process variable {@value #PICK} (REST {@code completeTask.nextSeatId}). The older
 * pack variable {@value #LEGACY_PICK} is read as an alias when {@value #PICK} is not set. The resolution step that
 * applies the pick consumes {@value #PICK}, so a pick never leaks to a later step.
 *
 * <h2>Rule at the step</h2>
 * {@link #choose}: a pick on the list wins; a pick off the list is refused with {@value #NOT_ELIGIBLE}; exactly one
 * eligible seat and no pick assigns it; several and no pick follow {@link WhenSeveral} ({@code first}, the default,
 * or {@code choice-required}, refused with {@value #CHOICE_REQUIRED}); none returns empty (the step's own fallback).
 *
 * <h2>Preview</h2>
 * A {@link Rule} (found by {@link ServiceLoader} or {@link #register}) computes, for one resolution element of a model,
 * the same list the element computes at run time, so the candidates API shows exactly what the commit will accept.
 */
public final class NextAssignee {

    /** Process variable carrying the actor's pick (REST {@code nextSeatId}); the single source of truth. */
    public static final String PICK = "sangamNextSeatId";
    /** Process variable carrying the actor's reason for the pick (REST {@code nextSeatReason}). */
    public static final String PICK_REASON = "sangamNextSeatReason";
    /** Older pack variable for the pick, read only when {@value #PICK} is not set. */
    public static final String LEGACY_PICK = "selectedSeat";

    /** Refusal code: the pick is not on the list the step computes at commit. */
    public static final String NOT_ELIGIBLE = "NEXT_SEAT_NOT_ELIGIBLE";
    /** Refusal code: several seats are eligible, the step requires a choice and none was made. */
    public static final String CHOICE_REQUIRED = "NEXT_SEAT_CHOICE_REQUIRED";

    /** Platform-wide default for several eligible seats and no pick: {@code first} or {@code choice-required}. */
    public static final String PROPERTY = "sangam.engine.next-assignee.when-several";

    /** What a step does when several seats are eligible and no pick was made. */
    public enum WhenSeveral {
        /** Take the first eligible seat (the behaviour before EV-M-1425; the default). */
        FIRST("first"),
        /** Refuse the completion with {@value NextAssignee#CHOICE_REQUIRED}. */
        CHOICE_REQUIRED("choice-required");

        private final String wire;

        WhenSeveral(String wire) {
            this.wire = wire;
        }

        public String wire() {
            return wire;
        }

        /** Parses {@code first} / {@code choice-required} (case and {@code _}/{@code -} insensitive); blank is null. */
        public static WhenSeveral parse(String s) {
            if (s == null || s.isBlank()) {
                return null;
            }
            String n = s.trim().toLowerCase(Locale.ROOT).replace('_', '-');
            for (WhenSeveral w : values()) {
                if (w.wire.equals(n)) {
                    return w;
                }
            }
            throw new IllegalArgumentException("unknown " + PROPERTY + " value '" + s
                    + "' (expected first or choice-required)");
        }
    }

    private static volatile WhenSeveral configuredDefault;

    private NextAssignee() {
    }

    /** Sets the platform default (from {@value #PROPERTY}); null returns to the system property, else {@code first}. */
    public static void setDefaultWhenSeveral(WhenSeveral w) {
        configuredDefault = w;
    }

    /** The platform default: the configured value, else the system property {@value #PROPERTY}, else {@code first}. */
    public static WhenSeveral defaultWhenSeveral() {
        WhenSeveral w = configuredDefault;
        if (w != null) {
            return w;
        }
        WhenSeveral p = WhenSeveral.parse(System.getProperty(PROPERTY));
        return p == null ? WhenSeveral.FIRST : p;
    }

    /** The step's own setting if given, else the platform default. */
    public static WhenSeveral effective(String stepSetting) {
        WhenSeveral w = WhenSeveral.parse(stepSetting);
        return w == null ? defaultWhenSeveral() : w;
    }

    /** The pick from the variables: {@value #PICK}, else the alias {@value #LEGACY_PICK}; blank is no pick. */
    public static String pick(Map<String, ?> vars) {
        String p = text(vars.get(PICK));
        return p != null ? p : text(vars.get(LEGACY_PICK));
    }

    private static String text(Object o) {
        if (o == null) {
            return null;
        }
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }

    /** The chosen seat and why ({@code explicit selection}, {@code only eligible}, {@code first eligible}). */
    public record Choice(String seat, String basis) {
    }

    /** A coded refusal ({@link #code()} is {@value #NOT_ELIGIBLE} or {@value #CHOICE_REQUIRED}); HTTP status 422. */
    public static final class Refused extends RuntimeException {
        private final String code;

        public Refused(String code, String detail) {
            super("422 " + code + ": " + detail);
            this.code = code;
        }

        public String code() {
            return code;
        }
    }

    /**
     * The rule at the step. Pure, so the same rule runs in the engine at commit and in tests.
     *
     * @return the choice, or empty when nothing is eligible and nothing was picked (the step applies its fallback)
     * @throws Refused {@value #NOT_ELIGIBLE} for a pick off the list (also when the list is empty),
     *                 {@value #CHOICE_REQUIRED} for several eligible, no pick and {@link WhenSeveral#CHOICE_REQUIRED}
     */
    public static Optional<Choice> choose(List<String> eligible, String pick, WhenSeveral whenSeveral) {
        if (pick != null) {
            if (eligible.contains(pick)) {
                return Optional.of(new Choice(pick, "explicit selection"));
            }
            throw new Refused(NOT_ELIGIBLE, "the chosen seat " + pick + " is not eligible for the next step "
                    + "(eligible now: " + eligible + ")");
        }
        if (eligible.isEmpty()) {
            return Optional.empty();
        }
        if (eligible.size() == 1) {
            return Optional.of(new Choice(eligible.get(0), "only eligible"));
        }
        if (whenSeveral == WhenSeveral.CHOICE_REQUIRED) {
            throw new Refused(CHOICE_REQUIRED, eligible.size() + " seats are eligible for the next step and the step "
                    + "requires a choice (send nextSeatId; eligible now: " + eligible + ")");
        }
        return Optional.of(new Choice(eligible.get(0), "first eligible"));
    }

    // ------------------------------------------------------------------ preview

    /** How a next step's assignee is known. */
    public enum Status {
        /** The step lets the actor choose from {@code seats} (the pick is validated against them at commit). */
        CHOICE,
        /** The step resolves exactly the seats listed, with no choice; a pick must be one of them. */
        FIXED,
        /** The next step cannot be determined now; {@code reasonCode} says why. A pick is validated at the step. */
        UNDETERMINED,
        /** The next step carries no seat resolution (left to the engine's own assignment). */
        NO_SEAT_RESOLUTION,
        /** The process ends after this step. */
        NO_NEXT_STEP
    }

    /** Reason codes of {@link Status#UNDETERMINED}. */
    public static final String GATEWAY_UNDECIDED = "GATEWAY_UNDECIDED";
    public static final String WAIT_STATE_BEFORE_STEP = "WAIT_STATE_BEFORE_STEP";
    public static final String DATA_NOT_SUBMITTED = "DATA_NOT_SUBMITTED";
    public static final String RESOLVED_AT_STEP = "RESOLVED_AT_STEP";
    public static final String MODEL_NOT_READABLE = "MODEL_NOT_READABLE";

    /**
     * The next step's assignee preview.
     *
     * @param stepId      the model element that resolves the seat (null when none)
     * @param whenSeveral the setting the step applies with several eligible and no pick (null when not a choice)
     */
    public record Preview(Status status, String reasonCode, String stepId, WhenSeveral whenSeveral,
                          List<String> seats) {
        public Preview {
            seats = seats == null ? List.of() : List.copyOf(seats);
        }

        public static Preview undetermined(String reasonCode, String stepId) {
            return new Preview(Status.UNDETERMINED, reasonCode, stepId, null, List.of());
        }

        /** True when the step has a list that a pick must be on. */
        public boolean hasList() {
            return status == Status.CHOICE || status == Status.FIXED;
        }
    }

    /**
     * A resolution element of a model that can be previewed. Implementations live with the element (for example the
     * pack seat resolution delegate) and compute exactly what the element computes at run time.
     */
    public interface Rule {
        /** True when this rule previews the element implemented by {@code implementation} with these fields. */
        boolean handles(String implementation, Map<String, String> fields);

        /**
         * The preview for the element.
         *
         * @param fields the element's configuration fields; a field written as {@code ${name}} is resolved by the
         *               caller from {@code vars} when the variable is set
         * @param vars   the case variables as the step will see them (current plus submitted)
         */
        Preview preview(String tenantId, String stepId, Map<String, String> fields, Map<String, Object> vars);
    }

    private static final List<Rule> REGISTERED = new CopyOnWriteArrayList<>();
    private static volatile List<Rule> loaded;

    /** Registers a rule (tests, hosts without {@link ServiceLoader}). */
    public static void register(Rule rule) {
        REGISTERED.add(rule);
    }

    /** Removes a registered rule. */
    public static void unregister(Rule rule) {
        REGISTERED.remove(rule);
    }

    /** The rule for an element, if any: registered rules first, then {@link ServiceLoader} ones. */
    public static Optional<Rule> ruleFor(String implementation, Map<String, String> fields) {
        if (implementation == null) {
            return Optional.empty();
        }
        for (Rule r : REGISTERED) {
            if (r.handles(implementation, fields)) {
                return Optional.of(r);
            }
        }
        for (Rule r : serviceRules()) {
            if (r.handles(implementation, fields)) {
                return Optional.of(r);
            }
        }
        return Optional.empty();
    }

    private static List<Rule> serviceRules() {
        List<Rule> l = loaded;
        if (l == null) {
            List<Rule> found = new ArrayList<>();
            ServiceLoader.load(Rule.class, NextAssignee.class.getClassLoader()).forEach(found::add);
            l = List.copyOf(found);
            loaded = l;
        }
        return l;
    }
}
