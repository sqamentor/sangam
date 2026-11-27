// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.core.layer.Jdbc;
import org.sangam.core.layer.Transactions;
import org.sangam.core.security.SecurityIdentity;
import org.sangam.persistence.SangamSchema;
import org.sangam.rest.config.SpringTxSupport;
import org.sangam.rest.port.AdminPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.support.RestProperties;
import org.sangam.rest.support.TxSupport;
import org.sangam.security.SangamSecurity;
import org.sangam.security.dialect.SecurityDialect;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * SD-669 F5: PUT /admin/seats/by-id answered 200 and dropped {@code roles}. A seat's roles are now persisted exactly
 * (as its seat: role bindings) and read back; an unknown role is refused, never dropped.
 */
class SeatRolesPersistH2Test {

    static final String T = "t-sd669-f5";

    private SecurityAdminBridge bridge;
    private final RequestContext ctx = new RequestContext(T, "f5-admin", Set.of("sangam-system"), null, null, null,
            null, null, "SYSTEM");

    @BeforeEach
    void schema() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:f5" + UUID.randomUUID().toString().replace("-", "") + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        SangamSchema.apply(ds);
        SangamSecurity security;
        try (Connection c = ds.getConnection()) {
            security = new SangamSecurity(SecurityDialect.detect(c), null);
        }
        Instant past = Instant.parse("2020-01-01T00:00:00Z");
        SecurityIdentity system = SecurityIdentity.system(T, "f5-admin");
        Transactions.of(ds).inTransaction(c -> {
            Jdbc.update(c, "INSERT INTO SEC_TENANT(tenant_id, name_en, status, config, quotas, four_eyes, created_at)"
                    + " VALUES (?,?,?,?,?,?,?)", T, "t", "ACTIVE", "{}", "{}", 0, past);
            security.orgUnits().defineLevels(c, system, List.of("HEAD_OFFICE"));
            security.roles().defineRole(c, system, "HOO", "Head of office", List.of());
            security.roles().defineRole(c, system, "DDO", "Drawing officer", List.of());
            return null;
        });
        bridge = new SecurityAdminBridge(security,
                new SpringTxSupport(ds, new DataSourceTransactionManager(ds), TxSupport.detectDialect(ds)), null, new RestProperties());
        bridge.createOrgUnit(ctx, new AdminPort.OrgUnit("HQ", T, null, "HQ", "Head office", Map.of(), "HEAD_OFFICE", true,
                Map.of(), 0));
        bridge.createSeat(ctx, new AdminPort.Seat("S1", T, "HQ", "S1", "Head of Office", "Head of Office", 1, null,
                List.of(), true, Map.of(), 0));
    }

    private AdminPort.Seat withRoles(List<String> roles) {
        AdminPort.Seat s = bridge.seat(ctx, "S1");
        return new AdminPort.Seat(s.id(), T, s.orgUnitId(), s.code(), s.designation(), s.name(), s.hierarchyLevel(),
                s.reportsToSeatId(), roles, s.active(), s.attributes(), s.revision());
    }

    @Test
    void rolesArePersistedExactlyAndReadBack() {
        assertEquals(List.of("DDO", "HOO"), bridge.updateSeat(ctx, "S1", withRoles(List.of("HOO", "DDO"))).roles());
        assertEquals(List.of("DDO", "HOO"), bridge.seat(ctx, "S1").roles(), "GET shows what PUT stored");
        assertEquals(List.of("HOO"), bridge.updateSeat(ctx, "S1", withRoles(List.of("HOO"))).roles(), "extra role unbound");
        assertEquals(List.of("HOO"), bridge.updateSeat(ctx, "S1", withRoles(null)).roles(), "no list: unchanged");
    }

    @Test
    void anUnknownRoleIsRefusedNeverDropped() {
        bridge.updateSeat(ctx, "S1", withRoles(List.of("HOO")));
        RuntimeException e = assertThrows(RuntimeException.class,
                () -> bridge.updateSeat(ctx, "S1", withRoles(List.of("HOO", "NO-SUCH-ROLE"))));
        assertTrue(String.valueOf(e.getMessage()).contains("NO-SUCH-ROLE") || e.toString().contains("UNKNOWN_ROLE"), e.toString());
        assertEquals(List.of("HOO"), bridge.seat(ctx, "S1").roles(), "the refused update changed nothing");
    }
}
