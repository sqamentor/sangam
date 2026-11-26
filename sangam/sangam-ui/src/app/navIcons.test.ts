// SPDX-License-Identifier: Apache-2.0
// UX4G (owner decision SD-605): every menu group names an icon as data (display only; visibility unchanged).
import { describe, expect, it } from 'vitest';
import { NAV } from './nav';

describe('menu icons are data', () => {
  it('every group names a Material Icons ligature', () => {
    expect(NAV.filter((a) => !/^[a-z0-9_]{2,40}$/.test(a.icon)).map((a) => a.id)).toEqual([]);
  });
});
