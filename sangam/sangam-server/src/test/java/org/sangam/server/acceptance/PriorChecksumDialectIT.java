// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.sangam.persistence.SangamSchema;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * SD-600 on the lane's real database: a database created before commit 6022568a0 (the ten edited CREATE changesets at
 * their prior checksum, the state columns at 32 characters, the 0052 widen changesets not run) now migrates: Liquibase
 * accepts exactly the listed prior checksum, and 0052-01..10 widen the columns to 64. A planted unknown checksum on a
 * listed changeset is still refused. The prior checksums and the 32-character statements are read from this dialect's
 * changelog ({@code --validCheckSum} lines and the 0052 rollbacks), so every lane checks its own dialect.
 */
class PriorChecksumDialectIT extends AbstractAcceptanceIT {

    private static final Pattern PRIOR = Pattern.compile("--changeset sangam:(\\S+)[^\\n]*\\n--validCheckSum: *(\\S+)");
    private static final Pattern WIDEN = Pattern.compile(
            "--changeset sangam:(0052-\\d\\d-\\S+)[^\\n]*\\n--comment:[^\\n]*\\n[^\\n]*\\n--rollback ([^\\n]+)");
    private static final Pattern INDEX = Pattern.compile("CREATE (?:UNIQUE )?INDEX (\\w+) ON (\\w+) \\(([^)]*)\\);");

    @Autowired
    DataSource dataSource;

    @Test
    void aDatabaseAtThePriorChecksumsMigratesAndAnUnknownChecksumIsRefused() throws Exception {
        String dbms;
        try (Connection c = dataSource.getConnection()) {
            dbms = SangamSchema.Dbms.fromProductName(c.getMetaData().getDatabaseProductName()).liquibaseName();
        }
        String text;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(
                "db/changelog/" + dbms + "/sangam-0001-baseline.sql")) {
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
        Map<String, String> prior = new LinkedHashMap<>();
        for (Matcher m = PRIOR.matcher(text); m.find(); ) {
            prior.put(m.group(1), m.group(2));
        }
        Map<String, String> narrow = new LinkedHashMap<>();
        for (Matcher m = WIDEN.matcher(text); m.find(); ) {
            narrow.put(m.group(1), m.group(2));
        }
        assertThat(prior).hasSize(10);
        assertThat(narrow).hasSize(10);

        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            c.setAutoCommit(true);
            for (Map.Entry<String, String> e : narrow.entrySet()) {
                String table = e.getKey().split("-")[2].toUpperCase(Locale.ROOT);
                List<String[]> indexes = "mssql".equals(dbms) ? indexesOn(text, table) : List.of();
                for (String[] ix : indexes) {   // SQL Server narrows an indexed column only without its index
                    s.execute("DROP INDEX " + ix[0] + " ON " + ix[1]);
                }
                s.execute(stripSemicolon(e.getValue()));
                for (String[] ix : indexes) {
                    s.execute(ix[2]);
                }
            }
            assertThat(width(c, "SANGAM_LEASE")).isEqualTo(32);
            assertThat(s.executeUpdate("DELETE FROM DATABASECHANGELOG WHERE ID LIKE '0052-%'")).isEqualTo(10);
            for (Map.Entry<String, String> e : prior.entrySet()) {
                setChecksum(c, e.getKey(), e.getValue());
            }
        }

        SangamSchema.apply(dataSource);   // was: ValidationFailedException, 10 changesets changed
        try (Connection c = dataSource.getConnection()) {
            for (String id : narrow.keySet()) {
                assertThat(width(c, id.split("-")[2].toUpperCase(Locale.ROOT))).as(id).isEqualTo(64);
            }
            setChecksum(c, "0001-01-sangam_lease", "9:00000000000000000000000000000000");   // the plant
        }
        assertThatThrownBy(() -> SangamSchema.apply(dataSource)).hasStackTraceContaining("0001-01-sangam_lease");
        try (Connection c = dataSource.getConnection()) {
            setChecksum(c, "0001-01-sangam_lease", null);   // Liquibase stores the current checksum again
        }
        SangamSchema.apply(dataSource);
    }

    private static List<String[]> indexesOn(String text, String table) {
        List<String[]> out = new java.util.ArrayList<>();
        for (Matcher m = INDEX.matcher(text); m.find(); ) {
            if (m.group(2).equals(table) && List.of(m.group(3).split(",\\s*")).contains("state")) {
                out.add(new String[]{m.group(1), m.group(2), stripSemicolon(m.group())});
            }
        }
        return out;
    }

    private static String stripSemicolon(String sql) {
        String t = sql.strip();
        return t.endsWith(";") ? t.substring(0, t.length() - 1) : t;
    }

    private static void setChecksum(Connection c, String id, String checksum) throws Exception {
        try (PreparedStatement p = c.prepareStatement("UPDATE DATABASECHANGELOG SET MD5SUM=? WHERE ID=?")) {
            p.setString(1, checksum);
            p.setString(2, id);
            assertThat(p.executeUpdate()).as(id).isEqualTo(1);
        }
    }

    private static int width(Connection c, String table) throws Exception {
        DatabaseMetaData md = c.getMetaData();
        for (String t : new String[]{table, table.toLowerCase(Locale.ROOT)}) {
            try (ResultSet rs = md.getColumns(c.getCatalog(), c.getSchema(), t, null)) {
                while (rs.next()) {
                    if ("state".equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
                        return rs.getInt("COLUMN_SIZE");
                    }
                }
            }
        }
        throw new AssertionError("no state column on " + table);
    }
}
