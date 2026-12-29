import { create } from 'zustand';
import { ApiError, apiFetch, configureAuth } from '../api/client';
import type { TokenPair } from '../api/types';
import { deleteItem, exclusively, getItem, onChangedElsewhere, setItem } from '../lib/tokenStore';

const REFRESH_KEY = 'prova.refreshToken';
const ONBOARDED_KEY = 'prova.onboarded';
const USER_KEY = 'prova.userId';

type SessionState = {
  status: 'idle' | 'loading' | 'ready' | 'error';
  userId: string | null;
  guest: boolean;
  accessToken: string | null;
  /** The intro pages were seen (or skipped) on this phone. */
  onboarded: boolean;
  /** Restores the stored session or starts a guest one (guests may try the app first, SPEC 3). */
  bootstrap: () => Promise<void>;
  refresh: () => Promise<boolean>;
  signOut: () => Promise<void>;
  /** Takes over the tokens of a completed Apple or e-mail sign-in. */
  signedIn: (pair: TokenPair) => Promise<void>;
  /** After account deletion: forget everything and start again as a fresh guest. */
  restartAsGuest: () => Promise<void>;
  finishOnboarding: () => Promise<void>;
};

let refreshing: Promise<boolean> | null = null;

async function storeTokens(pair: TokenPair, set: (s: Partial<SessionState>) => void): Promise<void> {
  // The refresh token is persisted (Keychain, or localStorage on the web); the access token lives in memory.
  await setItem(REFRESH_KEY, pair.refreshToken);
  await setItem(USER_KEY, pair.userId);
  set({ accessToken: pair.accessToken, userId: pair.userId, guest: pair.guest, status: 'ready' });
}

export const useSession = create<SessionState>((set, get) => ({
  status: 'idle',
  userId: null,
  guest: true,
  accessToken: null,
  onboarded: false,

  bootstrap: async () => {
    if (get().status === 'loading') return;
    set({ status: 'loading' });
    try {
      set({ onboarded: (await getItem(ONBOARDED_KEY)) === '1' });
      const stored = await getItem(REFRESH_KEY);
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
    refreshing = exclusively(async () => {
      const stored = await getItem(REFRESH_KEY);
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
          await deleteItem(REFRESH_KEY);
          set({ accessToken: null, userId: null });
        }
        return false;
      }
    }).finally(() => {
      refreshing = null;
    });
    return refreshing;
  },

  signOut: async () => {
    await deleteItem(REFRESH_KEY);
    set({ accessToken: null, userId: null, guest: true, status: 'idle' });
  },

  signedIn: (pair) => storeTokens(pair, set),

  restartAsGuest: async () => {
    await get().signOut();
    await get().bootstrap();
  },

  finishOnboarding: async () => {
    await setItem(ONBOARDED_KEY, '1');
    set({ onboarded: true });
  },
}));

configureAuth({
  getAccessToken: async () => useSession.getState().accessToken,
  refresh: () => useSession.getState().refresh(),
});

// Another browser tab signed in as someone else: start over, so two accounts are never mixed on one page.
onChangedElsewhere(USER_KEY, (userId) => {
  const mine = useSession.getState().userId;
  if (userId && mine && userId !== mine) globalThis.location.reload();
});
