// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.sangam.config.profile.ProfileDocument;
import org.sangam.config.profile.ProfileRepository.Revision;
import org.sangam.config.profile.ProfileRepository.Status;
import org.sangam.config.store.ConfigSchema;
import org.sangam.config.store.JdbcConfigStore;
import org.sangam.core.layer.Dialect;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Review 3, item 3 (D5 on real databases): the compare-and-set token of the config store ({@code updated_at}, a
 * {@code TIMESTAMP WITH TIME ZONE} / {@code datetimeoffset} column) is read back and bound again by the same JDBC code
 * on the lane's real database ({@code -Dsangam.db=postgres|oracle|sqlserver}), under a non-UTC JVM default zone and
 * with the reading and binding nodes on different zones. A stale token must fail.
 */
class ConfigRevisionTokenIT {

    static Dialect dialect() {
        return switch (AcceptanceDatabase.name()) {
            case "postgres", "postgres18" -> Dialect.POSTGRESQL;
            case "oracle" -> Dialect.ORACLE;
            case "sqlserver", "sqlserver2025" -> Dialect.SQLSERVER;
            default -> throw new IllegalStateException("lane " + AcceptanceDatabase.name() + " not covered here");
        };
    }

    @Test
    void theReadBackTokenMatchesOnTheRealDatabaseAcrossJvmZones() throws Exception {
        TimeZone saved = TimeZone.getDefault();
        try {
            DataSource ds = new DriverManagerDataSource(AcceptanceDatabase.jdbcUrl(), AcceptanceDatabase.username(),
                    AcceptanceDatabase.password());
            Dialect d = dialect();
            try (Connection c = ds.getConnection()) {
                ConfigSchema.create(c, d);
            } catch (java.sql.SQLException | RuntimeException alreadyThere) {
                // the lane's container is shared within the run; the tables may exist already
            }
            JdbcConfigStore s = new JdbcConfigStore(ds, d);
            String id = "RT-" + UUID.randomUUID().toString().substring(0, 8);
            ProfileDocument doc = new ProfileDocument(id, "government", "1", LocalDate.of(2026, 4, 1), null, List.of(),
                    List.of(), Map.of(), "test", Map.of(), List.of(), Map.of());

            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
            s.save(doc, Status.ACTIVE); // sub-millisecond Instant.now() written under +05:30
            assertTrue(s.setStatusIf(id, "1", s.revision(id, "1").orElseThrow(), Status.ACTIVE), "same zone");

            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
            assertTrue(s.setStatusIf(id, "1", s.revision(id, "1").orElseThrow(), Status.ACTIVE),
                    "written in +05:30, read and bound in -05:00");

            Revision read = s.revision(id, "1").orElseThrow();
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            assertTrue(s.setStatusIf(id, "1", read, Status.RETIRED), "read in one zone, bound in another");
            assertFalse(s.setStatusIf(id, "1", read, Status.ACTIVE), "a stale token fails");
            assertEquals(Status.RETIRED, s.get(id, "1").orElseThrow().status());

            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
            s.setStatus(id, "1", Status.ACTIVE); // plain Instant.now() (sub-millisecond) by setStatus
            assertTrue(s.setStatusIf(id, "1", s.revision(id, "1").orElseThrow(), Status.ACTIVE), "after setStatus");
        } finally {
            TimeZone.setDefault(saved);
        }
    }
}
