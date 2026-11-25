// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.core.layer.Dialect;
import org.sangam.persistence.SangamSchema;
import org.sangam.rest.adapter.jdbc.JdbcRoleGrantAdapter;
import org.sangam.rest.adapter.memory.GroupPermissionAdapter;
import org.sangam.rest.config.SpringTxSupport;
import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.AuditPort;
import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.port.RoleGrantPort;
import org.sangam.rest.support.Permissions;
import org.sangam.rest.support.RoleGrantPermissionPort;
import org.sangam.rest.support.RoleGrantService;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * SD-593: tenant role grants on the generated H2 changelog (0051-01..02): allow, deny, the off-by-default tenant
 * switch, expiry, cross-tenant isolation, Sangam group membership, maker-checker on high-risk grants and the audit.
 */
class RoleGrantsH2Test {

    static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

    private JdbcDataSource h2;
    private RoleGrantPort port;
    private final List<String> audits = new ArrayList<>();
    private final Set<String> enabledTenants = new java.util.HashSet<>(Set.of("t-a", "t-b"));
    private PermissionPort permissions;
    private RoleGrantService service;

    @BeforeEach
    void schema() {
        h2 = new JdbcDataSource();
        h2.setURL("jdbc:h2:mem:rg" + UUID.randomUUID().toString().replace("-", "") + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        SangamSchema.apply(h2);
        SpringTxSupport tx = new SpringTxSupport(h2, new DataSourceTransactionManager(h2), Dialect.POSTGRESQL);
        port = new JdbcRoleGrantAdapter(tx);
        permissions = new RoleGrantPermissionPort(new GroupPermissionAdapter(), port, enabledTenants::contains,
                Clock.fixed(NOW, ZoneOffset.UTC));
        service = new RoleGrantService(port, permissions, audit(), tx);
    }

    private AuditPort audit() {
        return (AuditPort) Proxy.newProxyInstance(AuditPort.class.getClassLoader(), new Class<?>[] {AuditPort.class},
                (proxy, m, args) -> {
                    if (m.getName().equals("record")) {
                        audits.add(args[1] + " " + args[2]);
                        return "e";
                    }
                    throw new UnsupportedOperationException(m.getName());
                });
    }

    static RequestContext ctx(String tenant, String principal, String... groups) {
        return new RequestContext(tenant, principal, Set.of(groups), null, null, null, null, null, "OIDC");
    }

    private RequestContext admin(String tenant, String who) {
        return ctx(tenant, who, Permissions.GROUP_TENANT_ADMIN);
    }

    private void grant(String tenant, String role, List<String> perms, String type, String subject, Instant from,
                       Instant to) {
        service.saveRole(admin(tenant, "maker"), role, null, perms);
        service.assign(admin(tenant, "maker"), role, type, subject, from, to, "test");
    }

    @Test
    void anActiveGrantAddsItsPermissionsAndNothingElse() {
        RequestContext officer = ctx("t-a", "officer.1");
        assertFalse(permissions.has(officer, Permissions.TASK_READ), "before: no permission without the token role");
        grant("t-a", "reader", List.of(Permissions.TASK_READ, Permissions.TASK_WRITE), "PRINCIPAL", "officer.1",
                NOW.minusSeconds(60), null);
        assertTrue(permissions.has(officer, Permissions.TASK_READ));
        assertTrue(permissions.has(officer, Permissions.TASK_WRITE));
        assertFalse(permissions.has(officer, Permissions.PACKAGE_DEPLOY));
        assertTrue(permissions.permissions(officer).containsAll(Set.of(Permissions.TASK_READ, Permissions.TASK_WRITE)));
        assertFalse(permissions.has(ctx("t-a", "officer.2"), Permissions.TASK_READ), "another principal gets nothing");
        assertTrue(audits.contains("sec:t-a ROLE_GRANT_ROLE_SAVED"));
        assertTrue(audits.contains("sec:t-a ROLE_GRANT_ASSIGNMENT_CREATED"));
    }

    @Test
    void tokenGroupsAndGrantsAreAUnion() {
        grant("t-a", "dep-reader", List.of(Permissions.DEPLOYMENT_READ), "GROUP", "clerks", NOW.minusSeconds(1), null);
        RequestContext user = ctx("t-a", "u1", Permissions.GROUP_USER, "clerks");
        assertTrue(permissions.has(user, Permissions.TASK_READ), "token group permission kept");
        assertTrue(permissions.has(user, Permissions.DEPLOYMENT_READ), "group grant added");
    }

    @Test
    void offByDefaultForATenantWithoutTheSwitch() {
        enabledTenants.remove("t-a");
        grant("t-a", "reader", List.of(Permissions.TASK_READ), "PRINCIPAL", "officer.1", NOW.minusSeconds(60), null);
        RequestContext officer = ctx("t-a", "officer.1");
        assertFalse(permissions.has(officer, Permissions.TASK_READ), "switch off: grants confer nothing");
        assertEquals(Set.of(), permissions.permissions(officer));
        RequestContext user = ctx("t-a", "officer.1", Permissions.GROUP_USER);
        assertEquals(new GroupPermissionAdapter().permissions(user), permissions.permissions(user),
                "switch off: exactly the token's group permissions");
    }

    @Test
    void anExpiredOrNotYetValidAssignmentConfersNothing() {
        grant("t-a", "reader", List.of(Permissions.TASK_READ), "PRINCIPAL", "old", NOW.minusSeconds(3600),
                NOW.minusSeconds(1));
        service.assign(admin("t-a", "maker"), "reader", "PRINCIPAL", "future", NOW.plusSeconds(60), null, null);
        service.assign(admin("t-a", "maker"), "reader", "PRINCIPAL", "edge", NOW.minusSeconds(60), NOW, null);
        assertFalse(permissions.has(ctx("t-a", "old"), Permissions.TASK_READ), "expired");
        assertFalse(permissions.has(ctx("t-a", "future"), Permissions.TASK_READ), "not yet valid");
        assertFalse(permissions.has(ctx("t-a", "edge"), Permissions.TASK_READ), "validTo is exclusive");
    }

    @Test
    void aGrantOfAnotherTenantNeverCounts() {
        grant("t-b", "reader", List.of(Permissions.TASK_READ), "PRINCIPAL", "officer.1", NOW.minusSeconds(60), null);
        grant("t-b", "grp", List.of(Permissions.TASK_READ), "GROUP", "clerks", NOW.minusSeconds(60), null);
        assertTrue(permissions.has(ctx("t-b", "officer.1"), Permissions.TASK_READ));
        assertFalse(permissions.has(ctx("t-a", "officer.1"), Permissions.TASK_READ), "same principal, other tenant");
        assertFalse(permissions.has(ctx("t-a", "x", "clerks"), Permissions.TASK_READ), "same group, other tenant");
        assertTrue(service.roles(admin("t-a", "maker")).isEmpty(), "tenant A lists none of B's roles");
        assertTrue(service.assignments(admin("t-a", "maker")).isEmpty());
    }

    @Test
    void sangamGroupMembershipCounts() throws Exception {
        try (var c = h2.getConnection(); var st = c.createStatement()) {
            st.executeUpdate("INSERT INTO SEC_PERSON(tenant_id, person_id, external_subject, status, created_at)"
                    + " VALUES ('t-a','P-1','officer.9','ACTIVE',CURRENT_TIMESTAMP)");
            st.executeUpdate("INSERT INTO SEC_GROUP_MEMBER(tenant_id, group_id, person_id, source, added_at)"
                    + " VALUES ('t-a','treasury-accounts','P-1','LOCAL',CURRENT_TIMESTAMP)");
            st.executeUpdate("INSERT INTO SEC_PERSON(tenant_id, person_id, external_subject, status, created_at)"
                    + " VALUES ('t-b','P-1','officer.9','ACTIVE',CURRENT_TIMESTAMP)");
        }
        grant("t-a", "acc", List.of(Permissions.TASK_READ), "GROUP", "treasury-accounts", NOW.minusSeconds(1), null);
        assertTrue(permissions.has(ctx("t-a", "officer.9"), Permissions.TASK_READ), "member through Sangam records");
        assertFalse(permissions.has(ctx("t-b", "officer.9"), Permissions.TASK_READ), "membership of another tenant");
    }

    @Test
    void unknownOrPlatformPermissionsAreRefusedAndStoredUnknownsConferNothing() {
        assertEquals("ROLE_GRANT_INVALID", assertThrows(ApiProblem.class, () -> service.saveRole(admin("t-a", "m"),
                "bad", null, List.of("no.such.permission"))).code());
        assertEquals("ROLE_GRANT_INVALID", assertThrows(ApiProblem.class, () -> service.saveRole(admin("t-a", "m"),
                "bad", null, List.of(Permissions.CATALOGUE_REVIEW))).code());
        assertEquals("ROLE_GRANT_INVALID", assertThrows(ApiProblem.class, () -> service.saveRole(admin("t-a", "m"),
                "bad", null, List.of("*"))).code());
        // a row written outside the service (e.g. a catalogue that shrank) still confers only catalogue permissions
        port.saveRole("t-a", "m", "raw", "raw", new java.util.TreeSet<>(Set.of("*", Permissions.TASK_READ)), "ACTIVE");
        port.createAssignment("t-a", "m", "raw", "PRINCIPAL", "p", NOW.minusSeconds(1), null, null, "ACTIVE");
        assertTrue(permissions.has(ctx("t-a", "p"), Permissions.TASK_READ));
        assertFalse(permissions.has(ctx("t-a", "p"), Permissions.PACKAGE_DEPLOY), "'*' is never a grant");
    }

    @Test
    void aLookupErrorConfersNothing() {
        PermissionPort broken = new RoleGrantPermissionPort(new GroupPermissionAdapter(), port, t -> {
            throw new IllegalStateException("settings unreadable");
        }, Clock.fixed(NOW, ZoneOffset.UTC));
        grant("t-a", "reader", List.of(Permissions.TASK_READ), "PRINCIPAL", "o", NOW.minusSeconds(1), null);
        assertFalse(broken.has(ctx("t-a", "o"), Permissions.TASK_READ));
    }

    @Test
    void highRiskGrantsNeedASecondPerson() {
        var role = service.saveRole(admin("t-a", "maker"), "deployer", "Deployer", List.of(Permissions.PACKAGE_DEPLOY));
        assertEquals("PENDING", role.state());
        var a = service.assign(admin("t-a", "maker"), "deployer", "PRINCIPAL", "dev.1", NOW.minusSeconds(1), null, "x");
        assertEquals("PENDING", a.state());
        RequestContext dev = ctx("t-a", "dev.1");
        assertFalse(permissions.has(dev, Permissions.PACKAGE_DEPLOY), "pending confers nothing");

        assertEquals("SEGREGATION_OF_DUTIES", assertThrows(ApiProblem.class,
                () -> service.decideRole(admin("t-a", "maker"), "deployer", "APPROVE", null)).code());
        service.decideRole(admin("t-a", "checker"), "deployer", "APPROVE", "ok");
        assertFalse(permissions.has(dev, Permissions.PACKAGE_DEPLOY), "assignment still pending");
        assertEquals("SEGREGATION_OF_DUTIES", assertThrows(ApiProblem.class,
                () -> service.decideAssignment(admin("t-a", "maker"), a.id(), "APPROVE", null)).code());
        assertEquals("SEGREGATION_OF_DUTIES", assertThrows(ApiProblem.class,
                () -> service.decideAssignment(admin("t-a", "dev.1"), a.id(), "APPROVE", null)).code(),
                "the beneficiary never approves their own grant");
        service.decideAssignment(admin("t-a", "checker"), a.id(), "APPROVE", "ok");
        assertTrue(permissions.has(dev, Permissions.PACKAGE_DEPLOY));

        service.decideAssignment(admin("t-a", "maker"), a.id(), "REVOKE", "done");
        assertFalse(permissions.has(dev, Permissions.PACKAGE_DEPLOY), "revocation is immediate");
        assertEquals("INVALID_TRANSITION", assertThrows(ApiProblem.class,
                () -> service.decideAssignment(admin("t-a", "checker"), a.id(), "APPROVE", null)).code());
        assertTrue(audits.contains("sec:t-a ROLE_GRANT_ROLE_ACTIVE"));
        assertTrue(audits.contains("sec:t-a ROLE_GRANT_ASSIGNMENT_ACTIVE"));
        assertTrue(audits.contains("sec:t-a ROLE_GRANT_ASSIGNMENT_REVOKED"));
    }

    /**
     * SD-595 removal path: every example role (IFMS 3.0 role set, deploy/demo/role-grants-example.json) is grantable,
     * and a role marked equivalentToGroup gives, through the grants alone, exactly the permissions of that realm role.
     */
    @Test
    void exampleRolesAreGrantableAndGrantsAloneEqualTheDemoRealmRoles() throws Exception {
        java.nio.file.Path seed = java.nio.file.Path.of("..", "deploy", "demo", "role-grants-example.json");
        com.fasterxml.jackson.databind.JsonNode roles = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(seed.toFile()).get("roles");
        int equivalents = 0;
        for (com.fasterxml.jackson.databind.JsonNode r : roles) {
            List<String> perms = new ArrayList<>();
            r.get("permissions").forEach(p -> perms.add(p.asText()));
            String key = r.get("key").asText();
            service.saveRole(admin("t-a", "maker"), key, r.get("name").asText(), perms);
            if (org.sangam.rest.support.RoleGrantRules.highRisk(perms)) {
                service.decideRole(admin("t-a", "checker"), key, "APPROVE", "seed");
            }
            var a = service.assign(admin("t-a", "maker"), key, "PRINCIPAL", "p-" + key, NOW.minusSeconds(1), null, null);
            if ("PENDING".equals(a.state())) {
                service.decideAssignment(admin("t-a", "checker"), a.id(), "APPROVE", "seed");
            }
            if (r.has("equivalentToGroup")) {
                equivalents++;
                String group = r.get("equivalentToGroup").asText();
                assertEquals(new GroupPermissionAdapter().permissions(ctx("t-a", "x", group)),
                        permissions.permissions(ctx("t-a", "p-" + key)),
                        key + ": the grant alone equals realm role " + group);
            } else {
                assertEquals(Set.copyOf(perms), permissions.permissions(ctx("t-a", "p-" + key)), key);
            }
        }
        assertEquals(2, equivalents);
    }

    @Test
    void administrationNeedsTheGrantAdminPermission() {
        assertEquals("ACTION_NOT_PERMITTED", assertThrows(ApiProblem.class,
                () -> service.roles(ctx("t-a", "u", Permissions.GROUP_USER))).code());
        assertEquals("ACTION_NOT_PERMITTED", assertThrows(ApiProblem.class,
                () -> service.saveRole(ctx("t-a", "u", Permissions.GROUP_USER), "r", null,
                        List.of(Permissions.TASK_READ))).code());
    }
}
