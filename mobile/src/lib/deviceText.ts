import { Platform } from 'react-native';
import { tr } from '../i18n/tr';

/** Phone instructions such as "Ayarlar > Prova" make no sense in a browser. */
export const onWeb = Platform.OS === 'web';

export const micDeniedText = onWeb ? tr.web.micDenied : tr.consent.micDenied;
export const micBodyText = onWeb ? tr.web.micBody : tr.consent.micBody;
export const queuedOfflineText = onWeb ? tr.web.queuedOffline : tr.attempt.queuedOffline;
export const signInIntroText = onWeb ? tr.web.signInIntro : tr.signIn.intro;
export const purchaseUnavailableText = onWeb ? tr.web.purchaseUnavailable : tr.paywall.unavailable;
