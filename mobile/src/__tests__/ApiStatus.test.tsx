import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react-native';
import type { ReactNode } from 'react';
import { ApiStatus } from '../components/ApiStatus';
import { tr } from '../i18n/tr';

function wrapper({ children }: { children: ReactNode }) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: Infinity } } });
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}

function mockFetch(response: Partial<Response> | Error) {
  globalThis.fetch = jest.fn(() =>
    response instanceof Error ? Promise.reject(response) : Promise.resolve(response as Response),
  ) as jest.Mock;
}

describe('ApiStatus', () => {
  it('shouldShowConnectedWhenApiIsUp', async () => {
    mockFetch({
      ok: true,
      status: 200,
      text: () => Promise.resolve(JSON.stringify({ status: 'UP', appName: 'prova', version: '0.1.0', database: 'UP' })),
    });

    await render(<ApiStatus />, { wrapper });

    expect(await screen.findByText(`${tr.status.title}: ${tr.status.up}`)).toBeTruthy();
    expect(screen.getByText(tr.status.version('0.1.0'))).toBeTruthy();
  });

  it('shouldShowUnreachableWhenNetworkFails', async () => {
    mockFetch(new Error('offline'));

    await render(<ApiStatus />, { wrapper });

    expect(await screen.findByText(`${tr.status.title}: ${tr.status.down}`, {}, { timeout: 5000 })).toBeTruthy();
  });
});
