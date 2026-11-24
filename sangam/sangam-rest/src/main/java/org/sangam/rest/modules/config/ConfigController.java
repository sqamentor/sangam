// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.modules.config;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.sangam.config.admin.ConfigAdminService;
import org.sangam.config.api.ConfigConnector;
import org.sangam.config.catalogue.DocumentType;
import org.sangam.config.catalogue.DocumentTypeCatalogue;
import org.sangam.config.common.Finding;
import org.sangam.config.master.ClassificationRegistry;
import org.sangam.config.master.MasterCode;
import org.sangam.config.master.MasterStore;
import org.sangam.config.master.SeedLoader;
import org.sangam.config.profile.ProfileDocument;
import org.sangam.config.profile.ProfileLoader;
import org.sangam.config.profile.ProfileRepository;
import org.sangam.config.profile.ProfileResolver;
import org.sangam.config.profile.ProfileValidator;
import org.sangam.config.profile.ResolvedProfile;
import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.web.Lists;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/v1/config} (sangam-config {@code api/ConfigPorts}): layered configuration profiles with maker-checker
 * lifecycle, master codes and classification schemes, the document-type catalogue and crosswalks (ADR-D-20).
 *
 * <p>Reads are open to {@code config.read} for any scope (configuration is jurisdiction data, not personal data). Writes
 * are limited to the caller's own scope: a profile id equal to the tenant or below it ({@code <tenant>.x},
 * {@code <tenant>/office}); platform administrators ({@code sangam-admin}, which only a platform-issuer identity holds,
 * SL-70) may write any profile. A tenant token's {@code sangam-admin} is the tenant administrator: own scope only.
 */
@RestController
@RequestMapping("/api/v1/config")
public class ConfigController {

    private final ProfileResolver resolver;
    private final ConfigAdminService admin;
    private final ProfileRepository repository;
    private final MasterStore master;
    private final ClassificationRegistry classification;
    private final ProfileValidator validator;
    private final ConfigConnector connector;
    private final PermissionPort permissions;
    private final org.sangam.rest.support.BusinessDates dates;

    public ConfigController(ProfileResolver resolver, ConfigAdminService admin, ProfileRepository repository,
                            MasterStore master, ClassificationRegistry classification, ProfileValidator validator,
                            ConfigConnector connector, PermissionPort permissions,
                            org.springframework.beans.factory.ObjectProvider<org.sangam.core.time.BusinessClock> businessClock) {
        this.dates = new org.sangam.rest.support.BusinessDates(businessClock::getIfAvailable);
        this.resolver = resolver;
        this.admin = admin;
        this.repository = repository;
        this.master = master;
        this.classification = classification;
        this.validator = validator;
        this.connector = connector;
        this.permissions = permissions;
    }

    /** One stored version of a profile document. */
    public record ProfileVersion(String id, String version, String layer, String status, String hash,
                                 LocalDate effectiveFrom, LocalDate effectiveTo, String source) {
    }

    public record ProfileVersionDocument(ProfileVersion version, Map<String, Object> document) {
    }

    public record FindingsResult(boolean valid, List<Finding> findings) {
        static FindingsResult of(List<Finding> f) {
            return new FindingsResult(!Finding.anyError(f), f);
        }
    }

    public record ApproveRequest(String presentedHash) {
    }

    public record RejectRequest(String reason) {
    }

    public record ActivateRequest(List<String> scopesToCheck) {
    }

    public record ValidateRequest(String scope, String office, LocalDate asOf) {
    }

    public record SeedResult(int count) {
    }

    public record ClassificationRequest(String scope, String office, String scheme, String code, LocalDate asOf) {
    }

    public record DocumentCheckRequest(String scope, String office, Map<String, Object> document, LocalDate asOf) {
    }

    public record CrosswalkRequest(String scope, String office, String code, String amount, LocalDate asOf) {
    }

    // ---------------------------------------------------------------- profiles

    @GetMapping("/profiles")
    public ResolvedProfile resolve(RequestContext ctx, @RequestParam(required = false) String scope,
            @RequestParam(required = false) String office,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        permissions.require(ctx, ConfigPermissions.READ);
        String s = scope(ctx, scope);
        return resolver.resolve(s, blank(office), dates.orToday(asOf, s));
    }

    @GetMapping("/profiles/versions")
    public ResponseEntity<List<ProfileVersion>> versions(RequestContext ctx, @RequestParam String id) {
        permissions.require(ctx, ConfigPermissions.READ);
        return Lists.ok(repository.versions(id).stream().map(ConfigController::view).toList());
    }

    @GetMapping("/profiles/version")
    public ProfileVersionDocument version(RequestContext ctx, @RequestParam String id, @RequestParam String version) {
        permissions.require(ctx, ConfigPermissions.READ);
        ProfileRepository.Stored s = repository.get(id, version)
                .orElseThrow(() -> ApiProblem.notFound("profile version", id + "@" + version));
        return new ProfileVersionDocument(view(s), s.document().toTree());
    }

    /** Saves a draft; the body is the profile document as YAML or JSON (its id and version must match the query). UI-DEMO-1: a profile id may carry '/' (ProfileValidator ID), refused encoded in a path segment, so id and version are query parameters on every profile-version route.. */
    @PutMapping(value = "/profiles/version",
            consumes = {"application/yaml", "application/x-yaml", "text/yaml", MediaType.TEXT_PLAIN_VALUE,
                    MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<FindingsResult> saveDraft(RequestContext ctx, @RequestParam String id,
                                                    @RequestParam String version, @RequestBody String body) {
        permissions.require(ctx, ConfigPermissions.WRITE);
        requireOwned(ctx, id);
        ProfileDocument doc;
        try {
            doc = ProfileLoader.parse(body);
        } catch (RuntimeException e) {
            throw ApiProblem.badRequest("PROFILE_UNPARSEABLE", e.getMessage());
        }
        if (!id.equals(doc.id()) || !version.equals(doc.version())) {
            throw ApiProblem.badRequest("ID_MISMATCH", "the document is " + doc.id() + "@" + doc.version()
                    + ", the request is " + id + "@" + version);
        }
        return Lists.okRef(id + "@" + version, FindingsResult.of(admin.saveDraft(doc, ctx.principalId())));
    }

    @PostMapping("/profiles/version/submit")
    public ResponseEntity<Void> submit(RequestContext ctx, @RequestParam String id, @RequestParam String version) {
        permissions.require(ctx, ConfigPermissions.WRITE);
        requireOwned(ctx, id);
        admin.submit(id, version, ctx.principalId());
        return ResponseEntity.noContent().header(Lists.RESOURCE_REF, id + "@" + version).build();
    }

    @PostMapping("/profiles/version/approve")
    public ResponseEntity<Void> approve(RequestContext ctx, @RequestParam String id, @RequestParam String version,
                                        @RequestBody ApproveRequest body) {
        permissions.require(ctx, ConfigPermissions.ADMIN);
        requireOwned(ctx, id);
        if (body == null || body.presentedHash() == null || body.presentedHash().isBlank()) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", "presentedHash (the hash the checker reviewed) is required");
        }
        admin.approve(id, version, ctx.principalId(), body.presentedHash());
        return ResponseEntity.noContent().header(Lists.RESOURCE_REF, id + "@" + version).build();
    }

    @PostMapping("/profiles/version/reject")
    public ResponseEntity<Void> reject(RequestContext ctx, @RequestParam String id, @RequestParam String version,
                                       @RequestBody RejectRequest body) {
        permissions.require(ctx, ConfigPermissions.ADMIN);
        requireOwned(ctx, id);
        if (body == null || body.reason() == null || body.reason().isBlank()) {
            throw ApiProblem.badRequest("REASON_REQUIRED", "a rejection needs a reason");
        }
        admin.reject(id, version, ctx.principalId(), body.reason());
        return ResponseEntity.noContent().header(Lists.RESOURCE_REF, id + "@" + version).build();
    }

    @PostMapping("/profiles/version/activate")
    public ResponseEntity<FindingsResult> activate(RequestContext ctx, @RequestParam String id,
            @RequestParam String version, @RequestBody(required = false) ActivateRequest body) {
        permissions.require(ctx, ConfigPermissions.ADMIN);
        requireOwned(ctx, id);
        List<String> scopes = body == null || body.scopesToCheck() == null ? List.of() : body.scopesToCheck();
        return Lists.okRef(id + "@" + version, FindingsResult.of(admin.activate(id, version, ctx.principalId(), scopes)));
    }

    /** Slice 2: activate provisionally; reverts automatically unless a second person confirms before confirmBy. */
    @PostMapping("/profiles/version/activate-provisional")
    public ResponseEntity<FindingsResult> activateProvisional(RequestContext ctx, @RequestParam String id,
            @RequestParam String version,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) java.time.OffsetDateTime confirmBy,
            @RequestBody(required = false) ActivateRequest body) {
        permissions.require(ctx, ConfigPermissions.ADMIN);
        requireOwned(ctx, id);
        List<String> scopes = body == null || body.scopesToCheck() == null ? List.of() : body.scopesToCheck();
        return Lists.okRef(id + "@" + version, FindingsResult.of(admin.activateProvisional(id, version,
                ctx.principalId(), scopes, confirmBy.toInstant())));
    }

    @PostMapping("/profiles/version/confirm-provisional")
    public ResponseEntity<Void> confirmProvisional(RequestContext ctx, @RequestParam String id,
                                                   @RequestParam String version) {
        permissions.require(ctx, ConfigPermissions.ADMIN);
        requireOwned(ctx, id);
        admin.confirmProvisional(id, version, ctx.principalId());
        return ResponseEntity.noContent().header(Lists.RESOURCE_REF, id + "@" + version).build();
    }

    @GetMapping("/profiles/provisional")
    public ResponseEntity<List<ConfigAdminService.Provisional>> provisional(RequestContext ctx) {
        permissions.require(ctx, ConfigPermissions.READ);
        return Lists.ok(admin.pendingProvisional().stream().filter(p -> owned(ctx, p.profileId())).toList());
    }

    /**
     * Runs the revert sweep now (the server also runs it on a timer, over every tenant). D1: a tenant caller sweeps
     * only its own tenant's profiles and sees only those records; only the platform administrator (SL-70) sweeps
     * across tenants.
     */
    @PostMapping("/profiles/provisional/sweep")
    public ResponseEntity<List<ConfigAdminService.ChangeRecord>> sweepProvisional(RequestContext ctx) {
        permissions.require(ctx, ConfigPermissions.ADMIN);
        return Lists.ok(admin.revertExpiredProvisional(id -> owned(ctx, id)));
    }

    @GetMapping("/profiles/history")
    public ResponseEntity<List<ConfigAdminService.ChangeRecord>> history(RequestContext ctx, @RequestParam String id) {
        permissions.require(ctx, ConfigPermissions.READ);
        return Lists.ok(admin.history(id));
    }

    @PostMapping("/validate")
    public FindingsResult validate(RequestContext ctx, @RequestBody ValidateRequest body) {
        permissions.require(ctx, ConfigPermissions.READ);
        String scope = scope(ctx, body == null ? null : body.scope());
        LocalDate asOf = dates.orToday(body == null ? null : body.asOf(), scope);
        return FindingsResult.of(validator.validate(resolver, scope, body == null ? null : blank(body.office()), asOf));
    }

    // ---------------------------------------------------------------- master data and classification

    @GetMapping("/master/by-scheme/by-segment")
    public ResponseEntity<List<MasterCode>> codes(RequestContext ctx, @RequestParam("scheme") String scheme,
            @RequestParam("segment") String segment, @RequestParam(required = false) String scope,
            @RequestParam(required = false) String parent,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        permissions.require(ctx, ConfigPermissions.READ);
        String s = scope(ctx, scope);
        LocalDate d = dates.orToday(asOf, s);
        List<MasterCode> all = parent == null ? master.list(s, scheme, segment)
                : master.find(s, scheme, segment, parent, null);
        return Lists.ok(all.stream().filter(c -> c.validOn(d)).toList());
    }

    /** Loads master codes from a CSV or YAML body ({@code ?format=csv|yaml}); idempotent (upsert by key). */
    @PostMapping(value = "/master/seed",
            consumes = {"text/csv", "application/yaml", "application/x-yaml", "text/yaml", MediaType.TEXT_PLAIN_VALUE})
    public ResponseEntity<SeedResult> seed(RequestContext ctx, @RequestParam(required = false) String scope,
            @RequestParam(required = false, defaultValue = "csv") String format, @RequestBody String body) {
        permissions.require(ctx, ConfigPermissions.WRITE);
        String s = scope(ctx, scope);
        requireOwned(ctx, s);
        List<MasterCode> codes = switch (format.toLowerCase(java.util.Locale.ROOT)) {
            case "csv" -> SeedLoader.csv(s, body);
            case "yaml", "yml" -> SeedLoader.yaml(s, body);
            default -> throw ApiProblem.badRequest("VALIDATION_FAILED", "format must be csv or yaml");
        };
        return Lists.okRef(s, new SeedResult(SeedLoader.load(master, codes)));
    }

    @PostMapping("/master/correction-slips")
    public ResponseEntity<FindingsResult> correctionSlip(RequestContext ctx,
                                                         @RequestBody ClassificationRegistry.CorrectionSlip slip) {
        permissions.require(ctx, ConfigPermissions.WRITE);
        if (slip == null || slip.scope() == null || slip.scheme() == null) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", "scope and scheme are required");
        }
        requireOwned(ctx, slip.scope());
        return Lists.okRef(slip.id(), FindingsResult.of(classification.apply(slip)));
    }

    @PostMapping("/classification/validate")
    public Map<String, Object> validateClassification(RequestContext ctx, @RequestBody ClassificationRequest body) {
        permissions.require(ctx, ConfigPermissions.READ);
        if (body == null || body.scheme() == null || body.code() == null) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", "scheme and code are required");
        }
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("scheme", body.scheme());
        in.put("code", body.code());
        put(in, "office", body.office());
        put(in, "asOf", body.asOf());
        return ModuleConnectors.read(connector, ctx, scope(ctx, body.scope()), "classification.validate", in);
    }

    // ---------------------------------------------------------------- document types and crosswalks

    @GetMapping("/document-types")
    public ResponseEntity<List<Map<String, Object>>> documentTypes(RequestContext ctx,
            @RequestParam(required = false) String scope, @RequestParam(required = false) String family,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        permissions.require(ctx, ConfigPermissions.READ);
        String s = scope(ctx, scope);
        DocumentTypeCatalogue cat = DocumentTypeCatalogue.of(resolver.resolve(s, dates.orToday(asOf, s)));
        List<DocumentType> types = family == null ? cat.all() : cat.family(family);
        List<Map<String, Object>> out = new ArrayList<>();
        for (DocumentType t : types) {
            Map<String, Object> m = new LinkedHashMap<>(t.raw());
            m.putIfAbsent("id", t.id());
            out.add(m);
        }
        return Lists.ok(out);
    }

    @PostMapping("/document-types/by-id/check")
    public Map<String, Object> checkDocument(RequestContext ctx, @RequestParam("id") String id,
                                             @RequestBody DocumentCheckRequest body) {
        permissions.require(ctx, ConfigPermissions.READ);
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("typeId", id);
        in.put("document", body == null || body.document() == null ? Map.of() : body.document());
        put(in, "office", body == null ? null : body.office());
        put(in, "asOf", body == null ? null : body.asOf());
        return ModuleConnectors.read(connector, ctx, scope(ctx, body == null ? null : body.scope()),
                "documentType.check", in);
    }

    @PostMapping("/crosswalks/by-id/map")
    public Map<String, Object> mapCrosswalk(RequestContext ctx, @RequestParam("id") String id,
                                            @RequestBody CrosswalkRequest body) {
        permissions.require(ctx, ConfigPermissions.READ);
        if (body == null || body.code() == null) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", "code is required");
        }
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("crosswalk", id);
        in.put("code", body.code());
        put(in, "amount", body.amount());
        put(in, "office", body.office());
        put(in, "asOf", body.asOf());
        return ModuleConnectors.read(connector, ctx, scope(ctx, body.scope()), "crosswalk.map", in);
    }

    // ---------------------------------------------------------------- helpers

    private static ProfileVersion view(ProfileRepository.Stored s) {
        ProfileDocument d = s.document();
        return new ProfileVersion(d.id(), d.version(), d.layer(), s.status().name(), s.hash(), d.effectiveFrom(),
                d.effectiveTo(), d.source());
    }

    /** The scope defaults to the caller's tenant (a tenant id is a scope id, e.g. {@code RJ.PWD}). */
    private static String scope(RequestContext ctx, String scope) {
        return scope == null || scope.isBlank() ? ctx.tenantId() : scope.trim();
    }

    /** Writes only within the caller's own scope, unless platform administrator. */
    private static boolean owned(RequestContext ctx, String profileOrScopeId) {
        try {
            requireOwned(ctx, profileOrScopeId);
            return true;
        } catch (ApiProblem e) {
            return false;
        }
    }

    private static void requireOwned(RequestContext ctx, String profileOrScopeId) {
        if (ctx.inGroup(org.sangam.rest.support.Permissions.GROUP_ADMIN)) { // platform administrator only (SL-70)
            return;
        }
        String t = ctx.tenantId();
        if (profileOrScopeId == null || !(profileOrScopeId.equals(t) || profileOrScopeId.startsWith(t + ".")
                || profileOrScopeId.startsWith(t + "/"))) {
            throw ApiProblem.forbidden("SCOPE_NOT_OWNED", "profile " + profileOrScopeId
                    + " is outside the scope of tenant " + t);
        }
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static void put(Map<String, Object> m, String k, Object v) {
        if (v != null) {
            m.put(k, v.toString());
        }
    }
}
