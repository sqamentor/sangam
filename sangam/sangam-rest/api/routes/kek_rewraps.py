# SPDX-License-Identifier: Apache-2.0
# SD-600 (owner 2026-11-25): re-wrap every tenant data key under the active key-encryption key (KEK), under
# maker-checker, resumable, and the retirement check of an old KEK (sangam-rest KekRewrapController over the server's
# KekRewrapBridge: sangam-security KekRewrapService). Platform operation: it spans tenants. Executed inside
# gen_openapi.py.

TAGS.append(("KekRewrap", "SD-600 key-encryption-key re-wrap of every tenant data key, four-eyes and resumable, and "
                          "the retirement check of an old key-encryption key; platform administrators only"))
_KR = ["SD-600", "VI.4"]
_KR_W = _KR + ["R41"]
_KR_PERM = "platform.kek.admin"
_KR_NOTE = ("SD-600. Platform-only permission platform.kek.admin (platform administrator on a platform-issuer "
            "identity); a tenant administrator never holds it. No key material, wrapped or not, is ever returned. ")

schema("KekRewrap", "SD-600: one re-wrap request.",
       "id targetKekId status reason requestedBy requestedAt:dt decidedBy decidedAt:dt decisionReason "
       "tenantsDone:int keysRewrapped:long keysVerified:long lastError updatedAt:dt finishedAt:dt",
       required=("id", "targetKekId", "status", "reason", "requestedBy", "requestedAt", "tenantsDone",
                 "keysRewrapped", "keysVerified", "updatedAt"),
       enums={"status": ["PENDING", "APPROVED", "RUNNING", "COMPLETED", "FAILED", "REJECTED", "SUPERSEDED"]},
       descs={"targetKekId": "The KEK that was active when the request was made; a request is never run under another",
              "status": "PENDING until a second platform administrator decides; COMPLETED after every live data key "
                        "was re-wrapped and verified; FAILED keeps the tenants finished so far and is resumed; "
                        "SUPERSEDED when the active KEK changed before it ran",
              "lastError": "Error class and message of a failed run; names key ids only"})
schema("KekRewrapRequest", "SD-600: a new re-wrap request.", "reason", required=("reason",),
       descs={"reason": "1..1000 characters; 422 VALIDATION_FAILED otherwise"})
schema("KekRewrapDecision", "SD-600: the second administrator's decision.", "decision reason", required=("decision",),
       enums={"decision": ["APPROVE", "REJECT"]},
       descs={"decision": "APPROVE runs the re-wrap at once; REJECT ends the request (reason required)",
              "reason": "Optional for APPROVE, required for REJECT"})
schema("KekRetirement", "SD-600: whether a KEK may be removed from the configuration.",
       "kekId activeKekId configured:bool keysUnder:long keysNotUnderActive:long retirable:bool reason",
       required=("kekId", "activeKekId", "configured", "keysUnder", "keysNotUnderActive", "retirable"),
       descs={"retirable": "True only when the KEK is not the active one, no live data key is wrapped under it, and "
                           "every live data key verifies under the active KEK",
              "reason": "Why it may not be retired yet; absent when retirable"})

op("post", "/admin/kek-rewraps", "requestKekRewrap", "KekRewrap", "Request a KEK re-wrap",
   _KR_NOTE + "A PENDING request to re-wrap every live tenant data key under the active KEK. One open request at a "
   "time: 409 KEK_REWRAP_OPEN. 422 SOD_VIOLATION for a system identity. Audited KEK_REWRAP_REQUESTED.", _KR_W,
   body="KekRewrapRequest", resp=(201, "KekRewrap"), cmd="kek.rewrap.request", perm=_KR_PERM, created=True,
   errors=STD_R)
op("get", "/admin/kek-rewraps/{id}", "getKekRewrap", "KekRewrap", "A KEK re-wrap request", _KR_NOTE, _KR,
   params=[ID], resp=(200, "KekRewrap"), perm=_KR_PERM, errors=GET_E)
op("post", "/admin/kek-rewraps/{id}/decisions", "decideKekRewrap", "KekRewrap", "Approve or reject a KEK re-wrap",
   _KR_NOTE + "By a platform administrator other than the requester (SOD_VIOLATION otherwise). APPROVE runs the re-wrap: "
   "one transaction per tenant, every new wrapping verified before it is written, then every live key read back and "
   "unwrapped under the target KEK; COMPLETED, or FAILED with 500 KEK_REWRAP_FAILED (resumable). 409 "
   "KEK_REWRAP_NOT_PENDING; 409 KEK_CHANGED when the active KEK is no longer the target (the request becomes "
   "SUPERSEDED). Audited KEK_REWRAP_APPROVED / KEK_REWRAP_REJECTED, then KEK_REWRAP_COMPLETED or KEK_REWRAP_FAILED.",
   _KR_W, params=[ID], body="KekRewrapDecision", resp=(200, "KekRewrap"), cmd="kek.rewrap.decide", perm=_KR_PERM)
op("post", "/admin/kek-rewraps/{id}/resume", "resumeKekRewrap", "KekRewrap", "Resume a KEK re-wrap",
   _KR_NOTE + "Runs a FAILED or APPROVED request again (or a RUNNING one without progress for 15 minutes); keys already "
   "under the target are skipped. 409 KEK_REWRAP_NOT_RESUMABLE, KEK_REWRAP_RUNNING or KEK_CHANGED.", _KR_W,
   params=[ID], resp=(200, "KekRewrap"), cmd="kek.rewrap.resume", perm=_KR_PERM)
op("get", "/admin/kek-rewraps/retirement/{kekId}", "getKekRetirement", "KekRewrap", "May a KEK be retired",
   _KR_NOTE + "Read-only. Retire a KEK (remove it from sangam.security.kek.*) only when retirable is true.", _KR,
   params=[pp("kekId", "KEK id as configured")], resp=(200, "KekRetirement"), perm=_KR_PERM, errors=STD_R[1:])

_KR_OFF = {"description": "CAPABILITY_NOT_INSTALLED: the field encryptor of this server is not the tenant-key "
                          "encryptor. Not retryable; checked after the permission", "content": PROBLEM}
for _p, _m in (("/admin/kek-rewraps", "post"), ("/admin/kek-rewraps/{id}", "get"),
               ("/admin/kek-rewraps/{id}/decisions", "post"), ("/admin/kek-rewraps/{id}/resume", "post"),
               ("/admin/kek-rewraps/retirement/{kekId}", "get")):
    PATHS[_p][_m]["responses"]["501"] = _KR_OFF
for _p in ("/admin/kek-rewraps", "/admin/kek-rewraps/{id}/decisions", "/admin/kek-rewraps/{id}/resume"):
    PATHS[_p]["post"]["responses"]["409"] = {"description": "KEK_REWRAP_OPEN, KEK_REWRAP_NOT_PENDING, "
                                             "KEK_REWRAP_NOT_RESUMABLE, KEK_REWRAP_RUNNING or KEK_CHANGED",
                                             "content": PROBLEM}
