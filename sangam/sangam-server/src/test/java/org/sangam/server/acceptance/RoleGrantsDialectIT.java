// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.sangam.core.layer.Dialect;
import org.sangam.persistence.SangamSchema;
import org.sangam.rest.adapter.jdbc.JdbcRoleGrantAdapter;
import org.sangam.rest.adapter.memory.GroupPermissionAdapter;
import org.sangam.rest.config.SpringTxSupport;
import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.port.RoleGrantPort;
import org.sangam.rest.support.Permissions;
import org.sangam.rest.support.RoleGrantPermissionPort;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * SD-593 on the lane's real database: changesets 0051-01..02 apply through {@link SangamSchema#apply}, and the role
 * grant store answers the same (grant in force, expired, other tenant, Sangam group membership) as on H2.
 */
class RoleGrantsDialectIT {

    static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

    private static Dialect dialect() {
        return switch (AcceptanceDatabase.name()) {
            case "postgres" -> Dialect.POSTGRESQL;
            case "oracle" -> Dialect.ORACLE;
            case "sqlserver" -> Dialect.SQLSERVER;
            case "mysql" -> Dialect.MYSQL;
            default -> throw new IllegalStateException(AcceptanceDatabase.name());
        };
    }

    @Test
    void migrationAppliesAndGrantsAnswerAsOnH2() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(AcceptanceDatabase.jdbcUrl(),
                AcceptanceDatabase.username(), AcceptanceDatabase.password());
        SangamSchema.apply(ds);
        SpringTxSupport tx = new SpringTxSupport(ds, new DataSourceTransactionManager(ds), dialect());
        RoleGrantPort port = new JdbcRoleGrantAdapter(tx);
        String a = "rg-a-" + UUID.randomUUID().toString().substring(0, 8);
        String b = "rg-b-" + UUID.randomUUID().toString().substring(0, 8);
        PermissionPort perms = new RoleGrantPermissionPort(new GroupPermissionAdapter(), port, t -> true,
                Clock.fixed(NOW, ZoneOffset.UTC));

        port.saveRole(a, "maker", "reader", "Reader", new TreeSet<>(Set.of(Permissions.TASK_READ)), "ACTIVE");
        port.createAssignment(a, "maker", "reader", "PRINCIPAL", "o1", NOW.minusSeconds(60), null, "r", "ACTIVE");
        port.createAssignment(a, "maker", "reader", "PRINCIPAL", "old", NOW.minusSeconds(600), NOW.minusSeconds(1),
                null, "ACTIVE");
        port.createAssignment(a, "maker", "reader", "GROUP", "desk", NOW.minusSeconds(60), null, null, "ACTIVE");
        try (var c = ds.getConnection(); var st = c.prepareStatement("INSERT INTO SEC_PERSON(tenant_id, person_id,"
                + " external_subject, status, source, created_at) VALUES (?,?,?,?,?,?)")) {
            st.setString(1, a);
            st.setString(2, "P-9");
            st.setString(3, "o9");
            st.setString(4, "ACTIVE");
            st.setString(5, "LOCAL");
            st.setTimestamp(6, java.sql.Timestamp.from(NOW));
            st.executeUpdate();
        }
        try (var c = ds.getConnection(); var st = c.prepareStatement("INSERT INTO SEC_GROUP_MEMBER(tenant_id, group_id,"
                + " person_id, source, added_at) VALUES (?,?,?,?,?)")) {
            st.setString(1, a);
            st.setString(2, "desk");
            st.setString(3, "P-9");
            st.setString(4, "LOCAL");
            st.setTimestamp(5, java.sql.Timestamp.from(NOW));
            st.executeUpdate();
        }

        assertTrue(perms.has(ctx(a, "o1"), Permissions.TASK_READ), "grant in force");
        assertFalse(perms.has(ctx(a, "old"), Permissions.TASK_READ), "expired");
        assertTrue(perms.has(ctx(a, "o9"), Permissions.TASK_READ), "Sangam group membership");
        assertTrue(perms.has(ctx(a, "x", "desk"), Permissions.TASK_READ), "token group");
        assertFalse(perms.has(ctx(b, "o1"), Permissions.TASK_READ), "other tenant");
        assertEquals(1, port.roles(a).size());
        assertEquals(0, port.roles(b).size());
        assertEquals("REVOKED", port.decideRole(a, "reader", Set.of("ACTIVE"), "REVOKED", "checker").orElseThrow()
                .state());
        assertFalse(perms.has(ctx(a, "o1"), Permissions.TASK_READ), "revoked role");
    }

    private static RequestContext ctx(String tenant, String principal, String... groups) {
        return new RequestContext(tenant, principal, Set.of(groups), null, null, null, null, null, "OIDC");
    }
}
