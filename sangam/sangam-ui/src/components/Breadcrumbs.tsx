// SPDX-License-Identifier: Apache-2.0
/**
 * UX-SPEC 6.1 (decision 397): Group > Entry > Item, built from the menu (nav.ts). The last item is the current page.
 * Rendered inside a router only: PageHeader leaves it out for embedded components and isolated tests.
 */
import { Link, useLocation } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { navLocate, navLocateFor, visibleNav } from '../app/nav';
import { menuCaller, menuShapeOf } from '../app/tenantMenu';

/** SD-651: with a tenant menu manifest the breadcrumb follows the caller's reshaped menu (labels, groups). */
function locate(pathname: string) {
  const me = menuCaller();
  return (me && menuShapeOf(me) && navLocateFor(pathname, visibleNav(me))) || navLocate(pathname);
}

export function Breadcrumbs({ current }: { current?: string }) {
  const { t } = useTranslation();
  const { pathname } = useLocation();
  const hit = locate(pathname);
  if (!hit || hit.area.id === 'help') return null;
  const atEntry = pathname === hit.item.to;
  const entry = t(hit.item.label);
  return (
    <nav aria-label={t('frame.breadcrumb')} className="breadcrumbs ux4g-breadcrumb ux4g-breadcrumb-divider">
      <ol>
        <li>{t(hit.area.label)}</li>
        <li>{atEntry ? <span aria-current="page">{entry}</span> : <Link to={hit.item.to}>{entry}</Link>}</li>
        {!atEntry && current && current !== entry && (
          <li>
            <span aria-current="page">{current}</span>
          </li>
        )}
      </ol>
    </nav>
  );
}

/**
 * The page's one-line "what this page is": the page's own description, else the menu entry's description when the
 * address is the entry itself. Rendered inside a router only (PageHeader checks).
 */
export function PageDescription({ given }: { given?: string }) {
  const { t } = useTranslation();
  const { pathname } = useLocation();
  const hit = locate(pathname);
  const text = given ?? (hit && hit.item.to === pathname ? t(hit.item.description) : undefined);
  return text ? <p className="muted">{text}</p> : null;
}
