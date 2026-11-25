#!/usr/bin/env node
// SPDX-License-Identifier: Apache-2.0
// SD-616 / R-UX4G-THEME §6: WCAG 2.1 AA contrast gate for the UX4G tokens the shell uses, in light and dark.
// Reads the vendored kit (vendor/ux4g/3.4.0/ux4g.css) plus the Sangam overrides (src/theme-sangam.css),
// resolves var() chains, and checks each text/background pair (4.5:1) and each UI pair (3:1).
//   node scripts/ux4g-contrast.mjs            exit 0 = all pairs pass
//   node scripts/ux4g-contrast.mjs --planted  plants a failing pair (#777 on #fff text); exit 0 = the gate refused it
import { readFileSync, existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const files = [join(root, 'vendor/ux4g/3.4.0/ux4g.css'), join(root, 'src/theme-sangam.css')].filter(existsSync);

/** light / dark maps of custom properties from :root-like rules (later files win). */
function tokens(css) {
  const light = {}, dark = {};
  const rule = /([^{}]+)\{([^{}]*)\}/g;
  let m;
  while ((m = rule.exec(css))) {
    const sel = m[1].trim();
    const isDark = /data-mode=["']?dark/.test(sel) || /(^|,)\s*\.dark\b/.test(sel);
    const isRoot = /(^|,)\s*:root(\s*,|\s*$|\[data-mode)/.test(sel) || isDark;
    if (!isRoot) continue;
    for (const d of m[2].split(';')) {
      const i = d.indexOf(':');
      if (i < 0) continue;
      const k = d.slice(0, i).trim(), v = d.slice(i + 1).trim();
      if (!k.startsWith('--ux4g-')) continue;
      (isDark ? dark : light)[k] = v;
    }
  }
  return { light, dark };
}
const all = { light: {}, dark: {} };
for (const f of files) {
  const t = tokens(readFileSync(f, 'utf8').replace(/\/\*[\s\S]*?\*\//g, ''));
  Object.assign(all.light, t.light);
  Object.assign(all.dark, t.dark);
}
function resolve(name, mode, depth = 0) {
  if (depth > 20) return null;
  let v = (mode === 'dark' ? all.dark[name] : undefined) ?? all.light[name];
  if (!v) return null;
  const ref = /^var\((--[a-z0-9-]+)(?:,\s*([^)]+))?\)$/i.exec(v);
  if (ref) return resolve(ref[1], mode, depth + 1) ?? (ref[2] ?? null);
  return v;
}
function rgb(hex) {
  if (!hex || !/^#[0-9a-f]{3,8}$/i.test(hex)) return null;
  let h = hex.slice(1);
  if (h.length === 3) h = [...h].map((c) => c + c).join('');
  return [0, 2, 4].map((i) => parseInt(h.slice(i, i + 2), 16) / 255);
}
const lum = (c) => {
  const [r, g, b] = c.map((x) => (x <= 0.03928 ? x / 12.92 : ((x + 0.055) / 1.055) ** 2.4));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
};
export function ratio(a, b) {
  const [x, y] = [lum(a), lum(b)].sort((p, q) => q - p);
  return (x + 0.05) / (y + 0.05);
}

// [foreground token, background token, minimum, what]
const PAIRS = [
  ['--ux4g-text-brand-primary-default', '--ux4g-bg-neutral-elevated', 4.5, 'brand text / links on cards'],
  ['--ux4g-text-brand-primary-default', '--ux4g-bg-neutral', 4.5, 'brand text on page'],
  ['--ux4g-text-neutral-inverse', '--ux4g-bg-primary-strong', 4.5, 'text on primary (header, primary button)'],
  ['--ux4g-text-neutral-inverse', '--ux4g-bg-primary-strong-hover', 4.5, 'text on primary hover'],
  ['--ux4g-text-neutral-primary', '--ux4g-bg-neutral', 4.5, 'body text'],
  ['--ux4g-text-neutral-primary', '--ux4g-bg-neutral-elevated', 4.5, 'body text on cards'],
  ['--ux4g-text-neutral-secondary', '--ux4g-bg-neutral-elevated', 4.5, 'muted text on cards'],
  ['--ux4g-text-neutral-secondary', '--ux4g-bg-neutral', 4.5, 'muted text on page'],
  ['--ux4g-text-status-success', '--ux4g-bg-neutral-elevated', 4.5, 'success text'],
  ['--ux4g-text-status-error', '--ux4g-bg-neutral-elevated', 4.5, 'error text'],
  ['--ux4g-text-status-warning', '--ux4g-bg-neutral-elevated', 4.5, 'warning text'],
  ['--ux4g-text-status-info', '--ux4g-bg-neutral-elevated', 4.5, 'info text'],
  ['--ux4g-text-status-success', '--ux4g-bg-success-subtle', 4.5, 'success tag'],
  ['--ux4g-text-status-error', '--ux4g-bg-error-subtle', 4.5, 'error tag'],
  ['--ux4g-text-status-warning', '--ux4g-bg-warning-subtle', 4.5, 'warning tag'],
  ['--ux4g-text-status-info', '--ux4g-bg-info-subtle', 4.5, 'info tag'],
  ['--ux4g-border-color-primary-strong', '--ux4g-bg-neutral-elevated', 3, 'primary border / focus ring'],
  ['--ux4g-border-color-primary-strong', '--ux4g-bg-neutral', 3, 'focus ring on page'],
  ['--ux4g-text-neutral-inverse', '--ux4g-bg-error-strong', 4.5, 'count badge (bell)'],
];

const planted = process.argv.includes('--planted');
if (planted) {
  all.light['--ux4g-planted-fg'] = '#777777';
  all.light['--ux4g-planted-bg'] = '#ffffff';
  PAIRS.push(['--ux4g-planted-fg', '--ux4g-planted-bg', 4.5, 'PLANTED #777 on #fff']);
}
let fails = 0;
for (const mode of ['light', 'dark']) {
  for (const [fg, bg, min, what] of PAIRS) {
    const f = resolve(fg, mode), b = resolve(bg, mode);
    const cf = rgb(f), cb = rgb(b);
    if (!cf || !cb) {
      console.log(`FAIL ${mode} ${what}: cannot resolve ${fg}=${f} / ${bg}=${b}`);
      fails++;
      continue;
    }
    const r = ratio(cf, cb);
    const ok = r >= min;
    if (!ok) fails++;
    console.log(`${ok ? 'ok  ' : 'FAIL'} ${mode.padEnd(5)} ${r.toFixed(2).padStart(5)}:1 (min ${min}) ${f} on ${b}  ${what}`);
  }
}
if (planted) {
  console.log(fails ? `planted failure refused (${fails} failing pair(s))` : 'PLANTED PAIR NOT CAUGHT');
  process.exit(fails ? 0 : 1);
}
console.log(fails ? `${fails} pair(s) below WCAG AA` : 'all pairs meet WCAG 2.1 AA');
process.exit(fails ? 1 : 0);
