// SPDX-License-Identifier: Apache-2.0
package org.sangam.resources.roster;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.core.layer.Jdbc;
import org.sangam.core.layer.SqlPredicate;
import org.sangam.core.security.SecurityIdentity;
import org.sangam.resources.ResourcesContext;
import org.sangam.resources.ResourcesSchema;
import org.sangam.resources.dialect.ResourcesDialect;

/**
 * SD-645: creating a roster period is decided on the unit scope of the new period ('unit:' + unit_id, the RES_ROSTER
 * descriptor scope of ModuleResourceTypes), not on a period row named by the unit id. The guard below decides as the
 * policy compiler does for a table-backed type: an id is allowed only when its row exists and the row's id or its
 * unit scope is granted.
 */
class RosterCreatePeriodScopeTest {

    static final SecurityIdentity ADMIN = SecurityIdentity.system("t1", null);

    Connection c;

    @BeforeEach
    void open() throws Exception {
        c = DriverManager.getConnection("jdbc:h2:mem:sd645-" + System.nanoTime() + ";MODE=LEGACY");
        c.setAutoCommit(false);
        ResourcesSchema.create(c, ResourcesDialect.H2);
    }

    @AfterEach
    void close() throws Exception {
        c.close();
    }

    RosterService service(Set<String> grants) {
        ResourcesContext ctx = ResourcesContext.builder(ResourcesDialect.H2)
                .guard((cn, actor, type, perm, id) -> {
                    boolean ok = ResourcesContext.RT_ROSTER.equals(type) && Jdbc.one(cn,
                            "SELECT unit_id FROM RES_ROSTER_PERIOD WHERE tenant_id=? AND period_id=?",
                            rs -> rs.getString(1), actor.tenantId(), id)
                            .map(unit -> grants.contains(id) || grants.contains("unit:" + unit)).orElse(false);
                    if (!ok) {
                        throw new SecurityException(perm + " on " + type + " not permitted");
                    }
                })
                .visibility((cn, a, t, p, alias) -> new SqlPredicate("1=1", java.util.List.of()))
                .build();
        return new RosterService(ctx);
    }

    long periods() {
        return Jdbc.one(c, "SELECT COUNT(*) FROM RES_ROSTER_PERIOD", rs -> rs.getLong(1)).orElse(0L);
    }

    @Test
    void aUnitScopedGrantAllowsTheCreate() {
        RosterModel.RosterPeriod p = service(Set.of("unit:TR-JPS-01")).createPeriod(c, ADMIN, "TR-JPS-01",
                "December 2026", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), Map.of());
        assertEquals("TR-JPS-01", p.unitId());
        assertEquals(RosterModel.PeriodState.DRAFT, p.state());
    }

    @Test
    void noGrantIsRefusedAndNothingIsKept() throws Exception {
        assertThrows(SecurityException.class, () -> service(Set.of()).createPeriod(c, ADMIN, "TR-JPS-01",
                "December 2026", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), Map.of()));
        c.rollback();   // the command transaction (RosterRestAdapter tx.inTransaction) rolls back on the refusal
        assertEquals(0, periods());
    }

    @Test
    void aGrantOnAnotherUnitIsRefused() {
        assertThrows(SecurityException.class, () -> service(Set.of("unit:TR-JOD-01")).createPeriod(c, ADMIN,
                "TR-JPS-01", "December 2026", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), Map.of()));
    }

    @Test
    void aGrantNamingTheBareUnitIdIsNotAPeriodGrant() {
        assertThrows(SecurityException.class, () -> service(Set.of("TR-JPS-01")).createPeriod(c, ADMIN,
                "TR-JPS-01", "December 2026", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), Map.of()));
    }

    @Test
    void aBlankUnitIsRefused() {
        assertThrows(RuntimeException.class, () -> service(Set.of("unit:")).createPeriod(c, ADMIN, " ",
                "x", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), Map.of()));
    }
}
