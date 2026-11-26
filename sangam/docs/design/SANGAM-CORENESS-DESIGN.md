---
id: SANGAM-CORENESS-DESIGN
title: Sangam core-ness design (core / connector plug-ins / packs as data)
version: 0.1
date: 2026-11-26
owner: Sangam core-ness lane (for the IFMS master)
decisions: SD-659 (owner approval), SD-660 (governing rule), SD-655, SD-658
evidence_basis: read-only investigation EV-M-1299, EV-M-1300, PHED feedback EV-M-1302; code at 42debb420
status: DRAFT
---

# Sangam core-ness design

## 0. Governing rule (SD-660, owner verbatim 2026-11-26)

> "It should be flexible to attach with any system, to plug with any systems, but it also restrict to its core. Okay, it should not change its core knowledge, core pattern, core module system for the any systems. Yeah, we can outer layer, we can do some coding to handle that any exception case, anything gaps. But core systems should be learned rigorously, so all scenario will become as soon as possible, and system will stable more to handle all the possibility scenario in the core systems."

The rule, as applied in this design:

- (a) Core knowledge, core patterns and core modules never change for one specific system or department (IFMS, PHED, any other).
- (b) System-specific exceptions and gaps are handled only in the outer layer: connector plug-ins, adapters, packs and profile data. Code is allowed there.
- (c) The core improves only through generic lessons. Every outer-layer workaround gets a row in the Core Learning Register (`docs/records/SANGAM-CORE-LEARNING-REGISTER.md`) that asks "is this a generic scenario?". If yes, it becomes a generic core capability with tests, so the core covers more scenarios over time. The register column "outer-layer workaround -> promoted to core?" holds yes / no / pending with the reason.
- (d) Enforcement: the core-neutrality gate (step 2) fails the build when a core module names a department or State or carries department logic.

Owner intent (SD-659): the core never weakens, it matures; never make the dynamic system static; plug-and-play, modular, microservice-ready; attachable to any system; side systems get simpler by attaching.

## 1. Layers

| Layer | Modules (today) | May contain | Must not contain |
|---|---|---|---|
| L1 Core | sangam-engine, sangam-core, sangam-config, sangam-rest-core, sangam-security, sangam-server (main wiring) | generic workflow, seat/authz, four-eyes/SoD, idempotency, audit, fail-closed, SPI interfaces, registry of plug-ins | department or State names, department rules, a switch per connector type |
| L2 Connector plug-ins | sangam-channels (generic SAP/ServiceNow), new `connectors/sangam-connector-ifms` | one external system's protocol and mapping; system-specific workarounds | core policy decisions (they call core guards) |
| L3 Packs as data | packs/* (BPMN, DMN, forms, group map, menu manifest, profile defaults) | process shape per department, versioned | Java code |
| L4 Authoring tools | sangam-packs/tools/packgen (Python) | generators for pack files | anything the runtime needs to start |

Dependency direction: L2 -> L1 SPI only; L3 is loaded by L1 at run time; L4 is never on the runtime class path.

## 2. Connector SPI (step 3)

```java
package org.sangam.channels.spi;
public interface EnterpriseConnectorFactory {
    String type();                                   // e.g. "sap-odata", "ifms-budget"
    EnterpriseConnector create(String id, String profile, Map<String,String> settings);
}
```

- Discovered by `java.util.ServiceLoader` (works in a plain jar and in a separate microservice) and also as Spring beans of that type (so an auto-config jar can add one).
- `ChannelRuntimeBinder` looks the type up in a `ConnectorRegistry`; no switch. Two factories with the same type: start-up refused (DUPLICATE_CONNECTOR_TYPE). Unknown type: start-up refused, fail closed, message names the type and the known types.
- Configuration keys `sangam.channels.enterprise.<tenant>.<id>.type` and the per-type settings stay exactly the same, so no configuration or API change.

## 3. Module and microservice boundaries

- `connectors/sangam-connector-ifms` (step 4): IfmsBudget, its tests and its simulator move there with the same Java package, so existing pack references and configs keep working. It is a plain jar on the server class path by default; the same factory can run behind the generic remote-connector HTTP contract as its own service later (backlog B-07).
- Packs (step 6): `packs/` becomes a separate Maven module set outside the core reactor profile; the server takes packs from a directory or REST deploy, not from the class path of a core module.

## 4. Steps, migration and rollback

| Step | Change | Contract change? | Rollback |
|---|---|---|---|
| 0 | this design + Learning Register | no | revert commit |
| 1 | integration branch `core/coreness-sd659`, merges of SD-645/649, SD-651 menu (+SSO), blank-page fix | no (each branch already reviewed) | reset branch to 42debb420 |
| 2 | core-neutrality gate (test in sangam-host-conformance or a build test per core module) | no | revert commit; gate is a test only |
| 3 | connector SPI, registry, binder without switch | no (config keys unchanged; Java SPI is additive) | revert commit; old switch returns |
| 4 | IFMS connector to its own module | no external change; Maven coordinates of the class change (internal) | revert commit |
| 5 | delete dead treasury pass/release (SD-655), keep IFMS-owned route | removes an OFF-switched path; no live route uses it | revert commit |
| 6 | pack format + loader + one pack moved | additive REST/CLI deploy | revert commit; class-path packs still load |
| 7 | start-up self-check, four-eyes as config, deployer role | additive | revert commit |

No step needs a breaking API or contract change in this design. If one turns out to, the lane stops and reports one question to the master.

## 5. Test plan with planted proofs

- Gate (step 2): plant `"Rajasthan"` / `"PHED"` / `IfmsBudget` reference in a core main source -> gate red; remove -> green.
- SPI (step 3): unknown type -> start-up refused naming the type; duplicate type -> refused; existing sap-odata/servicenow/sap-rfc/ifms-budget tests unchanged and green.
- Move (step 4): IfmsBudgetTest runs unchanged in the new module; server test that binds an ifms-budget channel still green; gate proves core no longer references IFMS.
- Dead code (step 5): grep proof that no pack or profile reaches the removed path; IFMS-owned route tests green.
- Packs (step 6): manifest with wrong version or missing file -> refused; one moved pack deploys and starts a case.
- PHED items (step 7): self-check names the failing component on a planted bad datasource / missing pack; four-eyes guard refuses initiator == approver when configured, allows when not.
- Real engines: Postgres, Oracle and SQL Server local images where the affected tests have engine variants; `--pull never`.

## 6. Change log

- 0.1 (2026-11-26): first version; SD-660 governing rule added at the master's request.
