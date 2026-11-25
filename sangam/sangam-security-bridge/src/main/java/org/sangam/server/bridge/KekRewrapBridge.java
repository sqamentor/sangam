// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.bridge;

import java.util.Objects;
import java.util.Optional;

import org.sangam.rest.port.KekRewrapPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.security.crypto.KekRewrapService;

/**
 * SD-600: {@link KekRewrapPort} over sangam-security {@link KekRewrapService}. The caller's permission
 * ({@code platform.kek.admin}) was checked by the controller; the service adds the four-eyes rules. Only the request's
 * fields cross; no key material.
 */
public final class KekRewrapBridge implements KekRewrapPort {

    private final KekRewrapService service;

    public KekRewrapBridge(KekRewrapService service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    @Override
    public Rewrap request(RequestContext ctx, String reason) {
        return of(service.request(SecurityIdentities.of(ctx), reason));
    }

    @Override
    public Rewrap decide(RequestContext ctx, String id, boolean approve, String reason) {
        return of(service.decide(SecurityIdentities.of(ctx), id, approve, reason));
    }

    @Override
    public Rewrap resume(RequestContext ctx, String id) {
        return of(service.resume(SecurityIdentities.of(ctx), id));
    }

    @Override
    public Optional<Rewrap> find(RequestContext ctx, String id) {
        return service.find(id).map(KekRewrapBridge::of);
    }

    @Override
    public Retirement retirement(RequestContext ctx, String kekId) {
        KekRewrapService.Retirement r = service.retirement(kekId);
        return new Retirement(r.kekId(), r.activeKekId(), r.configured(), r.keysUnder(), r.keysNotUnderActive(),
                r.retirable(), r.reason());
    }

    static Rewrap of(KekRewrapService.Request r) {
        return new Rewrap(r.id(), r.targetKekId(), r.status(), r.reason(), r.requestedBy(), r.requestedAt(), r.decidedBy(),
                r.decidedAt(), r.decisionReason(), r.tenantsDone(), r.keysRewrapped(), r.keysVerified(), r.lastError(),
                r.updatedAt(), r.finishedAt());
    }
}
