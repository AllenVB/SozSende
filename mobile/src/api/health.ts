import { useQuery } from '@tanstack/react-query';
import { apiFetch } from './client';

export type Health = {
  status: 'UP' | 'DEGRADED';
  appName: string;
  version: string;
  database: 'UP' | 'DOWN';
};

export function fetchHealth(): Promise<Health> {
  return apiFetch<Health>('/v1/health', { auth: false });
}

export function useHealth() {
  return useQuery({ queryKey: ['health'], queryFn: fetchHealth, retry: 1, refetchInterval: 30_000 });
}
