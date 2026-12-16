import * as AppleAuthentication from 'expo-apple-authentication';

/**
 * Asks Apple once more for a fresh authorization code, used only to revoke the app's Apple access when the
 * account is deleted (App Store 5.1.1(v)). Returns null when the person closes the Apple sheet.
 */
export async function appleAuthorizationCode(): Promise<string | null> {
  let credential: AppleAuthentication.AppleAuthenticationCredential;
  try {
    credential = await AppleAuthentication.signInAsync({ requestedScopes: [] });
  } catch (e) {
    if ((e as { code?: string }).code === 'ERR_REQUEST_CANCELED') return null;
    throw e;
  }
  if (!credential.authorizationCode) throw new Error('no authorization code');
  return credential.authorizationCode;
}
