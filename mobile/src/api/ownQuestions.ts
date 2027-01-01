import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiFetch } from './client';
import type { Question } from './types';

/** What the user pasted to get their own questions; the text itself is never stored. */
export type OwnSource = 'job' | 'cv';

const ENDPOINT = {
  job: { path: '/v1/me/job-questions', field: 'posting' },
  cv: { path: '/v1/me/cv-questions', field: 'cv' },
} as const;

/** The questions from the newest pasted text; null asks for nothing. */
export function useLatestOwnQuestions(source: OwnSource | null) {
  return useQuery({
    queryKey: ['own-questions', source],
    queryFn: () => apiFetch<Question[]>(`${ENDPOINT[source as OwnSource].path}?latest=true`),
    enabled: source !== null,
    staleTime: 0,
  });
}

export function useCreateOwnQuestions(source: OwnSource) {
  const client = useQueryClient();
  const { path, field } = ENDPOINT[source];
  return useMutation({
    mutationFn: (text: string) => apiFetch<Question[]>(path, { method: 'POST', body: { [field]: text } }),
    onSuccess: () => client.invalidateQueries({ queryKey: ['own-questions', source] }),
  });
}
