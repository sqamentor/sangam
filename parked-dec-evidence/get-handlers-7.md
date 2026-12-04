# GetHandlersNeverWriteTest: what "463 of 470" means (study, no code changed)

Lane PARKED-DECISIONS, branch fix/parked-decisions at 1cc66b2f (D:\sgw\parked-dec), tree clean. 2026-11-21.

## 1. Verdict
- **The premise is inverted.** CI 44875222868 reports "463 of 470 GET handlers reach a write". The test builds that text as `bad.size() + " of " + model.sources.size()` (GetHandlersNeverWriteTest.java:194). So **463 handlers are flagged and 7 are clean**. No list exists of "7 that still write".
- Green ("470 of 470") means 0 flagged. All 463 must be cleared.
- The 463 are not 463 separate writes. They come from the guard's dispatch model, which the javadoc states on purpose: "CodeQL's imprecision is the point". In that model, any call through a shared type reaches every implementation, lambda or constructor of that type, in main code and in sangam-server test code. One writer anywhere then flags almost every read.
- **Measured: fixing single roots does not move the count.** Each fix below was simulated on the guard's own model (scratch tool `GuardStudy.java`, a copy of the guard plus what-if switches; see section 5). The count stayed at 463 after every step.

## 2. The 7 clean handlers (no write reachable in the guard model)
| controller.method | route | why clean |
|---|---|---|
| server.web.OpenApiController.openApi | GET /api/v1/openapi.yaml | static resource |
| server.web.ProblemErrorController.error | ANY /error | problem body only |
| server.web.UiPluginController.list | GET /api/v1/plugins/ui | in-memory plugin list |
| server.web.UiPluginController.asset | GET /api/v1/plugins/ui/{id}/assets/{*path} | file read |
| rest.compliance.ComplianceController.jurisdiction | GET /api/v1/compliance/jurisdiction | configuration only |
| rest.modules.connectorshealth.HealthHooksFallbackController.cdsDiscovery | GET /cds-services | static discovery fallback |
| rest.web.InstalledModulesController.capabilities | GET /api/v1/me/capabilities | in-memory module list |

## 3. Root causes of the 463 (bridges found on the guard's shortest paths)
Shortest-path evidence: the 60 paths CI prints (55 go through `SangamMetricsGaugesTest$1.read` -> `EngineTxSupport.lambda$inTxWithStatus$0` -> `SpringTxSupportAfterCommitH2Test.lambda$insert$0`; 2 through `MessengerConnectors$Base.invoke`; 2 through `SecretResolver.require` -> `SecretAdmin` resolver lambda; 1 through `AiWiring.identityOf`). The local model gives the same split for all 463.

| # | root | write reached | fix class |
|---|---|---|---|
| R1 | `EngineTxSupport.inTxWithStatus` (the write API) runs on `engine.inEngineReadTransaction` (sangam-rest-core EngineTxSupport.java:87, set by R9 WIP 1f1dad4b = R9 5c8b058d). Its ReadWork lambda calls `Function.apply`, so every `ReadWork.read` reaches every Function write lambda. At runtime it is the same command, so the write API is mislabelled as a read. | any `inTransaction` / JDBC update lambda | (i), and a real defect: the write API goes back on `inEngineTransaction` |
| R2 | Read paths call JDK functional types (`Supplier.get`, `Function.apply`, `BiFunction`, `Consumer`, `Runnable`, `Predicate`, ...), e.g. `OperatonSupport.call`, `ScimController.guarded`, `BulkController.call`, `BusinessDates.clock`, `JdbcConfigStore.inTx`, `LedgerControlStore$JdbcStore.tx`, `MessengerConnectors$Base.invoke`, `OperatonWorkspaceAdapter.myAssignments`. About 2,445 writing lambdas use these types (1,794 main, 651 server test). Classes that implement them and write (`KafkaInboxConsumer.run`, `BotFrameworkKeys.apply`) bridge the same way. | e.g. `EngineAdapterWorkAdapter.outcomeUnknown` (inEngineTransaction), test `insert` (executeUpdate) | (i), but structural: give the write callbacks their own types (core API: Transactions, EngineAdapter, TxSupport and store helpers), or give every read path its own read type |
| R3 | Test doubles in sangam-server override product methods and sit on the paths: `SangamMetricsGaugesTest$1.read`, `DscCertificateControllerTest$1.withReadConnection`, `MessageCaptureCorrelationKeyH2Test$1.inTxWithStatus`; test lambdas also reach writes (`T08PoisonOutboxIT`, `GovCSupport.archive`) | test inserts | (i), test-code changes |
| R4 | Constructor calls: the guard dispatches `super()` (`Object.<init>()V`) to every no-arg constructor. 2,519 constructors reach a write (2,010 main, 509 test), e.g. `NotificationSentWiringH2Test.<init>`. CodeQL resolves constructor calls statically, so this departs from the javadoc's "mirrors CodeQL's call graph". | via the constructors | (i) only by rewriting the constructors; otherwise it is a guard-model question |
| R5 | Reads that run in write transactions: `SecurityPermissionBridge.allow` (`tx.withConnection`, on almost every GET's permission check), `SecretAdmin.resolver` lambda (a SELECT in `inTransaction`), `AiWiring.identityOf` (`principals().enrich` in `inTransaction`), and GET paths that call `TxSupport.inTx`/`withConnection`/`runInTx` | inTransaction / inTxWithStatus | (i) read twins, no route change |
| R6 | Intended writes on GET call graphs: AUTH_DENIED audit `SecurityAuditService.denial` (reached through `AuthorizationService.require`, also from ReadWork lambdas such as `ProgrammeRestAdapter.publishedConfig`); JWT replay guard `JdbcReplayGuard.firstUse` (SEC replay table); P-2 field pull `SyncService.pull` (FLD_DEVICE.last_seen_at, owner said keep GET); personal-data-read audit `AuditChain.append` (R9 bucket 2); `OperatonEngineAdapter.leaseOf` via `WorkStepController` (inEngineTransaction); `TokenExchangeConnector.authorised` | audit, replay and device tables | decision: (ii) POST changes the contract and the caller search; moving them out of the handler's call graph changes Q11 / P-2 behaviour |

Already done on this branch: 298 compliance report moved to POST (ii, P-1); 596 record-operation lookup read-only (i, P-3); 601 SoD read (i, E-2).

## 4. Measured what-ifs (guard model, scratch tool; classes compiled locally 08:35-10:57, before the last commits)
| step | simulated change | result |
|---|---|---|
| W0 | none | 463 of 470 (matches CI) |
| W1 | R1 fixed | 463 |
| W2 | W1 + all 2,445 writing lambdas off JDK types | 463 |
| W3 | W2 + 2,519 writing constructors fixed + R5 (allow, SecretAdmin, AiWiring) | 463; 340 of the shortest paths now end at the AUTH_DENIED audit, 51 at Inbox.receive, 49 at inTxWithStatus GET callers |
| M1 | measurement only: constructor calls resolved statically (a guard-model change, not a fix) | 463 |

Conclusion: under the unchanged rules, 0 flagged needs all of R1-R5 (a cross-module redesign of the core transaction API plus changes across main and test code), and R6 needs product decisions. It is not 7 local fixes.

Caveat: sangam-integration's local classes predate the P-3 fix. A fresh locked local run at 1cc66b2f is queued behind another owner's heavy lock (customwf-rwp032). Its full report will be added as `get-handlers-463-by-handler.tsv`. The CI count 463/470 at 1cc66b2f is exact.

## 5. Options for the integrator (decision needed; I decide nothing)
- A. Full redesign to satisfy the unchanged guard (R1-R6). This needs decisions on Q11 denial audit, the replay guard, the DPDP read audit and the P-2 GET. Multi-lane size; release risk.
- B. Correct the guard where it departs from its own spec (constructor dispatch, R4) by a joint decision. M1 shows that alone gives 463, so it does not suffice.
- C. Fix the real defects now as (i) with fail-first tests: R1 (the mislabelled write API) and R5 (reads in write transactions). Keep the guard as the documented CodeQL-model report (R9 rule 3), and gate on GetHandlerSideEffects plus ForgedCrossSiteGetIsRefusedH2Test. This changes the done criterion of Follow-up 1 (2).
- My recommendation: C. R1 alone is a correctness defect and should be fixed in any case. This is not a decision.

## 6. Round 9
Branch `fix/round9-csrf-read`, head 6638ed2f, lane R9-sec-java (worktree D:\sgw\r9-secjava). Last CI: ci-lanes 44474941467 on ci/r9-csrf-6638ed2f-ba2eaa (H2 5641/1 = only this guard; 5 IT DBs 81/0; UI green). Main workflows on the same SHA: build 44479007305 (red on the guard), security 44479036760 (red, OWASP NVD only), ui/sdks/governance/licence-check green. The R1 line is on that branch too. Not touched.

## 7. Not verified
The what-ifs are model simulations on near-tip classes; the fresh-build report is pending. Runtime behaviour of R5 reads was checked by reading the code (SELECT only), not by tests.
