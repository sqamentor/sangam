// SPDX-License-Identifier: Apache-2.0
package org.sangam.security.crypto;

import java.sql.Connection;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.sangam.core.layer.Jdbc;
import org.sangam.core.layer.Transactions;
import org.sangam.core.security.SangamSecurityException;
import org.sangam.core.security.SecurityIdentity;
import org.sangam.security.audit.SecurityAuditService;
import org.sangam.security.audit.SecurityEventType;
import org.sangam.security.dialect.SecurityDialect;
import org.sangam.security.support.Sql;

/**
 * SD-600: re-wraps every tenant data key under the active key-encryption key (KEK) after a KEK rotation, under
 * maker-checker, audited and resumable; and tells whether an old KEK may be retired.
 *
 * <ol>
 *   <li>{@link #request}: a platform administrator asks for the re-wrap with a reason; the target is the KEK that is
 *       active now ({@code sangam.security.kek.current-id}). One open request at a time. PENDING,
 *       {@code KEK_REWRAP_REQUESTED}.</li>
 *   <li>{@link #decide}: a second platform administrator (never the requester, never a system identity) approves or
 *       rejects. Approval runs the re-wrap at once.</li>
 *   <li>The run: one transaction per tenant ({@link JdbcTenantKeyStore#rewrapAll}, each new wrapping verified before it
 *       is written); the progress row is updated after each tenant. Then every live key of every tenant is read back
 *       and unwrapped under the target KEK ({@link JdbcTenantKeyStore#verifyAllUnder}). All of it: COMPLETED with the
 *       counts, {@code KEK_REWRAP_COMPLETED}. Any failure: FAILED with the counts so far and the error class,
 *       {@code KEK_REWRAP_FAILED}, and the caller gets the failure (fail closed). A tenant either is re-wrapped whole
 *       or not at all.</li>
 *   <li>{@link #resume}: a FAILED request (or a RUNNING one whose run stopped, no progress for {@link #STALE}) runs
 *       again; keys already under the target are skipped. A request whose target is no longer the active KEK is never
 *       run (KEK_CHANGED): it becomes SUPERSEDED, and a new request is made.</li>
 *   <li>{@link #retirement}: an old KEK may be retired (removed from the configuration) only when it is not the active
 *       one, no live key is wrapped under it, and every live key verifies under the active KEK.</li>
 * </ol>
 * No key material, wrapped or not, is ever stored in the request row, returned or audited; errors name key ids only.
 * The caller's permission to administer KEKs is checked by the API layer; this service adds the four-eyes rules.
 */
public final class KekRewrapService {

    /** A RUNNING request with no progress for this long is taken to have stopped and may be resumed. */
    public static final Duration STALE = Duration.ofMinutes(15);
    static final int MAX_REASON = 1000;

    /** One request as the API shows it; no key material. */
    public record Request(String id, String targetKekId, String status, String reason, String requestedBy,
                          Instant requestedAt, String decidedBy, Instant decidedAt, String decisionReason,
                          int tenantsDone, long keysRewrapped, long keysVerified, String lastError, Instant updatedAt,
                          Instant finishedAt) {
    }

    /** Whether {@code kekId} may be retired, and why not. */
    public record Retirement(String kekId, String activeKekId, boolean configured, long keysUnder,
                             long keysNotUnderActive, boolean retirable, String reason) {
    }

    private final Transactions tx;
    private final SecurityDialect dialect;
    private final JdbcTenantKeyStore store;
    private final SecurityAuditService audit;

    public KekRewrapService(Transactions tx, SecurityDialect dialect, JdbcTenantKeyStore store, SecurityAuditService audit) {
        this.tx = Objects.requireNonNull(tx, "tx");
        this.dialect = Objects.requireNonNull(dialect, "dialect");
        this.store = Objects.requireNonNull(store, "store");
        this.audit = Objects.requireNonNull(audit, "audit");
    }

    /** A new PENDING request to re-wrap every data key under the active KEK. */
    public Request request(SecurityIdentity actor, String reason) {
        person(actor, "request");
        String why = text(reason, "reason");
        String target = store.currentKekId();
        String id = UUID.randomUUID().toString();
        tx.inTransaction(c -> {
            Optional<String> open = Jdbc.one(c, "SELECT request_id FROM SEC_KEK_REWRAP WHERE status IN"
                    + " ('PENDING','APPROVED','RUNNING','FAILED')", rs -> rs.getString(1));
            if (open.isPresent()) {
                throw new SangamSecurityException.AdminConflict("KEK_REWRAP_OPEN",
                        "request " + open.get() + " is still open; decide, resume or wait for it first");
            }
            Instant now = Sql.dbNow(c, dialect);
            Jdbc.update(c, "INSERT INTO SEC_KEK_REWRAP(request_id, target_kek_id, status, reason, requested_by, requested_at,"
                    + " decided_by, decided_at, decision_reason, tenants_done, keys_rewrapped, keys_verified, last_error,"
                    + " updated_at, finished_at) VALUES (?,?,'PENDING',?,?,?,NULL,NULL,NULL,0,0,0,NULL,?,NULL)",
                    id, target, why, actor.personId(), now, now);
            audit.security(c, actor, SecurityEventType.KEK_REWRAP_REQUESTED, payload(id, target, Map.of(
                    "reason", why, "keys_to_rewrap", countNotUnder(target))));
            return null;
        });
        return find(id).orElseThrow();
    }

    /**
     * The four-eyes decision. APPROVE marks the request APPROVED and runs it; the returned request is COMPLETED, or the
     * run's failure is thrown after the request was marked FAILED. REJECT ends it.
     */
    public Request decide(SecurityIdentity decider, String id, boolean approve, String reason) {
        person(decider, approve ? "approve" : "reject");
        String why = approve ? optionalText(reason) : text(reason, "reason");
        tx.inTransaction(c -> {
            String[] row = Jdbc.one(c, dialect.lockingSelect("status, requested_by, target_kek_id", "SEC_KEK_REWRAP",
                    "request_id=?"), rs -> new String[]{rs.getString(1), rs.getString(2), rs.getString(3)}, id)
                    .orElseThrow(() -> unknown(id));
            if (!"PENDING".equals(row[0])) {
                throw new SangamSecurityException.AdminConflict("KEK_REWRAP_NOT_PENDING", "request " + id + " is " + row[0]);
            }
            if (decider.personId().equals(row[1])) {
                throw new SangamSecurityException.SodViolation("the requester cannot decide their own KEK re-wrap request");
            }
            Instant now = Sql.dbNow(c, dialect);
            Jdbc.update(c, "UPDATE SEC_KEK_REWRAP SET status=?, decided_by=?, decided_at=?, decision_reason=?, updated_at=?"
                            + (approve ? "" : ", finished_at=?") + " WHERE request_id=? AND status='PENDING'",
                    approve ? new Object[]{"APPROVED", decider.personId(), now, why, now, id}
                            : new Object[]{"REJECTED", decider.personId(), now, why, now, now, id});
            Map<String, Object> about = new LinkedHashMap<>();
            about.put("requested_by", row[1]);
            about.put("decided_by", decider.personId());
            if (why != null) {
                about.put("reason", why);
            }
            audit.security(c, decider, approve ? SecurityEventType.KEK_REWRAP_APPROVED : SecurityEventType.KEK_REWRAP_REJECTED,
                    payload(id, row[2], about));
            return null;
        });
        return approve ? run(decider, id, "APPROVED") : find(id).orElseThrow();
    }

    /** Runs a FAILED, APPROVED or stopped RUNNING request again; keys already under the target are skipped. */
    public Request resume(SecurityIdentity actor, String id) {
        person(actor, "resume");
        Request r = find(id).orElseThrow(() -> unknown(id));
        if ("RUNNING".equals(r.status())) {
            Instant now = tx.read(c -> Sql.dbNow(c, dialect));
            if (r.updatedAt().plus(STALE).isAfter(now)) {
                throw new SangamSecurityException.AdminConflict("KEK_REWRAP_RUNNING", "request " + id + " is running");
            }
            return run(actor, id, "RUNNING");
        }
        if (!"FAILED".equals(r.status()) && !"APPROVED".equals(r.status())) {
            throw new SangamSecurityException.AdminConflict("KEK_REWRAP_NOT_RESUMABLE", "request " + id + " is " + r.status()
                    + "; only an approved request that has not completed is resumed");
        }
        return run(actor, id, r.status());
    }

    public Optional<Request> find(String id) {
        return tx.read(c -> Jdbc.one(c, "SELECT request_id, target_kek_id, status, reason, requested_by, requested_at,"
                + " decided_by, decided_at, decision_reason, tenants_done, keys_rewrapped, keys_verified, last_error,"
                + " updated_at, finished_at FROM SEC_KEK_REWRAP WHERE request_id=?", rs -> new Request(rs.getString(1),
                rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), Jdbc.instant(rs, "requested_at"),
                rs.getString(7), Jdbc.instant(rs, "decided_at"), rs.getString(9), rs.getInt(10), rs.getLong(11),
                rs.getLong(12), rs.getString(13), Jdbc.instant(rs, "updated_at"), Jdbc.instant(rs, "finished_at")), id));
    }

    /**
     * Whether {@code kekId} may be removed from the configuration: it is not the active KEK, no live data key is
     * wrapped under it, and every live data key verifies under the active KEK.
     */
    public Retirement retirement(String kekId) {
        String active = store.currentKekId();
        boolean configured = store.kekConfigured(kekId);
        long under = store.countUnder(kekId);
        long notActive = countNotUnder(active);
        String why;
        if (kekId.equals(active)) {
            why = "it is the active KEK";
        } else if (under > 0 || notActive > 0) {
            why = (under + notActive) + " live data key(s) are not yet under the active KEK; run a re-wrap first";
        } else {
            try {
                store.verifyAllUnder(active);
                why = null;
            } catch (RuntimeException e) {
                why = "a data key does not verify under the active KEK: " + e.getMessage();
            }
        }
        return new Retirement(kekId, active, configured, under, notActive, why == null, why);
    }

    // ------------------------------------------------------------------ the run

    private Request run(SecurityIdentity actor, String id, String from) {
        String target = store.currentKekId();
        Request r = tx.inTransaction(c -> find(c, id));
        if (!target.equals(r.targetKekId())) {
            // terminal, so it never blocks a new request; the row says why
            tx.inTransaction(c -> Jdbc.update(c, "UPDATE SEC_KEK_REWRAP SET status='SUPERSEDED', last_error=?, updated_at=?,"
                    + " finished_at=? WHERE request_id=? AND status=?", "KEK_CHANGED: the active KEK is " + target
                    + ", not the request's target; request anew", Sql.dbNow(c, dialect), Sql.dbNow(c, dialect), id, from));
            throw new SangamSecurityException.AdminConflict("KEK_CHANGED", "request " + id + " targets KEK "
                    + r.targetKekId() + " but the active KEK is " + target + "; request anew");
        }
        tx.inTransaction(c -> {
            int n = Jdbc.update(c, "UPDATE SEC_KEK_REWRAP SET status='RUNNING', last_error=NULL, updated_at=?"
                    + " WHERE request_id=? AND status=?", Sql.dbNow(c, dialect), id, from);
            if (n != 1) {
                throw new SangamSecurityException.AdminConflict("KEK_REWRAP_RUNNING", "request " + id + " changed meanwhile");
            }
            return null;
        });
        int tenants = r.tenantsDone();
        long rewrapped = r.keysRewrapped();
        try {
            for (String tenant : store.tenantsNotUnder(target)) {
                rewrapped += store.rewrapAll(tenant);
                tenants++;
                progress(id, tenants, rewrapped);
            }
            long verified = store.verifyAllUnder(target);
            int t = tenants;
            long k = rewrapped;
            tx.inTransaction(c -> {
                Instant now = Sql.dbNow(c, dialect);
                Jdbc.update(c, "UPDATE SEC_KEK_REWRAP SET status='COMPLETED', tenants_done=?, keys_rewrapped=?,"
                        + " keys_verified=?, last_error=NULL, updated_at=?, finished_at=? WHERE request_id=?",
                        t, k, verified, now, now, id);
                audit.security(c, actor, SecurityEventType.KEK_REWRAP_COMPLETED, payload(id, target, Map.of(
                        "tenants", t, "keys_rewrapped", k, "keys_verified", verified)));
                return null;
            });
        } catch (RuntimeException e) {
            String error = e.getClass().getSimpleName() + ": " + clip(e.getMessage());
            int t = tenants;
            long k = rewrapped;
            tx.inTransaction(c -> {
                Jdbc.update(c, "UPDATE SEC_KEK_REWRAP SET status='FAILED', tenants_done=?, keys_rewrapped=?, last_error=?,"
                        + " updated_at=? WHERE request_id=?", t, k, error, Sql.dbNow(c, dialect), id);
                audit.security(c, actor, SecurityEventType.KEK_REWRAP_FAILED, payload(id, target, Map.of(
                        "tenants", t, "keys_rewrapped", k, "error", error)));
                return null;
            });
            throw new SangamSecurityException("KEK_REWRAP_FAILED", 500, "the KEK re-wrap of request " + id
                    + " stopped after " + t + " tenant(s) and " + k + " key(s): " + error + "; it is resumable");
        }
        return find(id).orElseThrow();
    }

    private void progress(String id, int tenants, long rewrapped) {
        tx.inTransaction(c -> Jdbc.update(c, "UPDATE SEC_KEK_REWRAP SET tenants_done=?, keys_rewrapped=?, updated_at=?"
                + " WHERE request_id=?", tenants, rewrapped, Sql.dbNow(c, dialect), id));
    }

    private long countNotUnder(String kekId) {
        return tx.read(c -> Jdbc.one(c, "SELECT COUNT(*) FROM SEC_TENANT_KEY WHERE status <> 'DESTROYED' AND kek_id <> ?",
                rs -> rs.getLong(1), kekId).orElse(0L));
    }

    private Request find(Connection c, String id) {
        return Jdbc.one(c, "SELECT request_id, target_kek_id, tenants_done, keys_rewrapped FROM SEC_KEK_REWRAP"
                + " WHERE request_id=?", rs -> new Request(rs.getString(1), rs.getString(2), null, null, null, null, null,
                null, null, rs.getInt(3), rs.getLong(4), 0, null, null, null), id).orElseThrow(() -> unknown(id));
    }

    // ------------------------------------------------------------------ helpers

    private static void person(SecurityIdentity actor, String verb) {
        if (actor == null || actor.system() || actor.personId() == null || actor.personId().isBlank()) {
            throw new SangamSecurityException.SodViolation("a KEK re-wrap is " + verb + "ed by a named person, never a"
                    + " system identity");
        }
    }

    private static String text(String value, String field) {
        if (value == null || value.isBlank() || value.strip().length() > MAX_REASON) {
            throw new SangamSecurityException("VALIDATION_FAILED", 422, field + " is required (1.." + MAX_REASON
                    + " characters)");
        }
        return value.strip();
    }

    private static String optionalText(String value) {
        return value == null || value.isBlank() ? null : text(value, "reason");
    }

    private static SangamSecurityException unknown(String id) {
        return new SangamSecurityException("UNKNOWN_KEK_REWRAP", 404, "no KEK re-wrap request " + id);
    }

    private static String clip(String s) {
        String v = s == null ? "" : s;
        return v.length() > 500 ? v.substring(0, 500) : v;
    }

    private static Map<String, Object> payload(String id, String target, Map<String, ?> more) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("request_id", id);
        p.put("target_kek_id", target);
        p.putAll(more);
        return p;
    }
}
