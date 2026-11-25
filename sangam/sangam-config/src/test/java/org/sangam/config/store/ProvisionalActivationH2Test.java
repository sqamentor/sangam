// SPDX-License-Identifier: Apache-2.0
package org.sangam.config.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import org.sangam.config.common.ConfigException;
import org.sangam.config.profile.LayerModel;
import org.sangam.config.profile.ProfileDocument;
import org.sangam.config.profile.ProfileRepository.Status;
import org.sangam.config.profile.ProfileResolver;
import org.sangam.config.profile.ProfileValidator;
import org.sangam.core.layer.Dialect;

/**
 * Slice 2 item 2: provisional activation with automatic revert, on the H2 change register ({@code CFG_CHANGE}). A
 * provisional version is in force at once; unless a second person confirms it before its confirm-by time, the sweep
 * retires it and the earlier version is resolved again. A case bound to the provisional version keeps it.
 */
class ProvisionalActivationH2Test {

    static final LocalDate FROM = LocalDate.of(2026, 4, 1);
    static final Instant T0 = LocalDate.of(2026, 11, 5).atStartOfDay().toInstant(ZoneOffset.UTC);

    JdbcConfigStore store;
    ProfileResolver resolver;
    ConfigAdminService admin;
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

    static ProfileDocument doc(String version, LocalDate from) {
        return new ProfileDocument("PX", "government", version, from, null, List.of(), List.of(), Map.of(), "test",
                Map.of(), List.of(), Map.of("limit", version));
    }

    @BeforeEach
    void db() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        try (Connection c = ds.getConnection()) {
            ConfigSchema.create(c, Dialect.POSTGRESQL);
        }
        store = new JdbcConfigStore(ds, Dialect.POSTGRESQL);
        resolver = new ProfileResolver(store, LayerModel.open());
        admin = new ConfigAdminService(store, resolver, new ProfileValidator(LayerModel.open()), store, clock);
        approve(doc("1", FROM));
        admin.activate("PX", "1", "activator", List.of());
        approve(doc("2", FROM.plusMonths(1)));
    }

    void approve(ProfileDocument d) {
        admin.saveDraft(d, "maker");
        admin.submit(d.id(), d.version(), "maker");
        admin.approve(d.id(), d.version(), "checker", store.get(d.id(), d.version()).orElseThrow().hash());
    }

    Object limitToday() {
        return resolver.resolve("PX", LocalDate.of(2026, 11, 5)).get("limit");
    }

    @Test
    void unconfirmedProvisionalRevertsToThePreviousVersionAndBoundCasesKeepTheirs() {
        admin.activateProvisional("PX", "2", "activator", List.of(), T0.plusSeconds(3600));
        assertEquals("2", limitToday(), "the provisional version is in force at once");
        String binding = resolver.resolve("PX", LocalDate.of(2026, 11, 5)).binding(); // a case started now
        assertEquals(1, admin.pendingProvisional().size());

        assertEquals(List.of(), admin.revertExpiredProvisional(), "not yet expired: nothing reverts");
        now.set(T0.plusSeconds(3600));
        List<ConfigAdminService.ChangeRecord> reverted = admin.revertExpiredProvisional();
        assertEquals(1, reverted.size());
        assertEquals(ConfigAdminService.PROVISIONAL_REVERTED, reverted.get(0).action());
        assertEquals(ConfigAdminService.SYSTEM_ACTOR, reverted.get(0).actor());
        assertEquals(Status.RETIRED, store.get("PX", "2").orElseThrow().status());
        assertEquals("1", limitToday(), "the previous version is in force again");
        assertEquals(List.of(), admin.pendingProvisional());
        assertEquals(List.of(), admin.revertExpiredProvisional(), "a second sweep does nothing");

        var bound = resolver.resolveBinding("PX", binding, LocalDate.of(2026, 11, 5));
        assertEquals("2", bound.get("limit"), "the in-flight case keeps its bound version");
        assertTrue(bound.findings().stream().noneMatch(ProfileResolver::isBindingError), String.valueOf(bound.findings()));

        List<String> actions = admin.history("PX").stream().filter(r -> r.version().equals("2"))
                .map(ConfigAdminService.ChangeRecord::action).toList();
        assertEquals(List.of("DRAFT_SAVED", "SUBMITTED", "APPROVED", "ACTIVATED", "ACTIVATED_PROVISIONAL",
                "PROVISIONAL_REVERTED"), actions);
    }

    @Test
    void confirmedInTimeByASecondPersonStays() {
        admin.activateProvisional("PX", "2", "activator", List.of(), T0.plusSeconds(3600));
        ConfigException same = assertThrows(ConfigException.class, () -> admin.confirmProvisional("PX", "2", "activator"));
        assertEquals("SOD_VIOLATION", same.code());
        ConfigException maker = assertThrows(ConfigException.class, () -> admin.confirmProvisional("PX", "2", "maker"));
        assertEquals("SOD_VIOLATION", maker.code());
        admin.confirmProvisional("PX", "2", "second");
        now.set(T0.plusSeconds(7200));
        assertEquals(List.of(), admin.revertExpiredProvisional());
        assertEquals(Status.ACTIVE, store.get("PX", "2").orElseThrow().status());
        assertEquals("2", limitToday());
        assertEquals("NOT_PROVISIONAL", assertThrows(ConfigException.class,
                () -> admin.confirmProvisional("PX", "2", "third")).code());
    }

    @Test
    void lateConfirmationIsRefusedAndReverts() {
        admin.activateProvisional("PX", "2", "activator", List.of(), T0.plusSeconds(60));
        now.set(T0.plusSeconds(61));
        assertEquals("PROVISIONAL_EXPIRED", assertThrows(ConfigException.class,
                () -> admin.confirmProvisional("PX", "2", "second")).code());
        assertEquals(Status.RETIRED, store.get("PX", "2").orElseThrow().status());
        assertEquals("1", limitToday());
    }

    @Test
    void confirmByMustBeInTheFuture() {
        assertEquals("CONFIRM_BY_INVALID", assertThrows(ConfigException.class,
                () -> admin.activateProvisional("PX", "2", "activator", List.of(), T0)).code());
        assertEquals(Status.APPROVED, store.get("PX", "2").orElseThrow().status());
    }

    @Test
    void theConfirmerDiffersFromMakerApproverAndActivator() { // D7
        admin.activateProvisional("PX", "2", "activator", List.of(), T0.plusSeconds(3600));
        for (String who : List.of("maker", "checker", "activator")) {
            assertEquals("SOD_VIOLATION", assertThrows(ConfigException.class,
                    () -> admin.confirmProvisional("PX", "2", who)).code(), who);
        }
        admin.confirmProvisional("PX", "2", "second");
    }

    @Test
    void aFirstVersionWithNothingToRevertToIsRefusedUpFront() { // D6
        ProfileDocument first = new ProfileDocument("PY", "government", "1", FROM, null, List.of(), List.of(), Map.of(),
                "test", Map.of(), List.of(), Map.of("limit", "1"));
        approve(first);
        assertEquals("NO_PREVIOUS_VERSION", assertThrows(ConfigException.class,
                () -> admin.activateProvisional("PY", "1", "activator", List.of(), T0.plusSeconds(60))).code());
        assertEquals(Status.APPROVED, store.get("PY", "1").orElseThrow().status(), "nothing was activated");
        assertEquals(List.of(), admin.pendingProvisional());
    }

    @Test
    void confirmAndSweepDoNotRace() throws Exception { // D5: exactly one of confirm / revert wins, never both
        for (int round = 0; round < 20; round++) {
            db();
            admin.activateProvisional("PX", "2", "activator", List.of(), T0.plusSeconds(60));
            now.set(T0.plusSeconds(59));
            java.util.concurrent.CyclicBarrier go = new java.util.concurrent.CyclicBarrier(2);
            Thread sweeper = new Thread(() -> {
                try {
                    go.await();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                now.set(T0.plusSeconds(61));
                admin.revertExpiredProvisional();
            });
            sweeper.start();
            go.await();
            try {
                admin.confirmProvisional("PX", "2", "second");
            } catch (ConfigException e) {
                assertTrue(Set.of("PROVISIONAL_EXPIRED", "NOT_PROVISIONAL").contains(e.code()), e.code()); // sweep won
            }
            sweeper.join();
            admin.revertExpiredProvisional();
            List<String> outcome = admin.history("PX").stream().filter(r -> r.version().equals("2"))
                    .map(ConfigAdminService.ChangeRecord::action)
                    .filter(a -> a.equals(ConfigAdminService.PROVISIONAL_CONFIRMED)
                            || a.equals(ConfigAdminService.PROVISIONAL_REVERTED)).toList();
            assertEquals(1, outcome.size(), "round " + round + ": " + outcome);
            Status st = store.get("PX", "2").orElseThrow().status();
            assertEquals(outcome.get(0).equals(ConfigAdminService.PROVISIONAL_CONFIRMED) ? Status.ACTIVE : Status.RETIRED,
                    st, "round " + round);
            now.set(T0);
        }
    }

    /**
     * D5 across nodes: node A sweeps (its clock is past the confirm-by time), node B confirms (its clock is not). Each
     * node has its own in-process lock, so only the store's compare-and-set can keep them apart. Node B's confirm is
     * forced in between node A's read of the register and node A's status write: node A must lose.
     */
    @Test
    void aConfirmOnAnotherNodeBetweenTheSweepsReadAndWriteWins() {
        admin.activateProvisional("PX", "2", "activator", List.of(), T0.plusSeconds(60));
        ConfigAdminService nodeB = new ConfigAdminService(store, resolver, new ProfileValidator(LayerModel.open()), store,
                Clock.fixed(T0.plusSeconds(59), ZoneOffset.UTC));
        java.util.concurrent.atomic.AtomicBoolean once = new java.util.concurrent.atomic.AtomicBoolean();
        org.sangam.config.profile.ProfileRepository interleaving = new org.sangam.config.profile.ProfileRepository() {
            @Override public void save(ProfileDocument doc, Status st) { store.save(doc, st); }
            @Override public void setStatus(String id, String v, Status st) {
                if (once.compareAndSet(false, true)) {
                    nodeB.confirmProvisional("PX", "2", "second");
                }
                store.setStatus(id, v, st);
            }
            @Override public java.util.Optional<Stored> get(String id, String v) { return store.get(id, v); }
            @Override public List<Stored> versions(String id) { return store.versions(id); }
            @Override public List<String> ids() { return store.ids(); }
            @Override public java.util.Optional<Revision> revision(String id, String v) { return store.revision(id, v); }
            @Override public boolean setStatusIf(String id, String v, Revision expected, Status st) {
                if (once.compareAndSet(false, true)) {
                    nodeB.confirmProvisional("PX", "2", "second");
                }
                return store.setStatusIf(id, v, expected, st);
            }
        };
        ConfigAdminService nodeA = new ConfigAdminService(interleaving, resolver, new ProfileValidator(LayerModel.open()),
                store, Clock.fixed(T0.plusSeconds(61), ZoneOffset.UTC));

        assertEquals(List.of(), nodeA.revertExpiredProvisional(), "the sweep lost the compare-and-set");
        assertTrue(once.get(), "node B confirmed in between");
        assertEquals(Status.ACTIVE, store.get("PX", "2").orElseThrow().status(), "a confirmed version is never retired");
        assertEquals("2", limitToday());
        assertEquals(List.of(), nodeA.revertExpiredProvisional(), "the confirmation now closes it for every node");
    }

    /**
     * Review 3 (MEDIUM): the confirm on node B reads the revision, then node A's sweep runs to the end (it still sees
     * the version pending, wins the compare-and-set and records the revert), then node B records its confirmation and
     * loses the compare-and-set. The register must end with a compensating record, so the latest event for the version
     * is never PROVISIONAL_CONFIRMED for a version that was reverted.
     */
    @Test
    void aConfirmThatLosesToASweepOnAnotherNodeIsCompensatedInTheRegister() {
        admin.activateProvisional("PX", "2", "activator", List.of(), T0.plusSeconds(60));
        ConfigAdminService nodeA = new ConfigAdminService(store, resolver, new ProfileValidator(LayerModel.open()), store,
                Clock.fixed(T0.plusSeconds(61), ZoneOffset.UTC));
        java.util.concurrent.atomic.AtomicBoolean once = new java.util.concurrent.atomic.AtomicBoolean();
        org.sangam.config.profile.ProfileRepository interleaving = new org.sangam.config.profile.ProfileRepository() {
            @Override public void save(ProfileDocument doc, Status st) { store.save(doc, st); }
            @Override public void setStatus(String id, String v, Status st) { store.setStatus(id, v, st); }
            @Override public java.util.Optional<Stored> get(String id, String v) { return store.get(id, v); }
            @Override public List<Stored> versions(String id) { return store.versions(id); }
            @Override public List<String> ids() { return store.ids(); }
            @Override public java.util.Optional<Revision> revision(String id, String v) {
                java.util.Optional<Revision> r = store.revision(id, v);
                if (once.compareAndSet(false, true)) {
                    assertEquals(1, nodeA.revertExpiredProvisional().size(), "node A's sweep wins in between");
                }
                return r;
            }
            @Override public boolean setStatusIf(String id, String v, Revision expected, Status st) {
                return store.setStatusIf(id, v, expected, st);
            }
        };
        ConfigAdminService nodeB = new ConfigAdminService(interleaving, resolver, new ProfileValidator(LayerModel.open()),
                store, Clock.fixed(T0.plusSeconds(59), ZoneOffset.UTC));

        assertEquals("PROVISIONAL_EXPIRED", assertThrows(ConfigException.class,
                () -> nodeB.confirmProvisional("PX", "2", "second")).code());
        assertTrue(once.get());
        assertEquals(Status.RETIRED, store.get("PX", "2").orElseThrow().status());
        assertEquals("1", limitToday());

        List<ConfigAdminService.ChangeRecord> v2 = admin.history("PX").stream().filter(r -> r.version().equals("2"))
                .toList();
        ConfigAdminService.ChangeRecord latest = v2.get(v2.size() - 1);
        assertEquals(ConfigAdminService.PROVISIONAL_CONFIRM_LOST, latest.action(), "latest event shows the true outcome");
        assertEquals("second", latest.actor());
        assertTrue(latest.reason().startsWith("lost=" + ConfigAdminService.PROVISIONAL_CONFIRMED), latest.reason());
        List<String> actions = v2.stream().map(ConfigAdminService.ChangeRecord::action).toList();
        assertEquals(List.of(ConfigAdminService.PROVISIONAL_REVERTED, ConfigAdminService.PROVISIONAL_CONFIRMED,
                ConfigAdminService.PROVISIONAL_CONFIRM_LOST), actions.subList(actions.size() - 3, actions.size()));
        assertEquals(List.of(), admin.pendingProvisional());
    }

    @Test
    void theStoreCompareAndSetFailsOnAStaleRevisionEvenWithTheSameStatus() {
        var rev = store.revision("PX", "1").orElseThrow();
        assertEquals(Status.ACTIVE, rev.status());
        assertTrue(store.setStatusIf("PX", "1", rev, Status.ACTIVE), "a fresh revision succeeds");
        assertEquals(false, store.setStatusIf("PX", "1", rev, Status.RETIRED), "the token moved on");
        assertEquals(Status.ACTIVE, store.get("PX", "1").orElseThrow().status());
    }
}
