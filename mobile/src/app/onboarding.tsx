import { router } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { Body, Button, Screen, Title } from '../components/ui';
import { tr } from '../i18n/tr';
import { useSession } from '../state/session';
import { spacing } from '../theme/theme';

/** At most three skippable intro pages (SPEC 6). */
export default function OnboardingScreen() {
  const [index, setIndex] = useState(0);
  const finishOnboarding = useSession((s) => s.finishOnboarding);
  const pages = tr.onboarding.pages;
  const page = pages[index] ?? pages[0];
  const last = index >= pages.length - 1;

  const finish = async () => {
    await finishOnboarding();
    router.replace({ pathname: '/setup', params: { first: '1' } });
  };

  return (
    <Screen scroll={false}>
      <View style={styles.body}>
        <Body muted>{`${index + 1} / ${pages.length}`}</Body>
        <Title>{page.title}</Title>
        <Body>{page.body}</Body>
      </View>
      <View style={styles.actions}>
        <Button
          label={last ? tr.onboarding.start : tr.onboarding.next}
          onPress={() => (last ? void finish() : setIndex(index + 1))}
        />
        {!last ? <Button label={tr.common.skip} variant="secondary" onPress={() => void finish()} /> : null}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { flex: 1, justifyContent: 'center', gap: spacing.md },
  actions: { gap: spacing.sm },
});
