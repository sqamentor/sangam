// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.config;

import java.time.Clock;
import java.util.function.Predicate;

import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.RoleGrantPort;
import org.sangam.rest.support.RoleGrantPermissionPort;
import org.springframework.core.ResolvableType;
import org.springframework.core.env.Environment;

/**
 * SD-593: the per-tenant switch of role grants, {@code sangam.role-grants.enabled[<tenant>]=true} (bracket notation,
 * {@link TenantConfig}). Off for every tenant unless configured; an unreadable value is off.
 */
public final class RoleGrantSettings {

    public static final String PREFIX = "sangam.role-grants.enabled";

    private RoleGrantSettings() {
    }

    /** True only when the tenant's switch is configured {@code true}. */
    public static Predicate<String> enabled(Environment env) {
        return tenant -> {
            if (env == null) {
                return false;
            }
            try {
                return TenantConfig.<Boolean>bind(env, PREFIX, tenant, ResolvableType.forClass(Boolean.class))
                        .orElse(Boolean.FALSE);
            } catch (RuntimeException e) {
                return false;
            }
        };
    }

    /** {@code delegate} plus the tenant's role grants (the union; nothing added while a tenant's switch is off). */
    public static PermissionPort withRoleGrants(PermissionPort delegate, RoleGrantPort grants, Environment env) {
        return new RoleGrantPermissionPort(delegate, grants, enabled(env), Clock.systemUTC());
    }
}
