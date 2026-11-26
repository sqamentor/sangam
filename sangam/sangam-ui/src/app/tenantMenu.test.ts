// SPDX-License-Identifier: Apache-2.0
/**
 * SD-651: the tenant menu manifest. No manifest = the default menu; a valid manifest reshapes it; an invalid one is
 * rejected as a whole (default menu, error logged); a manifest never widens who sees an entry (planted proof).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Me, Role, SeatHolding } from '../api/types';
import en from '../i18n/locales/en.json';
import { NAV_AREA_IDS, NAV_ROUTES, visibleNav } from './nav';
import { applyTenantStrings, loadTenantMenus, parseTenantMenus, setTenantMenus, tenantMenus, type TenantMenuSet } from './tenantMenu';

const flat = (o: object, p = '', out: Record<string, string> = {}): Record<string, string> => {
  for (const [k, v] of Object.entries(o)) {
    const key = p ? `${p}.${k}` : k;
    if (v && typeof v === 'object') flat(v as object, key, out);
    else out[key] = String(v);
  }
  return out;
};
const EN = flat(en);
const ctx = { routes: NAV_ROUTES, areaIds: NAV_AREA_IDS, knownKey: (k: string) => k in EN };
const seat = (seatId: string, designation = 'Clerk'): SeatHolding => ({ seatId, seatName: seatId, designation, orgUnitName: 'Office', kind: 'SUBSTANTIVE', validFrom: '2026-04-01' });
const caller = (roles: Role[], seats: SeatHolding[] = [], tenantId = 'GOI.FIN', permissions: string[] = []): Me => ({ userId: 'u', displayName: 'U', tenantId, roles, permissions, seats });
const routes = (areas: ReturnType<typeof visibleNav>) => areas.flatMap((a) => a.sections.flatMap((s) => s.items.map((i) => i.to)));
const labels = (areas: ReturnType<typeof visibleNav>) => areas.flatMap((a) => a.sections.flatMap((s) => s.items.map((i) => i.label)));

const VALID = {
  schema: 'sangam.tenant-menu/1',
  tenants: {
    'GOI.FIN': {
      fullMenu: { roles: ['ADMIN'] },
      areas: [
        { id: 'ifmsFlow', label: 'menu.tenant.flow.title', icon: 'inbox', zone: 'act', order: 1 },
        { id: 'treasury', label: 'menu.tenant.treasury.title', icon: 'account_balance', zone: 'act', order: 2 },
        { id: 'find', hidden: true },
      ],
      items: {
        '/tasks': { area: 'ifmsFlow', label: 'menu.tenant.inbox.label', order: 1 },
        '/cases': { area: 'ifmsFlow', label: 'menu.tenant.bills.label', order: 2 },
        '/m/ledger': { hidden: true },
        '/m/billing': { hidden: true },
        '/field': { hidden: true },
        '/m/rosters': { area: 'treasury', when: { seats: ['TR-'] } },
      },
      strings: {
        en: { 'menu.tenant.flow.title': 'Work Flow', 'menu.tenant.treasury.title': 'Treasury', 'menu.tenant.inbox.label': 'Inbox', 'menu.tenant.bills.label': 'My bills', 'task.currencyInvalid': 'Enter INR.' },
        hi: { 'menu.tenant.inbox.label': 'इनबॉक्स' },
      },
      badges: { sandbox: false },
    },
  },
};
const parsed = () => parseTenantMenus(structuredClone(VALID), ctx);

afterEach(() => setTenantMenus(null));

describe('SD-651 tenant menu manifest', () => {
  it('no manifest: the default menu, unchanged, for every tenant', () => {
    expect(tenantMenus()).toBeNull();
    const m = caller(['TASK_USER']);
    expect(visibleNav(m)).toEqual(visibleNav({ roles: m.roles, permissions: m.permissions }, undefined, null));
    expect(routes(visibleNav(m))).toContain('/m/ledger');
  });

  it('a manifest for another tenant leaves this tenant on the default menu', () => {
    const set = parsed();
    expect(routes(visibleNav(caller(['TASK_USER'], [], 'OTHER.T'), undefined, set))).toEqual(routes(visibleNav(caller(['TASK_USER'], [], 'OTHER.T'), undefined, null)));
  });

  it('a valid manifest applies: groups, order, labels, hidden entries, seat condition', () => {
    const set = parsed();
    const office = visibleNav(caller(['TASK_USER'], [seat('PHE-DDO-0301.DDO-BILL-MAKER')]), undefined, set);
    expect(office[0].id).toBe('ifmsFlow');
    expect(office[0].sections[0].items.map((i) => i.to)).toEqual(['/tasks', '/cases']);
    expect(labels(office)).toContain('menu.tenant.inbox.label');
    const r = routes(office);
    for (const gone of ['/m/ledger', '/m/billing', '/field', '/m/case-files', '/documents', '/m/rosters']) expect(r).not.toContain(gone);
    expect(r).toContain('/start');
    // treasury seat sees Rosters, in the Treasury group
    const trs = visibleNav(caller(['TASK_USER'], [seat('TR-JOD-01.TO', 'Treasury Officer')]), undefined, set);
    expect(trs.find((a) => a.id === 'treasury')?.sections[0].items.map((i) => i.to)).toEqual(['/m/rosters']);
  });

  it('the fullMenu role keeps the whole default menu', () => {
    const set = parsed();
    const admin = caller(['TASK_USER', 'ADMIN']);
    expect(visibleNav(admin, undefined, set)).toEqual(visibleNav(admin, undefined, null));
  });

  it('tenant strings are applied and restored; the sandbox badge switch is read', () => {
    const store: Record<string, string> = { 'en|task.currencyInvalid': 'EUR or INR' };
    const i18n = { getResource: (l: string, _n: string, k: string) => store[`${l}|${k}`], addResource: (l: string, _n: string, k: string, v: string) => (store[`${l}|${k}`] = v) };
    const t = parsed().tenants['GOI.FIN'];
    applyTenantStrings(i18n, t);
    expect(store['en|task.currencyInvalid']).toBe('Enter INR.');
    expect(store['hi|menu.tenant.inbox.label']).toBe('इनबॉक्स');
    applyTenantStrings(i18n, null);
    expect(store['en|task.currencyInvalid']).toBe('EUR or INR');
    expect(t.badges?.sandbox).toBe(false);
  });

  const bad: [string, (v: typeof VALID) => unknown][] = [
    ['wrong schema', (v) => ({ ...v, schema: 'x/2' })],
    ['unknown top field', (v) => ({ ...v, extra: 1 })],
    ['unknown route', (v) => ((v.tenants['GOI.FIN'].items as Record<string, unknown>)['/not/a/route'] = { hidden: true }, v)],
    ['unknown area', (v) => ((v.tenants['GOI.FIN'].items['/tasks'] as Record<string, unknown>).area = 'nowhere', v)],
    ['label with no text', (v) => ((v.tenants['GOI.FIN'].items['/tasks'] as Record<string, unknown>).label = 'menu.tenant.missing', v)],
    ['unknown role', (v) => ((v.tenants['GOI.FIN'].fullMenu.roles as string[]) = ['GOD'], v)],
    ['access smuggled in', (v) => ((v.tenants['GOI.FIN'].items['/tasks'] as Record<string, unknown>).access = { roles: [], perms: [] }, v)],
    ['hides every entry', (v) => ({ ...v, tenants: { 'GOI.FIN': { items: Object.fromEntries([...NAV_ROUTES].map((r) => [r, { hidden: true }])) } } })],
    ['not an object', () => '[]'],
  ];
  for (const [name, mutate] of bad)
    it(`an invalid manifest is rejected (${name})`, () => {
      expect(() => parseTenantMenus(mutate(structuredClone(VALID)), ctx)).toThrow();
    });

  it('an invalid file falls back: default menu, error logged, never a blank menu', async () => {
    const err = vi.spyOn(console, 'error').mockImplementation(() => {});
    const body = structuredClone(VALID) as unknown as { tenants: Record<string, { items: Record<string, unknown> }> };
    body.tenants['GOI.FIN'].items['/nope'] = { hidden: true };
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify(body), { status: 200 })));
    expect(await loadTenantMenus('/sangam/tenant-menu.json', ctx)).toBeNull();
    expect(err).toHaveBeenCalledWith(expect.stringContaining('/nope'));
    const m = caller(['TASK_USER']);
    expect(routes(visibleNav(m)).length).toBeGreaterThan(0);
    expect(visibleNav(m)).toEqual(visibleNav(m, undefined, null));
    vi.stubGlobal('fetch', vi.fn(async () => new Response('not json', { status: 200 })));
    expect(await loadTenantMenus('/sangam/tenant-menu.json', ctx)).toBeNull();
    vi.stubGlobal('fetch', vi.fn(async () => new Response('', { status: 404 })));
    expect(await loadTenantMenus('/sangam/tenant-menu.json', ctx)).toBeNull();
    vi.unstubAllGlobals();
    err.mockRestore();
  });

  it('a valid file loads', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify(VALID), { status: 200 })));
    expect((await loadTenantMenus('/sangam/tenant-menu.json', ctx))?.tenants['GOI.FIN']).toBeTruthy();
    vi.unstubAllGlobals();
  });

  it('planted proof: a manifest that moves or adds an admin-only entry into a user group never shows it to a task user', () => {
    const planted = structuredClone(VALID) as unknown as TenantMenuSet & { tenants: Record<string, Record<string, unknown>> };
    const t = planted.tenants['GOI.FIN'] as unknown as { items: Record<string, unknown>; add?: unknown[] };
    t.items['/admin/users'] = { area: 'ifmsFlow' };
    t.add = [{ to: '/admin/policies', label: 'menu.tenant.inbox.label', area: 'ifmsFlow' }];
    const set = parseTenantMenus(planted, ctx);
    const user = routes(visibleNav(caller(['TASK_USER']), undefined, set));
    expect(user).not.toContain('/admin/users');
    expect(user).not.toContain('/admin/policies');
    // the same manifest with the rule removed would leak: prove the check is what stops it (seat-less admin sees both)
    const admin = routes(visibleNav(caller(['ADMIN']), undefined, { ...set, tenants: { 'GOI.FIN': { ...set.tenants['GOI.FIN'], fullMenu: undefined } } }));
    expect(admin).toContain('/admin/users');
    expect(admin).toContain('/admin/policies');
  });
});
