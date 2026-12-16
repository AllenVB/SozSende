import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiFetch } from './client';

export type Subscription = {
  premium: boolean;
  productId: string | null;
  expiresAt: string | null;
  freeDailyAnalyses: number;
};

export function useSubscription() {
  return useQuery({ queryKey: ['subscription'], queryFn: () => apiFetch<Subscription>('/v1/subscription') });
}

/** After a purchase or restore: the server asks the store itself, the app's word is not enough. */
export function useSyncSubscription() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: () => apiFetch<Subscription>('/v1/subscription/sync', { method: 'POST' }),
    onSuccess: (data) => client.setQueryData(['subscription'], data),
  });
}
