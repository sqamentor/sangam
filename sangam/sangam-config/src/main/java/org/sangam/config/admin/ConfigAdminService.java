// SPDX-License-Identifier: Apache-2.0
package org.sangam.config.admin;

import org.sangam.config.common.ConfigException;
import org.sangam.config.common.Finding;
import org.sangam.config.profile.ProfileDocument;
import org.sangam.config.profile.ProfileRepository;
import org.sangam.config.profile.ProfileRepository.Status;
import org.sangam.config.profile.ProfileResolver;
import org.sangam.config.profile.ProfileValidator;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Configuration change control: draft → submitted → approved → active (or rejected), with maker ≠ checker, the
 * approval bound to the content hash, validation before submission and activation, and an append-only change register
 * (IFS-075 change register, IFMS-STATES 6.5 step 4, generalised). Every transition is recorded.
 */
public final class ConfigAdminService {

    /** One entry of the change register. */
    public record ChangeRecord(String profileId, String version, String action, String actor, Instant at,
                               String contentHash, String reason) {
    }

    /** Append-only store of change records. */
    public interface ChangeLog {
        void append(ChangeRecord r);

        List<ChangeRecord> history(String profileId);
    }

    public static final class InMemoryChangeLog implements ChangeLog {
        private final List<ChangeRecord> rows = new CopyOnWriteArrayList<>();

        @Override
        public void append(ChangeRecord r) {
            rows.add(r);
        }

        @Override
        public List<ChangeRecord> history(String profileId) {
            return rows.stream().filter(r -> r.profileId().equals(profileId)).toList();
        }
    }

    private final ProfileRepository repo;
    private final ProfileResolver resolver;
    private final ProfileValidator validator;
    private final ChangeLog log;
    private final Clock clock;

    public ConfigAdminService(ProfileRepository repo, ProfileResolver resolver, ProfileValidator validator, ChangeLog log,
                              Clock clock) {
        this.repo = repo;
        this.resolver = resolver;
        this.validator = validator;
        this.log = log;
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    public List<Finding> saveDraft(ProfileDocument doc, String maker) {
        List<Finding> f = validator.validateDocument(doc);
        repo.get(doc.id(), doc.version()).ifPresent(s -> {
            if (s.status() != Status.DRAFT && s.status() != Status.REJECTED) {
                throw new ConfigException("VERSION_FROZEN", doc.ref() + " is " + s.status() + "; create a new version");
            }
        });
        repo.save(doc, Status.DRAFT);
        record(doc, "DRAFT_SAVED", maker, null);
        return f;
    }

    public void submit(String id, String version, String maker) {
        ProfileRepository.Stored s = require(id, version, Status.DRAFT, Status.REJECTED);
        List<Finding> f = validator.validateDocument(s.document());
        if (Finding.anyError(f)) {
            throw new ConfigException("PROFILE_INVALID", s.document().ref() + " has errors", Finding.errors(f));
        }
        repo.setStatus(id, version, Status.SUBMITTED);
        record(s.document(), "SUBMITTED", maker, null);
    }

    /**
     * Approves a submitted version. {@code presentedHash} is the content hash the checker saw; a different stored
     * hash means the document changed after review (refused).
     */
    public void approve(String id, String version, String checker, String presentedHash) {
        ProfileRepository.Stored s = require(id, version, Status.SUBMITTED);
        String maker = log.history(id).stream().filter(r -> r.version().equals(version) && r.action().equals("SUBMITTED"))
                .reduce((a, b) -> b).map(ChangeRecord::actor).orElse(null);
        if (checker == null || checker.equals(maker)) {
            throw new ConfigException("SOD_VIOLATION", "the checker must differ from the maker");
        }
        if (presentedHash == null || !presentedHash.equals(s.hash())) {
            throw new ConfigException("APPROVAL_INVALIDATED", "content changed after review");
        }
        repo.setStatus(id, version, Status.APPROVED);
        record(s.document(), "APPROVED", checker, null);
    }

    public void reject(String id, String version, String checker, String reason) {
        ProfileRepository.Stored s = require(id, version, Status.SUBMITTED);
        repo.setStatus(id, version, Status.REJECTED);
        record(s.document(), "REJECTED", checker, reason);
    }

    /**
     * Activates an approved version after validating the chains that include it on its effective-from date: always
     * the document's own scope (an office overlay {@code scope/office} as that office of its scope; SL-121), then each
     * listed dependent scope. Running cases keep their bound version; new cases pick this one from its effective date.
     * A refusal is recorded ({@code ACTIVATION_REFUSED}), so other nodes see the change marker move (SL-120).
     */
    public List<Finding> activate(String id, String version, String actor, List<String> scopesToCheck) {
        ProfileRepository.Stored s = require(id, version, Status.APPROVED);
        repo.setStatus(id, version, Status.ACTIVE);
        resolver.invalidate();
        // Default effective date: today in the document scope's business zone (office overlay id "scope/office").
        String ownScope = id.contains("/") ? id.substring(0, id.indexOf('/')) : id;
        String ownOffice = id.contains("/") ? id.substring(id.indexOf('/') + 1) : null;
        LocalDate from = s.document().effectiveFrom() != null ? s.document().effectiveFrom()
                : new org.sangam.config.locale.ProfileBusinessClock(resolver, clock).today(ownScope);
        List<Finding> all = new ArrayList<>(validator.validate(resolver, ownScope, ownOffice, from));
        for (String scope : scopesToCheck == null ? List.<String>of() : scopesToCheck) {
            if (ownOffice == null && scope.equals(ownScope)) {
                continue; // already validated as the document's own scope
            }
            all.addAll(validator.validate(resolver, scope, null, from));
        }
        if (Finding.anyError(all)) {
            repo.setStatus(id, version, Status.APPROVED);
            resolver.invalidate();
            List<Finding> errors = Finding.errors(all);
            record(s.document(), "ACTIVATION_REFUSED", actor, errors.stream().map(Finding::code).distinct()
                    .collect(java.util.stream.Collectors.joining(",")));
            throw new ConfigException("ACTIVATION_REFUSED", "dependent chains have errors", errors);
        }
        changed(List.of(record(s.document(), "ACTIVATED", actor, null)));
        return all;
    }

    // ---------------------------------------------------------------- provisional activation (slice 2 item 2)

    /** Change-register action: a version was activated provisionally; reason {@code confirmBy=<instant>}. */
    public static final String ACTIVATED_PROVISIONAL = "ACTIVATED_PROVISIONAL";
    /** Change-register action: a second person confirmed a provisional activation in time. */
    public static final String PROVISIONAL_CONFIRMED = "PROVISIONAL_CONFIRMED";
    /**
     * Change-register action: compensates a {@link #PROVISIONAL_CONFIRMED} whose compare-and-set lost to a concurrent
     * revert; reason {@code lost=PROVISIONAL_CONFIRMED;by=<checker>;...}. The version is not in force.
     */
    public static final String PROVISIONAL_CONFIRM_LOST = "PROVISIONAL_CONFIRM_LOST";
    /** Change-register action: a provisional activation was not confirmed in time and was withdrawn. */
    public static final String PROVISIONAL_REVERTED = "PROVISIONAL_REVERTED";
    /** Actor recorded for the automatic revert. */
    public static final String SYSTEM_ACTOR = "system";
    private static final String CONFIRM_BY = "confirmBy=";

    /** A provisional activation awaiting confirmation. */
    public record Provisional(String profileId, String version, String activatedBy, Instant activatedAt,
                              Instant confirmBy) {
    }

    /**
     * Activates an approved version provisionally (same checks as {@link #activate}): it is in force at once, but unless
     * a second person ({@link #confirmProvisional}, checker ≠ the activating actor) confirms it before
     * {@code confirmBy}, {@link #revertExpiredProvisional} retires it and the version that was in force before it is
     * resolved again. Running cases keep their bound versions either way (bindings name exact versions, SL-119).
     */
    public List<Finding> activateProvisional(String id, String version, String actor, List<String> scopesToCheck,
                                             Instant confirmBy) {
        if (confirmBy == null || !confirmBy.isAfter(clock.instant())) {
            throw new ConfigException("CONFIRM_BY_INVALID", "confirmBy must be in the future");
        }
        require(id, version, Status.APPROVED);
        String previous = repo.versions(id).stream()
                .filter(v -> v.status() == Status.ACTIVE && !v.document().version().equals(version))
                .map(v -> v.document().version()).collect(java.util.stream.Collectors.joining(","));
        if (previous.isEmpty()) {
            // D6: a revert would leave the profile with no version in force; refuse up front (use activate instead)
            throw new ConfigException("NO_PREVIOUS_VERSION", id + " has no earlier active version to revert to; "
                    + "a first version is activated normally, not provisionally");
        }
        List<Finding> f = activate(id, version, actor, scopesToCheck);
        ProfileRepository.Stored s = require(id, version, Status.ACTIVE);
        record(s.document(), ACTIVATED_PROVISIONAL, actor, CONFIRM_BY + confirmBy + ";previous=" + previous);
        return f;
    }

    /** Confirms a pending provisional activation; maker ≠ checker; refused once the confirm-by time has passed. */
    public void confirmProvisional(String id, String version, String checker) {
        boolean expired;
        Provisional p;
        synchronized (lockFor(id, version)) { // D5: confirm and sweep of one profile version never interleave
            p = pending(id).stream().filter(x -> x.version().equals(version)).findFirst()
                    .orElseThrow(() -> new ConfigException("NOT_PROVISIONAL", id + "@" + version
                            + " has no pending provisional activation"));
            // D7: the confirmer differs from the maker, the approver and the activator
            java.util.Set<String> involved = new java.util.HashSet<>();
            for (ChangeRecord r : log.history(id)) {
                if (r.version().equals(version) && r.actor() != null && java.util.Set.of("DRAFT_SAVED", "SUBMITTED",
                        "APPROVED", "ACTIVATED", ACTIVATED_PROVISIONAL).contains(r.action())) {
                    involved.add(r.actor());
                }
            }
            if (checker == null || involved.contains(checker)) {
                throw new ConfigException("SOD_VIOLATION",
                        "the confirming checker must differ from the maker, the approver and the activating actor");
            }
            expired = !clock.instant().isBefore(p.confirmBy());
            if (!expired) {
                ProfileRepository.Stored s = require(id, version, Status.ACTIVE);
                ProfileRepository.Revision rev = repo.revision(id, version).orElse(null);
                // D5 across nodes: the confirmation is in the register before the compare-and-set, so a sweep that
                // reads the revision after this point also sees it; a sweep that read the revision before loses its
                // compare-and-set to this one (the token moves on), or wins it, and then this confirm fails below.
                record(s.document(), PROVISIONAL_CONFIRMED, checker, null);
                if (rev != null && repo.setStatusIf(id, version, rev, Status.ACTIVE)) {
                    return;
                }
                // review 3 (MEDIUM): the confirm above did not take effect; a compensating record names it, so the
                // latest event for this version is never a confirmation of a version that was reverted
                record(s.document(), PROVISIONAL_CONFIRM_LOST, checker, "lost=" + PROVISIONAL_CONFIRMED
                        + ";by=" + checker + ";cause=concurrent revert");
                throw new ConfigException("PROVISIONAL_EXPIRED", id + "@" + version
                        + " was reverted by a concurrent sweep before the confirmation took effect");
            }
        }
        revertExpiredProvisional(pid -> pid.equals(id));
        throw new ConfigException("PROVISIONAL_EXPIRED", id + "@" + version + " was not confirmed by "
                + p.confirmBy() + " and has been reverted");
    }

    private final java.util.concurrent.ConcurrentHashMap<String, Object> locks =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** One monitor per profile version in this node; across nodes the compare-and-set on the revision decides (D5). */
    private Object lockFor(String id, String version) {
        return locks.computeIfAbsent(id + "@" + version, k -> new Object());
    }

    /** Every pending provisional activation (activated, not yet confirmed, reverted or retired). */
    public List<Provisional> pendingProvisional() {
        List<Provisional> out = new ArrayList<>();
        for (String id : repo.ids()) {
            out.addAll(pending(id));
        }
        return out;
    }

    /**
     * Retires every pending provisional activation whose confirm-by time has passed, recording
     * {@link #PROVISIONAL_REVERTED} by {@link #SYSTEM_ACTOR}. Safe to call repeatedly and from several nodes.
     */
    public List<ChangeRecord> revertExpiredProvisional() {
        return revertExpiredProvisional(id -> true);
    }

    /**
     * D1: the same sweep limited to the profiles {@code inScope} accepts (a tenant caller: its own profiles only). The
     * unrestricted form is for the system timer and the platform administrator.
     */
    public List<ChangeRecord> revertExpiredProvisional(java.util.function.Predicate<String> inScope) {
        Instant now = clock.instant();
        List<ChangeRecord> reverted = new ArrayList<>();
        for (Provisional p : pendingProvisional()) {
            if (!inScope.test(p.profileId()) || now.isBefore(p.confirmBy())) {
                continue;
            }
            synchronized (lockFor(p.profileId(), p.version())) { // D5: re-check under the lock a confirm also takes
                // D5 across nodes: read the revision first, then the register, then compare-and-set on the revision,
                // so a confirmation from another node either shows in the register or makes the compare-and-set fail
                ProfileRepository.Revision rev = repo.revision(p.profileId(), p.version()).orElse(null);
                boolean stillPending = pending(p.profileId()).stream().anyMatch(x -> x.version().equals(p.version()));
                ProfileRepository.Stored s = repo.get(p.profileId(), p.version()).orElse(null);
                if (!stillPending || s == null || rev == null || rev.status() != Status.ACTIVE
                        || !repo.setStatusIf(p.profileId(), p.version(), rev, Status.RETIRED)) {
                    continue;
                }
                reverted.add(record(s.document(), PROVISIONAL_REVERTED, SYSTEM_ACTOR, "not confirmed by " + p.confirmBy()));
            }
        }
        if (!reverted.isEmpty()) {
            resolver.invalidate();
            changed(reverted);
        }
        return reverted;
    }

    private List<Provisional> pending(String id) {
        java.util.Map<String, Provisional> open = new java.util.LinkedHashMap<>();
        for (ChangeRecord r : log.history(id)) {
            switch (r.action()) {
                case ACTIVATED_PROVISIONAL -> open.put(r.version(), new Provisional(id, r.version(), r.actor(), r.at(),
                        confirmBy(r.reason())));
                case PROVISIONAL_CONFIRMED, PROVISIONAL_REVERTED, "RETIRED" -> open.remove(r.version());
                default -> { }
            }
        }
        return List.copyOf(open.values());
    }

    private static Instant confirmBy(String reason) {
        String v = reason.substring(CONFIRM_BY.length());
        int end = v.indexOf(';');
        return Instant.parse(end < 0 ? v : v.substring(0, end));
    }

    public void retire(String id, String version, String actor, String reason) {
        ProfileRepository.Stored s = require(id, version, Status.ACTIVE);
        repo.setStatus(id, version, Status.RETIRED);
        resolver.invalidate();
        changed(List.of(record(s.document(), "RETIRED", actor, reason)));
    }

    /** Loads shipped reference data (already approved at release time) as ACTIVE, recorded in the register. */
    public void importActive(List<ProfileDocument> docs, String actor) {
        List<ChangeRecord> imported = new ArrayList<>();
        for (ProfileDocument d : docs) {
            repo.save(d, Status.ACTIVE);
            imported.add(record(d, "IMPORTED", actor, d.source()));
        }
        resolver.invalidate();
        if (!imported.isEmpty()) {
            changed(imported);
        }
    }

    public List<ChangeRecord> history(String id) {
        return log.history(id);
    }

    private ProfileRepository.Stored require(String id, String version, Status... allowed) {
        ProfileRepository.Stored s = repo.get(id, version)
                .orElseThrow(() -> new ConfigException("NOT_FOUND", "no profile " + id + "@" + version));
        for (Status a : allowed) {
            if (s.status() == a) {
                return s;
            }
        }
        throw new ConfigException("STATE_INVALID", id + "@" + version + " is " + s.status());
    }

    private ChangeRecord record(ProfileDocument d, String action, String actor, String reason) {
        ChangeRecord r = new ChangeRecord(d.id(), d.version(), action, actor, clock.instant(), d.contentHash(), reason);
        log.append(r);
        return r;
    }

    /**
     * Told after a change to the profiles in force ({@code ACTIVATED}, {@code RETIRED}, {@code IMPORTED}) is stored and
     * the resolver's cache dropped, so a listener resolves the new chain (DEC-225-4: the tenants' own delegation
     * tables are re-deployed from it).
     */
    @FunctionalInterface
    public interface ActiveChangeListener {
        void changed(List<ChangeRecord> changes);
    }

    private final List<ActiveChangeListener> listeners = new CopyOnWriteArrayList<>();

    public void onActiveChange(ActiveChangeListener listener) {
        listeners.add(java.util.Objects.requireNonNull(listener, "listener"));
    }

    /**
     * Each listener in turn. The change is already in force and recorded, so a listener that fails cannot undo it: its
     * failure is logged and the other listeners still run; a listener reports its own refusals (DEC-225-4 audits them).
     */
    private void changed(List<ChangeRecord> changes) {
        for (ActiveChangeListener l : listeners) {
            try {
                l.changed(List.copyOf(changes));
            } catch (RuntimeException e) {
                System.getLogger(ConfigAdminService.class.getName()).log(System.Logger.Level.ERROR,
                        "profile change listener failed after " + changes.size() + " change(s): " + e);
            }
        }
    }
}
