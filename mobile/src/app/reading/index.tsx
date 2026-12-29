import { router } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { useReadingTexts } from '../../api/content';
import { EmptyState, ErrorState, Heading, LinkRow, Loading, Screen } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { spacing } from '../../theme/theme';

export default function ReadingListScreen() {
  const texts = useReadingTexts();
  if (texts.isPending) return <Screen><Loading /></Screen>;
  if (texts.isError) return <Screen><ErrorState onRetry={() => void texts.refetch()} /></Screen>;
  if (texts.data.length === 0) return <Screen><EmptyState /></Screen>;

  const levels = [...new Set(texts.data.map((t) => t.level))].sort();
  return (
    <Screen>
      {levels.map((level) => (
        <View key={level} style={styles.section}>
          <Heading>{`${tr.reading.level(level)} · ${tr.reading.levelNames[level] ?? ''}`}</Heading>
          {texts.data
            .filter((t) => t.level === level)
            .map((t) => (
              <LinkRow
                key={t.id}
                icon="reading"
                title={t.title}
                subtitle={tr.reading.words(t.wordCount)}
                accessibilityLabel={`${t.title}, ${tr.reading.words(t.wordCount)}`}
                onPress={() => router.push({ pathname: '/reading/[id]', params: { id: t.id } })}
              />
            ))}
        </View>
      ))}
    </Screen>
  );
}

const styles = StyleSheet.create({
  section: { gap: 12, marginBottom: spacing.sm },
});
