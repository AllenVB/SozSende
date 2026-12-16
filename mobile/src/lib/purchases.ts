import { Platform } from 'react-native';
import Purchases, { type PurchasesPackage } from 'react-native-purchases';
import { publicConfig } from './publicConfig';

/** The public iOS SDK key; the secret key lives only on the server. */
const apiKey = publicConfig.revenueCatIosKey;

/** Purchases need a development or store build with the key set; Expo Go and tests have neither. */
export const purchasesEnabled = Platform.OS === 'ios' && typeof apiKey === 'string' && apiKey.length > 0;

let configuredFor: string | null = null;

/** The store customer is our user id, so the server can check the same customer (SPEC 8). */
export async function ensureConfigured(userId: string): Promise<boolean> {
  if (!purchasesEnabled || !apiKey) return false;
  if (configuredFor === userId) return true;
  if (configuredFor === null) {
    Purchases.configure({ apiKey, appUserID: userId });
  } else {
    await Purchases.logIn(userId);
  }
  configuredFor = userId;
  return true;
}

export async function loadPackages(userId: string): Promise<PurchasesPackage[]> {
  if (!(await ensureConfigured(userId))) return [];
  const offerings = await Purchases.getOfferings();
  return offerings.current?.availablePackages ?? [];
}

function cancelled(e: unknown): boolean {
  return typeof e === 'object' && e !== null && 'userCancelled' in e && e.userCancelled === true;
}

/** Resolves false when the user backed out of Apple's sheet; other failures are thrown. */
export async function buy(userId: string, pkg: PurchasesPackage): Promise<boolean> {
  if (!(await ensureConfigured(userId))) return false;
  try {
    await Purchases.purchasePackage(pkg);
    return true;
  } catch (e) {
    if (cancelled(e)) return false;
    throw e;
  }
}

export async function restore(userId: string): Promise<void> {
  if (!(await ensureConfigured(userId))) return;
  await Purchases.restorePurchases();
}

/** Apple's own page; cancelling happens there, never inside the app (App Review 3.1.2). */
export const MANAGE_SUBSCRIPTIONS_URL = 'https://apps.apple.com/account/subscriptions';
/** Apple's standard licence agreement, linked from the paywall. */
export const TERMS_URL = 'https://www.apple.com/legal/internet-services/itunes/dev/stdeula/';
export const PRIVACY_URL = publicConfig.privacyUrl;
