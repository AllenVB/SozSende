import { useQuery } from '@tanstack/react-query';
import { router } from 'expo-router';
import { useState } from 'react';
import { Linking, StyleSheet, View } from 'react-native';
import type { PurchasesPackage } from 'react-native-purchases';
import { useMe } from '../api/consents';
import { useSubscription, useSyncSubscription } from '../api/subscription';
import { Body, Button, Card, Heading, Loading, Screen, Title } from '../components/ui';
import { tr } from '../i18n/tr';
import { purchaseUnavailableText } from '../lib/deviceText';
import { goBack } from '../lib/navigation';
import { buy, loadPackages, purchasesEnabled, restore } from '../lib/purchases';
import { MANAGE_SUBSCRIPTIONS_URL, PRIVACY_URL, TERMS_URL } from '../lib/storeLinks';
import { periodLabel } from '../lib/subscriptionText';
import { spacing, useTheme } from '../theme/theme';

function PackageRow({ pkg, disabled, onBuy }: { pkg: PurchasesPackage; disabled: boolean; onBuy: () => void }) {
  const period = periodLabel(pkg.product.subscriptionPeriod);
  return (
    <Card>
      <Heading>{pkg.product.title}</Heading>
      <Body>{tr.paywall.price(pkg.product.priceString, period)}</Body>
      {pkg.product.description ? <Body muted>{pkg.product.description}</Body> : null}
      <Button label={tr.paywall.subscribe(pkg.product.title)} disabled={disabled} onPress={onBuy} />
    </Card>
  );
}

export default function PaywallScreen() {
  const theme = useTheme();
  const me = useMe();
  const subscription = useSubscription();
  const sync = useSyncSubscription();
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const userId = me.data?.id;
  const signedIn = me.data !== undefined && !me.data.guest;
  const packages = useQuery({
    queryKey: ['packages', userId],
    queryFn: () => loadPackages(userId as string),
    enabled: purchasesEnabled && signedIn && userId !== undefined,
  });

  // The server checks the store itself before anything unlocks (SPEC 8).
  const confirm = async (okMessage: string) => {
    const view = await sync.mutateAsync();
    setMessage(view.premium ? okMessage : tr.paywall.pending);
    if (view.premium && okMessage === tr.paywall.success) goBack();
  };

  const purchase = async (pkg: PurchasesPackage) => {
    if (!userId) return;
    setBusy(true);
    setMessage(null);
    try {
      if (await buy(userId, pkg)) await confirm(tr.paywall.success);
    } catch {
      setMessage(tr.paywall.failed);
    } finally {
      setBusy(false);
    }
  };

  const restorePurchases = async () => {
    if (!userId) return;
    setBusy(true);
    setMessage(null);
    try {
      await restore(userId);
      await confirm(tr.subscription.restored);
    } catch {
      setMessage(tr.errors.STORE_UNAVAILABLE ?? tr.common.error);
    } finally {
      setBusy(false);
    }
  };

  if (me.isPending || subscription.isPending) return <Screen><Loading /></Screen>;

  return (
    <Screen>
      <Title>{tr.paywall.title}</Title>
      <Card tone="voice">
        {tr.paywall.benefits.map((b) => (
          <Body key={b} strong color={theme.onVoiceSoft}>{b}</Body>
        ))}
      </Card>

      {subscription.data?.premium ? (
        <Card>
          <Body>{tr.subscription.premium}</Body>
          <Button
            label={tr.subscription.manage}
            variant="secondary"
            onPress={() => void Linking.openURL(MANAGE_SUBSCRIPTIONS_URL)}
          />
        </Card>
      ) : !signedIn ? (
        <Card>
          <Body>{tr.paywall.signInFirst}</Body>
          <Button label={tr.signIn.title} onPress={() => router.push('/sign-in')} />
        </Card>
      ) : !purchasesEnabled ? (
        <Body>{purchaseUnavailableText}</Body>
      ) : packages.isPending ? (
        <Loading />
      ) : (packages.data ?? []).length === 0 ? (
        <Body>{tr.paywall.noPackages}</Body>
      ) : (
        (packages.data ?? []).map((pkg) => (
          <PackageRow key={pkg.identifier} pkg={pkg} disabled={busy} onBuy={() => void purchase(pkg)} />
        ))
      )}

      {busy ? <Loading /> : null}
      {message ? <Body>{message}</Body> : null}

      {signedIn && purchasesEnabled ? (
        <Button label={tr.paywall.restore} variant="secondary" disabled={busy} onPress={() => void restorePurchases()} />
      ) : null}

      <View style={styles.legal}>
        <Body muted>{tr.paywall.terms}</Body>
        <Button label={tr.paywall.termsLink} variant="secondary" onPress={() => void Linking.openURL(TERMS_URL)} />
        {PRIVACY_URL ? (
          <Button
            label={tr.paywall.privacyLink}
            variant="secondary"
            onPress={() => void Linking.openURL(PRIVACY_URL as string)}
          />
        ) : null}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  legal: { gap: spacing.sm },
});
