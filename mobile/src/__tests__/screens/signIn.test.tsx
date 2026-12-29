import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, userEvent, waitFor } from '@testing-library/react-native';
import type { ReactNode } from 'react';
import SignInScreen from '../../app/sign-in';
import { tr } from '../../i18n/tr';

jest.mock('expo-router', () => ({ router: { replace: jest.fn(), back: jest.fn(), push: jest.fn(), canGoBack: () => true } }));
const mockRouter = (jest.requireMock('expo-router') as { router: Record<string, jest.Mock> }).router;
jest.mock('expo-apple-authentication', () => ({
  isAvailableAsync: () => Promise.resolve(false),
  signInAsync: jest.fn(),
  AppleAuthenticationScope: { EMAIL: 1 },
  AppleAuthenticationButtonType: { SIGN_IN: 0 },
  AppleAuthenticationButtonStyle: { BLACK: 2 },
  AppleAuthenticationButton: () => null,
}));
jest.mock('expo-secure-store', () => ({
  getItemAsync: jest.fn(() => Promise.resolve(null)),
  setItemAsync: jest.fn(() => Promise.resolve()),
  deleteItemAsync: jest.fn(() => Promise.resolve()),
}));
jest.mock('../../state/uploads', () => ({
  useUploads: (select: (s: { flush: () => Promise<unknown[]> }) => unknown) => select({ flush: () => Promise.resolve([]) }),
}));

type Route = { status: number; body: string };

function serve(routes: Record<string, Route>): string[] {
  const seen: string[] = [];
  globalThis.fetch = jest.fn((url: string) => {
    const path = new URL(url).pathname;
    seen.push(path);
    const r = routes[path] ?? { status: 404, body: '' };
    return Promise.resolve({ ok: r.status < 300, status: r.status, text: () => Promise.resolve(r.body) } as Response);
  }) as unknown as typeof fetch;
  return seen;
}

const PAIR = JSON.stringify({ accessToken: 'a', expiresInSeconds: 900, refreshToken: 'r', userId: 'u', guest: false });

function wrapper({ children }: { children: ReactNode }) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}

describe('SignInScreen', () => {
  beforeEach(() => jest.clearAllMocks());

  it('shouldSignInWithEmailCodeAndCloseWhenCodeIsRight', async () => {
    const seen = serve({
      '/v1/auth/email/request-code': { status: 202, body: '' },
      '/v1/auth/email/verify': { status: 200, body: PAIR },
    });
    const user = userEvent.setup();
    await render(<SignInScreen />, { wrapper });

    await user.type(screen.getByLabelText(tr.signIn.emailLabel), 'ayse@ornek.com');
    await user.press(screen.getByRole('button', { name: tr.signIn.sendCode }));
    await user.type(await screen.findByLabelText(tr.signIn.codeLabel), '123456');
    await user.press(screen.getByRole('button', { name: tr.signIn.verify }));

    expect(seen).toContain('/v1/auth/email/verify');
    await waitFor(() => expect(mockRouter.back).toHaveBeenCalled());
  });

  it('shouldRejectMalformedEmailWithoutCallingServer', async () => {
    const seen = serve({});
    const user = userEvent.setup();
    await render(<SignInScreen />, { wrapper });

    await user.type(screen.getByLabelText(tr.signIn.emailLabel), 'ayse');
    await user.press(screen.getByRole('button', { name: tr.signIn.sendCode }));

    expect(await screen.findByText(tr.signIn.invalidEmail)).toBeTruthy();
    expect(seen).toHaveLength(0);
  });

  it('shouldShowInvalidCodeMessageWhenServerRejectsCode', async () => {
    serve({
      '/v1/auth/email/request-code': { status: 202, body: '' },
      '/v1/auth/email/verify': { status: 401, body: '{"status":401,"code":"INVALID_CODE"}' },
    });
    const user = userEvent.setup();
    await render(<SignInScreen />, { wrapper });

    await user.type(screen.getByLabelText(tr.signIn.emailLabel), 'ayse@ornek.com');
    await user.press(screen.getByRole('button', { name: tr.signIn.sendCode }));
    await user.type(await screen.findByLabelText(tr.signIn.codeLabel), '000000');
    await user.press(screen.getByRole('button', { name: tr.signIn.verify }));

    expect(await screen.findByText(tr.errors.INVALID_CODE ?? '')).toBeTruthy();
    expect(mockRouter.back).not.toHaveBeenCalled();
  });
});
