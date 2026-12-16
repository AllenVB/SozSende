import { ApiError, apiFetch, configureAuth } from '../api/client';

function reply(status: number, body: string) {
  return Promise.resolve({
    ok: status >= 200 && status < 300,
    status,
    text: () => Promise.resolve(body),
    json: () => Promise.resolve(JSON.parse(body) as unknown),
  } as Response);
}

describe('apiFetch', () => {
  beforeEach(() => configureAuth(null));

  it('shouldReturnUndefinedWhenSuccessHasNoBody', async () => {
    globalThis.fetch = jest.fn(() => reply(202, '')) as jest.Mock;

    await expect(apiFetch('/v1/auth/email/request-code', { method: 'POST', body: {}, auth: false })).resolves.toBeUndefined();
  });

  it('shouldParseJsonBody', async () => {
    globalThis.fetch = jest.fn(() => reply(200, '{"a":1}')) as jest.Mock;

    await expect(apiFetch<{ a: number }>('/x')).resolves.toEqual({ a: 1 });
  });

  it('shouldRaiseProblemCodeOnError', async () => {
    globalThis.fetch = jest.fn(() => reply(401, '{"status":401,"code":"INVALID_CODE"}')) as jest.Mock;

    const error = await apiFetch('/x').catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).problem?.code).toBe('INVALID_CODE');
  });

  it('shouldRetryOnceAfterRefreshWhenTokenExpired', async () => {
    let token = 'old';
    configureAuth({
      getAccessToken: () => Promise.resolve(token),
      refresh: () => {
        token = 'new';
        return Promise.resolve(true);
      },
    });
    const fetchMock = jest.fn((_url: string, init: RequestInit) =>
      (init.headers as Record<string, string>).Authorization === 'Bearer new' ? reply(200, '{"ok":true}') : reply(401, ''),
    );
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    await expect(apiFetch('/v1/me')).resolves.toEqual({ ok: true });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
});
