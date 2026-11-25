// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * SD-593: the tenant's role grants as data (tables {@code GRANT_ROLE} and {@code GRANT_ASSIGNMENT}). A role is a set of
 * catalogue permissions; an assignment gives a role to a principal or a group for an effective date range. Every
 * method takes the tenant explicitly and never reads or changes a row of another tenant; a blank tenant is refused
 * before any statement.
 */
public interface RoleGrantPort {

    /**
     * One role of a tenant.
     *
     * @param key         tenant-unique key
     * @param name        display name
     * @param permissions catalogue permissions the role confers when ACTIVE
     * @param state       PENDING, ACTIVE, REJECTED or REVOKED
     * @param requestedBy principal who last saved it
     * @param decidedBy   principal who approved, rejected or revoked it; null otherwise
     * @param version     row version, 1 on creation
     * @param updatedAt   database time of the last change
     */
    record Role(String key, String name, List<String> permissions, String state, String requestedBy, String decidedBy,
                int version, Instant updatedAt) {
    }

    /**
     * One assignment of a role.
     *
     * @param id          server-assigned id
     * @param roleKey     the role
     * @param subjectType PRINCIPAL or GROUP
     * @param subjectId   principal id or group id
     * @param validFrom   first instant in force (inclusive)
     * @param validTo     end of validity (exclusive); null for open-ended
     * @param state       PENDING, ACTIVE, REJECTED or REVOKED
     * @param requestedBy principal who created it
     * @param decidedBy   principal who approved, rejected or revoked it; null otherwise
     * @param reason      the requester's reason
     * @param updatedAt   database time of the last change
     */
    record Assignment(String id, String roleKey, String subjectType, String subjectId, Instant validFrom,
                      Instant validTo, String state, String requestedBy, String decidedBy, String reason,
                      Instant updatedAt) {
    }

    /** A stored assignment row for evaluation: the role's permissions and the validity window. */
    record Effective(List<String> permissions, Instant validFrom, Instant validTo) {
    }

    List<Role> roles(String tenantId);

    Optional<Role> role(String tenantId, String key);

    /** Creates or replaces a role with the given state; returns it as stored. */
    Role saveRole(String tenantId, String actor, String key, String name, Set<String> permissions, String state);

    /** Moves a role from {@code expected} to {@code state}; empty when it is not in {@code expected} (or absent). */
    Optional<Role> decideRole(String tenantId, String key, Set<String> expected, String state, String actor);

    List<Assignment> assignments(String tenantId);

    Optional<Assignment> assignment(String tenantId, String id);

    Assignment createAssignment(String tenantId, String actor, String roleKey, String subjectType, String subjectId,
                                Instant validFrom, Instant validTo, String reason, String state);

    /** Moves an assignment from {@code expected} to {@code state}; empty when not in {@code expected} (or absent). */
    Optional<Assignment> decideAssignment(String tenantId, String id, Set<String> expected, String state, String actor);

    /**
     * The ACTIVE assignments of ACTIVE roles of the tenant that name the principal, one of {@code groups}, or a group
     * the principal is a member of in Sangam's own records. Validity dates are returned, not applied.
     */
    List<Effective> effective(String tenantId, String principalId, Set<String> groups);
}
