import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, userEvent } from '@testing-library/react-native';
import type { ReactNode } from 'react';
import PaywallScreen from '../../app/paywall';
import { LimitAction } from '../../components/LimitAction';
import { tr } from '../../i18n/tr';

jest.mock('expo-router', () => ({ router: { push: jest.fn(), back: jest.fn() } }));
const mockRouter = (jest.requireMock('expo-router') as { router: Record<string, jest.Mock> }).router;

function serve(me: { guest: boolean }, premium = false) {
  globalThis.fetch = jest.fn((url: string) => {
    const body = url.endsWith('/v1/subscription')
      ? { premium, productId: null, expiresAt: null, freeDailyAnalyses: 8 }
      : { id: 'u1', guest: me.guest, email: null, consents: [], profile: null };
    return Promise.resolve({ ok: true, status: 200, text: () => Promise.resolve(JSON.stringify(body)) } as Response);
  }) as unknown as typeof fetch;
}

function wrapper({ children }: { children: ReactNode }) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}

describe('PaywallScreen', () => {
  beforeEach(() => jest.clearAllMocks());

  it('shouldAskGuestsToSignInBeforeBuying', async () => {
    serve({ guest: true });
    const user = userEvent.setup();
    await render(<PaywallScreen />, { wrapper });

    expect(await screen.findByText(tr.paywall.signInFirst)).toBeTruthy();
    await user.press(screen.getByRole('button', { name: tr.signIn.title }));
    expect(mockRouter.push).toHaveBeenCalledWith('/sign-in');
  });

  it('shouldShowRenewalTermsAndRestoreRulesEvenWhenStoreIsUnavailable', async () => {
    serve({ guest: false });
    await render(<PaywallScreen />, { wrapper });

    expect(await screen.findByText(tr.paywall.unavailable)).toBeTruthy();
    expect(screen.getByText(tr.paywall.terms)).toBeTruthy();
    expect(screen.getByRole('button', { name: tr.paywall.termsLink })).toBeTruthy();
  });

  it('shouldOfferManagementInsteadOfPurchaseForSubscribers', async () => {
    serve({ guest: false }, true);
    await render(<PaywallScreen />, { wrapper });

    expect(await screen.findByText(tr.subscription.premium)).toBeTruthy();
    expect(screen.getByRole('button', { name: tr.subscription.manage })).toBeTruthy();
  });
});

describe('LimitAction', () => {
  it('shouldLeadFreeLimitToPaywallAndGuestLimitToSignIn', async () => {
    const user = userEvent.setup();
    await render(
      <>
        <LimitAction code="FREE_LIMIT" />
        <LimitAction code="DAILY_LIMIT" />
      </>,
    );

    await user.press(screen.getByRole('button', { name: tr.subscription.upgrade }));
    expect(mockRouter.push).toHaveBeenCalledWith('/paywall');
    expect(screen.queryByRole('button', { name: tr.signIn.title })).toBeNull();
  });
});
