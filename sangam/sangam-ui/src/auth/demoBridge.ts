// SPDX-License-Identifier: Apache-2.0
/**
 * SD-631 DEMO ONLY: the OneIFMS demo token bridge. When /config.json names demoBridge (a same-origin path, off by
 * default), the UI asks that path for the access token of the user picked in the OneIFMS demo role dropdown, so
 * Sangam opens as that user with no second login. The answer is used only when it is a 200 with a token and a
 * future expiry; anything else (403 outside a demo, 401 without a demo session, a network error) means "no bridge",
 * and the normal OIDC sign-in runs as before. The token is held in memory only and fetched again shortly before it
 * ends. The server still validates every token (issuer, audience, signature, expiry); this changes no check.
 */
import { config } from '../config';

interface Held {
  token: string;
  expiresAt: number;
}

/** Fetched again this many milliseconds before the token ends. */
const EARLY_MS = 30_000;

let held: Held | null = null;
let inFlight: Promise<string | null> | null = null;
let active = false;
/** The last bridge call gave no token (no OneIFMS demo session, expired, or not reachable). */
let refused = false;

/**
 * True when the bridge is configured and its last answer was not a token: the sign-in screen then says to pick a
 * user on OneIFMS first (SD-631 defect: never a blank page).
 */
export function bridgeRefused(): boolean {
  return !!config().demoBridge && refused;
}

/** True once the bridge has given a token in this page (the session is a demo bridge session). */
export function bridgeActive(): boolean {
  return active;
}

/** Forgets the bridge token (sign-out, idle end). */
export function clearBridge(): void {
  held = null;
  active = false;
  refused = false;
}

async function fetchToken(path: string): Promise<string | null> {
  try {
    const res = await fetch(path, { credentials: 'same-origin', cache: 'no-store', headers: { Accept: 'application/json' } });
    if (res.status !== 200) return null;
    const body = (await res.json()) as { accessToken?: unknown; expiresAt?: unknown };
    const token = typeof body.accessToken === 'string' && body.accessToken.split('.').length === 3 ? body.accessToken : null;
    const expiresAt = typeof body.expiresAt === 'string' ? Date.parse(body.expiresAt) : NaN;
    if (!token || !Number.isFinite(expiresAt) || expiresAt <= Date.now()) return null;
    held = { token, expiresAt };
    active = true;
    return token;
  } catch {
    return null;
  }
}

/** The bridge token, fetched when missing or about to end; null when the bridge is off or gives no token. */
export async function bridgeToken(): Promise<string | null> {
  const path = config().demoBridge;
  if (!path) return null;
  if (held && held.expiresAt - EARLY_MS > Date.now()) return held.token;
  if (!inFlight) {
    inFlight = fetchToken(path).finally(() => {
      inFlight = null;
    });
  }
  const t = await inFlight;
  if (!t) held = null;
  refused = !t;
  return t;
}

/** The user a token names: sub, else preferred_username ('' when unreadable). */
export function tokenSubject(token: string | null | undefined): string {
  if (!token || token.split('.').length !== 3) return '';
  try {
    const c = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))) as { sub?: unknown; preferred_username?: unknown };
    return typeof c.sub === 'string' ? c.sub : typeof c.preferred_username === 'string' ? c.preferred_username : '';
  } catch {
    return '';
  }
}

/**
 * SD-631: the OneIFMS role switcher may have changed the demo user since this page took its token (another tab,
 * the back button). Asks the bridge again, bypassing the held token, and answers whether the user is now different:
 * a different subject, a token where there was none, or no token where there was one. The new token (or none) is
 * then the held one.
 */
export async function bridgeUserChanged(): Promise<boolean> {
  const path = config().demoBridge;
  if (!path) return false;
  const before = held ? tokenSubject(held.token) : '';
  const wasRefused = refused;
  held = null;
  const t = await bridgeToken();
  const after = t ? tokenSubject(t) : '';
  if (!t) active = false;
  return after !== before || (wasRefused && !!t);
}