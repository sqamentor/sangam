// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.support;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.port.RoleGrantPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * SD-593: a {@link PermissionPort} that adds the permissions of the caller's tenant role grants to those of the
 * wrapped port (a union; authentication, tenant and seats are untouched). It adds nothing, and the wrapped port alone
 * decides, unless the tenant has role grants switched on ({@code sangam.role-grants.enabled[<tenant>]=true}; off by
 * default). Fail closed: a permission outside {@link RoleGrantRules#CATALOGUE}, an assignment outside its validity
 * window, a row of another tenant, a PENDING/REJECTED/REVOKED role or assignment, or any lookup error confers nothing.
 * Replay re-checks stay with the wrapped port.
 */
public final class RoleGrantPermissionPort implements PermissionPort {

    /**
     * The per-tenant role-grant switch. A type of its own, not {@code java.util.function.Predicate}: a call graph
     * (CodeQL, GetHandlersNeverWriteTest) resolves a {@code Predicate.test} to every {@code Predicate} lambda, and some
     * of those write, so every GET handler's permission check reached a write (EV-M-1407, L-47).
     */
    @FunctionalInterface
    public interface TenantSwitch {
        /** True when role grants are switched on for {@code tenantId}. */
        boolean on(String tenantId);
    }

    private static final Logger LOG = LoggerFactory.getLogger(RoleGrantPermissionPort.class);

    private final PermissionPort delegate;
    private final RoleGrantPort grants;
    private final TenantSwitch enabled;
    private final Clock clock;

    public RoleGrantPermissionPort(PermissionPort delegate, RoleGrantPort grants, TenantSwitch enabled,
                                   Clock clock) {
        this.delegate = java.util.Objects.requireNonNull(delegate, "delegate");
        this.grants = grants;
        this.enabled = enabled;
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    /** The wrapped port, for callers that need its own type. */
    public PermissionPort delegate() {
        return delegate;
    }

    @Override
    public boolean has(RequestContext ctx, String permission) {
        if (delegate.has(ctx, permission)) {
            return true;
        }
        return RoleGrantRules.grantable(permission) && granted(ctx).contains(permission);
    }

    @Override
    public Set<String> permissions(RequestContext ctx) {
        Set<String> out = new LinkedHashSet<>(delegate.permissions(ctx));
        out.addAll(granted(ctx));
        return out;
    }

    @Override
    public boolean mayReplay(RequestContext ctx, String commandType, String resourceRef) {
        return delegate.mayReplay(ctx, commandType, resourceRef);
    }

    /** The permissions the tenant's role grants confer on the caller now; empty whenever anything is not certain. */
    Set<String> granted(RequestContext ctx) {
        if (grants == null || enabled == null || ctx == null || ctx.tenantId() == null || ctx.tenantId().isBlank()
                || ctx.principalId() == null || ctx.principalId().isBlank()) {
            return Set.of();
        }
        try {
            if (!enabled.on(ctx.tenantId())) {
                return Set.of();
            }
            Instant now = clock.instant();
            Set<String> out = new LinkedHashSet<>();
            for (RoleGrantPort.Effective e : grants.effective(ctx.tenantId(), ctx.principalId(), ctx.groups())) {
                if (inForce(e, now)) {
                    e.permissions().stream().filter(RoleGrantRules::grantable).forEach(out::add);
                }
            }
            return out;
        } catch (RuntimeException e) {
            LOG.warn("role grants of tenant {} not evaluated, nothing added: {}", ctx.tenantId(), e.toString());
            return Set.of();
        }
    }

    /** {@code validFrom <= now < validTo}; a missing start never counts as in force. */
    static boolean inForce(RoleGrantPort.Effective e, Instant now) {
        return e.validFrom() != null && !now.isBefore(e.validFrom()) && (e.validTo() == null || now.isBefore(e.validTo()));
    }
}
