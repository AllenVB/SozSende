import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, render, screen, userEvent, waitFor } from '@testing-library/react-native';
import type { ReactNode } from 'react';
import { Alert } from 'react-native';
import SettingsScreen from '../../app/(tabs)/settings';
import type { Me } from '../../api/types';
import { tr } from '../../i18n/tr';

let mockMe: Me;
jest.mock('../../api/consents', () => ({
  useMe: () => ({ isPending: false, isError: false, data: mockMe }),
  useConsentRequirements: () => ({ data: [] }),
  useRevokeConsent: () => ({ mutate: jest.fn(), isPending: false }),
  hasCurrentConsent: () => false,
}));
jest.mock('../../api/progress', () => ({ useDeleteRecordings: () => ({ mutate: jest.fn(), isPending: false }) }));
jest.mock('../../api/subscription', () => ({ useSubscription: () => ({ data: undefined }) }));
jest.mock('../../lib/reminders', () => ({
  cancelDailyReminder: jest.fn(() => Promise.resolve()),
  scheduleDailyReminder: jest.fn(() => Promise.resolve(true)),
  remindersAvailable: true,
}));
jest.mock('../../lib/saveExport', () => ({ saveExport: jest.fn() }));
jest.mock('../../components/ApiStatus', () => ({ ApiStatus: () => null }));
jest.mock('expo-router', () => ({ router: { push: jest.fn(), replace: jest.fn() } }));
jest.mock('expo-apple-authentication', () => ({ signInAsync: jest.fn() }));
const mockSignIn = (jest.requireMock('expo-apple-authentication') as { signInAsync: jest.Mock }).signInAsync;
const mockRestart = jest.fn(() => Promise.resolve());
jest.mock('../../state/session', () => ({
  useSession: (select: (s: { restartAsGuest: () => Promise<void> }) => unknown) =>
    select({ restartAsGuest: mockRestart }),
}));
jest.mock('../../state/uploads', () => ({
  useUploads: (select: (s: { clearAll: () => Promise<void> }) => unknown) =>
    select({ clearAll: () => Promise.resolve() }),
}));

type Call = { method: string; path: string; body: unknown };

function serveDelete(status: number, body = ''): Call[] {
  const calls: Call[] = [];
  globalThis.fetch = jest.fn((url: string, init?: { method?: string; body?: string }) => {
    calls.push({
      method: init?.method ?? 'GET',
      path: new URL(url).pathname,
      body: init?.body ? JSON.parse(init.body) : undefined,
    });
    return Promise.resolve({ ok: status < 300, status, text: () => Promise.resolve(body) } as Response);
  }) as unknown as typeof fetch;
  return calls;
}

function account(appleLinked: boolean): Me {
  return { id: 'u', guest: false, email: null, appleLinked, profile: null, consents: [] };
}

/** Taps "delete", confirms in the native alert and returns the alert's message. */
async function confirmDeletion(): Promise<string | undefined> {
  const alert = jest.spyOn(Alert, 'alert');
  await userEvent.setup().press(screen.getByRole('button', { name: tr.settings.deleteAccount }));
  const [, message, buttons] = alert.mock.calls[0] ?? [];
  const confirm = (buttons ?? []).find((b) => b.text === tr.settings.deleteConfirm);
  await act(async () => {
    confirm?.onPress?.();
    await Promise.resolve();
  });
  return message ?? undefined;
}

function wrapper({ children }: { children: ReactNode }) {
  return <QueryClientProvider client={new QueryClient()}>{children}</QueryClientProvider>;
}

describe('account deletion', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    jest.restoreAllMocks();
  });

  it('shouldSendAFreshAppleCodeWhenTheAccountIsAppleLinked', async () => {
    mockMe = account(true);
    mockSignIn.mockResolvedValue({ authorizationCode: 'fresh-code' });
    const calls = serveDelete(204);
    await render(<SettingsScreen />, { wrapper });

    const message = await confirmDeletion();

    expect(message).toContain(tr.settings.deleteAppleNote);
    await waitFor(() => expect(mockRestart).toHaveBeenCalled());
    expect(calls).toEqual([{ method: 'DELETE', path: '/v1/me', body: { appleAuthorizationCode: 'fresh-code' } }]);
  });

  it('shouldDeleteNothingWhenAppleConfirmationIsClosed', async () => {
    mockMe = account(true);
    mockSignIn.mockRejectedValue(Object.assign(new Error('closed'), { code: 'ERR_REQUEST_CANCELED' }));
    const calls = serveDelete(204);
    await render(<SettingsScreen />, { wrapper });

    await confirmDeletion();

    await waitFor(() => expect(mockSignIn).toHaveBeenCalled());
    await waitFor(() => expect(screen.getByRole('button', { name: tr.settings.deleteAccount })).toBeEnabled());
    expect(calls).toHaveLength(0);
    expect(mockRestart).not.toHaveBeenCalled();
  });

  it('shouldExplainWhenAppleCannotBeReached', async () => {
    mockMe = account(true);
    mockSignIn.mockResolvedValue({ authorizationCode: 'fresh-code' });
    serveDelete(503, JSON.stringify({ status: 503, code: 'APPLE_UNAVAILABLE', title: 'x' }));
    await render(<SettingsScreen />, { wrapper });

    await confirmDeletion();

    expect(await screen.findByText(String(tr.errors.APPLE_UNAVAILABLE))).toBeOnTheScreen();
    expect(mockRestart).not.toHaveBeenCalled();
  });

  it('shouldDeleteWithoutAppleStepForAnEmailAccount', async () => {
    mockMe = { ...account(false), email: 'a@b.co' };
    const calls = serveDelete(204);
    await render(<SettingsScreen />, { wrapper });

    const message = await confirmDeletion();

    expect(message).toBe(tr.settings.deleteConfirmBody);
    await waitFor(() => expect(mockRestart).toHaveBeenCalled());
    expect(mockSignIn).not.toHaveBeenCalled();
    expect(calls).toEqual([{ method: 'DELETE', path: '/v1/me', body: undefined }]);
  });
});
