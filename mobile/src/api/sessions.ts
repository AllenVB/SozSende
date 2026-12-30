import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useRef } from 'react';
import { POLL_INTERVAL_MS } from './attempts';
import { apiFetch } from './client';
import type { QuestionHistoryItem, SessionReport } from './types';

/** Polls while any answer of the prova is still being analysed. */
export function useSessionReport(id: string | undefined) {
  const client = useQueryClient();
  const query = useQuery({
    queryKey: ['session', id],
    queryFn: () => apiFetch<SessionReport>(`/v1/sessions/${encodeURIComponent(id as string)}`),
    enabled: id !== undefined,
    staleTime: 0,
    refetchInterval: (q) => ((q.state.data?.pendingCount ?? 0) > 0 ? POLL_INTERVAL_MS : false),
  });
  const pending = query.data?.pendingCount;
  const before = useRef<number | undefined>(undefined);
  // Scores that arrive while the report is open also change the home screen, the lessons and the history.
  useEffect(() => {
    if (before.current !== undefined && pending !== undefined && pending < before.current) {
      for (const key of ['units', 'progress', 'attempts']) void client.invalidateQueries({ queryKey: [key] });
    }
    before.current = pending;
  }, [pending, client]);
  return query;
}

/**
 * Loaded once per visit and never refreshed during it: the question set is picked from this, and must not
 * change under a running prova. A failure is not worth blocking for; the questions are then picked without it.
 */
export function useQuestionHistory(visit: number, enabled: boolean) {
  return useQuery({
    queryKey: ['question-history', visit],
    queryFn: () => apiFetch<QuestionHistoryItem[]>('/v1/me/question-history'),
    enabled,
    staleTime: Infinity,
    networkMode: 'always',
    retry: false,
    refetchOnMount: false,
    refetchOnReconnect: false,
    refetchOnWindowFocus: false,
  });
}
