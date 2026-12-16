import * as Sentry from '@sentry/react-native';
import type { Breadcrumb, ErrorEvent } from '@sentry/react-native';

import { publicConfig } from './publicConfig';

const dsn = publicConfig.sentryDsn;

/** Signed storage URLs and query strings can carry credentials or ids; keep only the path. */
function stripQuery(url: unknown): unknown {
  return typeof url === 'string' ? url.split('?')[0] : url;
}

/**
 * Crash reports carry no user, audio, answer text, e-mail or request bodies (SPEC 8): only the error, the stack
 * and the screen. Console output is dropped because it may contain anything.
 */
export function scrubEvent(event: ErrorEvent): ErrorEvent {
  // No user at all: crash data stays unlinked to the person (privacy label "not linked").
  const { user: _user, request, ...rest } = event;
  const scrubbed: ErrorEvent = { ...rest };
  if (request?.url) scrubbed.request = { url: stripQuery(request.url) as string };
  return scrubbed;
}

export function scrubBreadcrumb(crumb: Breadcrumb): Breadcrumb | null {
  if (crumb.category === 'console') return null;
  if (crumb.category === 'fetch' || crumb.category === 'xhr' || crumb.type === 'http') {
    const data = crumb.data ?? {};
    return { ...crumb, data: { url: stripQuery(data.url), method: data.method, status_code: data.status_code } };
  }
  return { ...crumb, message: crumb.category === 'navigation' ? crumb.message : undefined, data: undefined };
}

/** Off unless EXPO_PUBLIC_SENTRY_DSN is set at build time. */
export function initErrorReporting(): void {
  if (!dsn) return;
  Sentry.init({
    dsn,
    sendDefaultPii: false,
    attachScreenshot: false,
    attachViewHierarchy: false,
    tracesSampleRate: 0,
    beforeSend: (event) => scrubEvent(event),
    beforeBreadcrumb: (crumb) => scrubBreadcrumb(crumb),
  });
}
