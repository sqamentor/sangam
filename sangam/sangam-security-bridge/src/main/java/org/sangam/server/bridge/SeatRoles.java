// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.bridge;

import java.sql.Connection;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.sangam.core.security.SecurityIdentity;
import org.sangam.rest.port.ApiProblem;
import org.sangam.security.SangamSecurity;

/**
 * SD-669 F5: a seat's roles are its seat: role bindings. A given role list is persisted exactly (missing roles bound,
 * extra ones unbound) in the caller's transaction; a role that is no defined role of the tenant is refused (409
 * UNKNOWN_ROLE), never dropped.
 */
final class SeatRoles {

    private SeatRoles() {
    }

    static void apply(SangamSecurity security, Connection c, SecurityIdentity actor, String seatId, List<String> roles,
                      Instant now) {
        Set<String> wanted = new TreeSet<>();
        for (String r : roles) {
            if (r == null || r.isBlank()) {
                throw ApiProblem.badRequest("VALIDATION_FAILED", "a seat role is a role id").with("field", "roles");
            }
            wanted.add(r.trim());
        }
        Map<String, String> held = security.seats().roleBindingsOf(c, actor.tenantId(), seatId, now);
        for (Map.Entry<String, String> b : held.entrySet()) {
            if (!wanted.contains(b.getValue())) {
                security.roles().unbind(c, actor, b.getKey());
            }
        }
        for (String r : wanted) {
            if (!held.containsValue(r)) {
                security.roles().bind(c, actor, r, SecurityIdentity.SEAT + seatId, now, null);
            }
        }
    }
}
