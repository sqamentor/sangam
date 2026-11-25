// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.operaton.bpm.engine.task.IdentityLink;
import org.operaton.bpm.engine.task.Task;

import org.sangam.config.admin.ConfigAdminService;
import org.sangam.config.api.ConfigConnector;
import org.sangam.config.common.ConfigException;
import org.sangam.config.locale.ProfileBusinessClock;
import org.sangam.config.master.ClassificationRegistry;
import org.sangam.config.master.MasterStore;
import org.sangam.config.catalogue.NumberSeries;
import org.sangam.config.profile.InMemoryProfileRepository;
import org.sangam.config.profile.LayerModel;
import org.sangam.config.profile.ProfileDocument;
import org.sangam.config.profile.ProfileLoader;
import org.sangam.config.profile.ProfileRepository;
import org.sangam.config.profile.ProfileResolver;
import org.sangam.config.profile.ProfileValidator;
import org.sangam.packs.PackDriver.Answer;
import org.sangam.packs.port.ConnectorGateway;
import org.sangam.packs.port.ConnectorRequest;
import org.sangam.packs.port.ConnectorResult;
import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.port.SeatHolding;
import org.sangam.packs.sim.InMemorySeatDirectory;
import org.sangam.packs.spi.PackDeployer;
import org.sangam.packs.spi.PackRegistry;

/**
 * SD-579 / SD-580: workflow rules are configuration. One deployed P1 model ({@code sangam-p1-bill-payment}, checks
 * point {@code after-scrutiny}) behaves differently under two sets of profile documents (test resources
 * {@code config-rules/}), read through the real sangam-config resolver and connector:
 * <ul>
 *   <li>layered: the department adds one check, each office overlay another; an office change that drops the
 *       department's check is refused at activation (append-only list); a case running when a new department version
 *       activates keeps its bound version, a new case takes the new one; an office whose check role has no seat refuses
 *       only its own cases (422 SEAT_UNRESOLVED) while the other office proceeds;</li>
 *   <li>permissive: no checks, the case passes straight to recommendation.</li>
 * </ul>
 */
class ConfigRulesEngineTest {

    static final String TENANT = "CFGT";
    static final String P1 = "sangam-p1-bill-payment";
    static final LayerModel LAYERS = LayerModel.from(List.of("state", "department", "office"));

    static ProcessEngine engine;
    static PackDriver driver;
    /** The config connector the gateway sends {@code config.profile} to (one per test). */
    static volatile ConfigConnector config;
    static ConnectorGateway sim;

    @BeforeAll
    static void setUp() {
        PackRuntime.reset();
        sim = PackRuntime.ports().gateway();
        PackRuntime.install(PackRuntime.ports().withGateway(new Routing()));
        StandaloneInMemProcessEngineConfiguration cfg = new StandaloneInMemProcessEngineConfiguration();
        cfg.setJdbcUrl("jdbc:h2:mem:sangam-config-rules;DB_CLOSE_DELAY=-1");
        cfg.setDatabaseSchemaUpdate("create-drop");
        cfg.setJobExecutorActivate(false);
        cfg.setHistory("full");
        PackTestEngines.configure(cfg);
        engine = cfg.buildProcessEngine();
        new PackDeployer(engine, PackRegistry.discover()).deployAll(TENANT);
        driver = new PackDriver(engine);
        InMemorySeatDirectory seats = (InMemorySeatDirectory) PackRuntime.seats();
        seats.addOffice(TENANT, "OFF-ROOT", null);
        seats.addOffice(TENANT, "OFF-X", "OFF-ROOT");
        seats.addOffice(TENANT, "OFF-Y", "OFF-ROOT");
        seat(seats, "CLRK-X", "CLERK", "OFF-X", "init.x");
        seat(seats, "CLRK-Y", "CLERK", "OFF-Y", "init.y");
        seat(seats, "AO-X", "AO", "OFF-X", "ao.x");
        seat(seats, "AO-Y", "AO", "OFF-Y", "ao.y");
        seat(seats, "CHKD-1", "CHK-DEPT", "OFF-ROOT", "chk.dept");      // serves both offices (nearest ancestor)
        seat(seats, "CHKD-2", "CHK-DEPT2", "OFF-ROOT", "chk.dept2");
        seat(seats, "CHKO-X", "CHK-OFFICE", "OFF-X", "chk.office.x");   // office Y has no seat of this role
        seat(seats, "CHKS-X", "CHK-SELF", "OFF-X", "init.x");           // held by the initiator of office X's bills
        seat(seats, "QC-X", "QC", "OFF-X", "qc.x");                     // the conditional check (SD-584 step 3)
    }

    @AfterAll
    static void tearDown() {
        engine.close();
        engine = null;
        driver = null;
        config = null;
        sim = null;
        PackRuntime.reset();
    }

    static void seat(InMemorySeatDirectory d, String id, String role, String office, String person) {
        d.addSeat(TENANT, id, role, office, null);
        d.addHolding(TENANT, new SeatHolding(id, person, SeatHolding.Basis.SUBSTANTIVE, "test",
                LocalDate.of(2000, 1, 1), null));
    }

    // ---- wiring: config.profile goes to the real ConfigConnector, everything else to the simulator ------------------

    /** The simulator for every connector, except queries of {@code config.profile} while a test configured one. */
    static final class Routing implements ConnectorGateway {
        @Override
        public ConnectorResult query(ConnectorRequest r) {
            return route(r);
        }

        @Override
        public ConnectorResult submit(ConnectorRequest r) {
            return sim.submit(r);
        }

        @Override
        public ConnectorResult lookup(String tenantId, String connector, String operationId) {
            return sim.lookup(tenantId, connector, operationId);
        }

        @Override
        public ConnectorResult cancel(String tenantId, String connector, String operationId, String reason) {
            return sim.cancel(tenantId, connector, operationId, reason);
        }

        @Override
        public String openReconciliation(org.sangam.packs.port.ReconciliationRequest request) {
            return sim.openReconciliation(request);
        }

        @Override
        public org.sangam.core.layer.CapabilityClass capabilityOf(String connector) {
            return sim.capabilityOf(connector);
        }
    }

    /** True: every {@code config.profile} query fails (the configuration service is down). */
    static volatile boolean configDown;

    static ConnectorResult route(ConnectorRequest r) {
        if ("config.profile".equals(r.connector()) && configDown) {
            return ConnectorResult.failed("UNAVAILABLE", "configuration service down (test)");
        }
        if (!"config.profile".equals(r.connector()) || config == null) {
            return sim.query(r);
        }
        // the root case of the call (the integration gateway sends the root, SL-119); P1's checks run in the root
        String root = r.processInstanceId();
        org.sangam.core.integration.ConnectorResult res = config.invoke(new org.sangam.core.integration.ConnectorRequest(
                r.tenantId(), UUID.randomUUID(), "a", 1, root, r.businessKey(), r.operation(), r.payload(), null));
        if (res instanceof org.sangam.core.integration.ConnectorResult.Success s) {
            return ConnectorResult.completed("CFG", s.output());
        }
        org.sangam.core.integration.ConnectorResult.BusinessFailure f =
                (org.sangam.core.integration.ConnectorResult.BusinessFailure) res;
        return ConnectorResult.failed(f.code(), f.message());
    }

    record Config(InMemoryProfileRepository repo, ProfileResolver resolver, ConfigAdminService admin) {
    }

    /** A fresh store with the documents of one resource folder ACTIVE (shipped as approved reference data). */
    static Config configure(String folder, String... files) {
        InMemoryProfileRepository repo = new InMemoryProfileRepository();
        ProfileResolver resolver = new ProfileResolver(repo, LAYERS);
        ConfigAdminService admin = new ConfigAdminService(repo, resolver, new ProfileValidator(LAYERS),
                new ConfigAdminService.InMemoryChangeLog(), null);
        List<ProfileDocument> docs = new ArrayList<>();
        for (String f : files) {
            docs.add(doc(folder + "/" + f));
        }
        admin.importActive(docs, "release");
        // a case's stored binding: the profileVersion its start listener bound (CFG_CASE_BINDING in the server)
        config = new ConfigConnector(resolver, new ClassificationRegistry(new MasterStore.InMemory()),
                new NumberSeries.InMemory(), new ProfileBusinessClock(resolver, java.time.Clock.systemUTC()),
                (tenant, rootId) -> Optional.ofNullable(engine.getRuntimeService().getVariable(rootId, "profileVersion"))
                        .map(Object::toString));
        return new Config(repo, resolver, admin);
    }

    static ProfileDocument doc(String resource) {
        try (InputStream in = ConfigRulesEngineTest.class.getResourceAsStream("/config-rules/" + resource)) {
            if (in == null) {
                throw new IllegalStateException("missing resource " + resource);
            }
            return ProfileLoader.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Maker saves and submits, a different checker approves the hash she saw, then activation validates the chains. */
    static void change(Config c, String resource) {
        ProfileDocument d = doc(resource);
        c.admin().saveDraft(d, "cfg.maker");
        c.admin().submit(d.id(), d.version(), "cfg.maker");
        c.admin().approve(d.id(), d.version(), "cfg.checker", c.repo().get(d.id(), d.version()).orElseThrow().hash());
        c.admin().activate(d.id(), d.version(), "cfg.checker", List.of(TENANT));
    }

    // ---- driving a bill ----------------------------------------------------------------------------------------

    static void start(String bk, String office, String clerkSeat, String clerk) {
        start(bk, office, clerkSeat, clerk, 1_000_000L);
    }

    static void start(String bk, String office, String clerkSeat, String clerk, long amountPaise) {
        Map<String, Object> v = new HashMap<>();
        v.put("payee", "Example Payee");
        v.put("account", "50100012345678");
        v.put("ifsc", "SBIN0001234");
        v.put("payeePartyId", "PARTY-EXAMPLE");
        v.put("amount", amountPaise);
        v.put("invoiceNo", "INV-" + bk);
        v.put("budgetHead", "4059-01-051");
        v.put("sanctionRef", "AA/1");
        v.put("actingSeat", clerkSeat);
        v.put("initiator", clerk);
        v.put("officeId", office);
        engine.getRuntimeService().createProcessInstanceByKey(P1).businessKey(bk).setVariables(v)
                .processDefinitionTenantId(TENANT).execute();
    }

    static String seatOf(Task t) {
        return engine.getTaskService().getIdentityLinksForTask(t.getId()).stream().map(IdentityLink::getGroupId)
                .filter(java.util.Objects::nonNull).findFirst().orElse("none");
    }

    /** Acting as the holder of the task's seat; only scrutiny and the checks are answered (the run stops after). */
    static Answer answer(Task t, List<String> checkSeats) {
        String seat = seatOf(t);
        String person = PackRuntime.seats().holderOf(TENANT, seat, LocalDate.now()).orElse("user." + seat);
        return switch (t.getTaskDefinitionKey()) {
            case "sc_scrutiny" -> Answer.of(person, seat, "scrutinyDecision", "accept");
            case "p1_extraCheck" -> {
                checkSeats.add(seat);
                yield Answer.of(person, seat, "p1_extraCheckDecision", "concur", "remarks", "seen");
            }
            default -> null;
        };
    }

    /** Runs the bill to the first task after the checks; returns the seats the checks landed on. */
    static List<String> runToRecommendation(String bk) {
        List<String> checkSeats = new ArrayList<>();
        driver.run(bk, t -> answer(t, checkSeats), 30);
        return checkSeats;
    }

    static String openTask(String bk) {
        List<Task> open = engine.getTaskService().createTaskQuery().processInstanceBusinessKeyLike(bk + "%").list();
        return open.isEmpty() ? null : open.get(0).getTaskDefinitionKey();
    }

    static Object var(String bk, String name) {
        return driver.var(bk, name);
    }

    // ---- (a) layered rules -----------------------------------------------------------------------------------------

    @Test
    void layeredRulesAddChecksPerLayerKeepBoundVersionsAndRefuseOnlyTheUnstaffedOffice() {
        Config c = configure("layered", "1-state.yaml", "2-department.yaml", "3-office-x.yaml", "3-office-y.yaml");

        // office X: department check then office check, each a real task on the right seat
        start("CR-X1", "OFF-X", "CLRK-X", "init.x");
        assertTrue(String.valueOf(var("CR-X1", "profileVersion")).contains("CFGT/OFF-X@1"),
                "the case binds the office overlay: " + var("CR-X1", "profileVersion"));
        assertEquals(List.of("CHKD-1", "CHKO-X"), runToRecommendation("CR-X1"));
        assertEquals("dept-check,office-check", var("CR-X1", "p1_extraCheckIds"));
        assertFalse("p1_extraCheck".equals(openTask("CR-X1")), "the case moved on after the checks");

        // an office change dropping the department's check is refused; the office keeps version 1
        ConfigException refused = assertThrows(ConfigException.class,
                () -> change(c, "change-office-x-drops-dept-check.yaml"));
        assertEquals("ACTIVATION_REFUSED", refused.code());
        assertTrue(refused.findings().stream().anyMatch(f -> f.code().equals(ProfileResolver.APPEND_ONLY_VIOLATION)),
                refused.findings().toString());
        assertEquals(ProfileRepository.Status.APPROVED, c.repo().get("CFGT/OFF-X", "2").orElseThrow().status());

        // in flight: X2 starts under department v1, then v2 (a second department check) activates
        start("CR-X2", "OFF-X", "CLRK-X", "init.x");
        change(c, "change-department-adds-check.yaml");
        start("CR-X3", "OFF-X", "CLRK-X", "init.x");
        assertEquals(List.of("CHKD-1", "CHKO-X"), runToRecommendation("CR-X2"), "the running case keeps v1");
        assertEquals(List.of("CHKD-1", "CHKD-2", "CHKO-X"), runToRecommendation("CR-X3"), "a new case takes v2");

        // office Y: the office check's role has no seat there: only Y's case is refused
        start("CR-Y1", "OFF-Y", "CLRK-Y", "init.y");
        RuntimeException e = assertThrows(RuntimeException.class, () -> runToRecommendation("CR-Y1"));
        assertTrue(String.valueOf(e.getMessage()).contains("SEAT_UNRESOLVED"), e.getMessage());
        start("CR-X4", "OFF-X", "CLRK-X", "init.x");
        assertEquals(List.of("CHKD-1", "CHKD-2", "CHKO-X"), runToRecommendation("CR-X4"), "office X still proceeds");
    }

    // ---- (b) permissive rules ---------------------------------------------------------------------------------------

    @Test
    void permissiveProfilePassesStraightThrough() {
        configure("permissive", "1-tenant.yaml");
        start("CR-P1", "OFF-X", "CLRK-X", "init.x");
        assertEquals(List.of(), runToRecommendation("CR-P1"));
        assertEquals(0, var("CR-P1", "p1_extraCheckCount"));
        String next = openTask("CR-P1");
        assertTrue(next != null && !next.equals("p1_extraCheck"), "moved on to " + next);
    }

    // ---- refusals: fail closed, never a stuck check --------------------------------------------------------------

    /** Runs the bill; returns the refusal message and asserts that no check task was created. */
    static String refusedAtChecks(String bk) {
        RuntimeException e = assertThrows(RuntimeException.class, () -> runToRecommendation(bk));
        assertFalse("p1_extraCheck".equals(openTask(bk)), "no check task after a refusal");
        assertEquals(0L, engine.getTaskService().createTaskQuery().processInstanceBusinessKeyLike(bk + "%")
                .taskDefinitionKey("p1_extraCheck").count());
        return String.valueOf(e.getMessage());
    }

    @Test
    void configurationUnavailableRefusesTheCaseFailClosed() {
        configure("layered", "1-state.yaml", "2-department.yaml", "3-office-x.yaml", "3-office-y.yaml");
        configDown = true;
        try {
            start("CR-D1", "OFF-X", "CLRK-X", "init.x");
            String m = refusedAtChecks("CR-D1");
            assertTrue(m.contains("CONFIG_UNAVAILABLE"), m);
        } finally {
            configDown = false;
        }
    }

    @Test
    void checkSeatHeldByAnEarlierActorIsRefusedUpFront() {
        configure("sod", "1-self.yaml");
        start("CR-D2A", "OFF-X", "CLRK-X", "init.x");
        String m = refusedAtChecks("CR-D2A");
        assertTrue(m.contains("SOD_VIOLATION"), m);
    }

    @Test
    void twoChecksOnTheSameSeatAreRefusedUpFront() {
        configure("sod", "1-twice.yaml");
        start("CR-D2B", "OFF-X", "CLRK-X", "init.x");
        String m = refusedAtChecks("CR-D2B");
        assertTrue(m.contains("SOD_VIOLATION"), m);
    }

    @Test
    void moreChecksThanTheModelBoundAreRefused() {
        configure("overlimit", "1-eleven.yaml");
        start("CR-D5", "OFF-X", "CLRK-X", "init.x");
        String m = refusedAtChecks("CR-D5");
        assertTrue(m.contains("CHECKS_OVER_LIMIT"), m);
    }

    // ---- (c) conditional checks (SD-584 step 3): `when` over case variables ---------------------------------------

    @Test
    void aConditionalCheckAppliesOnlyWhenItsConditionHolds() {
        configure("conditional", "1-amount.yaml");
        start("CR-C1", "OFF-X", "CLRK-X", "init.x", 84_000_000L); // Rs 8,40,000 in paise
        assertEquals(List.of("QC-X"), runToRecommendation("CR-C1"), "above the amount: one check task");
        assertEquals(1, var("CR-C1", "p1_extraCheckCount"));
        assertEquals("QC", var("CR-C1", "p1_extraCheckIds"));

        start("CR-C2", "OFF-X", "CLRK-X", "init.x", 40_000_000L); // Rs 4,00,000 in paise
        assertEquals(List.of(), runToRecommendation("CR-C2"), "below the amount: no check task");
        assertEquals(0, var("CR-C2", "p1_extraCheckCount"));
        String next = openTask("CR-C2");
        assertTrue(next != null && !next.equals("p1_extraCheck"), "moved on to " + next);
    }

    @Test
    void aMalformedConditionIsRefusedFailClosed() {
        configure("conditional", "1-malformed.yaml");
        start("CR-C3", "OFF-X", "CLRK-X", "init.x", 84_000_000L);
        String m = refusedAtChecks("CR-C3");
        assertTrue(m.contains("422 CONDITION_INVALID"), m);
    }

    @Test
    void aConditionOnAMissingVariableIsRefusedNotReadAsFalse() {
        configure("conditional", "1-missing.yaml");
        start("CR-C4", "OFF-X", "CLRK-X", "init.x", 84_000_000L);
        String m = refusedAtChecks("CR-C4");
        assertTrue(m.contains("422 CONDITION_VARIABLE_MISSING") && m.contains("notAVariable"), m);
    }

    @Test
    void aConditionalCheckAppendsUnderTheAppendOnlyListAndCannotWeakenAnEarlierCheck() {
        Config c = configure("layered", "1-state.yaml", "2-department.yaml", "3-office-x.yaml", "3-office-y.yaml");
        // a condition added to the department's check by the office is a changed entry: refused
        ConfigException refused = assertThrows(ConfigException.class,
                () -> change(c, "change-office-x-makes-dept-check-conditional.yaml"));
        assertEquals("ACTIVATION_REFUSED", refused.code());
        assertTrue(refused.findings().stream().anyMatch(f -> f.code().equals(ProfileResolver.APPEND_ONLY_VIOLATION)),
                refused.findings().toString());

        // a new conditional check appended by the office is allowed and applies only above the amount
        Config c2 = configure("layered", "1-state.yaml", "2-department.yaml", "3-office-x.yaml", "3-office-y.yaml");
        change(c2, "change-office-x-adds-conditional-check.yaml");
        start("CR-C6", "OFF-X", "CLRK-X", "init.x", 84_000_000L);
        assertEquals(List.of("CHKD-1", "CHKO-X", "QC-X"), runToRecommendation("CR-C6"));
        start("CR-C7", "OFF-X", "CLRK-X", "init.x", 40_000_000L);
        assertEquals(List.of("CHKD-1", "CHKO-X"), runToRecommendation("CR-C7"));
    }

    @Test
    void aConditionalCheckOnASeatHeldByAnEarlierActorIsStillRefusedByExcludeActors() {
        configure("conditional", "1-amount.yaml");
        // the initiator of this bill holds the only QC seat of office X: EXCLUDE_ACTORS refuses it up front
        start("CR-C5", "OFF-X", "CLRK-X", "qc.x", 84_000_000L);
        String m = refusedAtChecks("CR-C5");
        assertTrue(m.contains("SOD_VIOLATION"), m);
    }

    @Test
    void aReturnedCheckSendsTheBillToRevise() {
        configure("layered", "1-state.yaml", "2-department.yaml", "3-office-x.yaml", "3-office-y.yaml");
        start("CR-D7", "OFF-X", "CLRK-X", "init.x");
        List<String> checkSeats = new ArrayList<>();
        driver.run("CR-D7", t -> {
            if ("p1_extraCheck".equals(t.getTaskDefinitionKey())) {
                String seat = seatOf(t);
                checkSeats.add(seat);
                return Answer.of(PackRuntime.seats().holderOf(TENANT, seat, LocalDate.now()).orElseThrow(), seat,
                        "p1_extraCheckDecision", "return", "remarks", "documents missing");
            }
            return "sc_scrutiny".equals(t.getTaskDefinitionKey()) ? answer(t, new ArrayList<>()) : null;
        }, 30);
        assertEquals(List.of("CHKD-1"), checkSeats, "the first return ends the round; the second check never opens");
        assertEquals("return", var("CR-D7", "p1_extraCheckDecision"));
        assertEquals("p1_revise", openTask("CR-D7"));
    }
}
