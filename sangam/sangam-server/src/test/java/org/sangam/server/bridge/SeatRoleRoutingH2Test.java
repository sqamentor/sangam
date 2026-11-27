// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.core.layer.Jdbc;
import org.sangam.core.layer.Transactions;
import org.sangam.core.security.SecurityIdentity;
import org.sangam.core.time.BusinessClock;
import org.sangam.persistence.SangamSchema;
import org.sangam.rest.config.SpringTxSupport;
import org.sangam.rest.support.TxSupport;
import org.sangam.security.SangamSecurity;
import org.sangam.security.admin.TenantAdminService;
import org.sangam.security.dialect.SecurityDialect;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * SD-669 F3: routing and delegated-powers checks use a seat's role, never only its display designation. A seat with
 * the real designation "Head of Office" that holds the seat: binding to role HOO serves role HOO; a seat without role
 * bindings keeps the earlier rule (designation = role code).
 */
class SeatRoleRoutingH2Test {

    static final String T = "t-sd669-f3";
    static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    static final LocalDate D = LocalDate.of(2026, 6, 10);
    static final Instant NOW = D.atTime(15, 0).atZone(IST).toInstant();
    static final Instant PAST = Instant.parse("2020-01-01T00:00:00Z");

    SangamSecurity security;
    PacksSeatDirectory dir;

    @BeforeEach
    void given() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:f3" + UUID.randomUUID().toString().replace("-", "") + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        SangamSchema.apply(ds);
        try (Connection c = ds.getConnection()) {
            security = new SangamSecurity(SecurityDialect.detect(c), null);
        }
        Transactions tx = Transactions.of(ds);
        SecurityIdentity setup = SecurityIdentity.system(T, "f3").withGroupsAndRoles(Set.of(),
                Set.of("system", TenantAdminService.PLATFORM_ADMIN_ROLE));
        tx.inTransaction(c -> {
            Jdbc.update(c, "INSERT INTO SEC_TENANT(tenant_id, name_en, status, config, quotas, four_eyes, created_at)"
                    + " VALUES (?,?,?,?,?,?,?)", T, "t", "ACTIVE", "{}", "{}", 0, PAST);
            security.orgUnits().defineLevels(c, setup, List.of("DEPT", "OFFICE"));
            security.orgUnits().createUnit(c, setup, "DEPT", "DEPT", null, "Dept", null, PAST);
            security.orgUnits().createUnit(c, setup, "OFFICE-A", "OFFICE", "DEPT", "Office A", null, PAST);
            security.seats().createSeat(c, setup, "HO-OFFICE-HEAD", "Head of Office", "OFFICE-A", 2, false, null, PAST);
            security.seats().createSeat(c, setup, "CLERK-1", "Clerk", "OFFICE-A", 1, false, null, PAST);
            security.seats().createSeat(c, setup, "SO-A", "SO", "OFFICE-A", 1, false, null, PAST);
            security.roles().defineRole(c, setup, "HOO", "Head of office (routing role)", List.of());
            security.roles().bind(c, setup, "HOO", SecurityIdentity.SEAT + "HO-OFFICE-HEAD", PAST, null);
            return null;
        });
        dir = new PacksSeatDirectory(security,
                new SpringTxSupport(ds, new DataSourceTransactionManager(ds), TxSupport.detectDialect(ds)),
                BusinessClock.fixedZone(Clock.fixed(NOW, ZoneOffset.UTC), IST));
    }

    @Test
    void aSeatWithARealDesignationServesItsBoundRole() {
        assertEquals(Optional.of("HO-OFFICE-HEAD"), dir.seatForRole(T, "HOO", "OFFICE-A"));
        assertEquals(List.of("HO-OFFICE-HEAD"), dir.eligibleSeats(T, "HOO", "OFFICE-A", D));
        assertEquals(Optional.of("HOO"), dir.roleOf(T, "HO-OFFICE-HEAD"), "the powers check reads the role, not the title");
    }

    @Test
    void seatsWithoutRoleBindingsKeepTheDesignationRule() {
        assertEquals(Optional.of("SO-A"), dir.seatForRole(T, "SO", "OFFICE-A"));
        assertEquals(Optional.of("Clerk"), dir.roleOf(T, "CLERK-1"));
        assertEquals(Optional.empty(), dir.seatForRole(T, "Head", "OFFICE-A"), "a part of a title is no role");
    }
}
