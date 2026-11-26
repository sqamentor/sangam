// @vitest-environment node
// SPDX-License-Identifier: Apache-2.0
import { describe, expect, it } from 'vitest';
import { wrapFocus } from './focusTrap';

// SD-428 finding 3. Planted failure: FOCUS_PLANT=1 expects Tab on the last item to leave the drawer (null).
const planted = (globalThis as { process?: { env: Record<string, string | undefined> } }).process?.env['FOCUS_PLANT'] === '1';

describe('menu drawer focus trap', () => {
  const items = ['home', 'bills', 'payments'];
  it('Tab on the last item wraps to the first', () => {
    expect(wrapFocus(items, 'payments', false)).toBe(planted ? null : 'home');
  });
  it('Shift+Tab on the first item wraps to the last', () => {
    expect(wrapFocus(items, 'home', true)).toBe('payments');
  });
  it('Tab in the middle is left to the browser', () => {
    expect(wrapFocus(items, 'bills', false)).toBeNull();
    expect(wrapFocus(items, 'bills', true)).toBeNull();
  });
  it('focus outside the drawer is brought back', () => {
    expect(wrapFocus(items, 'menu-button', false)).toBe('home');
    expect(wrapFocus(items, null, true)).toBe('payments');
  });
  it('an empty drawer does nothing', () => {
    expect(wrapFocus([], 'x', false)).toBeNull();
  });
});