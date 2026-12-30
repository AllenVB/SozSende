import { router } from 'expo-router';
import { useAttemptHistory } from '../../api/attempts';
import { useProgress } from '../../api/progress';
import type { AttemptSummary } from '../../api/types';
import type { IconName } from '../../components/Icon';
import { ProgressChart } from '../../components/ProgressChart';
import { Button, Columns, EmptyState, ErrorState, LinkRow, Loading, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { groupHistory, type HistoryEntry } from '../../lib/history';

const dateFormat = new Intl.DateTimeFormat('tr-TR', { dateStyle: 'medium', timeStyle: 'short' });

const ICON: Record<AttemptSummary['type'], IconName> = { READING: 'reading', INTERVIEW: 'home', LESSON: 'lessons' };

function Row({ item }: { item: AttemptSummary }) {
  const type = tr.history.types[item.type] ?? item.type;
  const status = tr.history.statuses[item.status] ?? item.status;
  const date = dateFormat.format(new Date(item.createdAt));
  const score = item.total?.toLocaleString('tr-TR');
  return (
    <LinkRow
      from="me"
      icon={ICON[item.type]}
      title={type}
      subtitle={score ? date : `${date} · ${status}`}
      value={score}
      accessibilityLabel={`${type}, ${date}, ${score ?? status}`}
      onPress={() => router.push({ pathname: '/attempt/[id]', params: { id: item.id } })}
    />
  );
}

function SessionRow({ entry }: { entry: Extract<HistoryEntry, { kind: 'session' }> }) {
  const date = dateFormat.format(new Date(entry.startedAt));
  const details = [
    date,
    entry.answerCount === null ? null : tr.history.answers(entry.answerCount),
    entry.pending ? tr.report.analysing : null,
  ].filter(Boolean);
  const score = entry.average?.toLocaleString('tr-TR');
  return (
    <LinkRow
      from="me"
      icon="home"
      title={tr.history.session}
      subtitle={details.join(' · ')}
      value={score}
      accessibilityLabel={[tr.history.session, ...details, score].filter(Boolean).join(', ')}
      onPress={() => router.push({ pathname: '/session/[id]', params: { id: entry.sessionId } })}
    />
  );
}

export default function HistoryScreen() {
  const history = useAttemptHistory();
  const progress = useProgress();
  if (history.isPending) return <Screen><Loading /></Screen>;
  if (history.isError) return <Screen><ErrorState onRetry={() => void history.refetch()} /></Screen>;
  const items = history.data.pages.flatMap((p) => p.items);
  return (
    <Screen wide={items.length > 0}>
      <Title>{tr.history.title}</Title>
      {items.length === 0 ? (
        <EmptyState message={tr.history.emptyAny} />
      ) : (
        <Columns
          left={
            <>
              {groupHistory(items, history.hasNextPage).map((entry) =>
                entry.kind === 'session' ? (
                  <SessionRow key={entry.sessionId} entry={entry} />
                ) : (
                  <Row key={entry.item.id} item={entry.item} />
                ),
              )}
              {history.hasNextPage ? (
                <Button
                  label={tr.history.more}
                  variant="secondary"
                  disabled={history.isFetchingNextPage}
                  onPress={() => void history.fetchNextPage()}
                />
              ) : null}
            </>
          }
          right={progress.data ? <ProgressChart trend={progress.data.trend} /> : null}
        />
      )}
    </Screen>
  );
}
