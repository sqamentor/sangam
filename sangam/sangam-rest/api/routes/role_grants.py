# SPDX-License-Identifier: Apache-2.0
# SD-593 (owner 2026-11-25): tenant role grants as data (sangam-rest RoleGrantController / RoleGrantService; tables
# GRANT_ROLE, GRANT_ASSIGNMENT). The tenant is always the caller's. Executed inside gen_openapi.py.

RG = ["SD-593", "VI.4"]
RG_W = RG + ["R41"]
RG_NOTE = ("SD-593: the caller's tenant's role grants. A role is a set of catalogue permissions (those a tenant persona "
           "group carries; never a platform-only permission); an assignment gives a role to a PRINCIPAL or a GROUP "
           "(token group or Sangam group membership) for [validFrom, validTo). They add permissions (a union with the "
           "token's groups) only while the tenant setting sangam.role-grants.enabled[<tenant>] is true (off by default); "
           "authentication, tenant and seats are unchanged. A role or assignment carrying a high-risk permission "
           "(package.deploy, deployment.write, rolegrant.admin, batch.admin, policy.admin, tenant.admin) is PENDING "
           "until a second person approves it. Every change is audited on sec:<tenant>. ")

schema("RoleGrantRole", "SD-593: one role of the caller's tenant.",
       "key name permissions:list:s state requestedBy decidedBy version:int updatedAt:dt",
       required=("key", "name", "permissions", "state", "requestedBy", "version"),
       enums={"state": ["PENDING", "ACTIVE", "REJECTED", "REVOKED"]},
       descs={"state": "Only ACTIVE confers anything", "decidedBy": "Approver, rejecter or revoker; null otherwise"})
schema("RoleGrantRoleRequest", "SD-593: create or replace a role (a replaced role is decided anew).",
       "name permissions:list:s", required=("permissions",),
       descs={"name": "Optional display name, at most 255 characters; defaults to the key",
              "permissions": "One or more catalogue permissions; 422 ROLE_GRANT_INVALID names any other"})
schema("RoleGrantAssignment", "SD-593: one effective-dated assignment of a role.",
       "id roleKey subjectType subjectId validFrom:dt validTo:dt state requestedBy decidedBy reason updatedAt:dt",
       required=("id", "roleKey", "subjectType", "subjectId", "validFrom", "state", "requestedBy"),
       enums={"subjectType": ["PRINCIPAL", "GROUP"], "state": ["PENDING", "ACTIVE", "REJECTED", "REVOKED"]},
       descs={"validTo": "Exclusive end; null for open-ended"})
schema("RoleGrantAssignmentRequest", "SD-593: a new assignment.",
       "roleKey subjectType subjectId validFrom:dt validTo:dt reason",
       required=("roleKey", "subjectType", "subjectId", "validFrom"),
       enums={"subjectType": ["PRINCIPAL", "GROUP"]},
       descs={"roleKey": "An ACTIVE or PENDING role of the tenant", "validTo": "Optional; after validFrom"})
schema("RoleGrantDecision", "SD-593: a decision on a role or an assignment.", "decision reason",
       required=("decision",), enums={"decision": ["APPROVE", "REJECT", "REVOKE"]},
       descs={"decision": "APPROVE and REJECT only on PENDING, by a person other than the requester (and, for an "
                          "assignment to a principal, other than that principal; 422 SEGREGATION_OF_DUTIES); REVOKE "
                          "on PENDING or ACTIVE, at once"})

RG_KEY = pp("key", "Role key, 1..64 of [A-Za-z0-9._-]")

op("get", "/admin/role-grants/roles", "listRoleGrantRoles", "Admin", "Roles of my tenant", RG_NOTE + "Ordered by key.",
   RG, list_=True, resp=(200, "array:RoleGrantRole"), perm="rolegrant.admin", errors=GET_E[:2])
op("put", "/admin/role-grants/roles/{key}", "saveRoleGrantRole", "Admin", "Create or replace a role",
   RG_NOTE + "ACTIVE at once unless it carries a high-risk permission (then PENDING). 400 VALIDATION_FAILED; 422 "
   "ROLE_GRANT_INVALID.", RG_W, params=[RG_KEY], body="RoleGrantRoleRequest", resp=(200, "RoleGrantRole"),
   cmd="role-grant.role.save", perm="rolegrant.admin", errors=("BadRequest", "Unauthorized", "Forbidden"))
op("post", "/admin/role-grants/roles/{key}/decisions", "decideRoleGrantRole", "Admin", "Approve, reject or revoke a role",
   RG_NOTE + "404 NOT_FOUND; 409 INVALID_TRANSITION; 422 SEGREGATION_OF_DUTIES.", RG_W, params=[RG_KEY],
   body="RoleGrantDecision", resp=(200, "RoleGrantRole"), cmd="role-grant.role.decide", perm="rolegrant.admin")
op("get", "/admin/role-grants/assignments", "listRoleGrantAssignments", "Admin", "Role assignments of my tenant",
   RG_NOTE + "Ordered by role, subject and id.", RG, list_=True, resp=(200, "array:RoleGrantAssignment"),
   perm="rolegrant.admin", errors=GET_E[:2])
op("post", "/admin/role-grants/assignments", "createRoleGrantAssignment", "Admin", "Assign a role",
   RG_NOTE + "ACTIVE at once unless the role carries a high-risk permission (then PENDING). 400 VALIDATION_FAILED; 422 "
   "ROLE_GRANT_INVALID (unknown or closed role, validTo not after validFrom).", RG_W,
   body="RoleGrantAssignmentRequest", resp=(201, "RoleGrantAssignment"), cmd="role-grant.assignment.create",
   perm="rolegrant.admin", created=True, errors=("BadRequest", "Unauthorized", "Forbidden"))
op("post", "/admin/role-grants/assignments/{id}/decisions", "decideRoleGrantAssignment", "Admin",
   "Approve, reject or revoke an assignment", RG_NOTE + "404 NOT_FOUND; 409 INVALID_TRANSITION; 422 "
   "SEGREGATION_OF_DUTIES.", RG_W, params=[ID], body="RoleGrantDecision", resp=(200, "RoleGrantAssignment"),
   cmd="role-grant.assignment.decide", perm="rolegrant.admin")
