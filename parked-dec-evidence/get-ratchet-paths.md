# GET ratchet: call paths of the two policy-change handlers (EV-M-0999, condition 1)

Tree: int/main-all-2026-11-22 at a443429a (also branch fix/get-ratchet-merge). The guard ran locally on main-all: 465 of 472 flagged. The report is `D:\sgw\main-all\sangam\sangam-server\target\get-handlers-write-report.txt`; the log is `D:\sgw\main-all-evidence\local-gethandlers-a443429a.log`.

These two are the only GET handlers added since 8c308cb7, which had 463 of 470. 472 - 465 = 7 handlers are still clean, the same 7 as before. The ratchet reported only the count: no clean handler started writing.

## 1. The shortest path the guard reports (BFS from the sinks)

```
GET /api/v1/admin/policies/changes
org.sangam.rest.web.AdminController.policyChanges            (AdminController.java:234)
  -> org.sangam.server.bridge.SecurityAdminBridge.policyChanges   (SecurityAdminBridge.java:456, run(...) at :462)
  -> org.sangam.server.bridge.SecurityAdminBridge.run              (:626, tx.withConnection(work))
  -> org.sangam.rest.support.TxSupport.withConnection
  -> org.sangam.rest.support.EngineTxSupport.inTxWithStatus        (EngineTxSupport.java:87, engine.inEngineTransaction = sink)

GET /api/v1/admin/policies/changes/{id}
org.sangam.rest.web.AdminController.policyChange             (AdminController.java:243)
  -> org.sangam.server.bridge.SecurityAdminBridge.policyChange    (:467, run(...) at :468)
  -> org.sangam.server.bridge.SecurityAdminBridge.run
  -> org.sangam.rest.support.TxSupport.withConnection
  -> org.sangam.rest.support.EngineTxSupport.inTxWithStatus        (sink: inEngineTransaction)
```

This shortest path writes no data. The sink here is the write-command wrapper: the read runs inside `inEngineTransaction`, which is the R5 class ("a read that runs in a write transaction"). Under C2, it is not renamed to a read wrapper.

## 2. The only data write: the AUTH_DENIED audit, reached through require

Each handler first runs the endpoint gate, which writes no data:

```
AdminController.policyChanges / policyChange
  -> permissions.require(ctx, POLICY_ADMIN)        (PermissionPort default method)
  -> SecurityPermissionBridge.has -> gate -> allow (tx.withConnection: a second write-transaction wrapper, R5)
  -> AuthorizationService.allow -> PolicyCompiler.allow    (queries; it can fill an in-memory condition cache)
  refused -> ApiProblem.notPermitted (403)         (no audit call in it)
```

So a caller refused by the gate gets a 403 without this audit row. The audit row is written when the gate passes and the object check below refuses.

The work each handler then runs inside the bridge's transaction:

- `policyChanges` calls `SecurityDirectoryService.policyChangeRows` (:270). Line 272 is `authz.require(c, actor, POLICY, READ, ANY_ID)`. Then comes `page(... "FROM SEC_POLICY_CHANGE" ...)`, which only runs a SELECT.
- `policyChange` calls `SecurityDirectoryService.policyChange` (:282). Line 283 is `authz.require(c, actor, POLICY, READ, ANY_ID)`. Then comes `Jdbc.one(c, "SELECT ... FROM SEC_POLICY_CHANGE WHERE tenant_id=? AND change_id=?")`, which also only reads.

`require` writes the denial audit, and only when access is denied:

```
AuthorizationService.require (AuthorizationService.java:83)
  allow(...) true  -> return (no write)
  allow(...) false -> audit.denial(c, identity, AUTH_DENIED, null, p)    (:95), then AccessDenied (403)
SecurityAuditService.denial (SecurityAuditService.java:67)
  denialTx == null -> chain.append(c, ...)                                 (:72, same connection)
  otherwise        -> denialTx.inTransaction(leaf -> chain.append(leaf, ...))  (:75, Transactions.inTransaction = guard sink)
```

The bridge mappers `change(...)` and `rest(...)` build values and do no I/O.

So on both handlers, the only write in the code is the R6 AUTH_DENIED denial audit, reached through `authz.require`. The CONTRACT-REGISTER row of 2026-11-22 already lists it as an accepted write on GET (Q11).

If `run` were switched to `withReadConnection`, both handlers would still be flagged: `require` leads to `denial`, then to `denialTx.inTransaction`. The denial write would also land inside a read wrapper. That is why the only change is the registration under EV-M-0999 (a).

## 3. Not verified

- I did not measure the length of the require path in the guard's model. The guard prints only the shortest path, which is section 1. Section 2 comes from reading the code at a443429a, with file and line numbers. It is not a runtime trace of SQL.
- "Only write" covers the handler call paths. Writes by servlet filters that run before every handler are outside it and outside the guard's handler paths: the JWT replay guard (already an R6 row) and `SeatDenialAudit` in `SecurityIdentityFilter.java:123` (a refused seat claim).
- Of the problem advices, I searched `SecurityProblemAdvice`, `ServerWebProblemHandler` and the sangam-rest handlers for audit, denial and transaction calls and found no audit write.
