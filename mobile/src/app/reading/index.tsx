import { router } from 'expo-router';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useReadingTexts } from '../../api/content';
import { Body, Card, EmptyState, ErrorState, Loading, Screen } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { MIN_TOUCH, spacing, useTheme } from '../../theme/theme';

export default function ReadingListScreen() {
  const theme = useTheme();
  const texts = useReadingTexts();
  if (texts.isPending) return <Screen><Loading /></Screen>;
  if (texts.isError) return <Screen><ErrorState onRetry={() => void texts.refetch()} /></Screen>;
  if (texts.data.length === 0) return <Screen><EmptyState /></Screen>;

  const levels = [...new Set(texts.data.map((t) => t.level))].sort();
  return (
    <Screen>
      {levels.map((level) => (
        <View key={level} style={styles.section}>
          <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
            {tr.reading.level(level)} · {tr.reading.levelNames[level] ?? ''}
          </Text>
          {texts.data
            .filter((t) => t.level === level)
            .map((t) => (
              <Pressable
                key={t.id}
                accessibilityRole="button"
                accessibilityLabel={`${t.title}, ${tr.reading.words(t.wordCount)}`}
                onPress={() => router.push({ pathname: '/reading/[id]', params: { id: t.id } })}
                style={({ pressed }) => [{ opacity: pressed ? 0.7 : 1, minHeight: MIN_TOUCH }]}
              >
                <Card>
                  <Text style={[styles.title, { color: theme.text }]}>{t.title}</Text>
                  <Body muted>{tr.reading.words(t.wordCount)}</Body>
                </Card>
              </Pressable>
            ))}
        </View>
      ))}
    </Screen>
  );
}

const styles = StyleSheet.create({
  section: { gap: spacing.sm },
  heading: { fontSize: 20, fontWeight: '700' },
  title: { fontSize: 17, fontWeight: '600' },
});
