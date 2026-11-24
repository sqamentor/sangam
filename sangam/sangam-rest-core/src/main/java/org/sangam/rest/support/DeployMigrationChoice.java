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

    public record Decision(String targetDefinitionId, Choice choice, String actor, String reason,
                           List<OpsPort.Batch> batches) {
    }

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

    public Decision decide(RequestContext ctx, String targetDefinitionId, Choice choice, String reason) {
        if (reason == null || reason.isBlank()) {
            throw ApiProblem.badRequest("REASON_REQUIRED", "a migration choice needs a reason");
        }
        Choice c = choice == null ? Choice.KEEP : choice;
        Impact impact = impact(ctx, targetDefinitionId);
        List<OpsPort.Batch> batches = new ArrayList<>();
        if (c == Choice.MIGRATE) {
            List<String> invalid = new ArrayList<>();
            for (VersionImpact v : impact.olderVersions()) {
                if (!v.dryRun().valid()) {
                    invalid.add(v.definitionId() + ": " + String.join("; ", v.dryRun().validationErrors()));
                }
            }
            if (!invalid.isEmpty()) {
                throw ApiProblem.unprocessable("MIGRATION_PLAN_INVALID", String.join(" | ", invalid))
                        .with("validationErrors", invalid);
            }
            for (VersionImpact v : impact.olderVersions()) {
                batches.add(ops.executeMigration(ctx, new OpsPort.MigrationExecuteRequest(
                        plan(v.definitionId(), impact.targetDefinitionId()), null, null, false, false, reason)));
            }
        }
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("targetDefinitionId", impact.targetDefinitionId());
        p.put("key", impact.key());
        p.put("choice", c.name());
        p.put("reason", reason);
        p.put("runningOnOlderVersions", impact.runningOnOlderVersions());
        p.put("olderVersions", impact.olderVersions().stream().map(VersionImpact::definitionId).toList());
        p.put("batchIds", batches.stream().map(OpsPort.Batch::id).toList());
        audit.record(ctx, "sec:" + ctx.tenantId(), EVENT, p);
        return new Decision(impact.targetDefinitionId(), c, ctx.principalId(), reason, List.copyOf(batches));
    }

    private static OpsPort.MigrationPlanRequest plan(String source, String target) {
        return new OpsPort.MigrationPlanRequest(source, target, true, null, null, null);
    }
}
