// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.port;

import java.time.Instant;
import java.util.Optional;

/**
 * SD-600: the re-wrap of every tenant data key under the active key-encryption key (KEK), under maker-checker, and
 * whether an old KEK may be retired. Implemented by the server over sangam-security when the tenant-key encryptor is
 * in use; without it the routes answer 501. No key material crosses this port.
 */
public interface KekRewrapPort {

    /** One re-wrap request. Status PENDING, APPROVED, RUNNING, COMPLETED, FAILED, REJECTED or SUPERSEDED. */
    record Rewrap(String id, String targetKekId, String status, String reason, String requestedBy, Instant requestedAt,
                  String decidedBy, Instant decidedAt, String decisionReason, int tenantsDone, long keysRewrapped,
                  long keysVerified, String lastError, Instant updatedAt, Instant finishedAt) {
    }

    /** Whether a KEK may be removed from the configuration; {@code reason} says why not. */
    record Retirement(String kekId, String activeKekId, boolean configured, long keysUnder, long keysNotUnderActive,
                      boolean retirable, String reason) {
    }

    Rewrap request(RequestContext ctx, String reason);

    /** {@code approve}: APPROVE runs the re-wrap at once; REJECT ends the request. */
    Rewrap decide(RequestContext ctx, String id, boolean approve, String reason);

    Rewrap resume(RequestContext ctx, String id);

    Optional<Rewrap> find(RequestContext ctx, String id);

    Retirement retirement(RequestContext ctx, String kekId);
}
