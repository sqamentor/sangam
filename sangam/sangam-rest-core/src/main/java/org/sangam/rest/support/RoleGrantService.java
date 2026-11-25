// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.support;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.AuditPort;
import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.port.RoleGrantPort;
import org.sangam.rest.port.RoleGrantPort.Assignment;
import org.sangam.rest.port.RoleGrantPort.Role;

/**
 * SD-593: administration of the caller's tenant's role grants. Every call needs {@link Permissions#ROLE_GRANT_ADMIN}
 * and a tenant. A role or an assignment that carries a high-risk permission ({@link RoleGrantRules#HIGH_RISK}) is
 * stored PENDING and confers nothing until a second person approves it ({@link RoleGrantRules#requireSecondPerson});
 * anything else is ACTIVE at once. Revocation is immediate. Every change is audited on {@code sec:<tenant>} in the
 * change's transaction.
 */
public final class RoleGrantService {

    static final String KEY = "[A-Za-z0-9._-]{1,64}";
    static final int MAX_TEXT = 255;

    /** A decision on a role or an assignment. */
    public enum Decision { APPROVE, REJECT, REVOKE }

    private final RoleGrantPort grants;
    private final PermissionPort permissions;
    private final AuditPort audit;
    private final TxSupport tx;

    public RoleGrantService(RoleGrantPort grants, PermissionPort permissions, AuditPort audit, TxSupport tx) {
        this.grants = grants;
        this.permissions = permissions;
        this.audit = audit;
        this.tx = tx;
    }

    public List<Role> roles(RequestContext ctx) {
        return grants.roles(admin(ctx));
    }

    public List<Assignment> assignments(RequestContext ctx) {
        return grants.assignments(admin(ctx));
    }

    public Role saveRole(RequestContext ctx, String key, String name, List<String> requested) {
        String tenant = admin(ctx);
        String k = key(key, "key");
        String n = text(name == null || name.isBlank() ? k : name.trim(), "name");
        Set<String> perms = RoleGrantRules.validated(requested);
        String state = RoleGrantRules.highRisk(perms) ? RoleGrantRules.PENDING : RoleGrantRules.ACTIVE;
        return tx.inTx(() -> {
            Role saved = grants.saveRole(tenant, ctx.principalId(), k, n, perms, state);
            record(ctx, tenant, "ROLE_GRANT_ROLE_SAVED", "roleKey", k, "permissions", saved.permissions(), "state",
                    saved.state(), "reason", null);
            return saved;
        });
    }

    public Role decideRole(RequestContext ctx, String key, String decision, String reason) {
        String tenant = admin(ctx);
        Decision d = decision(decision);
        return tx.inTx(() -> {
            Role cur = grants.role(tenant, key).orElseThrow(() -> ApiProblem.notFound("Role", key));
            if (d != Decision.REVOKE) {
                RoleGrantRules.requireSecondPerson(ctx.principalId(), cur.requestedBy(), null);
            }
            Role done = grants.decideRole(tenant, key, expected(d), target(d), ctx.principalId())
                    .orElseThrow(() -> invalidTransition(d, cur.state()));
            record(ctx, tenant, "ROLE_GRANT_ROLE_" + target(d), "roleKey", key, "permissions", done.permissions(),
                    "state", done.state(), "reason", reason);
            return done;
        });
    }

    public Assignment assign(RequestContext ctx, String roleKey, String subjectType, String subjectId,
                             Instant validFrom, Instant validTo, String reason) {
        String tenant = admin(ctx);
        String type = subjectType == null ? "" : subjectType.trim().toUpperCase(Locale.ROOT);
        if (!RoleGrantRules.PRINCIPAL.equals(type) && !RoleGrantRules.GROUP.equals(type)) {
            throw invalid("subjectType", "subjectType must be PRINCIPAL or GROUP");
        }
        String subject = text(required(subjectId, "subjectId").trim(), "subjectId");
        if (validFrom == null) {
            throw invalid("validFrom", "validFrom is required");
        }
        if (validTo != null && !validTo.isAfter(validFrom)) {
            throw ApiProblem.unprocessable("ROLE_GRANT_INVALID", "validTo must be after validFrom");
        }
        String why = reason == null || reason.isBlank() ? null : text(reason.trim(), "reason");
        return tx.inTx(() -> {
            Role role = grants.role(tenant, key(roleKey, "roleKey"))
                    .filter(r -> RoleGrantRules.ACTIVE.equals(r.state()) || RoleGrantRules.PENDING.equals(r.state()))
                    .orElseThrow(() -> ApiProblem.unprocessable("ROLE_GRANT_INVALID",
                            "role '" + roleKey + "' does not exist or is not in force"));
            String state = RoleGrantRules.highRisk(role.permissions()) ? RoleGrantRules.PENDING : RoleGrantRules.ACTIVE;
            Assignment a = grants.createAssignment(tenant, ctx.principalId(), role.key(), type, subject, validFrom,
                    validTo, why, state);
            record(ctx, tenant, "ROLE_GRANT_ASSIGNMENT_CREATED", "assignmentId", a.id(), "roleKey", a.roleKey(),
                    "subject", a.subjectType() + ":" + a.subjectId(), "state", a.state(), "reason", why);
            return a;
        });
    }

    public Assignment decideAssignment(RequestContext ctx, String id, String decision, String reason) {
        String tenant = admin(ctx);
        Decision d = decision(decision);
        return tx.inTx(() -> {
            Assignment cur = grants.assignment(tenant, id).orElseThrow(() -> ApiProblem.notFound("Assignment", id));
            if (d != Decision.REVOKE) {
                RoleGrantRules.requireSecondPerson(ctx.principalId(), cur.requestedBy(),
                        RoleGrantRules.PRINCIPAL.equals(cur.subjectType()) ? cur.subjectId() : null);
            }
            Assignment done = grants.decideAssignment(tenant, id, expected(d), target(d), ctx.principalId())
                    .orElseThrow(() -> invalidTransition(d, cur.state()));
            record(ctx, tenant, "ROLE_GRANT_ASSIGNMENT_" + target(d), "assignmentId", id, "roleKey", done.roleKey(),
                    "subject", done.subjectType() + ":" + done.subjectId(), "state", done.state(), "reason", reason);
            return done;
        });
    }

    // ------------------------------------------------------------------ helpers

    private String admin(RequestContext ctx) {
        permissions.require(ctx, Permissions.ROLE_GRANT_ADMIN);
        if (ctx.tenantId() == null || ctx.tenantId().isBlank()) {
            throw ApiProblem.forbidden("TENANT_REQUIRED", "role grants belong to a tenant");
        }
        return ctx.tenantId();
    }

    private static Decision decision(String decision) {
        try {
            return Decision.valueOf(required(decision, "decision").trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw invalid("decision", "decision must be APPROVE, REJECT or REVOKE");
        }
    }

    private static Set<String> expected(Decision d) {
        return d == Decision.REVOKE ? Set.of(RoleGrantRules.PENDING, RoleGrantRules.ACTIVE)
                : Set.of(RoleGrantRules.PENDING);
    }

    private static String target(Decision d) {
        return switch (d) {
            case APPROVE -> RoleGrantRules.ACTIVE;
            case REJECT -> RoleGrantRules.REJECTED;
            case REVOKE -> RoleGrantRules.REVOKED;
        };
    }

    private static ApiProblem invalidTransition(Decision d, String state) {
        return ApiProblem.conflict("INVALID_TRANSITION", d + " is not allowed from state " + state);
    }

    private static String key(String value, String field) {
        String v = required(value, field).trim();
        if (!v.matches(KEY)) {
            throw invalid(field, field + " must be 1..64 of [A-Za-z0-9._-]");
        }
        return v;
    }

    private static String text(String value, String field) {
        if (value.length() > MAX_TEXT) {
            throw invalid(field, field + " must be at most " + MAX_TEXT + " characters");
        }
        return value;
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw invalid(field, field + " is required");
        }
        return value;
    }

    private static ApiProblem invalid(String field, String detail) {
        return ApiProblem.badRequest("VALIDATION_FAILED", detail).with("field", field);
    }

    private void record(RequestContext ctx, String tenant, String type, Object... kv) {
        Map<String, Object> p = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            if (kv[i + 1] != null) {
                p.put(String.valueOf(kv[i]), kv[i + 1]);
            }
        }
        p.put("actor", ctx.actor());
        audit.record(ctx, "sec:" + tenant, type, p);
    }
}
