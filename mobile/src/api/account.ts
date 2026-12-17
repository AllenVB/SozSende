import { useMutation, useQueryClient } from '@tanstack/react-query';
import { apiFetch } from './client';
import type { Profile, TokenPair } from './types';

export function useUpdateProfile() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (profile: Profile) => apiFetch<Profile>('/v1/me/profile', { method: 'PATCH', body: profile }),
    onSuccess: () => client.invalidateQueries({ queryKey: ['me'] }),
  });
}

/** An Apple-linked account sends a fresh Apple authorization code so the server can revoke Apple's access. */
export function deleteAccount(appleAuthorizationCode?: string): Promise<void> {
  return apiFetch<void>('/v1/me', {
    method: 'DELETE',
    body: appleAuthorizationCode ? { appleAuthorizationCode } : undefined,
  });
}

/** The KVKK data copy as JSON text, ready to be written to a file and shared. */
export async function exportData(): Promise<string> {
  const data = await apiFetch<unknown>('/v1/me/export');
  return JSON.stringify(data, null, 2);
}

/**
 * Sign-in calls send the current (guest) token so the server can keep the guest's attempts:
 * the guest becomes the account, or its data moves into an existing one.
 */
export function signInWithApple(identityToken: string): Promise<TokenPair> {
  return apiFetch<TokenPair>('/v1/auth/apple', { method: 'POST', body: { identityToken } });
}

export function requestEmailCode(email: string): Promise<void> {
  return apiFetch<void>('/v1/auth/email/request-code', { method: 'POST', body: { email }, auth: false });
}

export function verifyEmailCode(email: string, code: string): Promise<TokenPair> {
  return apiFetch<TokenPair>('/v1/auth/email/verify', { method: 'POST', body: { email, code } });
}
