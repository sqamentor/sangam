---
id: SANGAM-PACK-FORMAT
title: Sangam pack format (packs as data)
version: 0.1
date: 2026-11-27
owner: Sangam core-ness lane
decisions: SD-659 step 6, SD-660
status: DRAFT
---

# Sangam pack format (packs as data)

A pack is data, never code. It is a directory tree in the class-path layout, so the same files work in a jar, in a
data directory and in a REST upload:

```
<root>/
  packs/<pack>/pack.json          manifest (required)
  packs/<pack>/seed.json          roles and seats (seed seats, group map)
  packs/<pack>/*.bpmn, *.dmn, *.cmmn
  packs/<pack>/forms/*.form.json  bilingual forms
  packs/<pack>/menu.json          menu manifest (optional; tenant menu, SD-651)
  packs/<pack>/profile.json       profile defaults (optional; budget.*, wait.*, ...)
```

## Manifest (`pack.json`)

| Field | Rule |
|---|---|
| `id` | required, unique across the server (`gov.ifms.bill`, `universal.up02-saga`) |
| `version` | required, MAJOR.MINOR.PATCH; two versions of one id on one server are refused |
| `resources[]` | `{kind: BPMN/DMN/CMMN/FORM/..., path}`; every path must exist inside the root |
| `seed` | path of the seed file (roles, seats, reportsTo, level) |
| `connectors[]` | connector ids the pack calls, capability class, money movement, simulator binding |
| `workers[]`, `dependsOn[]`, `tenantOverrides[]`, `placeholders[]`, `documentSlots[]`, `acceptance[]` | as `PackDescriptor` |

## Loading

- Class path: `META-INF/sangam/packs.idx` (unchanged; shipped packs keep working).
- Data directories (new, SD-659 step 6): `sangam.packs.data-dirs=<dir>[,<dir>]`. `DataPackDirectory` reads
  `packs/*/pack.json`, serves resources only (its loader refuses every class), and refuses the start when a pack has no
  id, a version that is not MAJOR.MINOR.PATCH, a missing resource or a path leaving the directory. The message names
  the pack and the path.
- REST: the existing package import and deployment routes (`/packages/import`, `/packages`, four-eyes transitions)
  take the same files; no new route was needed.

## Authoring

`sangam-packs/tools/packgen` (Python) is an optional authoring tool. It writes this format; the runtime never needs
it. A department may author packs by hand or with its own tool.

## Not yet done (register B-06)

The department packs (`ifms-*` and others) are still generated into `sangam-packs/src/main/resources`. Moving them
to a data directory needs the generator to write each pack family to its own output root (`--out`) and the about 40
pack tests that read them from the class path to read a data directory instead. Until then they are outer-layer data
that happen to sit in the packs module; the core modules never reference them (core-neutrality gate).
