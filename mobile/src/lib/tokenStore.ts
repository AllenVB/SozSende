import * as SecureStore from 'expo-secure-store';

/** Small persistent values: the Keychain on the phone, localStorage in the browser (tokenStore.web.ts). */
export const getItem = (key: string): Promise<string | null> => SecureStore.getItemAsync(key);
export const setItem = (key: string, value: string): Promise<void> => SecureStore.setItemAsync(key, value);
export const deleteItem = (key: string): Promise<void> => SecureStore.deleteItemAsync(key);

/** Only one app instance exists on a phone, so there is nobody to wait for. */
export function exclusively<T>(work: () => Promise<T>): Promise<T> {
  return work();
}

/** Nobody else can change the session on a phone. */
export function onChangedElsewhere(_key: string, _changed: (value: string | null) => void): void {}
