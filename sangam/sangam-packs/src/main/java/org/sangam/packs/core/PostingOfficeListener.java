// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.core;

import java.time.LocalDate;
import java.util.Set;
import java.util.TreeMap;

import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.ExecutionListener;

import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.port.SeatHolding;

/**
 * Process start listener of a pack whose cases a person starts for himself, on no seat (a self-service request: the
 * person is the subject of the case, not an office acting on it). Such a case names no {@code officeId}, and IX.5 rule
 * 7 ({@link PackStartListener#assignStarterOffice}) has no starting seat to take one from, so the first seat step would
 * be refused ({@code 422 SEAT_UNRESOLVED}). EV-M-1501 (owner decision, W-09): the pack gives such a case the office of
 * the starter's current posting.
 *
 * <p>Rules, all fail closed (nothing is invented; the case then stays without an office and the first seat step is
 * refused exactly as before):
 * <ul>
 *   <li>a case that names an {@code officeId}, or whose starter acts on a seat ({@code actingSeat}), is left alone
 *       (rule 7 applies to the latter);</li>
 *   <li>a process joining its caller's case (IFT-6) is left alone: the caller's case already has its office;</li>
 *   <li>the starter is the authenticated initiator ({@code initiatorPerson}, else Operaton's {@code initiator}), never a
 *       form field such as {@code employeeId}, so a request cannot be routed to another person's office;</li>
 *   <li>the current posting is the starter's substantive holdings valid today in the case's tenant (an additional
 *       charge or a delegation is not a posting); their seats must lie in exactly one office. No posting, a seat
 *       without an office, or postings in two offices leave the case without an office;</li>
 *   <li>the assignment is audited as {@code CASE_OFFICE_ASSIGNED} with {@code basis = "starter's posting"}.</li>
 * </ul>
 *
 * <p>Declared in the model before {@link PackStartListener}, so the case's profile binds with that office.
 */
public class PostingOfficeListener implements ExecutionListener {

    /** Audit basis of an office taken from the starter's posting. */
    public static final String BASIS = "starter's posting";

    @Override
    public void notify(DelegateExecution ex) {
        assignPostingOffice(ex, Vars.tenant(ex), Vars.today(Vars.tenant(ex)));
    }

    static void assignPostingOffice(DelegateExecution ex, String tenant, LocalDate today) {
        if (!blank(Vars.str(ex, "officeId")) || !blank(Vars.str(ex, "actingSeat"))
                || PackStartListener.joinsCallersCase(ex)) {
            return;
        }
        String person = Vars.str(ex, Vars.INITIATOR_PERSON);
        if (blank(person)) {
            person = Vars.str(ex, "initiator");
        }
        if (blank(person)) {
            return;
        }
        TreeMap<String, String> seatByOffice = new TreeMap<>();
        for (SeatHolding h : PackRuntime.seats().holdingsOf(tenant, person, today)) {
            if (h.basis() != SeatHolding.Basis.SUBSTANTIVE || !h.validOn(today)) {
                continue;
            }
            String office = PackRuntime.seats().officeOf(tenant, h.seatId()).orElse(null);
            if (blank(office)) {
                return; // a posting whose office is unknown: no office is guessed
            }
            seatByOffice.putIfAbsent(office, h.seatId());
        }
        Set<String> offices = seatByOffice.keySet();
        if (offices.size() != 1) {
            return; // no posting, or postings in two offices: ambiguous, nothing is invented
        }
        String office = seatByOffice.firstKey();
        ex.setVariable("officeId", office);
        Vars.audit(ex, "CASE_OFFICE_ASSIGNED", Vars.map("officeId", office, "seat", seatByOffice.get(office),
                "person", person, "basis", BASIS));
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
