// Sweep crawler (lane R7-ui): visits every UI route, follows in-app links, clicks every tab, and records every API
// answer >= 400, every console error and every visible error notice. Token: the h2 profile's documented dev default,
// read from the yaml (never printed).
import { createRequire } from 'node:module';
import { readFileSync, writeFileSync } from 'node:fs';
const require = createRequire('D:/sgw/r7-ui/sangam/sangam-ui/package.json');
const { chromium } = require('@playwright/test');

const BASE = process.env.UI ?? 'http://localhost:5273';
const OUT = process.env.OUT ?? 'D:/sgw/r7ui-run/crawl.json';
const yaml = readFileSync('D:/sgw/r7-ui/sangam/sangam-server/src/main/resources/application-h2.yaml', 'utf8');
const TOKEN = /SANGAM_DEV_TOKEN:([^}]+)}/.exec(yaml)[1];
const app = readFileSync('D:/sgw/r7-ui/sangam/sangam-ui/src/app/App.tsx', 'utf8');
const routes = [...app.matchAll(/path="([^"]+)"|\{m\('([^']+)'/g)].map((m) => m[1] ?? m[2]).filter((p) => !p.includes(':') && p !== '*');
const extra = (process.env.EXTRA ?? '').split(',').filter(Boolean);
const MAX_PER_PATTERN = Number(process.env.PER ?? 2);
const MAX_PAGES = Number(process.env.MAX ?? 400);

const pattern = (p) => p.split('?')[0].replace(/\/[^/]*\d[^/]*(?=\/|$)/g, '/:x');
const findings = [];
const visited = new Set();
const perPattern = new Map();
const queue = [...routes, ...extra];

const browser = await chromium.launch({ executablePath: process.env.LOCALAPPDATA + '/ms-playwright/chromium_headless_shell-1243/chrome-headless-shell-win64/chrome-headless-shell.exe' });
const ctx = await browser.newContext({ locale: 'en-GB', timezoneId: 'UTC' });
await ctx.addInitScript((t) => window.sessionStorage.setItem('sangam.devToken', t), TOKEN);
const page = await ctx.newPage();
let current = '';
page.on('response', async (r) => {
  const u = new URL(r.url());
  if (!u.pathname.startsWith('/api/') && !u.pathname.startsWith('/engine-rest')) return;
  if (r.status() >= 400) {
    let body = '';
    try { body = (await r.text()).slice(0, 300); } catch { /* */ }
    findings.push({ kind: 'http', page: current, status: r.status(), method: r.request().method(), url: u.pathname + u.search, accept: r.request().headers()['accept'], body });
  }
});
page.on('console', (m) => { if (m.type() === 'error') findings.push({ kind: 'console', page: current, text: m.text().slice(0, 300) }); });
page.on('pageerror', (e) => findings.push({ kind: 'pageerror', page: current, text: String(e).slice(0, 300) }));

const ERR = /Something went wrong|Not available for your current seat|Request failed|Network error|could not|cannot be shown|failed/i;
async function scan(label) {
  await page.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => undefined);
  await page.waitForTimeout(300);
  const alerts = await page.$$eval('[role=alert], .problem, .notice', (els) => els.map((e) => e.textContent?.trim()).filter(Boolean)).catch(() => []);
  for (const a of alerts) if (ERR.test(a)) findings.push({ kind: 'ui', page: label, text: a.slice(0, 300) });
  const h1 = await page.$$eval('h1', (els) => els.map((e) => e.textContent?.trim())).catch(() => []);
  for (const h of h1) if (ERR.test(h ?? '')) findings.push({ kind: 'ui-title', page: label, text: h });
}

while (queue.length && visited.size < MAX_PAGES) {
  const path = queue.shift();
  if (visited.has(path)) continue;
  const pat = pattern(path);
  const n = perPattern.get(pat) ?? 0;
  if (n >= MAX_PER_PATTERN) continue;
  perPattern.set(pat, n + 1);
  visited.add(path);
  current = path;
  try {
    await page.goto(BASE + path, { waitUntil: 'domcontentloaded', timeout: 30000 });
  } catch (e) { findings.push({ kind: 'nav', page: path, text: String(e).slice(0, 200) }); continue; }
  await scan(path);
  // tabs
  const tabs = await page.$$('[role=tab]');
  for (let i = 0; i < tabs.length && i < 15; i++) {
    const all = await page.$$('[role=tab]');
    if (!all[i]) break;
    const name = (await all[i].textContent())?.trim();
    current = `${path} [tab ${name}]`;
    await all[i].click().catch(() => undefined);
    await scan(current);
  }
  current = path;
  const links = await page.$$eval('a[href^="/"]', (as) => as.map((a) => a.getAttribute('href'))).catch(() => []);
  for (const l of links) if (l && !visited.has(l) && !l.startsWith('/api') && !l.startsWith('/engine-rest')) queue.push(l);
}
writeFileSync(OUT, JSON.stringify({ visited: [...visited], findings }, null, 1));
console.log(`visited ${visited.size}, findings ${findings.length}`);
await browser.close();
