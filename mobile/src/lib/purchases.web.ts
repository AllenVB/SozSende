import type { PurchasesPackage } from 'react-native-purchases';

/** Subscriptions are sold only through Apple, so the browser never loads the purchase SDK. */
export const purchasesEnabled = false;

export async function loadPackages(_userId: string): Promise<PurchasesPackage[]> {
  return [];
}

export async function buy(_userId: string, _pkg: PurchasesPackage): Promise<boolean> {
  return false;
}

export async function restore(_userId: string): Promise<void> {}
