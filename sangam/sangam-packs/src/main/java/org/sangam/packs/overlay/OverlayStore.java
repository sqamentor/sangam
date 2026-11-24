// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.overlay;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.sangam.packs.overlay.LayerModel.Layer;
import org.sangam.packs.overlay.LayerModel.LayerVersion;

/**
 * Storage of layer versions (PROC_LAYER_VERSION). Versions are inserted once and only their status moves
 * (DRAFT to ACTIVE); content is never rewritten, so a case's frozen fingerprint always finds the version it started on.
 * Default {@link InMemoryOverlayStore}; the JDBC store is {@code org.sangam.engine.packs.JdbcOverlayStore}.
 */
public interface OverlayStore {

    /** Next free version number of (process, layer, scope); 1 for the first. */
    int nextVersion(String tenantId, String processKey, Layer layer, String scopeId);

    /** Inserts a new version; refuses an existing (process, layer, scope, version). */
    void insert(String tenantId, LayerVersion v);

    /** Marks a stored version ACTIVE from {@code effectiveFrom}, with its checker and approval time. */
    void activate(String tenantId, String processKey, Layer layer, String scopeId, int version, String checkerId,
                  Instant approvedAt, LocalDate effectiveFrom);

    Optional<LayerVersion> find(String tenantId, String processKey, Layer layer, String scopeId, int version);

    /**
     * The version in force on {@code date}: among ACTIVE versions with {@code effectiveFrom <= date}, the latest
     * effective date, then the highest version. One answer per (process, scope, date) by construction.
     */
    default Optional<LayerVersion> inForce(String tenantId, String processKey, Layer layer, String scopeId,
                                           LocalDate date) {
        return all(tenantId, processKey, layer, scopeId).stream()
                .filter(v -> v.status() == LayerModel.Status.ACTIVE && v.effectiveFrom() != null
                        && !v.effectiveFrom().isAfter(date))
                .max((a, b) -> a.effectiveFrom().equals(b.effectiveFrom())
                        ? Integer.compare(a.version(), b.version()) : a.effectiveFrom().compareTo(b.effectiveFrom()));
    }

    List<LayerVersion> all(String tenantId, String processKey, Layer layer, String scopeId);

    /** Creates or updates the binding of (process, office, step, seat); audited with who and when. */
    void putBinding(String tenantId, LayerModel.SeatBinding b, String boundBy, Instant boundAt);

    /** All bindings (active or not) of a process in an office, read at the moment of the call. */
    List<LayerModel.SeatBinding> bindings(String tenantId, String processKey, String officeId);
}
