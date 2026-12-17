import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { renderHook, waitFor } from '@testing-library/react-native';
import type { ReactNode } from 'react';
import { useAttempt } from '../api/attempts';

function serve(status: string): void {
  globalThis.fetch = jest.fn(() =>
    Promise.resolve({
      ok: true,
      status: 200,
      text: () => Promise.resolve(JSON.stringify({ attempt: { id: 'a1', status }, stage: null, result: null })),
    } as Response),
  ) as unknown as typeof fetch;
}

function setup() {
  const client = new QueryClient();
  const invalidate = jest.spyOn(client, 'invalidateQueries');
  const wrapper = ({ children }: { children: ReactNode }) => (
    <QueryClientProvider client={client}>{children}</QueryClientProvider>
  );
  return { invalidate, wrapper };
}

describe('useAttempt', () => {
  it('shouldReloadLessonPathProgressAndHistoryWhenTheAttemptCompletes', async () => {
    serve('COMPLETED');
    const { invalidate, wrapper } = setup();

    await renderHook(() => useAttempt('a1'), { wrapper });

    await waitFor(() => {
      const keys = invalidate.mock.calls.map(([filter]) => filter?.queryKey?.[0]);
      expect(keys).toEqual(expect.arrayContaining(['units', 'progress', 'attempts']));
    });
  });

  it('shouldLeaveOtherQueriesAloneWhileTheAttemptIsStillProcessing', async () => {
    serve('PROCESSING');
    const { invalidate, wrapper } = setup();

    const { result } = await renderHook(() => useAttempt('a1'), { wrapper });

    await waitFor(() => expect(result.current.data?.attempt.status).toBe('PROCESSING'));
    expect(invalidate).not.toHaveBeenCalled();
  });

  it('shouldLeaveOtherQueriesAloneWhenAttemptIsInsufficientAudio', async () => {
    serve('INSUFFICIENT_AUDIO');
    const { invalidate, wrapper } = setup();

    const { result } = await renderHook(() => useAttempt('a1'), { wrapper });

    await waitFor(() => expect(result.current.data?.attempt.status).toBe('INSUFFICIENT_AUDIO'));
    expect(invalidate).not.toHaveBeenCalled();
  });
});
