import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiFetch } from './client';
import type { Lesson, Progress, Unit } from './types';

export function useUnits() {
  // Always refetched on screen mount: a finished lesson changes the path.
  return useQuery({ queryKey: ['units'], queryFn: () => apiFetch<Unit[]>('/v1/units'), staleTime: 0 });
}

export function useLesson(id: string | undefined) {
  const query = useUnits();
  let lesson: Lesson | undefined;
  for (const unit of query.data ?? []) {
    lesson = unit.lessons.find((l) => l.id === id) ?? lesson;
  }
  return { ...query, data: lesson };
}

export function useProgress() {
  return useQuery({ queryKey: ['progress'], queryFn: () => apiFetch<Progress>('/v1/progress'), staleTime: 0 });
}

/** "Kayıtlarımı sil": raw recordings go, scores and transcripts stay. */
export function useDeleteRecordings() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: () => apiFetch<void>('/v1/me/recordings', { method: 'DELETE' }),
    onSuccess: () => client.invalidateQueries({ queryKey: ['attempt'] }),
  });
}
