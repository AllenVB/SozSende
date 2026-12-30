import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import type { CameraSummary } from '../lib/camera';
import { apiFetch } from './client';
import {
  FINAL_STATUSES,
  type AttemptCreated,
  type AttemptDetail,
  type AttemptPage,
  type AttemptSummary,
  type AttemptType,
  type Comparison,
} from './types';

export type CreateAttemptInput = {
  type: AttemptType;
  readingTextId?: string;
  questionId?: string;
  lessonId?: string;
  sessionId?: string;
  idempotencyKey: string;
  durationMs: number;
  cameraEnabled?: boolean;
};

export function createAttempt(input: CreateAttemptInput): Promise<AttemptCreated> {
  return apiFetch<AttemptCreated>('/v1/attempts', { method: 'POST', body: input });
}

export function submitAttempt(id: string, camera?: CameraSummary): Promise<AttemptSummary> {
  return apiFetch<AttemptSummary>(`/v1/attempts/${id}/submit`, {
    method: 'POST',
    body: camera ? { camera } : undefined,
  });
}

export function fetchAttempt(id: string): Promise<AttemptDetail> {
  return apiFetch<AttemptDetail>(`/v1/attempts/${id}`);
}

export const POLL_INTERVAL_MS = 1500;

export function isFinal(detail: AttemptDetail | undefined): boolean {
  return detail !== undefined && FINAL_STATUSES.includes(detail.attempt.status);
}

/** Polls every 1.5 s until the attempt reaches a final status (SPEC 3.5). */
export function useAttempt(id: string | undefined) {
  const client = useQueryClient();
  const query = useQuery({
    queryKey: ['attempt', id],
    queryFn: () => fetchAttempt(id as string),
    enabled: id !== undefined,
    refetchInterval: (query) => (isFinal(query.state.data) ? false : POLL_INTERVAL_MS),
  });
  const status = query.data?.attempt.status;
  // A finished attempt changes the lesson path, the recommendation, the streak and the history. The tab
  // screens stay mounted, so they are told to reload instead of waiting for a remount.
  useEffect(() => {
    if (status === 'COMPLETED') {
      for (const key of ['units', 'progress', 'attempts']) void client.invalidateQueries({ queryKey: [key] });
    }
  }, [status, client]);
  return query;
}

export function useAttemptHistory() {
  return useInfiniteQuery({
    queryKey: ['attempts'],
    initialPageParam: null as string | null,
    queryFn: ({ pageParam }) =>
      apiFetch<AttemptPage>(`/v1/attempts?limit=20${pageParam ? `&cursor=${encodeURIComponent(pageParam)}` : ''}`),
    getNextPageParam: (last) => last.nextCursor,
  });
}

export function useDeleteAttempt() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => apiFetch<void>(`/v1/attempts/${id}`, { method: 'DELETE' }),
    onSuccess: (_data, id) => {
      client.removeQueries({ queryKey: ['attempt', id] });
      void client.invalidateQueries({ queryKey: ['session'] });
      return client.invalidateQueries({ queryKey: ['attempts'] });
    },
  });
}

export function useComparison(questionId: string | undefined) {
  return useQuery({
    queryKey: ['comparison', questionId],
    queryFn: () => apiFetch<Comparison>(`/v1/attempts/comparison?questionId=${encodeURIComponent(questionId as string)}`),
    enabled: questionId !== undefined,
  });
}
