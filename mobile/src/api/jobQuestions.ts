import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiFetch } from './client';
import type { Question } from './types';

/** Questions generated from the user's own job postings (the posting text is never stored). */
export function useJobQuestions(latestPostingOnly = false) {
  return useQuery({
    queryKey: ['job-questions', latestPostingOnly],
    queryFn: () => apiFetch<Question[]>(`/v1/me/job-questions${latestPostingOnly ? '?latest=true' : ''}`),
    staleTime: 0,
  });
}

export function useCreateJobQuestions() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (posting: string) =>
      apiFetch<Question[]>('/v1/me/job-questions', { method: 'POST', body: { posting } }),
    onSuccess: () => client.invalidateQueries({ queryKey: ['job-questions'] }),
  });
}
