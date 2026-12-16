/**
 * Build-time public settings (inlined by Expo from EXPO_PUBLIC_*). No secret ever goes here: anything in
 * the app bundle can be read by anyone (CLAUDE.md: no keys in the mobile app beyond public SDK keys).
 */
export const publicConfig = {
  /** RevenueCat public iOS SDK key (appl_...). */
  revenueCatIosKey: process.env.EXPO_PUBLIC_REVENUECAT_IOS_KEY ?? null,
  sentryDsn: process.env.EXPO_PUBLIC_SENTRY_DSN ?? null,
  privacyUrl: process.env.EXPO_PUBLIC_PRIVACY_URL ?? null,
};
