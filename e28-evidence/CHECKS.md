# E-28 checks (written before code, 2026-11-21)

Premises checked against source at 42439c36:
- P1 JdbcIdempotencyAdapter.deterministic: every 409 except CONFLICT_RETRY_EXHAUSTED / IDEMPOTENCY_IN_PROGRESS is stored (lines 125-134).
- P2 SANGAM.md:4793 stores only "409 version precondition failed (If-Match)"; :4794 transient row lacks IDEMPOTENCY_IN_PROGRESS.
- P3 If-Match / version-precondition 409 codes raised in sangam-rest-core / server: REVISION_CONFLICT (DocumentStore:204, JdbcSupport.checkRevision:89, JdbcLowCodeAdapter:151/288, JdbcTaskFilterAdapter:108, OperatonInstanceHandlerAdapter:163, PortsEventBridge:127), DRAFT_CONFLICT (OperatonFormAdapter:404/421, SANGAM.md:5300). Both compare a client-supplied revision (If-Match or body version, both in the fingerprint) with the stored one; revisions only grow, so the answer is deterministic.
- P4 Not stored = abandon() deletes the claim; the command transaction was already rolled back (adapter:93), so a re-run is safe.

Checks (each must be red before the fix where marked):
- C1 [red] 409 UNKNOWN_LEVEL: second begin with same key returns Claimed (command runs again), not Replay.
- C2 [red] 409 with no code (and with an unparseable body): not stored.
- C3 409 REVISION_CONFLICT and DRAFT_CONFLICT: stored, second begin is Replay 409 with the same body.
- C4 409 CONFLICT_RETRY_EXHAUSTED and IDEMPOTENCY_IN_PROGRESS: not stored.
- C5 2xx: replay with body; after response retention (24 h) cleanup gives a compacted replay (status + resource_ref, no body); after key retention (30 d) the key is free again.
- C6 boundaries: other deterministic 4xx (400/404/410/422) still stored; 401/403/429/500 not stored (unchanged).
- C7 H2 full build and PostgreSQL A-contracts chunk green via route_build.
