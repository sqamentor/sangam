// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.core;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.sangam.core.assignment.NextAssignee;
import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.port.SeatDirectory;

/**
 * Candidates preview of {@link SeatResolutionDelegate} (EV-M-1425): the list the step computes at commit, with the
 * same functions ({@link SeatResolutionDelegate#eligibleCandidates}, the same fallback and the same
 * {@code whenSeveral} setting), so the candidates API never offers a seat the commit refuses. Op {@code CANDIDATES} is
 * a choice; op {@code ROLE} resolves one seat with no choice. Other ops are not previewed.
 * Registered through {@code META-INF/services/org.sangam.core.assignment.NextAssignee$Rule}.
 */
public final class SeatResolutionPreviewRule implements NextAssignee.Rule {

    /** No seat resolves and no fallback seat is named: the step refuses with {@code 422 SEAT_UNRESOLVED}. */
    public static final String SEAT_UNRESOLVED = "SEAT_UNRESOLVED";

    @Override
    public boolean handles(String implementation, Map<String, String> fields) {
        if (!SeatResolutionDelegate.class.getName().equals(implementation)) {
            return false;
        }
        String op = fields.getOrDefault("op", "ROLE");
        return "CANDIDATES".equals(op) || "ROLE".equals(op);
    }

    @Override
    public NextAssignee.Preview preview(String tenantId, String stepId, Map<String, String> fields,
                                        Map<String, Object> vars) {
        SeatDirectory dir = PackRuntime.seats();
        String office = str(vars, "officeId");
        boolean strict = Boolean.parseBoolean(String.valueOf(fields.getOrDefault("strict", "false")).trim());
        String fallback = blankToNull(fields.get("fallbackSeat"));
        if (fallback == null && !strict) {
            fallback = str(vars, "fallbackSeat");
        }
        String op = fields.getOrDefault("op", "ROLE");
        if ("ROLE".equals(op)) {
            String role = blankToNull(fields.get("role"));
            if (role == null) {
                role = str(vars, fields.getOrDefault("roleVar", "competentRole"));
            }
            if (role == null) {
                return NextAssignee.Preview.undetermined(NextAssignee.DATA_NOT_SUBMITTED, stepId);
            }
            String seat = dir.seatForRole(tenantId, role, office).orElse(fallback);
            return new NextAssignee.Preview(NextAssignee.Status.FIXED, seat == null ? SEAT_UNRESOLVED : null, stepId,
                    null, seat == null ? List.of() : List.of(seat));
        }
        String role = SeatResolutionDelegate.candidateRole(blankToNull(fields.get("role")),
                blankToNull(fields.get("roleVar")), n -> str(vars, n));
        if (role == null) {
            return NextAssignee.Preview.undetermined(NextAssignee.DATA_NOT_SUBMITTED, stepId);
        }
        LocalDate today = Vars.today(tenantId);
        List<String> out = SeatResolutionDelegate.eligibleCandidates(dir, tenantId, role, office,
                str(vars, Vars.INITIATOR_PERSON), str(vars, Vars.INITIATOR_SEAT), today);
        NextAssignee.WhenSeveral mode = NextAssignee.effective(fields.get("whenSeveral"));
        if (out.isEmpty()) {
            return new NextAssignee.Preview(NextAssignee.Status.FIXED, fallback == null ? SEAT_UNRESOLVED : null,
                    stepId, null, fallback == null ? List.of() : List.of(fallback));
        }
        return new NextAssignee.Preview(NextAssignee.Status.CHOICE, null, stepId, mode, out);
    }

    private static String str(Map<String, Object> vars, String name) {
        Object v = name == null ? null : vars.get(name);
        return v == null ? null : blankToNull(v.toString());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
