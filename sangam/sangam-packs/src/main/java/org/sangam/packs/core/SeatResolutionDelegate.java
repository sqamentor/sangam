// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.core;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;

import org.operaton.bpm.engine.ProcessEngineException;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.Expression;
import org.operaton.bpm.engine.delegate.JavaDelegate;

import org.sangam.core.assignment.NextAssignee;
import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.port.SeatDirectory;

/**
 * Seat resolution by hierarchy, never by person (IX.5 rules 1 and 2). Field {@code op}:
 * <ul>
 *   <li>{@code ROLE}: {@code targetVar} = the seat with role {@code roleVar} (or {@code role}) serving the case office
 *       {@code officeId} (nearest ancestor); if none, the {@code fallbackSeat} (J-P1-E07 no-candidate fallback); with
 *       neither, the step is refused with {@code 422 SEAT_UNRESOLVED} (fail closed: never the role code as a pool);</li>
 *   <li>{@code ROLES}: maps a comma list of roles (variable {@code rolesVar}) to a comma list of seats in
 *       {@code targetVar} (the n-level recommendation chain, P2 "put up to" path); a role without a seat takes the
 *       fallback seat, else {@code 422 SEAT_UNRESOLVED};</li>
 *   <li>{@code CANDIDATES}: the eligible seats of role {@code role} today, excluding the initiator's seat and any seat
 *       the initiator holds (K5), as {@code <targetVar>Candidates}. The actor's pick (variable
 *       {@code sangamNextSeatId}, REST {@code nextSeatId}; alias {@code selectedSeat}) is re-validated against that
 *       list, recomputed here at commit, by {@link NextAssignee#choose} (S07, EV-M-1425): off the list is refused with
 *       {@code 422 NEXT_SEAT_NOT_ELIGIBLE}; one eligible seat and no pick takes it; several and no pick follow the field
 *       {@code whenSeveral} ({@code first} or {@code choice-required}, refused with
 *       {@code 422 NEXT_SEAT_CHOICE_REQUIRED}); with no candidate the fallback seat is used and
 *       {@code assignmentBasis=fallback}, and without one {@code 422 SEAT_UNRESOLVED};</li>
 *   <li>{@code ESCALATE}: {@code targetVar} = the reporting seat of the seat in {@code targetVar} (power forward,
 *       J-P3-E05);</li>
 *   <li>{@code EXCLUDE_ACTORS}: {@code targetVar} = the seats of the comma list in variable {@code seatsVar}, in that
 *       order, without every seat that an earlier actor of the case acted on or that an earlier actor holds today
 *       (substantive, additional charge or delegation), and {@code <targetVar>Count} = their number. The earlier
 *       actors are exactly those {@link SodGuardListener} compares a completion of step {@code step} with (field
 *       {@code steps}: the same filter as the task's SoD listener; empty = every earlier actor, including the
 *       initiator), so the task is never offered to a seat whose completion segregation of duties must refuse. A
 *       joint approval uses it: the seat that sanctioned the case already approved that payload and must not count as
 *       a second approval (SL-32, J-P1-E09). Then only the first seat of each current holder stays (one person
 *       holding two joint seats is one approval). Fewer than {@code min} (default 1) seats left is refused with
 *       {@code 422 SOD_VIOLATION} (fail closed: the two-approver control is never reduced to one).</li>
 * </ul>
 */
public class SeatResolutionDelegate implements JavaDelegate {

    private Expression op;
    private Expression role;
    private Expression roleVar;
    private Expression rolesVar;
    private Expression targetVar;
    private Expression fallbackSeat;
    private Expression seatsVar;
    private Expression step;
    private Expression steps;
    private Expression min;
    /** {@code true}: ignore the case variable {@code fallbackSeat}; only the {@code fallbackSeat} field may stand in. */
    private Expression strict;
    /**
     * CANDIDATES only (EV-M-1425): {@code first} or {@code choice-required} when several seats are eligible and no
     * pick was made; empty = the platform default {@value NextAssignee#PROPERTY} ({@code first}).
     */
    private Expression whenSeveral;

    @Override
    public void execute(DelegateExecution ex) {
        SeatDirectory dir = PackRuntime.seats();
        String tenant = Vars.tenant(ex);
        String office = Vars.str(ex, "officeId");
        String target = Vars.field(targetVar, ex, "resolvedSeat");
        // strict: only the model's own fallbackSeat field counts, never the case variable (an unstaffed role refuses)
        String fallback = Vars.fieldBool(strict, ex, false) ? Vars.field(fallbackSeat, ex)
                : Vars.field(fallbackSeat, ex, Vars.str(ex, "fallbackSeat"));
        switch (Vars.field(op, ex, "ROLE")) {
            case "ROLE" -> {
                String r = Vars.field(role, ex);
                if (r == null) {
                    r = Vars.str(ex, Vars.field(roleVar, ex, "competentRole"));
                }
                String seat = r == null ? null : dir.seatForRole(tenant, r, office).orElse(null);
                if (seat == null) {
                    seat = fallbackOrRefuse(fallback, r, office);
                    ex.setVariable("assignmentBasis", "fallback");
                } else {
                    ex.setVariable("assignmentBasis", "hierarchy");
                }
                ex.setVariable(target, seat);
                Vars.audit(ex, "TASK_ASSIGNED", Vars.map("role", r, "seat", seat,
                        "basis", Vars.str(ex, "assignmentBasis")));
            }
            case "ROLES" -> {
                List<String> seats = new ArrayList<>();
                for (String r : Vars.csv(Vars.str(ex, Vars.field(rolesVar, ex, "recommendationRoles")))) {
                    seats.add(dir.seatForRole(tenant, r, office).orElseGet(() -> fallbackOrRefuse(fallback, r, office)));
                }
                ex.setVariable(target, Vars.joinCsv(seats));
            }
            case "CANDIDATES" -> candidates(ex, dir, tenant, office, target, fallback);
            case "ESCALATE" -> {
                String cur = Vars.str(ex, target);
                String up = cur == null ? null : dir.escalationSeatOf(tenant, cur).orElse(null);
                if (up == null) {
                    up = fallback;
                }
                if (up == null) {
                    throw new ProcessEngineException("no higher seat above " + cur + " and no fallback seat");
                }
                ex.setVariable(target, up);
                Vars.audit(ex, "TASK_ASSIGNED", Vars.map("fromSeat", cur, "seat", up, "basis", "power-forward"));
            }
            case "EXCLUDE_ACTORS" -> excludeActors(ex, dir, tenant, target);
            default -> throw new ProcessEngineException("unknown seat op");
        }
    }

    /** Refusal code of a step for which no seat resolves and the pack names no fallback seat. */
    public static final String SEAT_UNRESOLVED = "422 SEAT_UNRESOLVED";

    /**
     * No seat of {@code role} serves {@code office}: the pack's fallback seat (J-P1-E07), else the step is refused with
     * {@value #SEAT_UNRESOLVED}. Never the role code: a role code as candidate group would offer the step to every
     * holder of the role in every office (IX.5 rule 1: a task goes to a seat, designation plus office).
     */
    static String fallbackOrRefuse(String fallback, String role, String office) {
        if (fallback != null && !fallback.isBlank()) {
            return fallback;
        }
        throw new ProcessEngineException(SEAT_UNRESOLVED + ": no seat of role " + role + " serves "
                + (office == null || office.isBlank() ? "the case (it names no officeId)" : "office " + office)
                + " and the pack names no fallbackSeat (IX.5 rules 1 and 2, J-P1-E07)");
    }

    /**
     * The seats of {@code pool}, in order, that none of {@code actors} acted on and none of them holds
     * ({@code holds.test(person, seat)}). Pure, so that the rule is tested without an engine.
     */
    static List<String> excludingActors(List<String> pool, List<SodGuardListener.EarlierActor> actors,
                                        BiPredicate<String, String> holds) {
        List<String> out = new ArrayList<>();
        for (String s : pool) {
            boolean acted = false;
            for (SodGuardListener.EarlierActor a : actors) {
                if (s.equals(a.seat()) || (a.person() != null && holds.test(a.person(), s))) {
                    acted = true;
                    break;
                }
            }
            if (!acted && !out.contains(s)) {
                out.add(s);
            }
        }
        return out;
    }

    /**
     * The seats in order, keeping only the first seat of each current holder ({@code holder.apply(seat)}; a seat
     * without a holder today stays): one person holding two joint seats (additional charge, delegation) is one
     * approval, so gets one instance (joint-approval rule: one seat, or one person, never counts as two approvals).
     * Pure, so that the rule is tested without an engine.
     */
    static List<String> firstSeatPerHolder(List<String> seats, Function<String, Optional<String>> holder) {
        List<String> out = new ArrayList<>();
        Set<String> people = new HashSet<>();
        for (String s : seats) {
            String p = holder.apply(s).orElse(null);
            if (p == null || people.add(p)) {
                out.add(s);
            }
        }
        return out;
    }

    private void excludeActors(DelegateExecution ex, SeatDirectory dir, String tenant, String target) {
        String poolVar = Vars.field(seatsVar, ex);
        if (poolVar == null) {
            throw new ProcessEngineException("seat op EXCLUDE_ACTORS needs the field seatsVar");
        }
        List<String> pool = Vars.csv(Vars.str(ex, poolVar));
        String forStep = Vars.field(step, ex, "");
        List<SodGuardListener.EarlierActor> actors = SodGuardListener.earlierActors(
                Set.copyOf(Vars.csv(Vars.field(steps, ex))), forStep, Vars.str(ex, Vars.INITIATOR_PERSON),
                Vars.str(ex, Vars.INITIATOR_SEAT), Vars.jsonList(ex, Vars.ACTOR_LOG));
        LocalDate today = Vars.today(tenant);
        List<String> out = firstSeatPerHolder(
                excludingActors(pool, actors, (p, s) -> dir.holding(tenant, p, s, today).isPresent()),
                s -> dir.holderOf(tenant, s, today));
        List<String> excluded = new ArrayList<>(pool);
        excluded.removeAll(out);
        int need = Integer.parseInt(Vars.field(min, ex, "1").trim());
        if (out.size() < need) {
            throw new ProcessEngineException("422 SOD_VIOLATION: " + poolVar + " " + pool + " leaves " + out.size()
                    + " seat(s) for " + forStep + " after the earlier actors of the case (" + excluded + "); "
                    + need + " needed (IX.5 rule 5)");
        }
        ex.setVariable(target, Vars.joinCsv(out));
        ex.setVariable(target + "Count", out.size());
        Vars.audit(ex, "TASK_ASSIGNED", Vars.map("seats", out, "excluded", excluded, "step", forStep,
                "basis", "excluding earlier actors"));
    }

    /**
     * The eligible seats of {@code role} under {@code office} on {@code day}, without the initiator's seat and any seat
     * the initiator holds (K5). The one rule both the step (at commit) and the candidates preview
     * ({@link SeatResolutionPreviewRule}) apply.
     */
    static List<String> eligibleCandidates(SeatDirectory dir, String tenant, String role, String office,
                                           String initiator, String initiatorSeat, LocalDate day) {
        List<String> out = new ArrayList<>();
        if (role == null) {
            return out;
        }
        for (String s : dir.eligibleSeats(tenant, role, office, day)) {
            if (s.equals(initiatorSeat)) {
                continue;
            }
            String holder = dir.holderOf(tenant, s, day).orElse(null);
            if (holder != null && holder.equals(initiator)) {
                continue;
            }
            out.add(s);
        }
        return out;
    }

    /** The role the CANDIDATES op lists: the field {@code role}, else the variable named by {@code roleVar}. */
    static String candidateRole(String roleField, String roleVarField, Function<String, String> var) {
        return roleField != null ? roleField : var.apply(roleVarField == null ? "checkerRole" : roleVarField);
    }

    private void candidates(DelegateExecution ex, SeatDirectory dir, String tenant, String office, String target,
                            String fallback) {
        String r = candidateRole(Vars.field(role, ex), Vars.field(roleVar, ex), n -> Vars.str(ex, n));
        LocalDate today = Vars.today(tenant);
        List<String> out = eligibleCandidates(dir, tenant, r, office, Vars.str(ex, Vars.INITIATOR_PERSON),
                Vars.str(ex, Vars.INITIATOR_SEAT), today);
        ex.setVariable(target + "Candidates", Vars.joinCsv(out));
        // EV-M-1425: one carrier (sangamNextSeatId, REST nextSeatId), selectedSeat as alias; consumed here
        java.util.Map<String, Object> picks = new java.util.HashMap<>();
        picks.put(NextAssignee.PICK, ex.getVariable(NextAssignee.PICK));
        picks.put(NextAssignee.LEGACY_PICK, ex.getVariable(NextAssignee.LEGACY_PICK));
        String selected = NextAssignee.pick(picks);
        String reason = Vars.str(ex, NextAssignee.PICK_REASON);
        if (ex.hasVariable(NextAssignee.PICK)) {
            ex.removeVariable(NextAssignee.PICK);
        }
        if (ex.hasVariable(NextAssignee.PICK_REASON)) {
            ex.removeVariable(NextAssignee.PICK_REASON);
        }
        String initiator = Vars.str(ex, Vars.INITIATOR_PERSON);
        if (selected != null && !out.contains(selected) && (selected.equals(Vars.str(ex, Vars.INITIATOR_SEAT))
                || (initiator != null && initiator.equals(dir.holderOf(tenant, selected, today).orElse(null))))) {
            // the initiator's own seat: a segregation-of-duties refusal, as before EV-M-1425
            throw new ProcessEngineException("422 SOD_VIOLATION: selected seat " + selected
                    + " is the initiator's seat or held by the initiator (eligible: " + out + ")");
        }
        NextAssignee.WhenSeveral mode = NextAssignee.effective(Vars.field(whenSeveral, ex));
        String chosen;
        String basis;
        if (out.isEmpty() && selected != null && selected.equals(fallback)) {
            selected = null; // nobody eligible: the fallback seat is the list, so picking it is picking the only seat
        }
        try {
            NextAssignee.Choice c = NextAssignee.choose(out, selected, mode).orElse(null);
            if (c != null) {
                chosen = c.seat();
                basis = c.basis();
            } else {
                chosen = fallbackOrRefuse(fallback, r, office);
                basis = "fallback";
            }
        } catch (NextAssignee.Refused e) {
            throw new ProcessEngineException(e.getMessage(), e);
        }
        ex.setVariable(target, chosen);
        ex.setVariable("assignmentBasis", basis);
        Map<String, Object> a = new java.util.LinkedHashMap<>();
        a.put("seat", chosen);
        a.put("basis", basis);
        a.put("candidates", out.size());
        a.put("whenSeveral", mode.wire());
        if (reason != null && "explicit selection".equals(basis)) {
            a.put("reason", reason);
        }
        Vars.audit(ex, "TASK_ASSIGNED", a);
    }
}
