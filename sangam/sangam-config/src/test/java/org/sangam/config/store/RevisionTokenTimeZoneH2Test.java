// SPDX-License-Identifier: Apache-2.0
package org.sangam.config.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.sangam.config.profile.ProfileDocument;
import org.sangam.config.profile.ProfileRepository.Revision;
import org.sangam.config.profile.ProfileRepository.Status;
import org.sangam.core.layer.Dialect;

/**
 * Review 3, item 3 (D5 on real databases, partial): the compare-and-set token is {@code updated_at}, a {@code TIMESTAMP
 * WITH TIME ZONE} column, read back and bound again by the same JDBC code ({@code Jdbc.instant} / {@code
 * setTimestamp}). Under a non-UTC JVM default time zone, and with the writer and the reader on different default time
 * zones (two nodes), the read-back token must still match the stored value exactly. H2 only; the same check on real
 * Oracle, PostgreSQL and SQL Server is still pending.
 */
class RevisionTokenTimeZoneH2Test {

    TimeZone saved;

    @BeforeEach
    void keep() {
        saved = TimeZone.getDefault();
    }

    @AfterEach
    void restore() {
        TimeZone.setDefault(saved);
    }

    static JdbcConfigStore store(Dialect dialect) throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        String mode = dialect == Dialect.ORACLE ? "Oracle" : "PostgreSQL";
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=" + mode + ";DB_CLOSE_DELAY=-1");
        try (Connection c = ds.getConnection()) {
            ConfigSchema.create(c, dialect);
        }
        return new JdbcConfigStore(ds, dialect);
    }

    static ProfileDocument doc() {
        return new ProfileDocument("PZ", "government", "1", LocalDate.of(2026, 4, 1), null, List.of(), List.of(),
                Map.of(), "test", Map.of(), List.of(), Map.of());
    }

    @ParameterizedTest
    @EnumSource(value = Dialect.class, names = {"POSTGRESQL", "ORACLE"})
    void theReadBackTokenMatchesUnderANonUtcZoneAndAcrossNodesInOtherZones(Dialect dialect) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        JdbcConfigStore s = store(dialect);
        s.save(doc(), Status.ACTIVE); // written with a sub-millisecond Instant.now() under +05:30

        Revision ist = s.revision("PZ", "1").orElseThrow();
        assertTrue(s.setStatusIf("PZ", "1", ist, Status.ACTIVE), "same zone: read back and bound again matches");

        // node 2 runs in another zone: it reads the token written by node 1 and binds it again
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        Revision ny = s.revision("PZ", "1").orElseThrow();
        assertTrue(s.setStatusIf("PZ", "1", ny, Status.ACTIVE), "token written in +05:30 matches when bound in -05:00");

        // a token read on one node and bound after that node's zone changed (stands for node 1 vs node 2 binding)
        Revision read = s.revision("PZ", "1").orElseThrow();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        assertTrue(s.setStatusIf("PZ", "1", read, Status.RETIRED), "the instant, not the wall clock, is compared");
        assertFalse(s.setStatusIf("PZ", "1", read, Status.ACTIVE), "and the token moved on");
        assertEquals(Status.RETIRED, s.get("PZ", "1").orElseThrow().status());

        // a sub-millisecond write by setStatus (plain Instant.now()) is matched as well
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        s.setStatus("PZ", "1", Status.ACTIVE);
        assertTrue(s.setStatusIf("PZ", "1", s.revision("PZ", "1").orElseThrow(), Status.ACTIVE));
    }
}
