// SPDX-License-Identifier: Apache-2.0
package org.sangam.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * SD-600: ten CREATE changesets were edited in place by commit 6022568a0 (state 32 to 64 characters), so Liquibase
 * refused to start on every database created before it. The generator now lists, for exactly those changesets, the one
 * prior checksum each accepts ({@code --validCheckSum}), and the WIDEN changesets 0052-01..10 widen the column there.
 *
 * <p>The prior checksums below are the H2 values Liquibase 4.33.0 computed from the changeset text at 0c3ef79140fa
 * (the demo image), written here independently of the generator.
 */
class PriorChecksumReconciliationH2Test {

    /** changeset id -> table, with the H2 checksum the changeset had before 6022568a0. */
    static final Map<String, String[]> PRIOR_H2 = new LinkedHashMap<>();

    static {
        PRIOR_H2.put("0001-01-sangam_lease", new String[]{"SANGAM_LEASE", "9:0af8c8d7a29830b6c9d415736e11e6ed"});
        PRIOR_H2.put("0002-03-sangam_engine_incident", new String[]{"SANGAM_ENGINE_INCIDENT", "9:c6a69912df60943e1add1d45fd24f409"});
        PRIOR_H2.put("0010-04-attachment", new String[]{"ATTACHMENT", "9:2489164eb9e1db4c440328c3a19003ab"});
        PRIOR_H2.put("0011-03-package_version", new String[]{"PACKAGE_VERSION", "9:e193986c433169dec470826bffcdc624"});
        PRIOR_H2.put("0015-03-pack_ledger_posting", new String[]{"PACK_LEDGER_POSTING", "9:2d0996d76d432d8a73cae3a3bcc4ddcd"});
        PRIOR_H2.put("0012-02-sangam_pause", new String[]{"SANGAM_PAUSE", "9:e57f7c003fed4864605c6969a4d5ba6a"});
        PRIOR_H2.put("0039-01-exec_partition", new String[]{"EXEC_PARTITION", "9:0da62458fddde50fc87eb34adfcf0eb3"});
        PRIOR_H2.put("0039-02-exec_slot", new String[]{"EXEC_SLOT", "9:9c30a11f1aeb8c0ee29f4b9a090d9469"});
        PRIOR_H2.put("0039-03-exec_map", new String[]{"EXEC_MAP", "9:4d53b64e06ba83905affc3ff2e7d3324"});
        PRIOR_H2.put("0045-01-ops_utc_run", new String[]{"OPS_UTC_RUN", "9:14a12f71c8a54199ba55e3a53c19d12a"});
    }

    private static Connection open() throws Exception {
        return DriverManager.getConnection("jdbc:h2:mem:pc-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
    }

    /**
     * Turns a freshly migrated database into one created before 6022568a0: the ten changesets carry their prior
     * checksum, the state columns are 32 characters, and the 0052 changesets have not run.
     */
    private static void asCreatedBefore6022568a0(Connection c) throws Exception {
        try (Statement s = c.createStatement()) {
            for (Map.Entry<String, String[]> e : PRIOR_H2.entrySet()) {
                s.execute("ALTER TABLE " + e.getValue()[0] + " ALTER COLUMN state SET DATA TYPE VARCHAR(32)");
                setChecksum(c, e.getKey(), e.getValue()[1]);
            }
            assertEquals(10, s.executeUpdate("DELETE FROM DATABASECHANGELOG WHERE ID LIKE '0052-%'"));
        }
    }

    private static void setChecksum(Connection c, String id, String checksum) throws Exception {
        try (PreparedStatement p = c.prepareStatement("UPDATE DATABASECHANGELOG SET MD5SUM=? WHERE ID=?")) {
            p.setString(1, checksum);
            p.setString(2, id);
            assertEquals(1, p.executeUpdate(), id);
        }
    }

    private static int width(Connection c, String table) throws Exception {
        try (PreparedStatement p = c.prepareStatement("SELECT CHARACTER_MAXIMUM_LENGTH FROM INFORMATION_SCHEMA.COLUMNS"
                + " WHERE TABLE_NAME=? AND COLUMN_NAME='STATE'")) {
            p.setString(1, table);
            try (ResultSet rs = p.executeQuery()) {
                assertTrue(rs.next(), table);
                return rs.getInt(1);
            }
        }
    }

    @Test
    void aDatabaseAtThePriorChecksumsStartsAndIsWidened() throws Exception {
        try (Connection c = open()) {
            SangamSchema.apply(c, SangamSchema.MASTER_CHANGELOG, null);
            asCreatedBefore6022568a0(c);
            assertEquals(32, width(c, "SANGAM_LEASE"));
            SangamSchema.apply(c, SangamSchema.MASTER_CHANGELOG, null); // was: ValidationFailedException, 10 changed
            for (String[] t : PRIOR_H2.values()) {
                assertEquals(64, width(c, t[0]), t[0]);
            }
            try (ResultSet rs = c.createStatement().executeQuery("SELECT COUNT(*) FROM DATABASECHANGELOG")) {
                rs.next();
                assertEquals(SangamSchema.PRODUCT_TABLES.size() + SangamSchema.ADDITIONAL_CHANGESETS, rs.getInt(1));
            }
            SangamSchema.apply(c, SangamSchema.MASTER_CHANGELOG, null); // and starts again
        }
    }

    @Test
    void anUnknownChecksumOnAReconciledChangesetIsStillRefused() throws Exception {
        try (Connection c = open()) {
            SangamSchema.apply(c, SangamSchema.MASTER_CHANGELOG, null);
            asCreatedBefore6022568a0(c);
            setChecksum(c, "0001-01-sangam_lease", "9:00000000000000000000000000000000");
            RuntimeException e = assertThrows(RuntimeException.class,
                    () -> SangamSchema.apply(c, SangamSchema.MASTER_CHANGELOG, null));
            assertTrue(chain(e).contains("0001-01-sangam_lease"), chain(e));
        }
    }

    @Test
    void anyOtherEditedChangesetIsStillRefused() throws Exception {
        try (Connection c = open()) {
            SangamSchema.apply(c, SangamSchema.MASTER_CHANGELOG, null);
            // a changeset not in the list, at the prior checksum of a listed one: refused
            setChecksum(c, "0001-02-sangam_fetch_lock", PRIOR_H2.get("0001-01-sangam_lease")[1]);
            RuntimeException e = assertThrows(RuntimeException.class,
                    () -> SangamSchema.apply(c, SangamSchema.MASTER_CHANGELOG, null));
            assertTrue(chain(e).contains("0001-02-sangam_fetch_lock"), chain(e));
        }
    }

    /** Every dialect lists exactly the ten changesets, one exact checksum each, never ANY. */
    @Test
    void everyDialectListsExactlyTheTenPriorChecksums() throws Exception {
        Pattern p = Pattern.compile("--changeset sangam:(\\S+)[^\\n]*\\n--validCheckSum: *(\\S+)");
        for (SangamSchema.Dbms d : SangamSchema.Dbms.values()) {
            String text;
            try (InputStream in = getClass().getClassLoader().getResourceAsStream(
                    "db/changelog/" + d.liquibaseName() + "/sangam-0001-baseline.sql")) {
                text = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
            }
            List<String> ids = new ArrayList<>();
            Matcher m = p.matcher(text);
            while (m.find()) {
                ids.add(m.group(1));
                assertTrue(m.group(2).matches("9:[0-9a-f]{32}"), d + " " + m.group(1) + " " + m.group(2));
            }
            assertEquals(List.copyOf(PRIOR_H2.keySet()), ids, d.toString());
            assertEquals(10, text.split("validCheckSum", -1).length - 1, d + ": validCheckSum only on the ten");
            if (d == SangamSchema.Dbms.H2) {
                for (Map.Entry<String, String[]> e : PRIOR_H2.entrySet()) {
                    assertTrue(text.contains("--changeset sangam:" + e.getKey() + " dbms:h2\n--validCheckSum: "
                            + e.getValue()[1] + "\n"), e.getKey());
                }
            }
        }
    }

    private static String chain(Throwable t) {
        StringBuilder b = new StringBuilder();
        for (Throwable x = t; x != null; x = x.getCause()) {
            b.append(x.getMessage()).append(" | ");
        }
        return b.toString();
    }
}
