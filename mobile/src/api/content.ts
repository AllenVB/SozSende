import { useQuery } from '@tanstack/react-query';
import { apiFetch } from './client';
import type { Question, ReadingText, Role } from './types';

export function useReadingTexts() {
  return useQuery({
    queryKey: ['reading-texts'],
    queryFn: () => apiFetch<ReadingText[]>('/v1/reading-texts'),
    staleTime: 60 * 60 * 1000,
  });
}

export function useReadingText(id: string | undefined) {
  const query = useReadingTexts();
  return { ...query, data: query.data?.find((t) => t.id === id) };
}

export function useQuestions(role: Role | null | undefined) {
  return useQuery({
    queryKey: ['questions', role ?? 'all'],
    queryFn: () => apiFetch<Question[]>(role ? `/v1/questions?role=${role}` : '/v1/questions'),
    staleTime: 60 * 60 * 1000,
  });
}

export function useQuestion(id: string | undefined) {
  const query = useQuestions(null);
  return { ...query, data: query.data?.find((q) => q.id === id) };
}
