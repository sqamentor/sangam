// SPDX-License-Identifier: Apache-2.0
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
// Fonts (owner decisions 120, 121): the approved deploy/fonts Noto TTFs are copied into the build as /fonts/noto/
// (scripts/deploy-fonts.mjs) and declared by applyFonts(), so Devanagari renders offline (air-gapped, no CDN).
// UX4G 3.4.0 kit (owner decisions SD-605, SD-617), vendored and hash-listed in vendor/ux4g/3.4.0/SHA256SUMS; its fonts
// and assets are bundled by Vite (no CDN). Then the generic Sangam overrides, then Sangam's own styles.
import '../vendor/ux4g/3.4.0/ux4g.css';
import './theme-sangam.css';
import './styles.css';
import { applyTheme } from './theme';
import { loadConfig } from './config';
import { applyFonts } from './fonts';
import { initI18n } from './i18n';
import { AuthProvider } from './auth/AuthProvider';
import { SeatContextGuard } from './auth/SeatContextGuard';
import { App } from './app/App';
import { NAV_AREA_IDS, NAV_ROUTES } from './app/nav';
import { loadTenantMenus } from './app/tenantMenu';
import i18n from 'i18next';

async function boot() {
  applyTheme();
  const cfg = await loadConfig();
  await applyFonts(cfg.fonts);
  initI18n(cfg.defaultLanguage);
  // SD-651: the tenant menu manifest; any failure leaves the default menu (logged).
  await loadTenantMenus(cfg.tenantMenu, { routes: NAV_ROUTES, areaIds: NAV_AREA_IDS, knownKey: (k) => typeof i18n.getResource('en', 'translation', k) === 'string' });
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <AuthProvider>
        <SeatContextGuard>
          <App />
        </SeatContextGuard>
      </AuthProvider>
    </StrictMode>,
  );
}

void boot();
