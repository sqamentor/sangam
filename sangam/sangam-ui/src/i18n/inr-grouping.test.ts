// @vitest-environment jsdom
// SPDX-License-Identifier: Apache-2.0
// SD-621 slice 4: a tenant whose profile says INR with 3-then-2 grouping sees rupee amounts in lakh/crore grouping.
// The grouping is tenant data (profile locale.grouping), never code (SD-579/580). Planted failure: INR_PLANT=1 expects
// the Western grouping, which this test must refuse.
import { beforeAll, beforeEach, describe, expect, it } from 'vitest';
import i18n, { fmtMoney, fmtMoneyAmount, fmtNumber, initI18n, setTenantLocale } from './index';

const planted = (globalThis as { process?: { env: Record<string, string | undefined> } }).process?.env['INR_PLANT'] === '1';
const digits = (s: string) => s.replace(/[^\d,.]/g, '');

beforeAll(() => {
  initI18n('en');
});
beforeEach(() => {
  setTenantLocale({ currency: 'INR', grouping: { first: 3, rest: 2 } });
  void i18n.changeLanguage('en');
});

describe('rupee amounts in lakh/crore grouping for an INR tenant', () => {
  it('shows 1234567 as ₹12,34,567', () => {
    const s = fmtMoney(1234567);
    expect(s).toMatch(/₹/);
    expect(digits(s)).toMatch(planted ? /^1,234,567(\.00)?$/ : /^12,34,567(\.00)?$/);
  });
  it('groups crore amounts from decimal text without a float', () => {
    expect(digits(fmtMoney('123456789.50'))).toBe('12,34,56,789.50');
  });
  it('a task amount (MoneyAmount text with its currency) shows 12,34,567.00', () => {
    expect(digits(fmtMoneyAmount('1234567.00', 'INR'))).toBe('12,34,567.00');
  });
  it('groups plain counts the same way', () => {
    expect(fmtNumber(1234567)).toBe('12,34,567');
  });
  it('a tenant without the grouping keeps the locale default', () => {
    setTenantLocale({ currency: 'INR' });
    expect(digits(fmtMoney(1234567))).not.toMatch(/^12,34,567/);
  });
});