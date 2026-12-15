import * as SecureStore from 'expo-secure-store';
import { create } from 'zustand';
import { ApiError, apiFetch, configureAuth } from '../api/client';
import type { TokenPair } from '../api/types';

const REFRESH_KEY = 'prova.refreshToken';

type SessionState = {
  status: 'idle' | 'loading' | 'ready' | 'error';
  userId: string | null;
  guest: boolean;
  accessToken: string | null;
  /** Restores the stored session or starts a guest one (guests may try the app first, SPEC 3). */
  bootstrap: () => Promise<void>;
  refresh: () => Promise<boolean>;
  signOut: () => Promise<void>;
};

let refreshing: Promise<boolean> | null = null;

async function storeTokens(pair: TokenPair, set: (s: Partial<SessionState>) => void): Promise<void> {
  // Only the refresh token is persisted, in the Keychain; the access token lives in memory.
  await SecureStore.setItemAsync(REFRESH_KEY, pair.refreshToken);
  set({ accessToken: pair.accessToken, userId: pair.userId, guest: pair.guest, status: 'ready' });
}

export const useSession = create<SessionState>((set, get) => ({
  status: 'idle',
  userId: null,
  guest: true,
  accessToken: null,

  bootstrap: async () => {
    if (get().status === 'loading') return;
    set({ status: 'loading' });
    try {
      const stored = await SecureStore.getItemAsync(REFRESH_KEY);
      if (stored && (await get().refresh())) return;
      const pair = await apiFetch<TokenPair>('/v1/auth/guest', { method: 'POST', auth: false });
      await storeTokens(pair, set);
    } catch {
      set({ status: 'error' });
    }
  },

  refresh: () => {
    // One refresh at a time: refresh tokens rotate, a parallel second call would look like reuse.
    if (refreshing) return refreshing;
    refreshing = (async () => {
      const stored = await SecureStore.getItemAsync(REFRESH_KEY);
      if (!stored) return false;
      try {
        const pair = await apiFetch<TokenPair>('/v1/auth/refresh', {
          method: 'POST',
          auth: false,
          body: { refreshToken: stored },
        });
        await storeTokens(pair, set);
        return true;
      } catch (e) {
        if (e instanceof ApiError && e.status === 401) {
          await SecureStore.deleteItemAsync(REFRESH_KEY);
          set({ accessToken: null, userId: null });
        }
        return false;
      }
    })().finally(() => {
      refreshing = null;
    });
    return refreshing;
  },

  signOut: async () => {
    await SecureStore.deleteItemAsync(REFRESH_KEY);
    set({ accessToken: null, userId: null, guest: true, status: 'idle' });
  },
}));

configureAuth({
  getAccessToken: async () => useSession.getState().accessToken,
  refresh: () => useSession.getState().refresh(),
});
