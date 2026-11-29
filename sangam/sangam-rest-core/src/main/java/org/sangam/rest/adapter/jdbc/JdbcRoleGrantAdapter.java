// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.adapter.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.sangam.core.layer.Jdbc;
import org.sangam.rest.port.RoleGrantPort;
import org.sangam.rest.support.TxSupport;

/**
 * SD-593: {@link RoleGrantPort} on {@code GRANT_ROLE} (PK {@code tenant_id, role_key}) and {@code GRANT_ASSIGNMENT}
 * (PK {@code tenant_id, assignment_id}). Every statement carries {@code tenant_id=?}; a blank tenant is refused
 * before any statement. Times are database time (A-1). Runs in the caller's transaction, so audit rows commit with it.
 */
public final class JdbcRoleGrantAdapter implements RoleGrantPort {

    /** Groups beyond this many are not matched (a token never carries that many; fail closed, never an error). */
    static final int MAX_GROUPS = 200;

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final TypeReference<List<String>> LIST = new TypeReference<>() { };
    private static final String ROLE_COLS = "role_key, name, permissions_json, state, requested_by, decided_by,"
            + " row_version, updated_at";
    private static final String ASSIGN_COLS = "assignment_id, role_key, subject_type, subject_id, valid_from, valid_to,"
            + " state, requested_by, decided_by, reason, updated_at";

    private final TxSupport tx;

    public JdbcRoleGrantAdapter(TxSupport tx) {
        this.tx = tx;
    }

    @Override
    public List<Role> roles(String tenantId) {
        String t = tenant(tenantId);
        return tx.withReadConnection(c -> Jdbc.query(c, "SELECT " + ROLE_COLS + " FROM GRANT_ROLE WHERE tenant_id=?"
                + " ORDER BY role_key", JdbcRoleGrantAdapter::role, t));
    }

    @Override
    public Optional<Role> role(String tenantId, String key) {
        String t = tenant(tenantId);
        return tx.withConnection(c -> Jdbc.one(c, "SELECT " + ROLE_COLS + " FROM GRANT_ROLE WHERE tenant_id=?"
                + " AND role_key=?", JdbcRoleGrantAdapter::role, t, key));
    }

    @Override
    public Role saveRole(String tenantId, String actor, String key, String name, Set<String> permissions, String state) {
        String t = tenant(tenantId);
        String now = tx.dialect().now();
        return tx.withConnection(c -> {
            int n = Jdbc.update(c, "UPDATE GRANT_ROLE SET name=?, permissions_json=?, state=?, requested_by=?,"
                    + " decided_by=NULL, row_version=row_version+1, updated_at=" + now + " WHERE tenant_id=? AND role_key=?",
                    name, json(permissions), state, actor, t, key);
            if (n == 0) {
                Jdbc.update(c, "INSERT INTO GRANT_ROLE(tenant_id, role_key, name, permissions_json, state, requested_by,"
                        + " row_version, created_at, updated_at) VALUES (?,?,?,?,?,?,1," + now + "," + now + ")",
                        t, key, name, json(permissions), state, actor);
            }
            return Jdbc.one(c, "SELECT " + ROLE_COLS + " FROM GRANT_ROLE WHERE tenant_id=? AND role_key=?",
                    JdbcRoleGrantAdapter::role, t, key).orElseThrow();
        });
    }

    @Override
    public Optional<Role> decideRole(String tenantId, String key, Set<String> expected, String state, String actor) {
        String t = tenant(tenantId);
        return tx.withConnection(c -> {
            Optional<Role> cur = Jdbc.one(c, "SELECT " + ROLE_COLS + " FROM GRANT_ROLE WHERE tenant_id=? AND role_key=?",
                    JdbcRoleGrantAdapter::role, t, key);
            if (cur.isEmpty() || !expected.contains(cur.get().state())) {
                return Optional.empty();
            }
            int n = Jdbc.update(c, "UPDATE GRANT_ROLE SET state=?, decided_by=?, row_version=row_version+1, updated_at="
                    + tx.dialect().now() + " WHERE tenant_id=? AND role_key=? AND row_version=?",
                    state, actor, t, key, cur.get().version());
            return n == 0 ? Optional.<Role>empty() : Jdbc.one(c, "SELECT " + ROLE_COLS + " FROM GRANT_ROLE"
                    + " WHERE tenant_id=? AND role_key=?", JdbcRoleGrantAdapter::role, t, key);
        });
    }

    @Override
    public List<Assignment> assignments(String tenantId) {
        String t = tenant(tenantId);
        return tx.withReadConnection(c -> Jdbc.query(c, "SELECT " + ASSIGN_COLS + " FROM GRANT_ASSIGNMENT WHERE tenant_id=?"
                + " ORDER BY role_key, subject_type, subject_id, assignment_id", JdbcRoleGrantAdapter::assignment, t));
    }

    @Override
    public Optional<Assignment> assignment(String tenantId, String id) {
        String t = tenant(tenantId);
        return tx.withConnection(c -> Jdbc.one(c, "SELECT " + ASSIGN_COLS + " FROM GRANT_ASSIGNMENT WHERE tenant_id=?"
                + " AND assignment_id=?", JdbcRoleGrantAdapter::assignment, t, id));
    }

    @Override
    public Assignment createAssignment(String tenantId, String actor, String roleKey, String subjectType,
                                       String subjectId, Instant validFrom, Instant validTo, String reason,
                                       String state) {
        String t = tenant(tenantId);
        String id = UUID.randomUUID().toString();
        String now = tx.dialect().now();
        return tx.withConnection(c -> {
            Jdbc.update(c, "INSERT INTO GRANT_ASSIGNMENT(tenant_id, assignment_id, role_key, subject_type, subject_id,"
                    + " valid_from, valid_to, state, requested_by, reason, created_at, updated_at)"
                    + " VALUES (?,?,?,?,?,?,?,?,?,?," + now + "," + now + ")",
                    t, id, roleKey, subjectType, subjectId, validFrom, validTo, state, actor, reason);
            return Jdbc.one(c, "SELECT " + ASSIGN_COLS + " FROM GRANT_ASSIGNMENT WHERE tenant_id=? AND assignment_id=?",
                    JdbcRoleGrantAdapter::assignment, t, id).orElseThrow();
        });
    }

    @Override
    public Optional<Assignment> decideAssignment(String tenantId, String id, Set<String> expected, String state,
                                                 String actor) {
        String t = tenant(tenantId);
        return tx.withConnection(c -> {
            Optional<Assignment> cur = Jdbc.one(c, "SELECT " + ASSIGN_COLS + " FROM GRANT_ASSIGNMENT WHERE tenant_id=?"
                    + " AND assignment_id=?", JdbcRoleGrantAdapter::assignment, t, id);
            if (cur.isEmpty() || !expected.contains(cur.get().state())) {
                return Optional.empty();
            }
            int n = Jdbc.update(c, "UPDATE GRANT_ASSIGNMENT SET state=?, decided_by=?, updated_at=" + tx.dialect().now()
                    + " WHERE tenant_id=? AND assignment_id=? AND state=?", state, actor, t, id, cur.get().state());
            return n == 0 ? Optional.<Assignment>empty() : Jdbc.one(c, "SELECT " + ASSIGN_COLS
                    + " FROM GRANT_ASSIGNMENT WHERE tenant_id=? AND assignment_id=?", JdbcRoleGrantAdapter::assignment,
                    t, id);
        });
    }

    @Override
    public List<Effective> effective(String tenantId, String principalId, Set<String> groups) {
        String t = tenant(tenantId);
        if (principalId == null || principalId.isBlank()) {
            return List.of();
        }
        List<String> named = groups == null ? List.of()
                : groups.stream().filter(g -> g != null && !g.isBlank()).sorted().limit(MAX_GROUPS).toList();
        List<Object> params = new ArrayList<>(List.of(t, t, principalId, t, principalId, principalId));
        StringBuilder sql = new StringBuilder("SELECT r.permissions_json, a.valid_from, a.valid_to FROM GRANT_ASSIGNMENT a"
                + " JOIN GRANT_ROLE r ON r.tenant_id=a.tenant_id AND r.role_key=a.role_key"
                + " WHERE a.tenant_id=? AND r.tenant_id=? AND a.state='ACTIVE' AND r.state='ACTIVE'"
                + " AND ((a.subject_type='PRINCIPAL' AND a.subject_id=?)"
                + " OR (a.subject_type='GROUP' AND a.subject_id IN (SELECT gm.group_id FROM SEC_GROUP_MEMBER gm"
                + " JOIN SEC_PERSON p ON p.tenant_id=gm.tenant_id AND p.person_id=gm.person_id"
                + " WHERE gm.tenant_id=? AND (p.external_subject=? OR p.person_id=?)))");
        if (!named.isEmpty()) {
            sql.append(" OR (a.subject_type='GROUP' AND a.subject_id IN (")
                    .append(String.join(",", java.util.Collections.nCopies(named.size(), "?"))).append("))");
            params.addAll(named);
        }
        sql.append(")");
        return tx.withConnection(c -> Jdbc.query(c, sql.toString(), rs -> new Effective(read(rs.getString(1)),
                Jdbc.instant(rs, "valid_from"), Jdbc.instant(rs, "valid_to")), params.toArray()));
    }

    private static String tenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("a role grant always belongs to one tenant");
        }
        return tenantId;
    }

    private static Role role(ResultSet rs) throws SQLException {
        return new Role(rs.getString("role_key"), rs.getString("name"), read(rs.getString("permissions_json")),
                rs.getString("state"), rs.getString("requested_by"), rs.getString("decided_by"),
                rs.getInt("row_version"), Jdbc.instant(rs, "updated_at"));
    }

    private static Assignment assignment(ResultSet rs) throws SQLException {
        return new Assignment(rs.getString("assignment_id"), rs.getString("role_key"), rs.getString("subject_type"),
                rs.getString("subject_id"), Jdbc.instant(rs, "valid_from"), Jdbc.instant(rs, "valid_to"),
                rs.getString("state"), rs.getString("requested_by"), rs.getString("decided_by"),
                rs.getString("reason"), Jdbc.instant(rs, "updated_at"));
    }

    private static String json(Set<String> permissions) {
        try {
            return JSON.writeValueAsString(List.copyOf(permissions));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("ROLE_GRANT_INVALID: permissions are not serialisable", e);
        }
    }

    /** A stored value that is not a JSON array of strings confers nothing (fail closed). */
    static List<String> read(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return List.copyOf(JSON.readValue(json, LIST));
        } catch (JsonProcessingException | NullPointerException e) {
            return List.of();
        }
    }
}
