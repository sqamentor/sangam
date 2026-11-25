// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.support;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.sangam.rest.port.ApiProblem;

/**
 * SD-593: the fixed rules of tenant role grants, which never depend on a scenario.
 * <ul>
 *   <li>{@link #CATALOGUE}: the permissions a grant may carry are exactly those a tenant persona group carries in
 *       {@link Permissions#DEFAULT_GROUP_PERMISSIONS} (what a tenant's administrator can already hand out), never the
 *       system group's, never {@code *} and never a platform-only permission. A grant therefore never exceeds what
 *       the tenant's admin could configure.</li>
 *   <li>{@link #HIGH_RISK}: permissions whose grant needs a second person (maker-checker).</li>
 * </ul>
 */
public final class RoleGrantRules {

    /** Lifecycle states of a role or an assignment; only ACTIVE confers anything. */
    public static final String PENDING = "PENDING";
    public static final String ACTIVE = "ACTIVE";
    public static final String REJECTED = "REJECTED";
    public static final String REVOKED = "REVOKED";

    /** Subject kinds of an assignment. */
    public static final String PRINCIPAL = "PRINCIPAL";
    public static final String GROUP = "GROUP";

    /** Platform-only permissions: never grantable by a tenant record. */
    static final Set<String> PLATFORM_ONLY = Set.of(Permissions.ADMIN_EXECUTOR, Permissions.TENANT_MIGRATION_ADMIN,
            Permissions.CATALOGUE_PUBLISH, Permissions.CATALOGUE_REVIEW, Permissions.KEK_ADMIN);

    /** Grants of these need a decision by a second person before they confer anything. */
    public static final Set<String> HIGH_RISK = Set.of(Permissions.PACKAGE_DEPLOY, Permissions.DEPLOYMENT_WRITE,
            Permissions.ROLE_GRANT_ADMIN, Permissions.BATCH_ADMIN, Permissions.POLICY_ADMIN, Permissions.TENANT_ADMIN);

    /** Every permission a tenant role grant may carry. */
    public static final Set<String> CATALOGUE = catalogue(Permissions.DEFAULT_GROUP_PERMISSIONS);

    private RoleGrantRules() {
    }

    static Set<String> catalogue(Map<String, Set<String>> groups) {
        Set<String> out = new HashSet<>();
        groups.forEach((group, permissions) -> {
            if (!Permissions.GROUP_SYSTEM.equals(group)) {
                out.addAll(permissions);
            }
        });
        out.remove("*");
        out.removeAll(PLATFORM_ONLY);
        out.removeIf(p -> p.startsWith("platform."));
        return Set.copyOf(out);
    }

    /** True when {@code permission} may be conferred by a tenant record. */
    public static boolean grantable(String permission) {
        return permission != null && CATALOGUE.contains(permission);
    }

    /**
     * The permissions of a role as stored, checked against the catalogue: 422 ROLE_GRANT_INVALID names every unknown
     * one. Returns them sorted and de-duplicated.
     */
    public static Set<String> validated(Collection<String> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            throw ApiProblem.unprocessable("ROLE_GRANT_INVALID", "a role needs at least one permission");
        }
        Set<String> unknown = new TreeSet<>();
        Set<String> out = new TreeSet<>();
        for (String p : permissions) {
            if (grantable(p)) {
                out.add(p);
            } else {
                unknown.add(String.valueOf(p));
            }
        }
        if (!unknown.isEmpty()) {
            throw ApiProblem.unprocessable("ROLE_GRANT_INVALID", "not grantable by a tenant role: " + unknown);
        }
        return out;
    }

    /** True when any of {@code permissions} is high-risk. */
    public static boolean highRisk(Collection<String> permissions) {
        return permissions != null && permissions.stream().anyMatch(HIGH_RISK::contains);
    }

    /**
     * Maker-checker: the decider of a pending grant differs from its requester and, for an assignment to a principal,
     * from the person who would receive it (422 SEGREGATION_OF_DUTIES).
     */
    public static void requireSecondPerson(String decider, String requester, String beneficiary) {
        if (decider == null || decider.isBlank() || decider.equals(requester) || decider.equals(beneficiary)) {
            throw ApiProblem.unprocessable("SEGREGATION_OF_DUTIES",
                    "a high-risk grant is decided by a second person, neither its requester nor its beneficiary");
        }
    }
}
