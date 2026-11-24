// SPDX-License-Identifier: Apache-2.0
package org.sangam.engine.packs;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import javax.sql.DataSource;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.sangam.core.layer.Jdbc;
import org.sangam.packs.overlay.LayerModel.InsertedStep;
import org.sangam.packs.overlay.LayerModel.Layer;
import org.sangam.packs.overlay.LayerModel.LayerVersion;
import org.sangam.packs.overlay.LayerModel.SeatBinding;
import org.sangam.packs.overlay.LayerModel.StateTemplate;
import org.sangam.packs.overlay.LayerModel.Status;
import org.sangam.packs.overlay.OverlayRefusal;
import org.sangam.packs.overlay.OverlayStore;

/**
 * JDBC {@link OverlayStore} over {@code PROC_LAYER_VERSION} (changeset 0051-01, all five dialects), same semantics as
 * {@code InMemoryOverlayStore}. Rows are inserted once; {@link #activate} moves only status, effective date, checker and
 * approval time, and only from DRAFT (the UPDATE names the expected status, so a second activation changes nothing and
 * is refused). Every statement carries {@code tenant_id}.
 */
public final class JdbcOverlayStore implements OverlayStore {

    private static final ObjectMapper JSON = new ObjectMapper().findAndRegisterModules();
    private static final String COLS = "process_key, layer, scope_id, version, status, effective_from, definition_json, "
            + "content_hash, maker_id, created_at, checker_id, approved_at";

    private final ProductJdbc jdbc;

    public JdbcOverlayStore(DataSource dataSource) {
        this.jdbc = new ProductJdbc(dataSource);
    }

    @Override
    public int nextVersion(String tenantId, String processKey, Layer layer, String scopeId) {
        return jdbc.run(c -> Jdbc.one(c, "SELECT MAX(version) FROM PROC_LAYER_VERSION WHERE tenant_id = ? AND "
                + "process_key = ? AND layer = ? AND scope_id = ?", rs -> rs.getInt(1), tenantId, processKey,
                layer.name(), scope(scopeId)).orElse(0) + 1);
    }

    @Override
    public void insert(String tenantId, LayerVersion v) {
        String def = write(v.layer() == Layer.L0 ? v.template() : v.inserts());
        jdbc.run(c -> {
            if (Jdbc.one(c, "SELECT version FROM PROC_LAYER_VERSION WHERE tenant_id = ? AND process_key = ? AND layer = ? "
                    + "AND scope_id = ? AND version = ?", rs -> rs.getInt(1), tenantId, v.processKey(), v.layer().name(),
                    scope(v.scopeId()), v.version()).isPresent()) {
                throw new OverlayRefusal(OverlayRefusal.INVALID, "version exists: " + v.ref());
            }
            Jdbc.update(c, "INSERT INTO PROC_LAYER_VERSION (tenant_id, " + COLS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    tenantId, v.processKey(), v.layer().name(), scope(v.scopeId()), v.version(), v.status().name(),
                    v.effectiveFrom() == null ? null : Date.valueOf(v.effectiveFrom()), def, v.contentHash(),
                    v.makerId(), v.createdAt(), v.checkerId(), v.approvedAt());
            return null;
        });
    }

    @Override
    public void activate(String tenantId, String processKey, Layer layer, String scopeId, int version, String checkerId,
                         Instant approvedAt, LocalDate effectiveFrom) {
        int n = jdbc.run(c -> Jdbc.update(c, "UPDATE PROC_LAYER_VERSION SET status = ?, effective_from = ?, checker_id = ?, "
                        + "approved_at = ? WHERE tenant_id = ? AND process_key = ? AND layer = ? AND scope_id = ? AND "
                        + "version = ? AND status = ?", Status.ACTIVE.name(), Date.valueOf(effectiveFrom), checkerId,
                approvedAt, tenantId, processKey, layer.name(), scope(scopeId), version, Status.DRAFT.name()));
        if (n != 1) {
            throw new OverlayRefusal(OverlayRefusal.INVALID, "no DRAFT version " + layer + ":" + scopeId + "@" + version);
        }
    }

    @Override
    public Optional<LayerVersion> find(String tenantId, String processKey, Layer layer, String scopeId, int version) {
        return jdbc.run(c -> Jdbc.one(c, "SELECT " + COLS + " FROM PROC_LAYER_VERSION WHERE tenant_id = ? AND "
                + "process_key = ? AND layer = ? AND scope_id = ? AND version = ?", JdbcOverlayStore::row, tenantId,
                processKey, layer.name(), scope(scopeId), version));
    }

    @Override
    public List<LayerVersion> all(String tenantId, String processKey, Layer layer, String scopeId) {
        return jdbc.run(c -> Jdbc.query(c, "SELECT " + COLS + " FROM PROC_LAYER_VERSION WHERE tenant_id = ? AND "
                + "process_key = ? AND layer = ? AND scope_id = ? ORDER BY version", JdbcOverlayStore::row, tenantId,
                processKey, layer.name(), scope(scopeId)));
    }

    @Override
    public void putBinding(String tenantId, SeatBinding b, String boundBy, Instant boundAt) {
        jdbc.run(c -> {
            int n = Jdbc.update(c, "UPDATE PROC_SEAT_BINDING SET active = ?, bound_by = ?, bound_at = ? WHERE tenant_id = ? "
                            + "AND process_key = ? AND office_id = ? AND step_id = ? AND seat_id = ?", b.active() ? 1 : 0,
                    boundBy, boundAt, tenantId, b.processKey(), b.officeId(), b.stepId(), b.seatId());
            if (n == 0) {
                Jdbc.update(c, "INSERT INTO PROC_SEAT_BINDING (tenant_id, process_key, office_id, step_id, seat_id, active, "
                                + "bound_by, bound_at) VALUES (?,?,?,?,?,?,?,?)", tenantId, b.processKey(), b.officeId(),
                        b.stepId(), b.seatId(), b.active() ? 1 : 0, boundBy, boundAt);
            }
            return null;
        });
    }

    @Override
    public List<SeatBinding> bindings(String tenantId, String processKey, String officeId) {
        return jdbc.run(c -> Jdbc.query(c, "SELECT step_id, seat_id, active FROM PROC_SEAT_BINDING WHERE tenant_id = ? "
                        + "AND process_key = ? AND office_id = ? ORDER BY step_id, bound_at, seat_id",
                rs -> new SeatBinding(processKey, officeId, rs.getString(1), rs.getString(2), rs.getInt(3) == 1),
                tenantId, processKey, officeId));
    }

    /** Oracle stores '' as NULL; the key column is NOT NULL, so the L0 scope is stored as "-". */
    private static String scope(String s) {
        return s == null || s.isEmpty() ? "-" : s;
    }

    private static LayerVersion row(ResultSet rs) throws SQLException {
        Layer layer = Layer.valueOf(rs.getString(2));
        String scope = rs.getString(3);
        Date from = rs.getDate(6);
        String def = rs.getString(7);
        StateTemplate t = layer == Layer.L0 ? read(def, new TypeReference<StateTemplate>() { }) : null;
        List<InsertedStep> ins = layer == Layer.L0 ? List.of() : read(def, new TypeReference<List<InsertedStep>>() { });
        return new LayerVersion(rs.getString(1), layer, "-".equals(scope) ? "" : scope, rs.getInt(4),
                Status.valueOf(rs.getString(5)), from == null ? null : from.toLocalDate(), t, ins, rs.getString(8),
                rs.getString(9), Jdbc.instant(rs, "created_at"), rs.getString(11), Jdbc.instant(rs, "approved_at"));
    }

    private static String write(Object o) {
        try {
            return JSON.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("layer definition not serialisable", e);
        }
    }

    private static <T> T read(String s, TypeReference<T> type) {
        try {
            return JSON.readValue(s, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("stored layer definition unreadable", e);
        }
    }
}
