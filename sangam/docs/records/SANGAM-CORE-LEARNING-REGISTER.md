---
id: SANGAM-CORE-LEARNING-REGISTER
title: Sangam Core Learning Register
version: 0.1
date: 2026-11-26
owner: Sangam core-ness lane
decisions: SD-658, SD-659, SD-660
status: LIVE (append a row for every lesson and every outer-layer workaround)
---

# Sangam Core Learning Register

Charter (SD-666): every row also answers the charter test; any "no" sends the item to the consumer.

Rule (SD-660): every outer-layer workaround gets a row. The question "is this a generic scenario?" is answered; if yes, it is promoted to a generic core capability with tests. The core-neutrality gate enforces that nothing department-specific enters core.

Seed: Sangam commits since 2026-10-01 touching core modules (git log over sangam-engine, -core, -config, -rest-core, -security, -server: 556 commits on this branch; 263 counted earlier on a narrower path set), grouped into lessons, plus PHED feedback (EV-M-1302).

| # | Problem / error / alert | Core rule / test / guard | Commit or decision | Source | Generic? | Outer-layer workaround -> promoted to core? | Charter test (a workflow / b missing in Operaton-Flowable / c generic / d consumer-free) |
|---|---|---|---|---|---|---|---|
| L-01 | Role step offered to a role pool when no seat resolved | 422 SEAT_UNRESOLVED, refusal audited (AUTH_DENIED) | 167720a8e, 3b1b23a13 | IFMS | yes | n/a (core from start) | a y, b y, c y, d y |
| L-02 | Seat refused by token seats claim not audited | AUTH_DENIED like every refusal | d04813047, bb18f4cdc | IFMS | yes | n/a | a y, b y, c y, d y |
| L-03 | API token offered a seat | GET /me offers API token no seat | cc52830ac, 0d31a41ff | IFMS | yes | n/a | a y, b y, c y, d y |
| L-04 | Delegation after valid-to still acted | DELEGATION_EXPIRED timer, refusal | d3c2a7ef1, aa4edd987 | IFMS | yes | n/a | a y, b y, c y, d y |
| L-05 | Seat resolved at fixed 12:00, not action instant; ancestor units ignored | PacksSeatDirectory resolves at action instant, walks ancestors | cb6902788, 6953e325f | IFMS | yes | n/a | a y, b y, c y, d y |
| L-06 | SoD exceptions written on GET | GET never writes (server test); red proof reverted | 16e73c4a3, 609db57b5, d1bffc1d7 | IFMS | yes | n/a | a y, b y, c y, d y |
| L-07 | Four-eyes counted per batch, not per decision | one four-eyes decision per deployment; forced four-eyes MIGRATE | 76c4611d9, e7e2cacaf, 64ac7d7a4 | IFMS | yes | n/a | a y, b y, c y, d y |
| L-08 | Provisional activation could stick | confirm-by, four-eyes confirm, auto revert sweep, tenant-scoped | a0819a06f, afb34fd2b | IFMS | yes | n/a | a y, b y, c y, d y |
| L-09 | Scope resolution silently fell back | resolution.failClosed -> SCOPE_UNRESOLVED | e364fed04 | IFMS | yes | n/a | a y, b y, c y, d y |
| L-10 | Every 409 stored as idempotent result | only If-Match precondition 409 stored | 721a0980a, 6df1d7639, c98973db5 | IFMS | yes | n/a | a y, b y, c y, d y |
| L-11 | Migration audit failure lost batch ids | PARTIAL + MIGRATION_AUDIT_FAILED | c13260436 | IFMS | yes | n/a | a y, b y, c y, d y |
| L-12 | Packs deployed without tenant list outside h2 | start-up refused without sangam.packs.tenants | fb0837417 | IFMS | yes | n/a | a y, b y, c y, d y |
| L-13 | Policy change bypassed four-eyes over API | four-eyes policy-change queue | 4cc5893b4, efdfbc99f | IFMS | yes | n/a | a y, b y, c y, d y |
| L-14 | Unregistered payee accepted | refused fail-closed, audited with reason | 6bf83ac27, 323e372fe | IFMS | yes | n/a | a y, b y, c y, d y (payee check as a generic refusal); the payee register itself is consumer domain |
| L-15 | Externally validated party id not trusted | profile setting, fail-closed; bank idInput refused | 9beb945f5, 8007ab321 | IFMS | yes | yes (generic profile setting) | a y, b y, c y, d y |
| L-16 | Secret store open without security module | fails closed when security module absent | 9073d9b3d, df4d4209d | IFMS | yes | n/a | a y, b y, c y, d y |
| L-17 | Task section list and count disagreed | list uses the count predicate; unknown section 400 | 9b88f7ef5, 166784c51 | IFMS | yes | n/a | a y, b y, c y, d y |
| L-18 | Oracle concurrent claim / relay double-send | skip-locked claim, relay fences | EV-M-1300 group | IFMS | yes | n/a | a y, b y (Operaton has no skip-locked fences), c y, d y |
| L-19 | Domain words leaking into core | SL-104 domain neutrality, HostFrameworkBoundaryTest | EV-M-1300 | IFMS | yes | extended by core-neutrality gate (SD-660) | a y, b y, c y, d y |
| L-20 | Connector type switch in ChannelRuntimeBinder (case IfmsBudget.TYPE) | connector SPI + registry, unknown type fail-closed | SD-659 step 3 (67c37ed9b) | IFMS | yes | yes: generic SPI in core, done | a y, b y, c y, d y |
| L-21 | IfmsBudget (718 lines) inside sangam-channels | own plug-in module connectors/sangam-connector-ifms | SD-659 step 4 | IFMS | no (system-specific) | no: stays outer layer (connectors/sangam-connector-ifms) | a n, d n -> consumer (SD-666: remove from Sangam, B-07) |
| L-22 | Process change = Python generator change (gov_ifms.py) | packs as versioned data; generator optional authoring tool | SD-659 step 6 | IFMS | yes | yes: format (docs/design/SANGAM-PACK-FORMAT.md) + DataPackDirectory loader (sangam.packs.data-dirs), generator optional; packs not yet moved (B-06) | a y, b y, c y, d y |
| L-23 | Department packs in the Sangam repo/build | packs module outside core build | SD-659 step 6 | IFMS, PHED | yes | pending | a y, b y, c y, d y |
| L-24 | Treasury pass/release in Sangam dead after SD-655 | removed; pass happens in IFMS | SD-655, SD-659 step 5 | IFMS | no | no: deleted (pack calls, lifecycle switch, connector pass/release ops, 2 hold forms); actual kept for the IFMS-owned route | a n -> deleted |
| L-25 | PHED own instance failed "Unable to start web server" after Liquibase, cause unclear | start-up self-check naming the failing component | EV-M-1302 | PHED | yes | see step 7 note | a y, b y, c y, d y |
| L-26 | Service-to-service auth needed | auth mode (client credentials / mTLS) as config | EV-M-1302 | PHED | yes | backlog B-01 | a y, b y, c y, d y |
| L-27 | Deployer rights global | per-tenant deployer role | EV-M-1302 | PHED | yes | see step 7 note | a y, b y, c y, d y |
| L-28 | External identity groups | external identity source + group-name prefix per tenant | EV-M-1302 | PHED | yes | backlog B-02 | a y, b y, c y, d y |
| L-29 | Four-eyes coded per process | core four-eyes guard (initiator != approver) configured per process | EV-M-1302 | PHED | yes | see step 7 note | a y, b y, c y, d y |
| L-30 | Pack deploy needs code/build | pack (BPMN+DMN+group map+menu) as versioned data via REST | EV-M-1302 | PHED | yes | pending (step 6) | a y, b y, c y, d y |
| L-31 | Escalation/delegation timers in code | timers as pack data | EV-M-1302 | PHED | yes | backlog B-03 | a y, b y, c y, d y |
| L-32 | No release artifact for consumers | versioned release artifact with changelog | EV-M-1302 | PHED | yes | backlog B-04 | a y, b y, c y, d y |
| L-33 | Consumers cannot test their integration | embeddable contract-test kit | EV-M-1302 | PHED | yes | backlog B-05 | a y, b y, c y, d y |
| L-35 | Merged branches pushed classes past M-098 ceilings; base already red on SL-104/SG-37/SPDX from the IFMS connector inside channels | integration branch runs the core guards; plug-in moved out | SD-659 step 1, 4 | IFMS | yes (process) | yes: guards are the enforcement | a y, b y, c y, d y |
| L-36 | SD-669 F1: GET /tasks showed a hash over every case variable, the pack approval binding compared materialFields only -> every REST approval 409 APPROVAL_INVALIDATED | one definition: sangam-core MaterialHash, used by PayloadHash (REST) and Vars (packs); PayloadHashOneDefinitionTest (fail-first: 2 red before) | SD-669 F1 | IFMS scenario load | yes | yes: the load retried approvals without the hash; now core | a y, b y (approval-to-payload binding is not in Operaton), c y, d y |
| L-37 | SD-669 F2: same process key deployed twice with versionTag 1.0.4 (pack auto-deploy + governed package) -> call activity ENGINE-03045 | post-deployer VersionTagUniqueness refuses a second (key, versionTag, tenant) with 409 DUPLICATE_VERSION_TAG; repair: delete or migrate the newer deployment; VersionTagUniquenessTest (fail-first) | SD-669 F2 | IFMS scenario load | yes | n/a | a y, b y (Operaton accepts the duplicate), c y, d y |
| L-38 | SD-669 F3: routing and powers read the seat designation as the role code; seats with real titles never matched HOO/PAO | a seat serves role R through its seat: role binding (designation rule kept for seats without bindings); routingRoleOf for the powers check; SeatRoleRoutingH2Test (fail-first) | SD-669 F3 | IFMS scenario load | yes | yes: the load added role seats named after role codes; now core | a y, b y, c y, d y |
| L-39 | SD-669 F5: PUT /admin/seats/by-id 200 but roles dropped | seat roles persisted exactly as seat: bindings, read back by GET, unknown role refused 409 UNKNOWN_ROLE in one transaction; SeatRolesPersistH2Test (fail-first) | SD-669 F5 | IFMS scenario load | yes | n/a | a y, b y, c y, d y |
| L-40 | SD-669 F7 / SD-670: a missing or unconfigured connector ended the case REJECTED | ConnectorHold: CONNECTOR_NOT_CONFIGURED throws a technical hold (job retry, then incident for the admin; retry resumes with the same operation id) in ExternalOperationDelegate, ConnectorCallDelegate, DocumentDelegate, SignatureDelegate and BatchDelegate (LOAD no longer synthesises items for a gap); SandboxBillJourneyTest case + ConnectorHoldStepsTest held-then-resumed (fail-first 3 red) | SD-670 owner "A" | IFMS scenario load | yes | n/a | a y, b y, c y, d y |
| L-41 | SD-669 F6: ledger REST accepts undefined stages/periods | not fixed in core: ledger is domain-to-move-out (SD-666); listed in the extraction plan | SD-669 F6 | IFMS scenario load | no (domain) | consumer | a n -> consumer |
| L-42 | SD-669 F4: GPF return DMN outputs fixed seat DDO-1 | pack data, not core: listed for the consumer pack | SD-669 F4 | IFMS scenario load | no (pack data) | consumer | d n -> consumer |
| L-43 | SD-676/677 Oracle lane: E2, E3, E4, E16b failed with DATABASE_UNAVAILABLE; Hikari pool exhausted (total=20, active=20, waiting up to 8) because the job executor (core 16, max 32) and background workers (inbox, pipeline scheduler, bulk ingest) share a pool of 20 | SD-678 owner "A": Oracle IT profile only sets SANGAM_DB_POOL_SIZE=40, SANGAM_JOB_MAX_POOL_SIZE=16 (failsafe systemPropertyVariables); production default unchanged; the 4 classes rerun as the fail-first proof (red at 20/32 in SD-676/677 logs); SD-684 per-class rerun at 40/16 (2026-11-28): no DATABASE_UNAVAILABLE; E2 e2_1..e2_6 6/6, E3 9/9, E4 6/6, E16b 19/20 (GP-39, L-45), e2_7 timed out (L-46) | SD-678, SD-684 | Oracle IT lane | no (test config) | sangam-server pom | t n |
| L-44 | SD-684 Oracle lane: the nightly usage-rollup ops job failed on Oracle with ORA-12704 (character set mismatch): COALESCE(TENANT_ID_,'-') mixed the engine's NVARCHAR2 TENANT_ID_ with a VARCHAR literal; seen as a WARN during E16b, never failed a test | UsageMetrics groups by the raw TENANT_ID_ and maps NULL to '-' in Java (same buckets as before); UsageRollupOracleIT fail-first red (ORA-12704) then green on Oracle; sangam-ops unit 143/0 | SD-684 | Oracle IT lane | yes (generic ops roll-up over engine history) | core fix in sangam-ops | a y, b y, c y, d y |
| L-45 | SD-684: E16b GP-39 (inbox under authorization) fails on Oracle: the test builds AuthorizationPolicy with Dialect.POSTGRESQL hard-coded, so grant() sends INSERT .. ON CONFLICT DO NOTHING to Oracle (ORA-03048); its inbox list also used LIMIT 50; 10 000 starts take 673 s there and the class overran the 25-min cap inside GP-39 | EV-M-1406: test uses TxSupport.detectDialect(dataSource) (product resolver); list paging OFFSET 0 ROWS FETCH NEXT 50 ROWS ONLY (portable); inbox size named constant GP39_INBOX_TASKS = 2 000 with reason (10 000 scale claim stays with the perf lane). Production AuthorizationPolicy takes the dialect as a parameter, no core defect. Oracle E16bPatternsIT 20/0 in 1173 s | SD-684, EV-M-1406 | Oracle IT lane | no (test) | closed | t n |
| L-46 | SD-684: E2 e2_7_latencyWith300Groups exceeds 25 min on Oracle: it times the CORE reference predicate (sangam-core AuthorizationPolicy, no production caller, no latency budget) 330 times for list, count and native; each CORE list run is 3.57 s / 41.6k buffer gets (FILTER over full ACT_RU_TASK scan, INDEX SKIP SCAN per row from 'resource_id = id OR resource_id = ?' with a 301-id IN list) | test design, not core: the COMPILER form carries the 200 ms budget; reported, not changed in SD-684; SD-685 (owner 'B', 2026-11-29): CORE loop cut to 2 warm-up + 10 measured (named constants), COMPILER kept 30+300 with 200 ms budget; Oracle rerun PASS in 712 s (test 602.8 s), COMPILER p95 list 34.96 / count 27.25 / native 50.71 ms, CORE p95 list 3114 / count 3171 ms (log sangam-handoff/2026-11-29/E2-e2_7-sd685.log) | SD-684, SD-685 | Oracle IT lane | no (test design) | closed | t n |
| L-34 | Same lane changes IFMS and Sangam together; many unmerged branches | branch discipline, integration branch, neutrality gate | EV-M-1299, SD-659 step 1-2 | IFMS | yes (process) | pending | a y, b y, c y, d y |

## Step 7 notes (2026-11-27)

- L-25 start-up self-check: done, StartupSelfCheck (FailureAnalyzer) names PACK / CONNECTOR_PLUGIN / SCHEMA_MIGRATION / DATABASE / WEB_SERVER / IDENTITY / CONFIGURATION; promoted to core: yes.
- L-27 per-tenant deployer role: already generic - group sangam-model-deployer (PACKAGE_DEPLOY/OPERATE, Permissions.java) evaluated in the caller's tenant context; separate author/reviewer/deployer enforced in JdbcPackageAdapter. INFERRED that the group is tenant-scoped through the tenant token; a per-tenant test is backlog B-08.
- L-29 four-eyes as configuration per process: already generic - SodGuardListener (initiator, checker, approver differ by person and seat; fields steps/excludeVar set in the pack BPMN, i.e. pack data) and SeatResolutionDelegate EXCLUDE_ACTORS (422 SOD_VIOLATION). No new code needed; PHED configures it in its pack.

## Backlog

- B-01 service-to-service auth mode as config. B-02 external identity source + group prefix. B-03 escalation/delegation timers as pack data. B-04 versioned release artifact + changelog. B-05 contract-test kit. B-06 department packs moved out of sangam-packs into data directories (needs packgen --out per pack family and ~40 class-path pack tests switched to a data dir). B-07 IFMS connector as its own microservice behind the remote-connector contract (or moved to the IFMS repo). B-08 per-tenant deployer test (tenant A deployer cannot deploy in tenant B).
