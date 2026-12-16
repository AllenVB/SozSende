import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiFetch } from './client';
import type { ConsentRequirement, ConsentType, ConsentView, Me } from './types';

export function useConsentRequirements() {
  return useQuery({
    queryKey: ['legal', 'consents'],
    queryFn: () => apiFetch<ConsentRequirement[]>('/v1/legal/consents', { auth: false }),
  });
}

export function useMe(enabled = true) {
  return useQuery({ queryKey: ['me'], queryFn: () => apiFetch<Me>('/v1/me'), enabled });
}

/** True when the user holds an unrevoked consent of the current version. */
export function hasCurrentConsent(me: Me | undefined, requirement: ConsentRequirement | undefined): boolean {
  if (!me || !requirement) return false;
  return me.consents.some(
    (c) => c.type === requirement.type && c.textVersion === requirement.currentVersion && c.revokedAt === null,
  );
}

export function useGrantConsent() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (input: { type: ConsentType; textVersion: string }) =>
      apiFetch<ConsentView>('/v1/consents', { method: 'POST', body: input }),
    onSuccess: () => client.invalidateQueries({ queryKey: ['me'] }),
  });
}

export function useRevokeConsent() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (type: ConsentType) => apiFetch<void>(`/v1/consents/${type}`, { method: 'DELETE' }),
    onSuccess: () => client.invalidateQueries({ queryKey: ['me'] }),
  });
}
