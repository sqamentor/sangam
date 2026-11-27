---
id: SANGAM-CORENESS-DESIGN
title: Sangam core-ness design (core / connector plug-ins / packs as data)
version: 0.2
date: 2026-11-26
owner: Sangam core-ness lane (for the IFMS master)
decisions: SD-659 (owner approval), SD-660 (governing rule), SD-655, SD-658
evidence_basis: read-only investigation EV-M-1299, EV-M-1300, PHED feedback EV-M-1302; code at 42debb420
status: DRAFT
---

# Sangam core-ness design

## Sangam charter (SD-666, owner, standing; outranks everything below)

Sangam's code stays like Operaton/Flowable: a workflow product. Sangam develops only workflow capabilities that
Operaton/Flowable lack and that suit most sectors. Billing, ledger, budget, voucher, payment, programme, resources,
field and geo are NOT Sangam modules or plug-ins: they belong in the consumers' own core modules, and IFMS is
designed to fit Sangam. No per-system connectors (no "connector flood": no IFMS, e-commerce or similar connector);
only generic integration patterns (REST call, message in/out, external task, webhook) configured by data.

**Charter test, before every Sangam change:** (a) is it workflow? (b) is it missing in Operaton/Flowable? (c) is it
generic for most sectors? (d) is it free of consumer names and consumer logic? Any "no" -> it goes to the consumer.
Enforcement: `CoreNeutralityGateTest` (names and logic in core modules) and `ModuleCharterGateTest` (a new domain
module or per-system connector module fails the build; the existing ones sit on a shrink-only ratchet until the owner
decides their removal).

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

## 7. Module classification under the charter (SD-666, 2026-11-27)

Classes: **keep** (workflow product), **generic-capability** (optional workflow add-on that passes the charter test),
**review** (part passes, part does not; split needed), **domain-to-move-out**, **per-system-connector-to-remove**.
The same classes are the data of `ModuleCharterGateTest`.

| Module | Class | Reason |
|---|---|---|
| sangam-bom, sangam-core, sangam-persistence, sangam-feel, sangam-engine, sangam-assembly | keep | engine, contracts, FEEL/DMN, schema: the workflow product |
| sangam-security, sangam-security-bridge | keep | seats, delegation, maker-checker, deny-wins authz: workflow authority missing in Operaton |
| sangam-flowable-ports | keep | Flowable strengths on Operaton (charter b by definition) |
| sangam-rest-core, sangam-rest, sangam-host-conformance, sangam-server | keep | API, adapters, assembly, conformance kit |
| sangam-config | keep | profile hierarchy, master data, document-type catalogue: process configuration as data |
| sangam-case | keep | case file, meetings, references: case management |
| sangam-modeller, sangam-ops, sangam-onboarding | keep | modelling, migration, operations, tenant onboarding |
| sangam-cell, sangam-control-plane, sangam-gateway, sangam-rollup, sangam-kube, sangam-backup, deploy/operator | keep | scale and operations |
| sdks/java, sdks/java-spring-boot, sangam-spring-boot-starter, sangam-quarkus-extension, tools/sangam-cli, tools/sangam-script-worker | keep | hosts and clients |
| sangam-esign, sangam-pdf-validator, sangam-ocr-sidecar | generic-capability | document signing / validation / OCR inside a workflow step; optional add-ons |
| sangam-ai | generic-capability | provider-neutral agent/LLM step port (provider adapters to review) |
| sangam-integration | review | outbox, inbox, idempotency, reconciliation = generic patterns (keep); `connector/gov/*` (Aadhaar, DigiLocker, DLT SMS, eSign connector, PFMS file, IfmsJitConnector, payment gateway, bank feed) = per-system, remove |
| sangam-packs | review | pack runtime, delegates, data-pack loader = keep; department packs (ifms-*, gov.*, sector packs) = consumer data, move out (B-06) |
| sangam-channels | review | conversation, messenger, inbound-mail channels = generic; SAP OData, SAP RFC, ServiceNow factories = per-system, remove (generic REST pattern instead) |
| sangam-compliance | review | Indian DPDP / CERT-In / IT Act = one jurisdiction: generic consent and retention hooks keep, the Indian rule content goes to a jurisdiction pack |
| sangam-registry | review | numbering and registers = generic workflow need; instruments, parties, assets, custody = domain, move out |
| sangam-connectors-health | per-system-connector-to-remove | FHIR, X12, Da Vinci PAS, CDS Hooks adapters: sector connectors |
| sangam-ledger | domain-to-move-out | fund-control ledger = budget / money domain |
| sangam-billing | domain-to-move-out | tariffs, invoices, collection, receipts = billing domain |
| sangam-programme | domain-to-move-out | programmes, targets, indicators, returns = programme domain |
| sangam-resources | domain-to-move-out | booking, allotment, queue/token, rostering = resources domain |
| sangam-geo | domain-to-move-out | geometry, jurisdiction layers, GIS = geo domain |
| sangam-field | domain-to-move-out | inspection, offline capture, dispatch = field domain |
| connectors/sangam-connector-ifms | per-system-connector-to-remove | IFMS budget/bill connector (SD-659 step 4 took it out of core; the charter takes it out of Sangam) |

## 8. Extraction plan (SD-666; nothing is deleted or moved until the owner decides)

**How a module leaves.** (1) Freeze: no new features; it stays on the `ModuleCharterGateTest` ratchet. (2) Cut every
Sangam dependency on it behind an existing port or a generic pattern. (3) Publish it once as a consumer-owned
artifact (same packages, the consumer's repo and groupId) so consumers keep running. (4) Remove it from the Sangam
reactor and the ratchet. One commit per step, each revertable on its own.

**What replaces the IFMS connector.** A data-configured REST-call step (method, URL template from profile, body
mapping, idempotency key from the case, outcome mapping to COMPLETED / BUSINESS_FAILURE / UNKNOWN, read-back for an
unknown outcome) plus message in/out (the `sangam.ifms.paymentConfirmed` wake-up is already a message correlation in
pack data) and an external task for anything IFMS prefers to run itself. The IFMS mapping (cde-bill 2.3.0 fields,
reservation version, document-dsc envelope, authz decide on behalf of a seat) becomes IFMS-owned pack data, or an
IFMS external-task worker. The live IFMS route uses reserve, mirror, sign, submit, billStatus, payment and actual:
each maps to one REST-call or external-task definition. Prerequisite and first gap check: the generic REST-call step
must carry the idempotency key, outcome mapping and read-back (INFERRED mostly present in the sangam-integration
connector framework; to verify).

**Per module** (dependants found so far; a `mvn dependency:tree` and pack-reference sweep is step 1 of each move):

| Module | Depends on it | Replacement in Sangam | Consumer home |
|---|---|---|---|
| connectors/sangam-connector-ifms | sangam-server (runtime), ifms-bill pack (`ifms.*` connector ids) | REST-call / external-task definitions in pack data | IFMS repo (B-07) |
| sangam-ledger | packs calling `ledger.encumber/release/consume` (ifms-bill Sangam-ledger route, gem-purchase, works, p1-bill-payment); demo bill cases parked on Sangam ledger funds (data-set step 3a: ALLOCATE + DISTRIBUTE) | the same steps as REST calls to the consumer's budget service | IFMS budget module; other consumers' own |
| sangam-billing | billing packs (tariffs, receipts, refunds) | REST-call / message steps | consumer billing systems |
| sangam-programme | programme / returns packs | REST-call steps; indicator rules stay DMN | consumer |
| sangam-resources | roster / booking / token packs, the SD-645 roster fix, possibly PHED rostering | external task / REST-call | consumer (PHED if it uses rosters) |
| sangam-geo, sangam-field | field-inspection packs, geofence checks | external task + generic document/evidence slots | consumer |
| sangam-integration `connector/gov` | gov packs (DigiLocker, eSign, DLT SMS, PFMS) | generic REST / message patterns; eSign step stays via sangam-esign | consumer adapters |
| sangam-channels SAP / ServiceNow | config types sap-odata, sap-rfc, servicenow | generic REST-call | consumer adapters |
| sangam-connectors-health | health sector packs | generic REST-call with FHIR payload as data | health consumer |

**What the live demo (D:\oneifms-local) depends on.** The Jaipur data set's bill cases use the Sangam-ledger route
(3a funds and `ledger.*` steps); the IFMS-owned bills use the `ifms.*` connector ids. Removing sangam-ledger or the
IFMS connector breaks those cases until the IFMS budget and bill services answer the generic REST steps. Order:
(1) build and prove the generic REST-call step against the IFMS simulator; (2) switch the ifms-bill pack to it behind
a profile setting, old path kept; (3) run the demo data set on both paths; (4) switch the demo profile; (5) remove the
connector; (6) the same for the ledger. **PHED** runs its own Sangam instance: it must say which of resources, geo,
field and registry its packs use before those leave (a question to the PHED session; no PHED file is read).

**Rollback.** Each step reverts with its commit. Consumer artifacts keep the package names, so a consumer can pin the
last Sangam version that still shipped the module. No table is dropped by a move; schema removal is a separate,
owner-approved step after the consumers have migrated.

## 6. Change log

- 0.1 (2026-11-26): first version; SD-660 governing rule added at the master's request.
- 0.2 (2026-11-27): SD-666 charter at the top; module classification (section 7); extraction plan (section 8).

- 0.3 (2026-11-27): extraction plan note: SD-669 F6 (ledger REST accepts undefined stages/periods) goes with sangam-ledger to the consumer; validation only if the module stays.
