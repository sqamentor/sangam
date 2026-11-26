// @vitest-environment jsdom
// SPDX-License-Identifier: Apache-2.0
/**
 * SD-630: the banner's "← OneIFMS" link goes back to the host application. Its target is /config.json homeUrl,
 * the same-origin root "/" when not set; its text and accessible name come from i18n (English and Hindi).
 */
import { afterEach, beforeAll, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import type { Role } from '../api/types';
import { setConfig } from '../config';
import { initI18n, tr } from '../i18n';
import hi from '../i18n/locales/hi.json';

vi.mock('../auth/AuthProvider', async (orig) => {
  const real = await orig<typeof import('../auth/AuthProvider')>();
  return {
    ...real,
    useAuth: () => ({
      status: 'authenticated',
      me: { userId: 'p1', displayName: 'P', tenantId: 't', roles: ['TASK_USER'], seats: [] },
      seat: null,
      hasRole: (...r: Role[]) => r.includes('TASK_USER' as Role),
      can: () => true,
      logout: () => undefined,
    }),
  };
});
vi.mock('../auth/IdleSession', () => ({ IdleSession: () => null }));

import { App } from './App';

beforeAll(async () => {
  await initI18n('en');
});

afterEach(() => {
  cleanup();
  window.history.replaceState(null, '', '/');
});

async function link(homeUrl?: string): Promise<HTMLAnchorElement> {
  setConfig({ authMode: 'oidc', environment: 'demo', oidc: { issuer: 'https://idp.example/realms/r', clientId: 'sangam-ui' }, ...(homeUrl === undefined ? {} : { homeUrl }) });
  window.history.replaceState(null, '', '/welcome');
  render(<App />);
  return (await waitFor(() => screen.getByTestId('home-link'))) as HTMLAnchorElement;
}

it('defaults to the same-origin root, with the i18n text and name', async () => {
  const a = await link();
  expect(a.getAttribute('href')).toBe('/');
  expect(a.textContent).toBe(tr('app.backToHome'));
  expect(a.getAttribute('aria-label')).toBe(tr('app.backToHomeLabel'));
  expect(a.textContent).toContain('OneIFMS');
}, 30_000);

it('follows the configured target, and refuses an unsafe one', async () => {
  expect((await link('https://demo.ifms.dev/')).getAttribute('href')).toBe('https://demo.ifms.dev/');
  cleanup();
  expect((await link('//evil.example/')).getAttribute('href')).toBe('/');
}, 30_000);

it('has Hindi text', () => {
  expect(hi.app.backToHome).toContain('OneIFMS');
  expect(hi.app.backToHomeLabel).toMatch(/वापस/);
});
