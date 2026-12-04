# W-08/W-09 lane: paused by owner order (2026-12-01)

Worktree D:\sgw\wt-w0809, branch core/w-08-09. Nothing committed after 192119e86. No merge, no push.

## In flight at pause
- run7.sh (background, lock owner coreness-sd659). Done: compile=0, FieldPull alone 3x = 0/0/0 (run7-fieldpull-1..3.log).
  In flight: H2 reactor (run7-h2.log), left to finish, not killed.
- The Oracle step of run7 must not start. Guard: D:\sgw\wt-w0809\sangam\.mvn\maven.config holds an invalid option
  (--owner-pause-do-not-build), so the queued Oracle mvn aborts at startup (no build, no container); the script then
  releases the lock (see run7-rc "released="). Check `heavy_lock.py status` after run7 ends.

## On resume (first steps)
1. Delete D:\sgw\wt-w0809\sangam\.mvn\maven.config (pause guard).
2. Read run7-rc and run7-h2.log (expect 0F/0E; FieldPull is now per-request write recording).
3. Run under the lock: Oracle IfmsPacksIT, PlugAndPlayIT, E5OutboxInboxIT (last block of run7.sh).
4. At 0F/0E commit two commits on core/w-08-09:
   - EV-M-1521/1518/1519: pao-chain passBill-only + refusal (paoOutcome=REFUSED, PAO_DECISION_NOT_BOUND /
     SIGNATURE_COUNT_UNCONFIRMED at pc_sigGw after the PAO), versions pao-chain 1.0.5, bill 1.0.8, gia-uc 1.0.7,
     loans-advances 1.0.7, sec.bank.account-opening 1.0.4 (office from posting); tests: CheckFailClosedTest,
     IfmsPackScenariosTest negative, SectorConformanceTest, PC-1 scenario, PostingOfficeTest, IfmsPacksIT
     (APPROVE passBill, ChainSignaturesSource, null-count negative), PlugAndPlayIT (AT-4 starter posting, AT-1 passBill).
   - FieldPull root fix: FieldPullWritesOnlyLastSeenH2Test attributes writes per request (test-only).
5. Report to master with log evidence; FMEA in commit body; E5 5 Whys still unproven (no failure in run6).

## Uncommitted files (git status in D:\sgw\wt-w0809)
packgen gov_ifms.py, sec_fin.py, releases.py, acceptance_runs.py; regenerated packs ifms-pao-chain, ifms-bill,
ifms-gpf, ifms-gia-uc, ifms-loans-advances, sec-bank-account-opening; the tests listed above; AT-1.json, AT-4.json.

## Logs
D:\sgw\w0809-logs: run3..run7 (*-rc, *-h2.log, *-oracle.log, run4/run5-packs.log).

## Update after the pause (2026-12-01 ~12:00 UTC)
- run7 ended with exit 255 at 12:00:15 during the H2 reactor (sangam-server tests, after packs 678/0F/0E;
  run7-h2.log ends mid-server, no h2reactor= line). It was terminated from outside this lane; I did not kill it.
- The Oracle step never started (no run7-oracle.log). The script's own release did not run; the lock log shows
  sai-sdlc took the lock at 12:00:19, so coreness-sd659 no longer holds it.
- On resume: H2 reactor must be rerun in full (server module not completed), then the Oracle step.
