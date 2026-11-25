// SPDX-License-Identifier: Apache-2.0
/**
 * UX4G colour mode (owner decisions SD-605, SD-614): the kit switches its semantic tokens on `data-mode="dark"` on
 * <html>. The viewer picks Light, Dark or System; System follows `prefers-color-scheme` and changes with it. The choice
 * is a per-viewer convenience kept in localStorage (a blocked store falls back to System).
 */
export type ThemeChoice = 'light' | 'dark' | 'system';
export const THEME_CHOICES: readonly ThemeChoice[] = ['light', 'dark', 'system'];
const KEY = 'sangam.theme';

export function storedTheme(): ThemeChoice {
  try {
    const v = globalThis.localStorage?.getItem(KEY);
    return v === 'light' || v === 'dark' || v === 'system' ? v : 'system';
  } catch {
    return 'system';
  }
}

const systemDark = (): boolean => {
  try {
    return globalThis.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false;
  } catch {
    return false;
  }
};

/** The mode written on <html> for a choice. */
export const modeFor = (c: ThemeChoice, dark = systemDark()): 'light' | 'dark' => (c === 'system' ? (dark ? 'dark' : 'light') : c);

let unwatch: (() => void) | null = null;

/** Writes data-mode on <html>, stores the choice, and (for System) follows later changes of the system setting. */
export function applyTheme(c: ThemeChoice = storedTheme(), doc: Document = document): void {
  doc.documentElement.setAttribute('data-mode', modeFor(c));
  try {
    globalThis.localStorage?.setItem(KEY, c);
  } catch {
    /* blocked storage: the choice lasts for this page only */
  }
  unwatch?.();
  unwatch = null;
  if (c === 'system') {
    const mq = globalThis.matchMedia?.('(prefers-color-scheme: dark)');
    if (mq?.addEventListener) {
      const on = () => doc.documentElement.setAttribute('data-mode', modeFor('system', mq.matches));
      mq.addEventListener('change', on);
      unwatch = () => mq.removeEventListener('change', on);
    }
  }
}
