// SPDX-License-Identifier: Apache-2.0
// SD-428 finding 3: keyboard focus stays inside the mobile menu drawer while it is open (WCAG 2.4.3 focus order).
// Framework-free so the rule is tested without a browser: given the focusable items in order, the focused one and the
// Tab direction, it returns the item to move to when focus would leave the drawer, or null to let the browser move.

export const FOCUSABLE =
  'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), summary, [tabindex]:not([tabindex="-1"])';

export function wrapFocus<T>(items: readonly T[], active: T | null | undefined, backwards: boolean): T | null {
  if (!items.length) return null;
  const first = items[0];
  const last = items[items.length - 1];
  const i = active === null || active === undefined ? -1 : items.indexOf(active);
  if (i < 0) return backwards ? last : first; // focus is outside the drawer: bring it back
  if (backwards && i === 0) return last;
  if (!backwards && i === items.length - 1) return first;
  return null;
}

/** Keydown handler body: keeps Tab inside `container`. Returns true when it moved the focus. */
export function trapTab(container: Element | null, e: Pick<KeyboardEvent, 'key' | 'shiftKey' | 'preventDefault'>, doc: Document): boolean {
  if (!container || e.key !== 'Tab') return false;
  const items = Array.from(container.querySelectorAll<HTMLElement>(FOCUSABLE)).filter((el) => el.getClientRects().length > 0);
  const target = wrapFocus(items, doc.activeElement as HTMLElement | null, e.shiftKey);
  if (!target) return false;
  e.preventDefault();
  target.focus();
  return true;
}