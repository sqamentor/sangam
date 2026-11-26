// SPDX-License-Identifier: Apache-2.0
// Runs in the node environment with a small store and <html> stand-in, so it needs no jsdom.
import { describe, expect, it, beforeEach } from 'vitest';
import { applyTheme, modeFor, storedTheme } from './theme';

const store = new Map<string, string>();
(globalThis as unknown as { localStorage: Storage }).localStorage = {
  getItem: (k: string) => store.get(k) ?? null,
  setItem: (k: string, v: string) => void store.set(k, v),
  removeItem: (k: string) => void store.delete(k),
  clear: () => store.clear(),
  key: () => null,
  length: 0,
};
const attrs = new Map<string, string>();
const doc = { documentElement: { setAttribute: (k: string, v: string) => void attrs.set(k, v) } } as unknown as Document;

describe('UX4G colour mode', () => {
  beforeEach(() => {
    store.clear();
    attrs.clear();
  });
  it('System follows the system setting', () => {
    expect(modeFor('system', true)).toBe('dark');
    expect(modeFor('system', false)).toBe('light');
    expect(modeFor('dark', false)).toBe('dark');
  });
  it('writes data-mode on <html> and keeps the choice', () => {
    applyTheme('dark', doc);
    expect(attrs.get('data-mode')).toBe('dark');
    expect(storedTheme()).toBe('dark');
    applyTheme('light', doc);
    expect(attrs.get('data-mode')).toBe('light');
  });
  it('planted: an unknown stored value falls back to System', () => {
    store.set('sangam.theme', '<script>');
    expect(storedTheme()).toBe('system');
  });
});
