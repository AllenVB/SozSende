/**
 * The browser has no Keychain. localStorage keeps the session across visits, but any script running on this
 * origin could read it, so the web app must never load third-party scripts.
 */
export async function getItem(key: string): Promise<string | null> {
  return localStorage.getItem(key);
}

export async function setItem(key: string, value: string): Promise<void> {
  localStorage.setItem(key, value);
}

export async function deleteItem(key: string): Promise<void> {
  localStorage.removeItem(key);
}

/**
 * Tabs share one refresh token and it rotates: two tabs refreshing at once would look like a stolen token and
 * end the session. The lock makes the second tab wait and read the new token.
 */
export function exclusively<T>(work: () => Promise<T>): Promise<T> {
  if (!navigator.locks) return work();
  return navigator.locks.request('prova.session', work) as Promise<T>;
}

/** Calls back when another tab changes the value. */
export function onChangedElsewhere(key: string, changed: (value: string | null) => void): void {
  window.addEventListener('storage', (e) => {
    if (e.key === key) changed(e.newValue);
  });
}
