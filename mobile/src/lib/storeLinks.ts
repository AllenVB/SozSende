import { publicConfig } from './publicConfig';

/** Apple's own page; cancelling happens there, never inside the app (App Review 3.1.2). */
export const MANAGE_SUBSCRIPTIONS_URL = 'https://apps.apple.com/account/subscriptions';
/** Apple's standard licence agreement, linked from the paywall. */
export const TERMS_URL = 'https://www.apple.com/legal/internet-services/itunes/dev/stdeula/';
export const PRIVACY_URL = publicConfig.privacyUrl;
