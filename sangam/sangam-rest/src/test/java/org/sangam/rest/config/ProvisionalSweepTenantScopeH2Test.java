// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.config.admin.ConfigAdminService;
import org.sangam.config.profile.LayerModel;
import org.sangam.config.profile.ProfileDocument;
import org.sangam.config.profile.ProfileRepository.Status;
import org.sangam.config.profile.ProfileResolver;
import org.sangam.config.profile.ProfileValidator;
import org.sangam.config.store.ConfigSchema;
import org.sangam.config.store.JdbcConfigStore;
import org.sangam.core.layer.Dialect;
import org.sangam.rest.modules.config.ConfigController;
import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.support.Permissions;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

/**
 * D1 (independent review of slice 2): {@code POST /config/profiles/provisional/sweep} and
 * {@code GET /config/profiles/provisional} are tenant-scoped. A tenant administrator of A neither reverts nor sees a
 * provisional activation of tenant B; only the platform administrator sweeps across tenants.
 */
class ProvisionalSweepTenantScopeH2Test {

    static final Instant T0 = LocalDate.of(2026, 11, 5).atStartOfDay().toInstant(ZoneOffset.UTC);
    final AtomicReference<Instant> now = new AtomicReference<>(T0);
    final Clock clock = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    };

    JdbcConfigStore store;
    ConfigAdminService admin;
    ConfigController controller;

    static final PermissionPort ALL = new PermissionPort() {
        @Override
        public boolean has(RequestContext ctx, String permission) {
            return true;
        }

        @Override
        public Set<String> permissions(RequestContext ctx) {
            return Set.of();
        }

        @Override
        public boolean mayReplay(RequestContext ctx, String commandType, String resourceRef) {
            return false;
        }
    };

    static RequestContext caller(String tenant, String... groups) {
        return new RequestContext(tenant, "u-" + tenant, Set.of(groups), null, null, null, null, null, "TEST");
    }

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        try (Connection c = ds.getConnection()) {
            ConfigSchema.create(c, Dialect.POSTGRESQL);
        }
        store = new JdbcConfigStore(ds, Dialect.POSTGRESQL);
        ProfileResolver resolver = new ProfileResolver(store, LayerModel.open());
        ProfileValidator validator = new ProfileValidator(LayerModel.open());
        admin = new ConfigAdminService(store, resolver, validator, store, clock);
        controller = new ConfigController(resolver, admin, store, null, null, validator, null, ALL,
                new StaticListableBeanFactory().getBeanProvider(org.sangam.core.time.BusinessClock.class));
        for (String id : List.of("TA.X", "TB.X")) {
            approve(id, "1");
            admin.activate(id, "1", "activator", List.of());
            approve(id, "2");
            admin.activateProvisional(id, "2", "activator", List.of(), T0.plusSeconds(60));
        }
        now.set(T0.plusSeconds(61));
    }

    void approve(String id, String version) {
        ProfileDocument d = new ProfileDocument(id, "government", version, LocalDate.of(2026, 4, 1), null, List.of(),
                List.of(), Map.of(), "test", Map.of(), List.of(), Map.of("v", version));
        admin.saveDraft(d, "maker");
        admin.submit(id, version, "maker");
        admin.approve(id, version, "checker", store.get(id, version).orElseThrow().hash());
    }

    @Test
    void aTenantSweepsAndSeesOnlyItsOwnProvisionalActivations() {
        List<ConfigAdminService.Provisional> seenByA = controller.provisional(caller("TA")).getBody();
        assertEquals(List.of("TA.X"), seenByA.stream().map(ConfigAdminService.Provisional::profileId).toList());

        List<ConfigAdminService.ChangeRecord> sweptByA = controller.sweepProvisional(caller("TA")).getBody();
        assertEquals(List.of("TA.X"), sweptByA.stream().map(ConfigAdminService.ChangeRecord::profileId).toList(),
                "tenant A's sweep returns only its own records");
        assertEquals(Status.RETIRED, store.get("TA.X", "2").orElseThrow().status());
        assertEquals(Status.ACTIVE, store.get("TB.X", "2").orElseThrow().status(), "tenant B's version is untouched");
        assertEquals(List.of("TB.X"), admin.pendingProvisional().stream()
                .map(ConfigAdminService.Provisional::profileId).toList());

        assertEquals(List.of(), controller.sweepProvisional(caller("TA")).getBody(), "nothing of B for A");
        assertEquals(List.of(), controller.provisional(caller("TA")).getBody());
    }

    @Test
    void onlyThePlatformAdministratorSweepsAcrossTenants() {
        List<ConfigAdminService.ChangeRecord> all =
                controller.sweepProvisional(caller("platform", Permissions.GROUP_ADMIN)).getBody();
        assertEquals(Set.of("TA.X", "TB.X"),
                Set.copyOf(all.stream().map(ConfigAdminService.ChangeRecord::profileId).toList()));
    }
}
