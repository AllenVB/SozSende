import { useLocalSearchParams } from 'expo-router';
import { useComparison } from '../../api/attempts';
import { useQuestion } from '../../api/content';
import type { AttemptDetail } from '../../api/types';
import { CriterionBar } from '../../components/ResultView';
import { Body, Card, Columns, EmptyState, ErrorState, Heading, Loading, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { fixText } from '../../lib/feedback';

function Column({ label, detail }: { label: string; detail: AttemptDetail }) {
  const result = detail.result;
  const date = new Date(detail.attempt.createdAt).toLocaleDateString('tr-TR');
  return (
    <Card from="me">
      <Heading>{`${label} · ${date}`}</Heading>
      <Body>{`${tr.result.total}: ${result?.total?.toLocaleString('tr-TR') ?? tr.common.notMeasured}`}</Body>
      {result?.criteria?.map((c) => <CriterionBar key={c.criterion} item={c} />)}
      {result ? <Body muted>{fixText(result.priorityFix)}</Body> : null}
    </Card>
  );
}

/** First try vs. latest answer to the same question (SPEC 6). */
export default function CompareScreen() {
  const { questionId } = useLocalSearchParams<{ questionId: string }>();
  const comparison = useComparison(questionId);
  const question = useQuestion(questionId);

  if (comparison.isPending) return <Screen><Loading /></Screen>;
  if (comparison.isError) return <Screen><ErrorState onRetry={() => void comparison.refetch()} /></Screen>;
  const { first, latest } = comparison.data;
  const delta =
    typeof first?.result?.total === 'number' && typeof latest?.result?.total === 'number'
      ? Math.round((latest.result.total - first.result.total) * 10) / 10
      : null;

  return (
    <Screen wide>
      <Title>{tr.compare.title}</Title>
      {question.data ? <Body>{question.data.text}</Body> : null}
      {!first ? <EmptyState /> : null}
      {first && !latest ? <Body muted>{tr.compare.onlyOne}</Body> : null}
      {delta !== null ? (
        <Body>{tr.compare.delta(`${delta > 0 ? '+' : ''}${delta.toLocaleString('tr-TR')}`)}</Body>
      ) : null}
      <Columns
        left={first ? <Column label={tr.compare.first} detail={first} /> : null}
        right={latest ? <Column label={tr.compare.latest} detail={latest} /> : null}
      />
    </Screen>
  );
}
