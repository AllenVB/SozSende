import { router } from 'expo-router';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useAttemptHistory } from '../../api/attempts';
import { useProgress } from '../../api/progress';
import type { AttemptSummary } from '../../api/types';
import { ProgressChart } from '../../components/ProgressChart';
import { Body, Button, Card, EmptyState, ErrorState, Loading, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { MIN_TOUCH, useTheme } from '../../theme/theme';

const dateFormat = new Intl.DateTimeFormat('tr-TR', { dateStyle: 'medium', timeStyle: 'short' });

function Row({ item }: { item: AttemptSummary }) {
  const theme = useTheme();
  const type = tr.history.types[item.type] ?? item.type;
  const status = tr.history.statuses[item.status] ?? item.status;
  const score = item.total !== null ? item.total.toLocaleString('tr-TR') : status;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={`${type}, ${dateFormat.format(new Date(item.createdAt))}, ${score}`}
      onPress={() => router.push({ pathname: '/attempt/[id]', params: { id: item.id } })}
      style={({ pressed }) => [{ opacity: pressed ? 0.7 : 1, minHeight: MIN_TOUCH }]}
    >
      <Card>
        <View style={styles.row}>
          <View>
            <Text style={[styles.type, { color: theme.text }]}>{type}</Text>
            <Body muted>{dateFormat.format(new Date(item.createdAt))}</Body>
          </View>
          <Text style={[styles.score, { color: item.total !== null ? theme.text : theme.textMuted }]}>{score}</Text>
        </View>
      </Card>
    </Pressable>
  );
}

export default function HistoryScreen() {
  const history = useAttemptHistory();
  const progress = useProgress();
  if (history.isPending) return <Screen><Loading /></Screen>;
  if (history.isError) return <Screen><ErrorState onRetry={() => void history.refetch()} /></Screen>;
  const items = history.data.pages.flatMap((p) => p.items);
  return (
    <Screen>
      <Title>{tr.history.title}</Title>
      {progress.data && items.length > 0 ? <ProgressChart trend={progress.data.trend} /> : null}
      {items.length === 0 ? <EmptyState message={tr.history.emptyAny} /> : null}
      {items.map((item) => (
        <Row key={item.id} item={item} />
      ))}
      {history.hasNextPage ? (
        <Button
          label={tr.history.more}
          variant="secondary"
          disabled={history.isFetchingNextPage}
          onPress={() => void history.fetchNextPage()}
        />
      ) : null}
    </Screen>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  type: { fontSize: 17, fontWeight: '600' },
  score: { fontSize: 22, fontWeight: '700' },
});
