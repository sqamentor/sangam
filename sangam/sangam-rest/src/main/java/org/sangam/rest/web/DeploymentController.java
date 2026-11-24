// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.web;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.DeploymentPort;
import org.sangam.rest.port.PackagePort;
import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.support.DeployMigrationChoice;
import org.sangam.rest.support.Permissions;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Raw deployments and governed executable packages (R43 / X.2.4, FLOWABLE-INTO-OPERATON FC-41 app bundles). */
@RestController
@RequestMapping("/api/v1")
public class DeploymentController {

    private final DeploymentPort deployments;
    private final PackagePort packages;
    private final PermissionPort permissions;

    private final org.springframework.beans.factory.ObjectProvider<org.sangam.rest.port.ProcessPort> processes;
    private final org.springframework.beans.factory.ObjectProvider<org.sangam.rest.port.OpsPort> ops;
    private final org.springframework.beans.factory.ObjectProvider<org.sangam.rest.port.AuditPort> audit;

    public DeploymentController(DeploymentPort deployments, PackagePort packages, PermissionPort permissions,
                                org.springframework.beans.factory.ObjectProvider<org.sangam.rest.port.ProcessPort> processes,
                                org.springframework.beans.factory.ObjectProvider<org.sangam.rest.port.OpsPort> ops,
                                org.springframework.beans.factory.ObjectProvider<org.sangam.rest.port.AuditPort> audit) {
        this.deployments = deployments;
        this.packages = packages;
        this.permissions = permissions;
        this.processes = processes;
        this.ops = ops;
        this.audit = audit;
    }

    /** Response header: what the deploy-time migration choice did ({@link DeployMigrationChoice.Outcome}). */
    public static final String MIGRATION_OUTCOME = "X-Sangam-Migration-Outcome";
    /** Response header: the migration batch ids started, comma-separated. */
    public static final String MIGRATION_BATCHES = "X-Sangam-Migration-Batches";
    /** Response header: why a migration did not (fully) start; the deployment itself succeeded. */
    public static final String MIGRATION_PROBLEM = "X-Sangam-Migration-Problem";

    /**
     * SD-581: applies a deploy-time migration choice to every process definition the deployment created. MIGRATE needs
     * the batch permission (the batches follow the existing four-eyes policy); KEEP is recorded only. The deployment is
     * live by now, so a migration that fails or only partly starts never turns the answer into a 4xx: the outcome is
     * reported in the response headers (D2 of the independent review).
     */
    private org.springframework.http.HttpHeaders applyMigrationChoice(RequestContext ctx, DeploymentPort.Deployment d,
                                                                      String choice, String reason) {
        DeployMigrationChoice.Choice c = DeployMigrationChoice.choice(choice);
        org.springframework.http.HttpHeaders h = new org.springframework.http.HttpHeaders();
        org.sangam.rest.port.ProcessPort p = processes.getIfAvailable();
        org.sangam.rest.port.OpsPort o = ops.getIfAvailable();
        org.sangam.rest.port.AuditPort a = audit.getIfAvailable();
        if (p == null || o == null || a == null) {
            h.set(MIGRATION_OUTCOME, DeployMigrationChoice.Outcome.FAILED.name());
            h.set(MIGRATION_PROBLEM, "NOT_AVAILABLE: process, ops and audit ports are required");
            return h;
        }
        DeployMigrationChoice glue = new DeployMigrationChoice(p, o, a);
        java.util.List<String> batches = new java.util.ArrayList<>();
        java.util.List<String> problems = new java.util.ArrayList<>();
        java.util.Set<DeployMigrationChoice.Outcome> outcomes = java.util.EnumSet.noneOf(DeployMigrationChoice.Outcome.class);
        for (DeploymentPort.DeployedDefinition def : d.definitions()) {
            if (!"bpmn".equals(def.kind())) {
                continue;
            }
            try {
                DeployMigrationChoice.Decision r = glue.decide(ctx, def.id(), c, reason);
                outcomes.add(r.outcome());
                r.batches().forEach(b -> batches.add(b.id()));
                problems.addAll(r.failures());
            } catch (ApiProblem e) {
                outcomes.add(DeployMigrationChoice.Outcome.FAILED);
                problems.add(def.id() + ": " + e.code() + ": " + e.detail());
            }
        }
        DeployMigrationChoice.Outcome overall = c == DeployMigrationChoice.Choice.KEEP && problems.isEmpty()
                ? DeployMigrationChoice.Outcome.KEPT
                : problems.isEmpty() ? DeployMigrationChoice.Outcome.STARTED
                : batches.isEmpty() ? DeployMigrationChoice.Outcome.FAILED : DeployMigrationChoice.Outcome.PARTIAL;
        h.set(MIGRATION_OUTCOME, overall.name());
        if (!batches.isEmpty()) {
            h.set(MIGRATION_BATCHES, String.join(",", batches));
        }
        if (!problems.isEmpty()) {
            // header values: one line, printable ASCII
            h.set(MIGRATION_PROBLEM, String.join(" | ", problems).replaceAll("[^ -~]", "?"));
        }
        return h;
    }

    @PostMapping(value = "/deployments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DeploymentPort.Deployment> deploy(RequestContext ctx,
            @RequestParam(required = false) String name, @RequestParam(required = false) String source,
            @RequestParam(required = false, defaultValue = "false") boolean duplicateFiltering,
            @RequestParam(required = false) String migrationChoice,
            @RequestParam(required = false) String migrationReason,
            @RequestPart("files") List<MultipartFile> files) throws IOException {
        permissions.require(ctx, Permissions.DEPLOYMENT_WRITE);
        if (files == null || files.isEmpty()) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", "at least one file is required");
        }
        if (migrationChoice != null && !migrationChoice.isBlank()) {
            // 400 / 403 before deploying, so a refused choice deploys nothing
            if (org.sangam.rest.support.DeployMigrationChoice.choice(migrationChoice)
                    == org.sangam.rest.support.DeployMigrationChoice.Choice.MIGRATE) {
                permissions.require(ctx, Permissions.BATCH_ADMIN);
            }
            ProcessController.requireReason(migrationReason);
        }
        Map<String, byte[]> resources = new LinkedHashMap<>();
        for (MultipartFile f : files) {
            String n = f.getOriginalFilename() != null ? f.getOriginalFilename() : f.getName();
            resources.put(n, f.getBytes());
        }
        DeploymentPort.Deployment d = deployments.deploy(ctx, new DeploymentPort.DeployRequest(
                name != null ? name : "deployment", source != null ? source : "sangam-rest", duplicateFiltering, resources));
        ResponseEntity<DeploymentPort.Deployment> created = Lists.created("/api/v1/deployments/" + d.id(), d.id(), d);
        if (migrationChoice == null || migrationChoice.isBlank()) {
            return created;
        }
        org.springframework.http.HttpHeaders h = new org.springframework.http.HttpHeaders();
        h.putAll(created.getHeaders());
        h.putAll(applyMigrationChoice(ctx, d, migrationChoice, migrationReason));
        return ResponseEntity.status(created.getStatusCode()).headers(h).body(d);
    }

    @GetMapping("/deployments")
    public ResponseEntity<List<DeploymentPort.Deployment>> list(RequestContext ctx,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        permissions.require(ctx, Permissions.DEPLOYMENT_READ);
        return Lists.ok(deployments.list(ctx, name, Lists.page(page, size)));
    }

    @GetMapping("/deployments/{id}")
    public DeploymentPort.Deployment get(RequestContext ctx, @PathVariable String id) {
        permissions.require(ctx, Permissions.DEPLOYMENT_READ);
        return deployments.get(ctx, id);
    }

    /** UI-DEMO-1: resource names are paths ("packs/x/y.bpmn"), so the name is a query parameter. */
    @GetMapping("/deployments/{id}/resource")
    public ResponseEntity<byte[]> resource(RequestContext ctx, @PathVariable String id,
                                           @RequestParam("name") String resourceName) {
        permissions.require(ctx, Permissions.DEPLOYMENT_READ);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header("Content-Disposition", ContentDisposition.attachment().filename(resourceName).build().toString())
                .body(deployments.resource(ctx, id, resourceName));
    }

    @DeleteMapping("/deployments/{id}")
    public ResponseEntity<Void> delete(RequestContext ctx, @PathVariable String id,
            @RequestParam(required = false, defaultValue = "false") boolean cascade,
            @RequestParam(required = false) String reason) {
        permissions.require(ctx, Permissions.DEPLOYMENT_WRITE);
        ProcessController.requireReason(reason);
        deployments.delete(ctx, id, cascade, reason);
        return ResponseEntity.noContent().header(Lists.RESOURCE_REF, id).build();
    }

    @PostMapping("/packages")
    public ResponseEntity<PackagePort.Package> createPackage(RequestContext ctx,
                                                             @RequestBody PackagePort.CreatePackageRequest body) {
        permissions.require(ctx, Permissions.PACKAGE_AUTHOR);
        PackagePort.Package p = packages.create(ctx, body);
        return ResponseEntity.created(java.net.URI.create("/api/v1/packages/" + p.id()))
                .header(Lists.RESOURCE_REF, p.id()).eTag("\"" + p.revision() + "\"").body(p);
    }

    @GetMapping("/packages")
    public ResponseEntity<List<PackagePort.Package>> packages(RequestContext ctx,
            @RequestParam(required = false) String key, @RequestParam(required = false) String state,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        permissions.require(ctx, Permissions.PACKAGE_READ);
        return Lists.ok(packages.list(ctx, key, state, Lists.page(page, size)));
    }

    @GetMapping("/packages/{id}")
    public ResponseEntity<PackagePort.Package> getPackage(RequestContext ctx, @PathVariable String id) {
        permissions.require(ctx, Permissions.PACKAGE_READ);
        PackagePort.Package p = packages.get(ctx, id);
        return Lists.withRevision(p.revision(), p);
    }

    @PutMapping("/packages/{id}")
    public ResponseEntity<PackagePort.Package> updatePackage(RequestContext ctx, @PathVariable String id,
            @RequestHeader(value = "If-Match", required = false) String ifMatch,
            @RequestBody PackagePort.UpdatePackageRequest body) {
        permissions.require(ctx, Permissions.PACKAGE_AUTHOR);
        PackagePort.Package p = packages.update(ctx, id, Lists.ifMatchRevision(ifMatch), body);
        return ResponseEntity.ok().header(Lists.RESOURCE_REF, id).eTag("\"" + p.revision() + "\"").body(p);
    }

    @PostMapping("/packages/{id}/transitions")
    public ResponseEntity<PackagePort.Package> transition(RequestContext ctx, @PathVariable String id,
                                                          @RequestBody PackagePort.TransitionRequest body) {
        permissions.require(ctx, Permissions.PACKAGE_READ);
        if (body.action() == null || body.action().isBlank()) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", "action is required");
        }
        // The adapter checks the permission per transition (author / reviewer / approver / deployer / operator).
        return Lists.okRef(id, packages.transition(ctx, id, body));
    }

    @GetMapping("/packages/{id}/diff")
    public ResponseEntity<List<PackagePort.DiffEntry>> diff(RequestContext ctx, @PathVariable String id) {
        permissions.require(ctx, Permissions.PACKAGE_READ);
        return Lists.ok(packages.diff(ctx, id));
    }
}
