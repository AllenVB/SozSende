import { useQuery } from '@tanstack/react-query';
import { apiFetch } from './client';
import type { ReadingText } from './types';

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
