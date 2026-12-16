import type { Breadcrumb, ErrorEvent } from '@sentry/react-native';
import { scrubBreadcrumb, scrubEvent } from '../lib/errorReporting';

jest.mock('@sentry/react-native', () => ({ init: jest.fn() }));

describe('scrubEvent', () => {
  it('shouldDropUserAndKeepOnlyRequestPath', () => {
    const event = {
      type: undefined,
      message: 'boom',
      user: { id: 'u1', email: 'a@b.c', ip_address: '1.2.3.4' },
      request: { url: 'https://s3.test/a.m4a?X-Amz-Signature=secret', data: '{"text":"cevap"}' },
    } as ErrorEvent;

    const s = scrubEvent(event);

    expect(s.user).toBeUndefined();
    expect(s.request).toEqual({ url: 'https://s3.test/a.m4a' });
    expect(s.message).toBe('boom');
  });
});

describe('scrubBreadcrumb', () => {
  it('shouldDropConsoleOutput', () => {
    expect(scrubBreadcrumb({ category: 'console', message: 'transcript: merhaba' })).toBeNull();
  });

  it('shouldStripQueryAndBodiesFromHttpCrumbs', () => {
    const crumb: Breadcrumb = {
      category: 'fetch',
      data: { url: 'https://api.test/v1/attempts?cursor=x', method: 'POST', status_code: 201, body: 'x' },
    };

    expect(scrubBreadcrumb(crumb)?.data).toEqual({ url: 'https://api.test/v1/attempts', method: 'POST', status_code: 201 });
  });

  it('shouldDropMessagesOfOtherCrumbs', () => {
    expect(scrubBreadcrumb({ category: 'ui.input', message: 'a@b.c', data: { v: 1 } })).toEqual({
      category: 'ui.input',
      message: undefined,
      data: undefined,
    });
  });
});
