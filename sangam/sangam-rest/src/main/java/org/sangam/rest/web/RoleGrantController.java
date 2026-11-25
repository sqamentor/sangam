// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.web;

import java.time.Instant;
import java.util.List;

import org.sangam.rest.port.RequestContext;
import org.sangam.rest.port.RoleGrantPort.Assignment;
import org.sangam.rest.port.RoleGrantPort.Role;
import org.sangam.rest.support.RoleGrantService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SD-593: the caller's tenant's role grants as data ({@link RoleGrantService}; {@code rolegrant.admin}). Whether they
 * confer anything is the tenant setting {@code sangam.role-grants.enabled[<tenant>]} (off by default).
 */
@RestController
@RequestMapping(RoleGrantController.BASE)
public class RoleGrantController {

    static final String BASE = "/api/v1/admin/role-grants";

    /** PUT body of a role. */
    public record RoleRequest(String name, List<String> permissions) {
    }

    /** POST body of a new assignment. */
    public record AssignmentRequest(String roleKey, String subjectType, String subjectId, Instant validFrom,
                                    Instant validTo, String reason) {
    }

    /** POST body of a decision: APPROVE, REJECT or REVOKE. */
    public record DecisionRequest(String decision, String reason) {
    }

    private final RoleGrantService service;

    public RoleGrantController(RoleGrantService service) {
        this.service = service;
    }

    @GetMapping("/roles")
    public ResponseEntity<List<Role>> roles(RequestContext ctx) {
        return Lists.ok(service.roles(ctx));
    }

    @PutMapping("/roles/{key}")
    public Role saveRole(RequestContext ctx, @PathVariable String key, @RequestBody(required = false) RoleRequest body) {
        RoleRequest b = body == null ? new RoleRequest(null, null) : body;
        return service.saveRole(ctx, key, b.name(), b.permissions());
    }

    @PostMapping("/roles/{key}/decisions")
    public Role decideRole(RequestContext ctx, @PathVariable String key,
                           @RequestBody(required = false) DecisionRequest body) {
        DecisionRequest b = body == null ? new DecisionRequest(null, null) : body;
        return service.decideRole(ctx, key, b.decision(), b.reason());
    }

    @GetMapping("/assignments")
    public ResponseEntity<List<Assignment>> assignments(RequestContext ctx) {
        return Lists.ok(service.assignments(ctx));
    }

    @PostMapping("/assignments")
    public ResponseEntity<Assignment> assign(RequestContext ctx, @RequestBody(required = false) AssignmentRequest body) {
        AssignmentRequest b = body == null ? new AssignmentRequest(null, null, null, null, null, null) : body;
        Assignment a = service.assign(ctx, b.roleKey(), b.subjectType(), b.subjectId(), b.validFrom(), b.validTo(),
                b.reason());
        return Lists.created(BASE + "/assignments/" + a.id(), a.id(), a);
    }

    @PostMapping("/assignments/{id}/decisions")
    public Assignment decideAssignment(RequestContext ctx, @PathVariable String id,
                                       @RequestBody(required = false) DecisionRequest body) {
        DecisionRequest b = body == null ? new DecisionRequest(null, null) : body;
        return service.decideAssignment(ctx, id, b.decision(), b.reason());
    }
}
