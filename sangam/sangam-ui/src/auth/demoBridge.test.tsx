// @vitest-environment jsdom
// SPDX-License-Identifier: Apache-2.0
/**
 * SD-630 / SD-631: the OneIFMS demo token bridge and the header's back link.
 * - config: demoBridge only as a same-origin path (off by default); homeUrl a same-origin path or https URL, else "/".
 * - AuthProvider: with a bridge configured and a token from it, the user is signed in with no OIDC redirect; with the
 *   bridge off or refusing (403), the normal sign-in screen shows and nothing is signed in.
 */
import { afterEach, beforeAll, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor } from '@testing-library/react';

const api = vi.hoisted(() => ({ get: vi.fn() }));
vi.mock('../api/client', async (orig) => {
  const real = await orig<typeof import('../api/client')>();
  return { ...real, http: { ...real.http, get: api.get } };
});

import { initI18n, tr } from '../i18n';
import { SignIn } from '../areas/auth/SignIn';
import { MemoryRouter } from 'react-router-dom';
import { demoBridge, homeUrl, normalise, setConfig } from '../config';
import { AuthProvider, useAuth } from './AuthProvider';
import { bridgeActive, clearBridge } from './demoBridge';

const ME = { userId: 'u1', displayName: 'Harish Mathur', tenantId: 't1', roles: ['TASK_USER'], seats: [{ seatId: 's1', seatName: 'SO', designation: 'SO', orgUnitName: 'U', kind: 'SUBSTANTIVE', validFrom: '2026-01-01' }] };
const JWT = 'eyJhbGciOiJub25lIn0.eyJzdWIiOiJ1MSJ9.sig';
const json = (body: unknown, status: number) => new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

function Shell() {
  const { status, me } = useAuth();
  return <output data-testid="status">{status === 'authenticated' ? `in:${me?.displayName}` : status}</output>;
}

/** What App renders when nobody is signed in (App.tsx: status !== 'authenticated' gives SignIn). */
function SignInWhenOut() {
  const { status } = useAuth();
  return status === 'loading' ? <output>loading</output> : status === 'authenticated' ? <output>in</output> : <SignIn />;
}

beforeAll(async () => {
  await initI18n('en');
});

afterEach(() => {
  cleanup();
  clearBridge();
  vi.unstubAllGlobals();
  api.get.mockReset();
  window.sessionStorage.clear();
});

describe('config: homeUrl and demoBridge (SD-630, SD-631)', () => {
  it('homeUrl defaults to the same-origin root and refuses unsafe targets', () => {
    expect(normalise({}).homeUrl).toBe('/');
    expect(homeUrl('/')).toBe('/');
    expect(homeUrl('/home?x=1')).toBe('/home?x=1');
    expect(homeUrl('https://demo.ifms.dev/')).toBe('https://demo.ifms.dev/');
    for (const bad of ['//evil.example', '/\\evil.example', 'http://demo.ifms.dev/', 'javascript:alert(1)', 'https://u:p@x.example/', 42, null]) {
      expect(homeUrl(bad)).toBe('/');
    }
  });

  it('demoBridge is off by default and only a same-origin path', () => {
    expect(normalise({}).demoBridge).toBe('');
    expect(demoBridge('/bff/demo/sangam/token')).toBe('/bff/demo/sangam/token');
    for (const bad of ['https://x.example/token', '//x.example/t', '/a/../b', 'token', '/a b', '']) {
      expect(demoBridge(bad)).toBe('');
    }
  });
});

describe('AuthProvider with the demo bridge (SD-631)', () => {
  const base = { environment: 'demo', authMode: 'oidc' as const, oidc: { issuer: 'https://idp.example/realms/r', clientId: 'sangam-ui' } };

  it('signs in as the bridge user with no redirect', async () => {
    setConfig({ ...base, demoBridge: '/bff/demo/sangam/token' });
    const fetchMock = vi.fn(async (url: string) =>
      url === '/bff/demo/sangam/token' ? json({ accessToken: JWT, expiresAt: new Date(Date.now() + 300_000).toISOString() }, 200) : json({}, 404),
    );
    vi.stubGlobal('fetch', fetchMock);
    api.get.mockResolvedValue(ME);
    render(<AuthProvider><Shell /></AuthProvider>);
    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('in:Harish Mathur'));
    expect(bridgeActive()).toBe(true);
    expect(fetchMock).toHaveBeenCalledWith('/bff/demo/sangam/token', expect.objectContaining({ credentials: 'same-origin' }));
  });

  it('drops a seat kept for the previous demo user and takes the new user\'s seat', async () => {
    setConfig({ ...base, demoBridge: '/bff/demo/sangam/token' });
    window.sessionStorage.setItem('sangam.seat', 'seat-of-previous-user');
    vi.stubGlobal('fetch', vi.fn(async () => json({ accessToken: JWT, expiresAt: new Date(Date.now() + 300_000).toISOString() }, 200)));
    api.get.mockResolvedValue(ME);
    render(<AuthProvider><Shell /></AuthProvider>);
    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('in:Harish Mathur'));
    await waitFor(() => expect(window.sessionStorage.getItem('sangam.seat')).toBe('s1'));
  });

  it('follows the OneIFMS role switcher: on focus a different bridge user reloads the session', async () => {
    setConfig({ ...base, demoBridge: '/bff/demo/sangam/token' });
    const jwtOf = (sub: string) => `eyJhbGciOiJub25lIn0.${btoa(JSON.stringify({ sub, preferred_username: sub })).replace(/=+$/, '')}.sig`;
    let current = 'pawan.tanwar';
    vi.stubGlobal('fetch', vi.fn(async () => json({ accessToken: jwtOf(current), expiresAt: new Date(Date.now() + 300_000).toISOString() }, 200)));
    api.get.mockImplementation(async () => ({ ...ME, userId: current, displayName: current }));
    render(<AuthProvider><Shell /></AuthProvider>);
    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('in:pawan.tanwar'));
    for (const next of ['saroj.shekhawat', 'vandana.ranawat']) {
      current = next; // the role was switched in OneIFMS (another tab)
      window.dispatchEvent(new Event('focus'));
      await waitFor(() => expect(screen.getByTestId('status').textContent).toBe(`in:${next}`));
    }
    // the same user on focus: no reload of the session
    const calls = api.get.mock.calls.length;
    window.dispatchEvent(new Event('focus'));
    await new Promise((r) => setTimeout(r, 50));
    expect(api.get.mock.calls.length).toBe(calls);
  });

  it('stays signed out when the bridge refuses (outside a demo)', async () => {
    setConfig({ ...base, demoBridge: '/bff/demo/sangam/token' });
    vi.stubGlobal('fetch', vi.fn(async () => json({ code: 'DEMO_LOGIN_NOT_ALLOWED' }, 403)));
    render(<AuthProvider><Shell /></AuthProvider>);
    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('anonymous'));
    expect(bridgeActive()).toBe(false);
    expect(api.get).not.toHaveBeenCalled();
  });

  it('never leaves a blank page: a refused bridge shows "pick a user on OneIFMS first" with a link home', async () => {
    setConfig({ ...base, demoBridge: '/bff/demo/sangam/token', homeUrl: '/' });
    vi.stubGlobal('fetch', vi.fn(async () => json({ code: 'UNAUTHENTICATED' }, 401)));
    window.history.replaceState(null, '', '/m/rosters');
    const { container } = render(<MemoryRouter><AuthProvider><SignInWhenOut /></AuthProvider></MemoryRouter>);
    await waitFor(() => expect(screen.getByTestId('bridge-refused')).toBeTruthy());
    expect(container.textContent?.trim().length ?? 0).toBeGreaterThan(20);
    expect(screen.getByRole('heading', { level: 1 }).textContent).toBe(tr('auth.bridgeTitle'));
    expect(screen.getByTestId('bridge-home').getAttribute('href')).toBe('/');
    // the provider's sign-in (unreachable on this route) is not offered in its place
    expect(screen.queryByText(tr('auth.signInSso'))).toBeNull();
    window.history.replaceState(null, '', '/');
  });

  it('never calls the bridge when it is not configured', async () => {
    setConfig(base);
    const fetchMock = vi.fn(async (_url: string) => json({}, 404));
    vi.stubGlobal('fetch', fetchMock);
    render(<AuthProvider><Shell /></AuthProvider>);
    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('anonymous'));
    expect(fetchMock.mock.calls.some((c) => String(c[0]).includes('/bff/'))).toBe(false);
  });
});
