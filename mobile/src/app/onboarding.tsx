import { router } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { Body, Button, Screen, Title } from '../components/ui';
import { VoiceShape } from '../components/VoiceShape';
import { tr } from '../i18n/tr';
import { useSession } from '../state/session';
import { spacing, useTheme } from '../theme/theme';

/** At most three skippable intro pages (SPEC 6). */
export default function OnboardingScreen() {
  const theme = useTheme();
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
        <VoiceShape size={200} alive />
        <Title>{page.title}</Title>
        <Body>{page.body}</Body>
      </View>
      <View style={styles.actions}>
        <View accessible accessibilityLabel={`${index + 1} / ${pages.length}`} style={styles.dots}>
          {pages.map((p, i) => (
            <View
              key={p.title}
              style={[styles.dot, i === index && styles.dotNow, { backgroundColor: i <= index ? theme.primary : theme.soft }]}
            />
          ))}
        </View>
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
  actions: { gap: 12 },
  dots: { flexDirection: 'row', gap: 6, marginBottom: spacing.sm },
  dot: { width: 10, height: 10, borderRadius: 5 },
  dotNow: { width: 26 },
});
