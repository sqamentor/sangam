# PlugAndPlayIT study (read-only), 2026-11-22

Scope: `D:\sgw\main-all` int/main-all-2026-11-22 b4715920d, origin/main 71646cc72, CI run 44963286110 (ci/main-all-b4715920-ce651b, ci-lane commit ce651beab, parent b4715920d, chunks "all").
Report: `ci-b4715920d\gh-44963286110\it-postgres-reports\sangam-server\target\failsafe-reports\TEST-org.sangam.server.acceptance.plugandplay.PlugAndPlayIT.xml` (tests=7 failures=7).

## Verdict

There are three separate causes. Only one of them came in with the 2026-11-22 merge.

- at1 to at5 fail with **SL-13** in the PACKS step. This was already broken on origin/main. It comes from commit 0e53f91b2 (2026-11-12, SL-70 plus the SL-13 deployment check), which is an ancestor of 71646cc72. The 2026-11-21 lanes did not introduce it.
- at6 fails because **moneyMovement is missing** from the example plugin's manifest. This came in with the merge: ARCH-JURIS commit ea27576f0, through `d13d1209d Merge int/next-demo-image`. Every lane carries it.
- at7, **PROFILE_DOCUMENT_MISSING**, is a knock-on of at1 and has no cause of its own.
- FORM_NUMBER_MISSING is only a WARNING (`error:false`). It does not cause any failure.

PlugAndPlayIT has never passed in CI. The last recorded pass is local, on 2026-11-10 (6 passed, AT-6 skipped), which is before 0e53f91b2.

## Q1: does it pass on origin/main 71646cc7?

- No CI evidence exists either way, because no CI run ever executed PlugAndPlayIT before 44963286110.
- The test is in chunk **F-platform**: `sangam/tools/ci/ci_plan.py:40`, the same on 71646cc7. The chunk names are listed in `sangam/docs/CI-LANES.md:25`.
- ci-lanes runs (364 listed, from 2026-11-17 on):
  - Only two had chunks=all: 44954769120 (2ab88252a, parent efb1819b6) and 44963286110 (ce651beab, parent b4715920d). Both are main-all runs.
  - In 44954769120 the IT job was **skipped**, because the cache writer failed.
  - No lane run and no run whose ci-lane commit has a parent on main used F-platform or all. Examples of what they did run: r7-it 1447defc9 ran "A-contracts,B-engine,B2-e2"; the lane runs on 2026-11-21 ran A-contracts or module-only.
  - About 32 older runs (2026-11-17/18) have head commits that are not local and had no ci-lane.json. I sampled six IT logs from them (44190062567, 44169024404, 44213076102, 44016608864, 44124692849, 44110461559). None mentions PlugAndPlayIT.
- db-matrix on main 71646cc72 (scheduled, 44967216315, 44223755933 and others), postgres leg: Maven stops at the POM ("duplicate declaration of plugin maven-site-plugin @ line 633"), so no IT runs. Older main runs (209d27651: 44007237767, 43778630351) fail at an earlier IT with "Tests run: 1, Errors: 1".
- Local reports: `D:\sgw\j2` (ec1244642) and `D:\sgw\r1` (fc914de8b), both 2026-11-15, show tests=7 **errors=7**. That is an earlier context error, not a pass.
- Documented status: `sangam/ACCEPTANCE-PLUG-AND-PLAY.md:6` says the last run was 2026-11-10, "PlugAndPlayIT 6 + AT-6 skipped", and "has not been run on the current tree".
- Deduction: on 71646cc72 at1 to at5 fail the same way (cause B below, all code identical), and at6 would load the plugin and then fail the same way in onboarding.

## Q2: causes

### (a) FORM_NUMBER_MISSING: not a cause

- This is a WARNING with `error:false`, raised in step PROFILE for `documentTypes.RJ_PD_PAYMENT_ADVICE` and `RJ_WAM_BILL`. It is emitted at `sangam-config/.../DocumentTypeCatalogue.java:185` and has been there since 7b688b0f9 (2026-11-05).
- The PROFILE step finished. The failing step is PACKS.
- It reflects a data gap: the RJ document types have no form number. It is not a regression.

### (b) SL-13 in PACKS (at1 to at5): one cause, already on main

The chain, from the test to the refusal:

1. The maker is the dev token "acceptance-token" for tenant `acc`: `AbstractAcceptanceIT.java:132-133`, `PlugAndPlayIT.java:52-54`, POST /onboarding/runs at :97. SL-70 (0e53f91b2) makes an API or dev token always a tenant identity. Only the checker is a platform admin (`PlugAndPlayIT.java:47-50`).
2. `SecurityIdentityFilter` binds `TenantContext.set(resolved)` (b4715920 line 223; this line is unchanged by the lanes).
3. The onboarding definition is shared, with no tenant: `OnboardingFlowEngine.java:28-29`. It is started at :35 inside the maker's request.
4. `SangamTenantIdProvider` (installed by `SangamSecurityEnginePlugin.java:37`) binds an instance of a shared definition to the caller's tenant. So the onboarding instance and its jobs get tenant `acc`.
5. Every step is `asyncBefore` (`sangam-onboarding.bpmn:12-64`, PACKS at :24). Operaton's ExecuteJobsCmd runs a job of tenant T with the authentication [T] (`TenantScopedCreation.java:30-32`). So the PACKS job runs as [acc].
6. `OnboardingService.java:425` calls `OnboardingBridges.java:261` (`deployer.deploy(ids, tenant)`), which reaches `DeploymentManager.insertDeployment`. `TenantScopedCreation.java:258-262` and `requireCallersTenant` at :246-254 refuse it: "deployment 'pack:sangam.core@1.0.3' of tenant acc may not be created in tenant ATS1907C30".
7. The exception is turned into STEP_FAILED at `OnboardingService.java:310-317`. The test fails at `PlugAndPlayIT.java:86`.

Files on this path that the lanes did not change (`git log 71646cc7..b4715920` is empty for each): `sangam-onboarding/**`, `OnboardingBridges.java`, `TenantScopedCreation.java`, `SangamTenantIdProvider.java`, `SangamSecurityEnginePlugin.java`, `PlugAndPlayIT.java`, `AbstractAcceptanceIT.java`.

- The only lane change on SecurityIdentityFilter is the seat attribute (8d6ab9ea0, fdfa58b32, bb18f4cdc). TenantContext binding is unchanged.
- The PackDeployer diff (7d4ded12e, 8f3be4ff6) only adds MoneyPathGuard.
- When it was introduced: commit 0e53f91b2 (2026-11-12) added both SL-70 and the `insertDeployment` refusal. `git show 0e53f91b2:.../TenantScopedCreation.java` contains `insertDeployment`, and `git merge-base --is-ancestor 0e53f91b2 71646cc72` returns 0. The last recorded pass was 2026-11-10.
- Side effect: `OnboardingBridges.Packs.installed()` (:242, `tenantIdIn(tenant)`) under [acc] cannot see the target tenant's deployments either. That matters for upgrades and re-runs.

### (c) at6: the example plugin fails to load: introduced by the merge

- The report says: status FAILED, reason "IllegalArgumentException: connector example.post: moneyMovement (OUT, IN or NONE) is required". The test fails at `PlugAndPlayIT.java:224`. (The brief said IllegalStateException; the actual exception is IllegalArgumentException.)
- `ManifestPack.java:93` calls `MoneyMovement.parse`, which refuses a null value (`MoneyMovement.java:19-22`).
- `examples/plugin-connector-example/src/main/resources/packs/example-echo/pack.json:9` declares `example.post` without moneyMovement.
- Origin: ea27576f0 (ARCH-JURIS I1/I2 fail-first, 2026-11-18) made the field required and updated 139 pack.json files, but none under `examples/`. 71646cc72 has no moneyMovement in ManifestPack. It came in through d13d1209d (int/next-demo-image), so every lane branch carries it.
- Scanning every tracked pack.json for connectors without moneyMovement finds only this example and the fuzz input `PackParserFuzzTestInputs/packManifest/minimal-pack.json`.
- Even after a fix, at6 then onboards (:225) and runs into (b).

### (d) at7 PROFILE_DOCUMENT_MISSING: knock-on of (b)

1. AT-1's run is FAILED, but `PlugAndPlayIT.java:235` only checks that *some* run exists, not that one is LIVE.
2. `BundleService.java:57` exports only ACTIVE profiles. Profiles become ACTIVE only at GO_LIVE (`OnboardingService.java:605-615`). AT-1 stopped at PACKS with its profile SUBMITTED.
3. So the bundle holds no document for the source tenant, and the import dry run reports `ProfilePlanner.java:68` PROFILE_DOCUMENT_MISSING.
4. PROFILE_NOT_FOUND, PROFILE_KEY_MISSING and ORG_LEVELS_MISSING follow from the empty profile.
5. The test fails at :243.

## Q3: smallest root-cause fixes (described only, no code written)

**B (SL-13 in onboarding). Needs a SANGAM.md decision.**

The root issue: a platform operation (SL-70: onboarding is a platform operation) runs as the maker's tenant. Its jobs therefore act as tenant `acc` when they create things in the new tenant.

- Recommended, smallest blast radius:
  - In `sangam-server/.../bridge/OnboardingBridges.java`, run every engine call that `Packs` makes for the target tenant under an engine authentication of exactly [target tenant], and restore the previous authentication afterwards. That covers `installed`, `deploy` and `deployDecisionOverrides`, plus any other engine-creating port.
  - This is the same pattern as `EngineRestTenantFilter.java:78-85` and `AiBindings.java:132-140`.
  - SL-13 stays as it is: the deployment is created by an identity of its own tenant.
  - Regression test: an H2 test where a job of tenant X deploys a pack into T through the bridge and succeeds, and a tenant identity outside the bridge is still refused (`TenantScopedCreationH2Test` stays green). Then PlugAndPlayIT at1 to at5 on postgres.
- Alternative:
  - Start the onboarding instance with no tenant binding (clear TenantContext around `OnboardingFlowEngine.start`), so the jobs run without authentication.
  - This contradicts VI.4 rule 6 and the `SangamTenantIdProvider` rule ("every instance carries the identity's tenant"). It needs a decision.
- Either way, record a decision on:
  - whether platform onboarding code may act as the target tenant;
  - whether a tenant-identity maker (the dev token `acc`) may start onboarding at all, given that SL-70 calls it a platform operation. If not, the maker in PlugAndPlayIT also becomes a platform bearer. That is a contract change on /onboarding/runs.
- Lane: none of the 2026-11-21 lanes. This is pre-main, so it needs a new lane (onboarding tenant scope, off int/main-all). The nearest existing owner is PACKS-BOOTSTRAP / PACKS-TENANT (fix/packs-bootstrap).

**C (moneyMovement in the example). No decision needed (A1 is already decided). Needs a contract register row.**

- Add `"moneyMovement": "NONE"` to `examples/plugin-connector-example/src/main/resources/packs/example-echo/pack.json:9`. `EchoLedgerConnector` only echoes and moves no money; confirm with the ARCH-JURIS owner.
- Say in the example README and in `sangam/docs/PLUG-AND-PLAY.md` that a plugin's pack connectors must declare moneyMovement.
- Add a guard test that every tracked pack.json outside the fuzz inputs parses through ManifestPack, so examples are covered too.
- Lane: ARCH-JURIS (feat/arch-juris), or the integrator on int/main-all, because the gap was carried in through int/next-demo-image.
- The manifest field is now required for third-party plugins. That is a breaking change to the plugin contract, so it needs a contract register row (BREAKING) and an IFMS [ACK].

**D (at7).** No product fix. It goes away with B. Optionally, a test-only change in the same lane as B: tighten `PlugAndPlayIT.java:235` to assume a LIVE run of the source tenant, so at7 is skipped rather than failing misleadingly.

**A.** No fix needed. If wanted, the RJ form numbers for RJ_PD_PAYMENT_ADVICE and RJ_WAM_BILL are a data question for the IFMS side.

## Not verified

- No test was run, locally or in CI. Everything in B is read from code plus the report message.
- I have not seen the tenant of the onboarding instance and its jobs in a database. It is inferred from `SangamTenantIdProvider` and the "of tenant acc" text.
- I did not check Operaton 2.2.1's ExecuteJobsCmd, which authenticates with the job's tenant, against its source (no source jar is local). I relied on the SL-13 javadoc and the reported tenant.
- That 71646cc72 fails the same way is a deduction from identical code, not a run.
- After B is fixed, later steps (CONNECTORS, SECURITY, SEEDS, GO_LIVE) and the business() part of at1 to at6 may still show further problems.
- About 26 of the roughly 32 older ci-lanes runs without a local commit were not opened (six were sampled).
- I did not confirm with the ARCH-JURIS owner that the example connector should be NONE.
