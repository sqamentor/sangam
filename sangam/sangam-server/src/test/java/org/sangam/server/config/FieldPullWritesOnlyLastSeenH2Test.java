// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.sangam.server.acceptance.AcceptanceIdp;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Register P-2 (CodeQL alert 375, CSRF report bucket 4; owner decision 2026-11-20: keep on GET):
 * {@code GET /field/sync/by-device-id/pull} records that the device made contact and changes nothing else. The test
 * compares every row of every table of the server's database before and after the GET: the one difference allowed
 * is the column {@code last_seen_at} of that device's own {@code FLD_DEVICE} row.
 *
 * <p>The server runs its background work (job executor, relays, inbox, sweepers) during the test, on schedules of up
 * to minutes, so a time window cannot tell its writes from a request's (the full H2 reactor showed INTEGRATION_LEADER,
 * then EVT_LOG and INBOX, blamed on a GET). Writes are therefore attributed to the request that made them: a test-only
 * wrapper of the server's data sources (this class only) records the table of every INSERT, UPDATE, DELETE and MERGE
 * executed while a request of this test is served on its thread (the pull runs synchronously in the request's
 * transaction, ac445d631). What every admitted request writes (the tenant request quota window) is found by a
 * read-only control GET and may be that table only. The row comparison of {@code FLD_DEVICE} then proves that only
 * {@code last_seen_at} of the pulling device's row changed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("h2")
@DirtiesContext
@org.springframework.context.annotation.Import(FieldPullWritesOnlyLastSeenH2Test.RequestWrites.class)
class FieldPullWritesOnlyLastSeenH2Test {

    /**
     * Test-only: the tables each request of this test writes. A servlet filter names the request (header
     * {@value #HEADER}) on its thread; a wrapper of every DataSource bean records the table of each write statement
     * executed on a thread that serves a named request.
     */
    @org.springframework.boot.test.context.TestConfiguration
    static class RequestWrites {
        static final String HEADER = "X-P2-Request";
        static final ThreadLocal<String> CURRENT = new ThreadLocal<>();
        static final Map<String, Set<String>> WRITES = new java.util.concurrent.ConcurrentHashMap<>();
        static final java.util.regex.Pattern WRITE = java.util.regex.Pattern.compile(
                "^\\s*(?:INSERT\\s+INTO|UPDATE|DELETE\\s+FROM|MERGE\\s+INTO)\\s+(?:\"?[A-Za-z0-9_]+\"?\\.)?\"?([A-Za-z0-9_]+)",
                java.util.regex.Pattern.CASE_INSENSITIVE);

        @org.springframework.context.annotation.Bean
        static org.springframework.boot.web.servlet.FilterRegistrationBean<jakarta.servlet.Filter> p2RequestNamer() {
            jakarta.servlet.Filter f = (req, res, chain) -> {
                CURRENT.set(((jakarta.servlet.http.HttpServletRequest) req).getHeader(HEADER));
                try {
                    chain.doFilter(req, res);
                } finally {
                    CURRENT.remove();
                }
            };
            var r = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(f);
            r.setOrder(org.springframework.core.Ordered.HIGHEST_PRECEDENCE);
            return r;
        }

        @org.springframework.context.annotation.Bean
        static org.springframework.beans.factory.config.BeanPostProcessor p2DataSourceRecorder() {
            return new org.springframework.beans.factory.config.BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String name) {
                    return bean instanceof DataSource d ? wrap(d, DataSource.class) : bean;
                }
            };
        }

        static void record(String sql) {
            String req = CURRENT.get();
            if (req == null || sql == null) {
                return;
            }
            java.util.regex.Matcher m = WRITE.matcher(sql);
            if (m.find()) {
                WRITES.computeIfAbsent(req, k -> new java.util.concurrent.ConcurrentSkipListSet<>())
                        .add(m.group(1).toUpperCase(java.util.Locale.ROOT));
            }
        }

        @SuppressWarnings("unchecked")
        static <T> T wrap(Object target, Class<T> type) {
            java.lang.reflect.InvocationHandler h = (proxy, method, args) -> {
                String n = method.getName();
                if (target instanceof Statement && !(target instanceof PreparedStatement) && args != null
                        && args.length > 0 && args[0] instanceof String sql && (n.startsWith("execute") || n.equals("addBatch"))) {
                    record(sql);
                }
                Object out;
                try {
                    out = method.invoke(target, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause();
                }
                if (out instanceof PreparedStatement ps && args != null && args.length > 0 && args[0] instanceof String sql) {
                    return prepared(ps, sql, method.getReturnType());
                }
                if (out instanceof Connection c && method.getReturnType() == Connection.class) {
                    return wrap(c, Connection.class);
                }
                if (out instanceof Statement st && method.getReturnType() == Statement.class) {
                    return wrap(st, Statement.class);
                }
                return out;
            };
            return (T) java.lang.reflect.Proxy.newProxyInstance(FieldPullWritesOnlyLastSeenH2Test.class.getClassLoader(),
                    new Class<?>[]{type}, h);
        }

        static Object prepared(PreparedStatement ps, String sql, Class<?> type) {
            java.lang.reflect.InvocationHandler h = (proxy, method, args) -> {
                String n = method.getName();
                if ((args == null || args.length == 0) && (n.equals("execute") || n.equals("executeUpdate")
                        || n.equals("executeLargeUpdate") || n.equals("executeBatch") || n.equals("executeLargeBatch"))) {
                    record(sql);
                }
                try {
                    return method.invoke(ps, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause();
                }
            };
            return java.lang.reflect.Proxy.newProxyInstance(FieldPullWritesOnlyLastSeenH2Test.class.getClassLoader(),
                    new Class<?>[]{type}, h);
        }
    }

    private static Set<String> writes(String request) {
        return new TreeSet<>(RequestWrites.WRITES.getOrDefault(request, Set.of()));
    }

    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry r) {
        r.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> AcceptanceIdp.get().issuer());
        r.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> AcceptanceIdp.get().jwksUri());
    }

    @LocalServerPort
    int port;
    @Autowired
    Environment env;
    @Autowired
    DataSource ds;

    @Test
    void aPullChangesLastSeenAtOfItsOwnDeviceAndNothingElse() throws Exception {
        String device = "p2-device-" + UUID.randomUUID();
        String other = "p2-other-" + UUID.randomUUID();
        for (String id : List.of(device, other)) {
            HttpResponse<String> reg = send("POST", "/field/devices",
                    "{\"deviceId\":\"" + id + "\",\"platform\":\"android\",\"appVersion\":\"1.0.0\"}");
            assertEquals(2, reg.statusCode() / 100, "POST /field/devices: " + reg.statusCode() + " " + reg.body());
        }
        // a known, old contact time, so the change is seen whatever the clock resolution
        Instant old = Instant.parse("2026-01-01T00:00:00Z");
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE FLD_DEVICE SET last_seen_at=? WHERE device_id IN (?, ?)")) {
            ps.setTimestamp(1, Timestamp.from(old));
            ps.setString(2, device);
            ps.setString(3, other);
            assertEquals(2, ps.executeUpdate());
        }

        // control request: what any admitted API request writes, shown on a read-only GET of the same module. The
        // tenant request quota (JdbcTenantQuotas, SEC_TENANT_QUOTA_WINDOW) counts every request; only that table may be
        // request accounting.
        HttpResponse<String> read = send("GET", "/field/devices", null, "control");
        assertEquals(200, read.statusCode(), "GET /field/devices: " + read.body());
        Set<String> accounting = writes("control");
        System.out.println("PARKED-DEC P-2 | written by a read-only control GET (request accounting): " + accounting);
        assertTrue(Set.of("SEC_TENANT_QUOTA_WINDOW").containsAll(accounting),
                "a read-only GET changed more than the request quota: " + accounting);

        Map<String, List<String>> before = snapshot();
        Map<String, String> deviceBefore = deviceRow(device);
        String otherBefore = deviceRow(other).toString();

        // typical: the first pull, and a later pull with a cursor
        for (String query : List.of("?deviceId=" + device, "?deviceId=" + device + "&cursor=7")) {
            HttpResponse<String> pull = send("GET", "/field/sync/by-device-id/pull" + query, null, "pull");
            assertEquals(200, pull.statusCode(), "GET pull" + query + ": " + pull.body());
        }
        // difficult: a device that is not registered is refused and records nothing
        HttpResponse<String> unknown = send("GET", "/field/sync/by-device-id/pull?deviceId=p2-not-registered", null,
                "unknown");
        assertEquals(4, unknown.statusCode() / 100, "pull of an unregistered device: " + unknown.statusCode() + " " + unknown.body());

        Map<String, List<String>> after = snapshot();
        Map<String, String> deviceAfter = deviceRow(device);

        Set<String> pulled = writes("pull");
        pulled.removeAll(accounting);
        Set<String> refused = writes("unknown");
        refused.removeAll(accounting);
        System.out.println("PARKED-DEC P-2 | tables written by the two pulls: " + pulled + " | by the refused pull: " + refused);
        assertEquals(Set.of("FLD_DEVICE"), pulled, "the pull wrote more than FLD_DEVICE");
        assertEquals(Set.of(), refused, "the refused pull wrote");
        assertEquals(before.get("FLD_DEVICE").size(), after.get("FLD_DEVICE").size(), "no device row is added or removed");

        Set<String> columns = new TreeSet<>();
        for (Map.Entry<String, String> e : deviceBefore.entrySet()) {
            if (!String.valueOf(e.getValue()).equals(String.valueOf(deviceAfter.get(e.getKey())))) {
                columns.add(e.getKey());
            }
        }
        System.out.println("PARKED-DEC P-2 | FLD_DEVICE columns changed for the pulling device: " + columns
                + " | last_seen_at " + deviceBefore.get("LAST_SEEN_AT") + " -> " + deviceAfter.get("LAST_SEEN_AT"));
        assertEquals(Set.of("LAST_SEEN_AT"), columns, "the pull changed other columns of its device row");
        assertNotEquals(deviceBefore.get("LAST_SEEN_AT"), deviceAfter.get("LAST_SEEN_AT"));
        assertEquals(deviceBefore.keySet(), deviceAfter.keySet());
        assertEquals(otherBefore, deviceRow(other).toString(), "another device's row changed");
    }

    /** Every base table of the database: table name to its rows (all columns), sorted. */
    private Map<String, List<String>> snapshot() throws Exception {
        Map<String, List<String>> out = new TreeMap<>();
        try (Connection c = ds.getConnection()) {
            List<String[]> tables = new ArrayList<>();
            try (Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery("SELECT TABLE_SCHEMA, TABLE_NAME FROM INFORMATION_SCHEMA.TABLES"
                         + " WHERE TABLE_TYPE = 'BASE TABLE' AND TABLE_SCHEMA <> 'INFORMATION_SCHEMA'")) {
                while (rs.next()) {
                    tables.add(new String[]{rs.getString(1), rs.getString(2)});
                }
            }
            assertTrue(tables.size() > 50, "the server's schema is expected here, found " + tables.size() + " tables");
            for (String[] t : tables) {
                List<String> rows = new ArrayList<>();
                try (Statement s = c.createStatement();
                     ResultSet rs = s.executeQuery("SELECT * FROM \"" + t[0] + "\".\"" + t[1] + "\"")) {
                    int n = rs.getMetaData().getColumnCount();
                    while (rs.next()) {
                        StringBuilder row = new StringBuilder();
                        for (int i = 1; i <= n; i++) {
                            row.append(rs.getString(i)).append('\u001f');
                        }
                        rows.add(row.toString());
                    }
                }
                Collections.sort(rows);
                out.put(t[1].toUpperCase(java.util.Locale.ROOT), rows);
            }
        }
        return out;
    }

    private Map<String, String> deviceRow(String deviceId) throws Exception {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM FLD_DEVICE WHERE device_id=?")) {
            ps.setString(1, deviceId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(), "no FLD_DEVICE row for " + deviceId);
                ResultSetMetaData md = rs.getMetaData();
                Map<String, String> row = new LinkedHashMap<>();
                for (int i = 1; i <= md.getColumnCount(); i++) {
                    row.put(md.getColumnName(i).toUpperCase(java.util.Locale.ROOT), rs.getString(i));
                }
                return row;
            }
        }
    }

    HttpResponse<String> send(String method, String path, String body) throws Exception {
        return send(method, path, body, null);
    }

    /** {@code request}: the name its writes are recorded under (null: not recorded). */
    HttpResponse<String> send(String method, String path, String body, String request) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path))
                .timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + env.getRequiredProperty("sangam.security.dev-token.token"))
                .header("Accept", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        if (body != null) {
            b.header("Content-Type", "application/json");
        }
        if (request != null) {
            b.header(RequestWrites.HEADER, request);
        }
        if (!"GET".equals(method)) {
            b.header("Idempotency-Key", UUID.randomUUID().toString());
        }
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
}
