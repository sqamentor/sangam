// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.web;

import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.KekRewrapPort;
import org.sangam.rest.port.KekRewrapPort.Retirement;
import org.sangam.rest.port.KekRewrapPort.Rewrap;
import org.sangam.rest.port.PermissionPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.support.Permissions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SD-600: re-wrap every tenant data key under the active key-encryption key ({@code routes/kek_rewraps.py}). Every
 * route needs the platform-only {@link Permissions#KEK_ADMIN}. A request is PENDING until a second platform
 * administrator approves it (the requester never decides); approval runs it. A failed run is resumed. Without the
 * tenant-key encryptor: 501.
 */
@RestController
@RequestMapping(KekRewrapController.BASE)
public class KekRewrapController {

    static final String BASE = "/api/v1/admin/kek-rewraps";
    /** A KEK id or request id in a path: no / or :, at most 64 characters (decision 393). */
    static final java.util.regex.Pattern ID = java.util.regex.Pattern.compile("[A-Za-z0-9._-]{1,64}");

    /** POST body of a request. */
    public record RewrapRequest(String reason) {
    }

    /** POST body of a decision: APPROVE or REJECT. */
    public record DecisionRequest(String decision, String reason) {
    }

    private final ObjectProvider<KekRewrapPort> port;
    private final PermissionPort permissions;

    public KekRewrapController(ObjectProvider<KekRewrapPort> port, PermissionPort permissions) {
        this.port = port;
        this.permissions = permissions;
    }

    @PostMapping
    public ResponseEntity<Rewrap> request(RequestContext ctx, @RequestBody(required = false) RewrapRequest body) {
        permissions.require(ctx, Permissions.KEK_ADMIN);
        Rewrap r = port().request(ctx, body == null ? null : body.reason());
        return Lists.created(BASE + "/" + r.id(), r.id(), r);
    }

    @GetMapping("/{id}")
    public Rewrap get(RequestContext ctx, @PathVariable String id) {
        permissions.require(ctx, Permissions.KEK_ADMIN);
        return port().find(ctx, id(id, "id")).orElseThrow(() -> ApiProblem.notFound("KEK re-wrap request", id));
    }

    @PostMapping("/{id}/decisions")
    public Rewrap decide(RequestContext ctx, @PathVariable String id, @RequestBody(required = false) DecisionRequest body) {
        permissions.require(ctx, Permissions.KEK_ADMIN);
        String d = body == null || body.decision() == null ? "" : body.decision().trim();
        if (!d.equals("APPROVE") && !d.equals("REJECT")) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", "decision is APPROVE or REJECT").with("field", "decision");
        }
        return port().decide(ctx, id(id, "id"), d.equals("APPROVE"), body.reason());
    }

    @PostMapping("/{id}/resume")
    public Rewrap resume(RequestContext ctx, @PathVariable String id) {
        permissions.require(ctx, Permissions.KEK_ADMIN);
        return port().resume(ctx, id(id, "id"));
    }

    @GetMapping("/retirement/{kekId}")
    public Retirement retirement(RequestContext ctx, @PathVariable String kekId) {
        permissions.require(ctx, Permissions.KEK_ADMIN);
        return port().retirement(ctx, id(kekId, "kekId"));
    }

    private static String id(String value, String field) {
        if (value == null || !ID.matcher(value).matches()) {
            throw ApiProblem.badRequest("VALIDATION_FAILED", field + " is 1..64 of [A-Za-z0-9._-]").with("field", field);
        }
        return value;
    }

    private KekRewrapPort port() {
        KekRewrapPort p = port.getIfAvailable();
        if (p == null) {
            throw ApiProblem.notInstalled("key-encryption-key re-wrap (SD-600)", "the tenant-key field encryptor");
        }
        return p;
    }
}
