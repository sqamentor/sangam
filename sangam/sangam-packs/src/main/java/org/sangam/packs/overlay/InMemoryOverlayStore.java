// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.overlay;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.sangam.packs.overlay.LayerModel.Layer;
import org.sangam.packs.overlay.LayerModel.LayerVersion;

/** In-memory {@link OverlayStore} (simulator and tests); same semantics as the JDBC store. */
public final class InMemoryOverlayStore implements OverlayStore {

    private final Map<String, LayerVersion> rows = new ConcurrentHashMap<>();

    private static String key(String t, String p, Layer l, String s, int v) {
        return t + "\u0000" + p + "\u0000" + l + "\u0000" + (s == null ? "" : s) + "\u0000" + v;
    }

    @Override
    public synchronized int nextVersion(String tenantId, String processKey, Layer layer, String scopeId) {
        return all(tenantId, processKey, layer, scopeId).stream().mapToInt(LayerVersion::version).max().orElse(0) + 1;
    }

    @Override
    public synchronized void insert(String tenantId, LayerVersion v) {
        if (rows.putIfAbsent(key(tenantId, v.processKey(), v.layer(), v.scopeId(), v.version()), v) != null) {
            throw new OverlayRefusal(OverlayRefusal.INVALID, "version exists: " + v.ref());
        }
    }

    @Override
    public synchronized void activate(String tenantId, String processKey, Layer layer, String scopeId, int version,
                                      String checkerId, Instant approvedAt, LocalDate effectiveFrom) {
        String k = key(tenantId, processKey, layer, scopeId, version);
        LayerVersion v = rows.get(k);
        if (v == null || v.status() != LayerModel.Status.DRAFT) {
            throw new OverlayRefusal(OverlayRefusal.INVALID, "no DRAFT version " + layer + ":" + scopeId + "@" + version);
        }
        rows.put(k, v.activated(checkerId, approvedAt, effectiveFrom));
    }

    private final Map<String, LayerModel.SeatBinding> bindings = new java.util.LinkedHashMap<>();

    @Override
    public synchronized void putBinding(String tenantId, LayerModel.SeatBinding b, String boundBy, Instant boundAt) {
        bindings.put(String.join("\u0000", tenantId, b.processKey(), b.officeId(), b.stepId(), b.seatId()), b);
    }

    @Override
    public synchronized List<LayerModel.SeatBinding> bindings(String tenantId, String processKey, String officeId) {
        String prefix = String.join("\u0000", tenantId, processKey, officeId) + "\u0000";
        List<LayerModel.SeatBinding> out = new ArrayList<>();
        for (Map.Entry<String, LayerModel.SeatBinding> e : bindings.entrySet()) {
            if (e.getKey().startsWith(prefix)) {
                out.add(e.getValue());
            }
        }
        return out;
    }

    @Override
    public Optional<LayerVersion> find(String tenantId, String processKey, Layer layer, String scopeId, int version) {
        return Optional.ofNullable(rows.get(key(tenantId, processKey, layer, scopeId, version)));
    }

    @Override
    public List<LayerVersion> all(String tenantId, String processKey, Layer layer, String scopeId) {
        String prefix = key(tenantId, processKey, layer, scopeId, 0);
        prefix = prefix.substring(0, prefix.length() - 1);
        List<LayerVersion> out = new ArrayList<>();
        for (Map.Entry<String, LayerVersion> e : rows.entrySet()) {
            if (e.getKey().startsWith(prefix) && e.getKey().indexOf('\u0000', prefix.length()) < 0) {
                out.add(e.getValue());
            }
        }
        return out;
    }
}
