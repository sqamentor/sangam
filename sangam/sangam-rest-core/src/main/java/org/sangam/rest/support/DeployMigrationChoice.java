// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.support;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.AuditPort;
import org.sangam.rest.port.OpsPort;
import org.sangam.rest.port.Page;
import org.sangam.rest.port.ProcessPort;
import org.sangam.rest.port.RequestContext;

/**
 * Deploy-time migration choice (owner SD-581), glue over the existing ports only. After a new definition version is
 * deployed, {@link #impact} lists the running cases on each older version of the same key, each with a dry run of the
 * existing migration plan ({@link OpsPort#planMigration}, map equal activities). {@link #decide} records the choice:
 * <ul>
 *   <li>{@code KEEP} (the default): nothing moves; new cases start on the new version, running cases stay on theirs.
 *       A later "migrate now" stays possible through {@code POST /ops/migrations/execute} or a later MIGRATE here.</li>
 *   <li>{@code MIGRATE}: one {@link OpsPort#executeMigration} batch per older version with running cases; the batch
 *       follows the existing batch policy (four-eyes above the threshold: a second person approves it). Every dry run
 *       must be valid first, otherwise nothing is started ({@code MIGRATION_PLAN_INVALID}).</li>
 * </ul>
 * Both choices are recorded in the tenant's audit chain ({@link #EVENT}) with the actor, reason and batch ids.
 */
public final class DeployMigrationChoice {

    /** Audit event type of a recorded choice. */
    public static final String EVENT = "DEPLOY_MIGRATION_CHOICE";

    public enum Choice { KEEP, MIGRATE }

    /** One older version with running cases and the dry run of migrating them to the target. */
    public record VersionImpact(String definitionId, int version, String versionTag, long runningInstances,
                                OpsPort.MigrationPlan dryRun) {
    }

    public record Impact(String targetDefinitionId, String key, int targetVersion, long runningOnOlderVersions,
                         List<VersionImpact> olderVersions) {
    }

    /**
     * What a choice did. {@code KEPT}: nothing moved. {@code STARTED}: every batch started (each may still wait for a
     * second person's approval, {@code fourEyesRequired}). {@code PARTIAL}: some batches started, then one failed to
     * start and the rest were not tried. {@code FAILED}: no batch started. {@code REFUSED}: a dry run was invalid, so
     * nothing was tried.
     */
    public enum Outcome { KEPT, STARTED, PARTIAL, FAILED, REFUSED }

    public record Decision(String targetDefinitionId, Choice choice, String actor, String reason,
                           List<OpsPort.Batch> batches, Outcome outcome, boolean fourEyesRequired, List<String> failures,
                           boolean auditFailed) {
    }

    /** Prefix of the failure entry added when the audit entry could not be written after batches had started. */
    public static final String AUDIT_FAILED = "AUDIT_FAILED";

    private final ProcessPort processes;
    private final OpsPort ops;
    private final AuditPort audit;

    public DeployMigrationChoice(ProcessPort processes, OpsPort ops, AuditPort audit) {
        this.processes = processes;
        this.ops = ops;
        this.audit = audit;
    }

    /** Parses a choice; null or blank is {@link Choice#KEEP}. */
    public static Choice choice(String raw) {
        if (raw == null || raw.isBlank()) {
            return Choice.KEEP;
        }
        try {
            return Choice.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", "choice must be KEEP or MIGRATE");
        }
    }

    public Impact impact(RequestContext ctx, String targetDefinitionId) {
        if (targetDefinitionId == null || targetDefinitionId.isBlank()) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", "targetDefinitionId is required");
        }
        ProcessPort.ProcessDefinition target = processes.definition(ctx, targetDefinitionId);
        List<VersionImpact> older = new ArrayList<>();
        long total = 0;
        int pageNo = 0;
        while (true) {
            Page<ProcessPort.ProcessDefinition> page = processes.definitions(ctx,
                    new ProcessPort.DefinitionFilter(target.key(), null, null),
                    new Page.PageRequest(pageNo, Page.PageRequest.MAX_SIZE));
            for (ProcessPort.ProcessDefinition d : page.items()) {
                if (d.version() >= target.version() || d.runningInstances() <= 0) {
                    continue;
                }
                OpsPort.MigrationPlan dry = ops.planMigration(ctx, plan(d.id(), target.id()));
                older.add(new VersionImpact(d.id(), d.version(), d.versionTag(), d.runningInstances(), dry));
                total += d.runningInstances();
            }
            if (page.items().size() < Page.PageRequest.MAX_SIZE) {
                break;
            }
            pageNo++;
        }
        older.sort((a, b) -> Integer.compare(a.version(), b.version()));
        return new Impact(target.id(), target.key(), target.version(), total, List.copyOf(older));
    }

    /**
     * Records a choice. For MIGRATE every dry run must be valid before anything starts ({@code MIGRATION_PLAN_INVALID},
     * audited as REFUSED). The four-eyes threshold counts the running cases of all batches of this one decision
     * together, so splitting by version never slips under it. Batches start one by one; if one fails to start, the
     * rest are not tried, and the audit entry (always written) names what started and what failed. A batch start
     * cannot be rolled back across the port, so a partial start is reported as {@link Outcome#PARTIAL}, never hidden.
     */
    public Decision decide(RequestContext ctx, String targetDefinitionId, Choice choice, String reason) {
        requireReason(reason);
        Choice c = choice == null ? Choice.KEEP : choice;
        Impact impact = impact(ctx, targetDefinitionId);
        return decide(ctx, impact, c, reason, c == Choice.MIGRATE && fourEyesFor(ctx, List.of(impact)));
    }

    /**
     * D4: one four-eyes decision for several definitions deployed together. The running cases on the older versions
     * of all {@code impacts} are counted together, so splitting one deployment into definitions (or a definition into
     * versions) never slips under the threshold.
     */
    public boolean fourEyesFor(RequestContext ctx, List<Impact> impacts) {
        long total = 0;
        boolean any = false;
        for (Impact i : impacts) {
            total += i.runningOnOlderVersions();
            any |= !i.olderVersions().isEmpty();
        }
        return any && ops.fourEyesRequired(ctx, "MIGRATE", total);
    }

    /**
     * Records a choice on an impact already computed, with the four-eyes decision given by the caller (see
     * {@link #fourEyesFor}); otherwise as {@link #decide(RequestContext, String, Choice, String)}.
     */
    public Decision decide(RequestContext ctx, Impact impact, Choice choice, String reason, boolean fourEyesDecision) {
        requireReason(reason);
        Choice c = choice == null ? Choice.KEEP : choice;
        List<OpsPort.Batch> batches = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        Outcome outcome = Outcome.KEPT;
        boolean fourEyes = false;
        if (c == Choice.MIGRATE) {
            List<String> invalid = new ArrayList<>();
            for (VersionImpact v : impact.olderVersions()) {
                if (v.dryRun() == null || !v.dryRun().valid()) {
                    invalid.add(v.definitionId() + ": " + (v.dryRun() == null ? "no dry run"
                            : String.join("; ", v.dryRun().validationErrors())));
                }
            }
            if (!invalid.isEmpty()) {
                record(ctx, impact, c, reason, Outcome.REFUSED, false, batches, invalid);
                throw ApiProblem.unprocessable("MIGRATION_PLAN_INVALID", String.join(" | ", invalid))
                        .with("validationErrors", invalid);
            }
            fourEyes = !impact.olderVersions().isEmpty() && fourEyesDecision;
            for (VersionImpact v : impact.olderVersions()) {
                try {
                    batches.add(ops.executeMigration(ctx, new OpsPort.MigrationExecuteRequest(
                            plan(v.definitionId(), impact.targetDefinitionId()), null, null, false, false, reason),
                            fourEyes));
                } catch (RuntimeException e) {
                    String code = e instanceof ApiProblem ap ? ap.code() + ": " : "";
                    failures.add(v.definitionId() + ": " + code + e.getMessage());
                    break; // later versions are not tried; what started stays reported below
                }
            }
            int tried = batches.size() + failures.size();
            if (tried < impact.olderVersions().size()) {
                for (VersionImpact v : impact.olderVersions().subList(tried, impact.olderVersions().size())) {
                    failures.add(v.definitionId() + ": not tried after an earlier batch failed to start");
                }
            }
            outcome = failures.isEmpty() ? Outcome.STARTED : batches.isEmpty() ? Outcome.FAILED : Outcome.PARTIAL;
        }
        boolean auditFailed = false;
        try {
            record(ctx, impact, c, reason, outcome, fourEyes, batches, failures);
        } catch (RuntimeException e) {
            if (batches.isEmpty()) {
                throw e; // nothing started: the caller reports the failure as before
            }
            // batches have started and cannot be taken back across the port: never drop their ids; PARTIAL + audit error
            auditFailed = true;
            failures.add(AUDIT_FAILED + ": " + e.getClass().getSimpleName());
            outcome = Outcome.PARTIAL;
        }
        return new Decision(impact.targetDefinitionId(), c, ctx.principalId(), reason, List.copyOf(batches), outcome,
                fourEyes, List.copyOf(failures), auditFailed);
    }

    /**
     * Records, in the same audit chain, a choice that failed before a decision could be made for {@code
     * targetDefinitionId} (for example the impact could not be read). {@code detail} is the full server-side detail.
     */
    public void recordFailure(RequestContext ctx, String targetDefinitionId, Choice choice, String reason, String code,
                              String detail) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("targetDefinitionId", targetDefinitionId);
        p.put("choice", (choice == null ? Choice.KEEP : choice).name());
        p.put("reason", reason);
        p.put("outcome", Outcome.FAILED.name());
        p.put("problemCode", code);
        p.put("failures", List.of(String.valueOf(detail)));
        audit.record(ctx, "sec:" + ctx.tenantId(), EVENT, p);
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw ApiProblem.badRequest("REASON_REQUIRED", "a migration choice needs a reason");
        }
    }

    private void record(RequestContext ctx, Impact impact, Choice c, String reason, Outcome outcome, boolean fourEyes,
                        List<OpsPort.Batch> batches, List<String> failures) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("targetDefinitionId", impact.targetDefinitionId());
        p.put("key", impact.key());
        p.put("choice", c.name());
        p.put("reason", reason);
        p.put("outcome", outcome.name());
        p.put("fourEyesRequired", fourEyes);
        p.put("runningOnOlderVersions", impact.runningOnOlderVersions());
        p.put("olderVersions", impact.olderVersions().stream().map(VersionImpact::definitionId).toList());
        p.put("batchIds", batches.stream().map(OpsPort.Batch::id).toList());
        p.put("failures", List.copyOf(failures));
        audit.record(ctx, "sec:" + ctx.tenantId(), EVENT, p);
    }

    private static OpsPort.MigrationPlanRequest plan(String source, String target) {
        return new OpsPort.MigrationPlanRequest(source, target, true, null, null, null);
    }
}
