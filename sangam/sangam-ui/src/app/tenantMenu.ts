// SPDX-License-Identifier: Apache-2.0
/**
 * SD-651 (owner, 2026-11-26): the tenant menu manifest. Tenant-level DATA that reshapes the menu of nav.ts for the
 * callers of one tenant: labels (i18n keys, with the tenant's own strings), groups, order, hidden entries, extra entries
 * that link to existing menu routes, and per-role / per-permission / per-seat visibility. No per-tenant code (SD-579,
 * SD-580, SD-586).
 *
 * Rules:
 * - Presentation only. A manifest can only REMOVE entries from what nav.ts already shows a caller; an entry it moves,
 *   relabels or adds keeps the access rule of the nav.ts entry for that route (navVisible), and every route stays
 *   guarded in App.tsx and authorised by the server. Hiding an entry never grants or removes a server permission.
 * - Default: no manifest (config tenantMenu empty, or no entry for the caller's tenant) = the nav.ts menu, unchanged.
 * - Fail closed: a manifest that does not validate is rejected as a whole, an error is logged and the default menu
 *   stays. A manifest can never blank the menu (validation also refuses one that hides every entry).
 *
 * Served as a static file next to the UI (config.json tenantMenu, e.g. "/sangam/tenant-menu.json"); the file is kept
 * with the tenant's pack data and copied at deploy time.
 */
import type { Me, Role } from '../api/types';

export const TENANT_MENU_SCHEMA = 'sangam.tenant-menu/1';

const ROLES: readonly Role[] = ['TASK_USER', 'OPERATOR', 'PLATFORM_OPERATOR', 'ADMIN', 'PLATFORM_ADMIN', 'MODELLER', 'REVIEWER', 'ANALYST', 'AUDITOR', 'INTEGRATION', 'CITIZEN'];
const ZONE_IDS = ['act', 'watch', 'lifecycle', 'support', 'admin', 'public'] as const;

/** Extra visibility condition; every field present must match (any one of its values). Only ever narrows. */
export interface MenuWhen {
  roles?: Role[];
  perms?: string[];
  /** Case-insensitive substrings matched against the caller's seat holdings (seatId, seatName, designation, orgUnitName). */
  seats?: string[];
}
export interface MenuAreaOverride {
  id: string;
  label?: string;
  icon?: string;
  zone?: (typeof ZONE_IDS)[number];
  order?: number;
  /** Stage number shown before the label; 0 removes the default one. */
  stage?: number;
  hidden?: boolean;
}
export interface MenuItemOverride {
  hidden?: boolean;
  label?: string;
  description?: string;
  /** Area (nav.ts id or a manifest area) the entry moves to. */
  area?: string;
  order?: number;
  when?: MenuWhen;
}
export interface MenuAddition {
  /** Must be a nav.ts route: the added entry inherits that entry's access rule. */
  to: string;
  label: string;
  description?: string;
  area: string;
  order?: number;
  when?: MenuWhen;
}
export interface TenantMenu {
  /** Callers holding one of these roles keep the full default menu (e.g. the process administrator). */
  fullMenu?: { roles: Role[] };
  areas?: MenuAreaOverride[];
  items?: Record<string, MenuItemOverride>;
  add?: MenuAddition[];
  /** The tenant's own strings, by language; may also replace existing UI text for this tenant (e.g. a hint). */
  strings?: { en?: Record<string, string>; hi?: Record<string, string> };
  /** Header badges; sandbox false hides the "Sandbox" badge for this tenant. */
  badges?: { sandbox?: boolean };
}
export interface TenantMenuSet {
  schema: typeof TENANT_MENU_SCHEMA;
  /** Keyed by tenant id (matched first) or tenant name. */
  tenants: Record<string, TenantMenu>;
}

const KEY = /^[A-Za-z][A-Za-z0-9_.-]{0,119}$/;
const ID = /^[A-Za-z][A-Za-z0-9_-]{0,39}$/;
const ICON = /^[a-z][a-z0-9_]{0,39}$/;
const ROUTE = /^\/[A-Za-z0-9/_-]{0,120}$/;
const TENANT = /^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$/;
const MAX = { areas: 40, items: 300, add: 60, strings: 600, text: 300, list: 30 } as const;

class Invalid extends Error {}
const fail = (path: string, why: string): never => {
  throw new Invalid(`${path}: ${why}`);
};
const isObj = (v: unknown): v is Record<string, unknown> => typeof v === 'object' && v !== null && !Array.isArray(v);
function keysOnly(v: Record<string, unknown>, allowed: string[], path: string) {
  for (const k of Object.keys(v)) if (!allowed.includes(k)) fail(path, `unknown field "${k}"`);
}
function str(v: unknown, re: RegExp, path: string): string {
  if (typeof v !== 'string' || !re.test(v)) fail(path, 'invalid value');
  return v as string;
}
function int(v: unknown, path: string, min = 0, max = 9999): number {
  if (typeof v !== 'number' || !Number.isInteger(v) || v < min || v > max) fail(path, `whole number ${min}..${max} expected`);
  return v as number;
}
function bool(v: unknown, path: string): boolean {
  if (typeof v !== 'boolean') fail(path, 'true or false expected');
  return v as boolean;
}
function list<T>(v: unknown, path: string, each: (x: unknown, p: string) => T, max: number = MAX.list): T[] {
  if (!Array.isArray(v) || v.length === 0 || v.length > max) fail(path, `non-empty list of at most ${max} expected`);
  return (v as unknown[]).map((x, i) => each(x, `${path}[${i}]`));
}
const role = (x: unknown, p: string): Role => (ROLES.includes(x as Role) ? (x as Role) : fail(p, 'unknown role'));

function when(v: unknown, path: string): MenuWhen {
  if (!isObj(v)) return fail(path, 'object expected');
  keysOnly(v, ['roles', 'perms', 'seats'], path);
  if (Object.keys(v).length === 0) fail(path, 'empty condition');
  const w: MenuWhen = {};
  if (v.roles !== undefined) w.roles = list(v.roles, `${path}.roles`, role);
  if (v.perms !== undefined) w.perms = list(v.perms, `${path}.perms`, (x, p) => str(x, /^[a-z*][a-z0-9.*_-]{0,79}$/, p));
  if (v.seats !== undefined) w.seats = list(v.seats, `${path}.seats`, (x, p) => str(x, /^[^\s<>"'`]{2,60}$/, p));
  return w;
}

export interface ValidateContext {
  /** Every route of the default menu (nav.ts). */
  routes: ReadonlySet<string>;
  /** Default area ids (nav.ts). */
  areaIds: ReadonlySet<string>;
  /** True when the i18n key exists in the bundled English catalogue. */
  knownKey: (key: string) => boolean;
}

function tenantMenu(v: unknown, path: string, ctx: ValidateContext): TenantMenu {
  if (!isObj(v)) return fail(path, 'object expected');
  keysOnly(v, ['_comment', 'fullMenu', 'areas', 'items', 'add', 'strings', 'badges'], path);
  const m: TenantMenu = {};
  if (v.strings !== undefined) {
    if (!isObj(v.strings)) fail(`${path}.strings`, 'object expected');
    const s = v.strings as Record<string, unknown>;
    keysOnly(s, ['en', 'hi'], `${path}.strings`);
    m.strings = {};
    for (const lang of ['en', 'hi'] as const) {
      const bundle = s[lang];
      if (bundle === undefined) continue;
      if (!isObj(bundle) || Object.keys(bundle).length > MAX.strings) fail(`${path}.strings.${lang}`, `object of at most ${MAX.strings} entries expected`);
      const out: Record<string, string> = {};
      for (const [k, t] of Object.entries(bundle as Record<string, unknown>)) {
        str(k, KEY, `${path}.strings.${lang} key "${k}"`);
        if (typeof t !== 'string' || t.trim() === '' || t.length > MAX.text) fail(`${path}.strings.${lang}.${k}`, `text of 1..${MAX.text} characters expected`);
        out[k] = t as string;
      }
      m.strings[lang] = out;
    }
  }
  const own = new Set(Object.keys(m.strings?.en ?? {}));
  // Every Hindi string must have its English counterpart (English is the fallback).
  for (const k of Object.keys(m.strings?.hi ?? {})) if (!own.has(k) && !ctx.knownKey(k)) fail(`${path}.strings.hi.${k}`, 'no English text for this key');
  const label = (x: unknown, p: string) => {
    const k = str(x, KEY, p);
    if (!own.has(k) && !ctx.knownKey(k)) fail(p, `no text for i18n key "${k}"`);
    return k;
  };
  if (v.fullMenu !== undefined) {
    if (!isObj(v.fullMenu)) fail(`${path}.fullMenu`, 'object expected');
    keysOnly(v.fullMenu as Record<string, unknown>, ['roles'], `${path}.fullMenu`);
    m.fullMenu = { roles: list((v.fullMenu as Record<string, unknown>).roles, `${path}.fullMenu.roles`, role) };
  }
  const areaIds = new Set(ctx.areaIds);
  if (v.areas !== undefined) {
    m.areas = list(
      v.areas,
      `${path}.areas`,
      (x, p) => {
        if (!isObj(x)) return fail(p, 'object expected');
        keysOnly(x, ['id', 'label', 'icon', 'zone', 'order', 'stage', 'hidden'], p);
        const a: MenuAreaOverride = { id: str(x.id, ID, `${p}.id`) };
        if (areaIds.has(a.id) && !ctx.areaIds.has(a.id)) fail(`${p}.id`, 'area listed twice');
        if (!ctx.areaIds.has(a.id) && x.label === undefined) fail(`${p}.label`, 'a new area needs a label');
        if (!ctx.areaIds.has(a.id) && x.zone === undefined) fail(`${p}.zone`, 'a new area needs a zone');
        areaIds.add(a.id);
        if (x.label !== undefined) a.label = label(x.label, `${p}.label`);
        if (x.icon !== undefined) a.icon = str(x.icon, ICON, `${p}.icon`);
        if (x.zone !== undefined) a.zone = (ZONE_IDS as readonly string[]).includes(x.zone as string) ? (x.zone as MenuAreaOverride['zone']) : fail(`${p}.zone`, 'unknown zone');
        if (x.order !== undefined) a.order = int(x.order, `${p}.order`);
        if (x.stage !== undefined) a.stage = int(x.stage, `${p}.stage`, 0, 9);
        if (x.hidden !== undefined) a.hidden = bool(x.hidden, `${p}.hidden`);
        return a;
      },
      MAX.areas,
    );
    const seen = new Set<string>();
    for (const a of m.areas) {
      if (seen.has(a.id)) fail(`${path}.areas`, `area "${a.id}" listed twice`);
      seen.add(a.id);
    }
  }
  const area = (x: unknown, p: string) => {
    const id = str(x, ID, p);
    if (!areaIds.has(id)) fail(p, `unknown area "${id}"`);
    return id;
  };
  const route = (x: unknown, p: string) => {
    const r = str(x, ROUTE, p);
    if (!ctx.routes.has(r)) fail(p, `"${r}" is not a menu route`);
    return r;
  };
  if (v.items !== undefined) {
    if (!isObj(v.items) || Object.keys(v.items).length > MAX.items) fail(`${path}.items`, `object of at most ${MAX.items} entries expected`);
    m.items = {};
    for (const [to, o] of Object.entries(v.items as Record<string, unknown>)) {
      const p = `${path}.items["${to}"]`;
      route(to, p);
      if (!isObj(o)) fail(p, 'object expected');
      const x = o as Record<string, unknown>;
      keysOnly(x, ['hidden', 'label', 'description', 'area', 'order', 'when'], p);
      const it: MenuItemOverride = {};
      if (x.hidden !== undefined) it.hidden = bool(x.hidden, `${p}.hidden`);
      if (x.label !== undefined) it.label = label(x.label, `${p}.label`);
      if (x.description !== undefined) it.description = label(x.description, `${p}.description`);
      if (x.area !== undefined) it.area = area(x.area, `${p}.area`);
      if (x.order !== undefined) it.order = int(x.order, `${p}.order`);
      if (x.when !== undefined) it.when = when(x.when, `${p}.when`);
      m.items[to] = it;
    }
  }
  if (v.add !== undefined) {
    m.add = list(
      v.add,
      `${path}.add`,
      (x, p) => {
        if (!isObj(x)) return fail(p, 'object expected');
        keysOnly(x, ['to', 'label', 'description', 'area', 'order', 'when'], p);
        const a: MenuAddition = { to: route(x.to, `${p}.to`), label: label(x.label, `${p}.label`), area: area(x.area, `${p}.area`) };
        if (x.description !== undefined) a.description = label(x.description, `${p}.description`);
        if (x.order !== undefined) a.order = int(x.order, `${p}.order`);
        if (x.when !== undefined) a.when = when(x.when, `${p}.when`);
        return a;
      },
      MAX.add,
    );
  }
  if (v.badges !== undefined) {
    if (!isObj(v.badges)) fail(`${path}.badges`, 'object expected');
    keysOnly(v.badges as Record<string, unknown>, ['sandbox'], `${path}.badges`);
    const s = (v.badges as Record<string, unknown>).sandbox;
    m.badges = s === undefined ? {} : { sandbox: bool(s, `${path}.badges.sandbox`) };
  }
  // Never blank the menu: at least one default entry, or one added entry, must survive the manifest.
  const hiddenAreas = new Set((m.areas ?? []).filter((a) => a.hidden).map((a) => a.id));
  const kept = [...ctx.routes].some((r) => !m.items?.[r]?.hidden && !hiddenAreas.has(m.items?.[r]?.area ?? '')) || (m.add ?? []).some((a) => !hiddenAreas.has(a.area));
  if (!kept) fail(path, 'the manifest hides every menu entry');
  return m;
}

/** Validates a manifest file; throws with the path of the first error. */
export function parseTenantMenus(raw: unknown, ctx: ValidateContext): TenantMenuSet {
  if (!isObj(raw)) return fail('$', 'object expected');
  keysOnly(raw, ['_comment', 'schema', 'tenants'], '$');
  if (raw.schema !== TENANT_MENU_SCHEMA) fail('$.schema', `"${TENANT_MENU_SCHEMA}" expected`);
  if (!isObj(raw.tenants) || Object.keys(raw.tenants).length === 0) fail('$.tenants', 'non-empty object expected');
  const tenants: Record<string, TenantMenu> = {};
  for (const [k, v] of Object.entries(raw.tenants as Record<string, unknown>)) tenants[str(k, TENANT, `$.tenants key "${k}"`)] = tenantMenu(v, `$.tenants["${k}"]`, ctx);
  return { schema: TENANT_MENU_SCHEMA, tenants };
}

let current: TenantMenuSet | null = null;

export function tenantMenus(): TenantMenuSet | null {
  return current;
}
/** The signed-in caller as Layout last rendered him (for the breadcrumb, which has no auth context of its own). */
let caller: Me | null = null;
export function setMenuCaller(me: Me | null | undefined): void {
  caller = me ?? null;
}
export function menuCaller(): Me | null {
  return caller;
}

/** Tests and the loader only. */
export function setTenantMenus(set: TenantMenuSet | null): void {
  current = set;
}

/**
 * Same-origin absolute path only (as config demoBridge); '' = no manifest. The file is fetched once at boot.
 * Any failure (not found, not JSON, invalid) logs an error and leaves the default menu.
 */
export async function loadTenantMenus(path: string, ctx: ValidateContext): Promise<TenantMenuSet | null> {
  current = null;
  if (!path) return null;
  try {
    const res = await fetch(path, { cache: 'no-store', credentials: 'same-origin' });
    if (!res.ok) throw new Invalid(`HTTP ${res.status}`);
    current = parseTenantMenus(await res.json(), ctx);
  } catch (e) {
    console.error(`[sangam] tenant menu ${path} rejected; the default menu is used. ${e instanceof Error ? e.message : String(e)}`);
    current = null;
  }
  return current;
}

/** The manifest entry of the caller's tenant (tenant id first, then tenant name), or null. */
export function tenantMenuOf(me: Pick<Me, 'tenantId' | 'tenantName'> | null | undefined, set: TenantMenuSet | null = current): TenantMenu | null {
  if (!me || !set) return null;
  const hit = (k: string | undefined) => (k !== undefined && Object.prototype.hasOwnProperty.call(set.tenants, k) ? set.tenants[k] : undefined);
  return hit(me.tenantId) ?? hit(me.tenantName) ?? null;
}

/** The manifest that shapes this caller's menu: null for the default menu (no entry, or a fullMenu role). */
export function menuShapeOf(me: Pick<Me, 'tenantId' | 'tenantName' | 'roles'> | null | undefined, set: TenantMenuSet | null = current): TenantMenu | null {
  const m = tenantMenuOf(me, set);
  if (!m || !me) return null;
  if (m.fullMenu && m.fullMenu.roles.some((r) => me.roles.includes(r))) return null;
  return m;
}

export function whenMatches(me: Pick<Me, 'roles' | 'permissions' | 'seats'>, w: MenuWhen | undefined): boolean {
  if (!w) return true;
  if (w.roles && !w.roles.some((r) => me.roles.includes(r))) return false;
  if (w.perms && !w.perms.some((p) => (me.permissions ?? []).includes(p))) return false;
  if (w.seats) {
    const hay = (me.seats ?? []).flatMap((s) => [s.seatId, s.seatName, s.designation, s.orgUnitName]).filter((x): x is string => typeof x === 'string').map((x) => x.toLowerCase());
    if (!w.seats.some((t) => hay.some((h) => h.includes(t.toLowerCase())))) return false;
  }
  return true;
}

/** i18n strings of the tenant manifest, with the replaced originals kept so a tenant change restores them. */
type Store = { getResource(lng: string, ns: string, key: string): unknown; addResource(lng: string, ns: string, key: string, value: string): unknown };
let applied: { tenant: TenantMenu | null; originals: { lang: string; key: string; value: unknown }[] } = { tenant: null, originals: [] };

export function applyTenantStrings(i18n: Store, m: TenantMenu | null): void {
  if (applied.tenant === m) return;
  for (const o of applied.originals.reverse()) i18n.addResource(o.lang, 'translation', o.key, typeof o.value === 'string' ? o.value : '');
  applied = { tenant: m, originals: [] };
  for (const lang of ['en', 'hi'] as const)
    for (const [key, value] of Object.entries(m?.strings?.[lang] ?? {})) {
      applied.originals.push({ lang, key, value: i18n.getResource(lang, 'translation', key) });
      i18n.addResource(lang, 'translation', key, value);
    }
}
