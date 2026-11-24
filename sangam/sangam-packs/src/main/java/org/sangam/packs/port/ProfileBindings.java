// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.port;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Configuration-profile binding of a case (ADR-D-20, GP-19 semantics): at start every case records the version of the
 * tenant's configuration chain in force ({@code profileVersion}, e.g.
 * {@code INTL@2026.11.0>REGIME-...>IN@2026.11.0>...>RJ.PWD@3#a1b2c3d4e5f6}), so a running case keeps the rules it started
 * with. The default asks the {@code config.profile} connector (operation {@code profile.binding}, read-only) through the
 * installed {@link ConnectorGateway}; the integrator may install a direct binder instead. A tenant without a profile, or a
 * connector that is not bound, yields {@code null} and the case simply has no profile binding.
 */
public final class ProfileBindings {

    /** Gives the binding string for a tenant, or null. */
    @FunctionalInterface
    public interface Binder {
        String bind(String tenantId, String packId, String businessKey);

        /**
         * The binding for a case of office {@code officeId} (the chain then ends with that office's overlay, so an
         * office rule binds the case like every other layer). The default ignores the office.
         */
        default String bind(String tenantId, String packId, String businessKey, String officeId) {
            return bind(tenantId, packId, businessKey);
        }
    }

    /** The default binder: the {@code config.profile} connector, asked with the case office. */
    private static final Binder GATEWAY = new Binder() {
        @Override
        public String bind(String tenantId, String packId, String businessKey) {
            return viaGateway(tenantId, packId, businessKey, null);
        }

        @Override
        public String bind(String tenantId, String packId, String businessKey, String officeId) {
            return viaGateway(tenantId, packId, businessKey, officeId);
        }
    };

    private static final Logger LOG = LoggerFactory.getLogger(ProfileBindings.class);

    private static volatile Binder binder = GATEWAY;

    private ProfileBindings() {
    }

    public static void install(Binder b) {
        binder = b == null ? GATEWAY : b;
    }

    public static String bind(String tenantId, String packId, String businessKey) {
        return bind(tenantId, packId, businessKey, null);
    }

    /** The binding of a case of {@code officeId} (null or blank: the tenant chain without an office overlay). */
    public static String bind(String tenantId, String packId, String businessKey, String officeId) {
        try {
            return officeId == null || officeId.isBlank() ? binder.bind(tenantId, packId, businessKey)
                    : binder.bind(tenantId, packId, businessKey, officeId);
        } catch (RuntimeException e) {
            // never fail a case start because configuration is not wired, but never silently either
            LOG.warn("profile binding failed for case {} (tenant {}, pack {}): {}", businessKey, tenantId, packId,
                    e.toString());
            return null;
        }
    }

    private static String viaGateway(String tenantId, String packId, String businessKey, String officeId) {
        if (tenantId == null) {
            return null;
        }
        Map<String, Object> in = new java.util.LinkedHashMap<>();
        in.put("packId", packId == null ? "" : packId);
        if (officeId != null && !officeId.isBlank()) {
            in.put("office", officeId);
        }
        ConnectorResult r = PackRuntime.gateway().query(new ConnectorRequest(tenantId, "config.profile", "profile.binding",
                null, businessKey, null, in, null));
        if (r == null || r.status() != OperationStatus.COMPLETED) {
            return null;
        }
        Object b = r.data().get("binding");
        return b == null ? null : b.toString();
    }
}
