import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, userEvent, waitFor } from '@testing-library/react-native';
import type { ReactNode } from 'react';
import SetupScreen from '../../app/setup';
import { tr } from '../../i18n/tr';

jest.mock('expo-router', () => ({
  router: { replace: jest.fn(), back: jest.fn(), push: jest.fn() },
  useLocalSearchParams: () => ({ first: '1' }),
}));
const mockRouter = (jest.requireMock('expo-router') as { router: Record<string, jest.Mock> }).router;

const ME = {
  id: 'u1',
  guest: true,
  email: null,
  appleLinked: false,
  profile: { targetRole: null, experienceLevel: null, interviewDate: null, dailyReminder: '19:00:00' },
  consents: [],
};

type Call = { url: string; method: string; body: unknown };

function serve(patchStatus: number): Call[] {
  const calls: Call[] = [];
  globalThis.fetch = jest.fn((url: string, init: RequestInit) => {
    const method = init.method ?? 'GET';
    calls.push({ url, method, body: init.body ? (JSON.parse(String(init.body)) as unknown) : undefined });
    const body = method === 'PATCH' ? (patchStatus === 200 ? JSON.stringify({}) : '{"status":500}') : JSON.stringify(ME);
    const status = method === 'PATCH' ? patchStatus : 200;
    return Promise.resolve({ ok: status < 300, status, text: () => Promise.resolve(body), json: () => Promise.resolve(JSON.parse(body) as unknown) } as Response);
  }) as unknown as typeof fetch;
  return calls;
}

function wrapper({ children }: { children: ReactNode }) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}

describe('SetupScreen', () => {
  beforeEach(() => jest.clearAllMocks());

  it('shouldSaveWholeProfileAndOpenLevelTestWhenFormIsValid', async () => {
    const calls = serve(200);
    const user = userEvent.setup();
    await render(<SetupScreen />, { wrapper });

    await user.press(await screen.findByRole('radio', { name: tr.setup.roles.SOFTWARE }));
    await user.press(screen.getByRole('radio', { name: tr.setup.levels.JUNIOR }));
    await user.type(screen.getByLabelText(tr.setup.dateTitle), '20.01.2099');
    await user.press(screen.getByRole('button', { name: tr.setup.save }));

    const patch = calls.find((c) => c.method === 'PATCH');
    expect(patch?.body).toEqual({
      targetRole: 'SOFTWARE',
      experienceLevel: 'JUNIOR',
      interviewDate: '2099-01-20',
      dailyReminder: '19:00:00',
    });
    await waitFor(() => expect(mockRouter.replace).toHaveBeenCalledWith('/level-test'));
  });

  it('shouldShowDateErrorAndNotSaveWhenDateIsInvalid', async () => {
    const calls = serve(200);
    const user = userEvent.setup();
    await render(<SetupScreen />, { wrapper });

    await user.type(await screen.findByLabelText(tr.setup.dateTitle), '31.02.2099');
    await user.press(screen.getByRole('button', { name: tr.setup.save }));

    expect(screen.getByText(tr.setup.dateInvalid)).toBeTruthy();
    expect(calls.some((c) => c.method === 'PATCH')).toBe(false);
  });

  it('shouldShowErrorWhenServerRejectsProfile', async () => {
    serve(500);
    const user = userEvent.setup();
    await render(<SetupScreen />, { wrapper });

    await user.press(await screen.findByRole('radio', { name: tr.setup.roles.SALES }));
    await user.press(screen.getByRole('button', { name: tr.setup.save }));

    expect(await screen.findByText(tr.common.error)).toBeTruthy();
    expect(mockRouter.replace).not.toHaveBeenCalled();
  });
});
