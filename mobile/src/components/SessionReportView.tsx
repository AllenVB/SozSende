import { router } from 'expo-router';
import { StyleSheet, Text, View } from 'react-native';
import type { SessionAnswer, SessionReport, SessionWeakness } from '../api/types';
import { tr } from '../i18n/tr';
import { criterionLabel, failureText, fixText } from '../lib/feedback';
import { fonts, useTheme } from '../theme/theme';
import { ScorePebble } from './ScorePebble';
import { Body, Card, Columns, Heading, LinkRow, Loading } from './ui';

function WeaknessCard({ weakness, question }: { weakness: SessionWeakness; question: string | undefined }) {
  const theme = useTheme();
  const average = weakness.average.toLocaleString('tr-TR');
  return (
    <Card tone="voice">
      <Body color={theme.onVoiceSoft}>{tr.report.weaknessTitle}</Body>
      <Text style={[styles.weakness, { color: theme.onVoiceSoft }]}>{criterionLabel(weakness.criterion)}</Text>
      <Body color={theme.onVoiceSoft}>
        {weakness.belowPass > 0 && weakness.measured > 1
          ? tr.report.belowPass(weakness.belowPass, weakness.measured, average)
          : tr.report.onlyAverage(average)}
      </Body>
      {weakness.fix && question ? (
        <Body strong color={theme.onVoiceSoft}>{tr.report.example(question, fixText(weakness.fix))}</Body>
      ) : null}
    </Card>
  );
}

function note(answer: SessionAnswer, best: boolean): string | undefined {
  if (answer.status === 'INSUFFICIENT_AUDIO' || answer.status === 'FAILED') return failureText(answer.failureReason);
  if (answer.status !== 'COMPLETED') return tr.report.analysing;
  if (best) return tr.report.best;
  return answer.followUp ? tr.voice.followUpLabel : undefined;
}

export function SessionReportView({ report }: { report: SessionReport }) {
  const { weakness, lesson, retryQuestionId, pendingCount } = report;
  const retry = report.answers.find((a) => a.questionId === retryQuestionId);
  const scored = report.averageTotal !== null;
  const summary = (
    <>
      {scored ? (
        <ScorePebble
          score={report.averageTotal}
          label={tr.report.average}
          headline={tr.report.average}
          beta={report.beta}
        />
      ) : null}
      {pendingCount > 0 ? <Loading label={tr.report.pending(pendingCount)} /> : null}
      {!scored && pendingCount === 0 ? <Card><Body>{tr.report.nothingScored}</Body></Card> : null}
      {weakness ? (
        <WeaknessCard
          weakness={weakness}
          question={report.answers.find((a) => a.attemptId === weakness.lowestAttemptId)?.questionText}
        />
      ) : null}
      {scored && !weakness && pendingCount === 0 ? <Card tone="soft"><Body>{tr.report.noWeakness}</Body></Card> : null}
      {/* Next steps wait for the last score: until then they could still point somewhere else. */}
      {pendingCount === 0 && (lesson || retry) ? (
        <>
          <Heading>{tr.report.nextTitle}</Heading>
          {lesson ? (
            <LinkRow
              icon="lessons"
              title={lesson.title}
              subtitle={tr.report.lessonHint}
              onPress={() => router.push({ pathname: '/lesson/[id]', params: { id: lesson.lessonId } })}
            />
          ) : null}
          {retry ? (
            <LinkRow
              icon="mic"
              title={tr.report.retry}
              subtitle={retry.questionText}
              onPress={() => router.push({ pathname: '/interview', params: { questionId: retry.questionId } })}
            />
          ) : null}
        </>
      ) : null}
    </>
  );
  const answers = (
    <View style={styles.answers}>
      <Heading>{tr.report.answersTitle}</Heading>
      {report.answers.map((a) => (
        <LinkRow
          key={a.attemptId}
          icon="home"
          from="me"
          title={a.questionText}
          subtitle={note(a, a.attemptId === report.bestAttemptId)}
          value={a.total?.toLocaleString('tr-TR')}
          onPress={() => router.push({ pathname: '/attempt/[id]', params: { id: a.attemptId } })}
        />
      ))}
    </View>
  );
  return <Columns left={summary} right={answers} />;
}

const styles = StyleSheet.create({
  weakness: { fontFamily: fonts.medium, fontSize: 25, lineHeight: 30 },
  answers: { gap: 12 },
});
