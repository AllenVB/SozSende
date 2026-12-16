import { router } from 'expo-router';
import { tr } from '../i18n/tr';
import { Button } from './ui';

/** The way out of a blocking problem: sign in for the guest limit, the paywall for the free limit. */
export function LimitAction({ code }: { code: string | null | undefined }) {
  if (code === 'FREE_LIMIT') {
    return <Button label={tr.subscription.upgrade} onPress={() => router.push('/paywall')} />;
  }
  if (code === 'ACCOUNT_REQUIRED') {
    return <Button label={tr.signIn.title} onPress={() => router.push('/sign-in')} />;
  }
  return null;
}
