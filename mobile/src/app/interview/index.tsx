import { useQueries, useQueryClient } from '@tanstack/react-query';
import { File } from 'expo-file-system';
import * as Speech from 'expo-speech';
import { router, useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { fetchAttempt, isFinal, POLL_INTERVAL_MS, useAttempt } from '../../api/attempts';
import { hasCurrentConsent, useConsentRequirements, useMe } from '../../api/consents';
import { useQuestions } from '../../api/content';
import type { Question } from '../../api/types';
import { Body, Button, Card, EmptyState, ErrorState, Loading, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { failureText, fixText, newIdempotencyKey, newSessionId, seededRandom } from '../../lib/feedback';
import { average, MAX_ANSWER_MS, pickQuestions } from '../../lib/interview';
import { useRecorder, type Finished } from '../../lib/useRecorder';
import { useUploads } from '../../state/uploads';
import { spacing, useTheme } from '../../theme/theme';

/** One sent answer: an attempt id, or the problem code that kept it on the phone. */
type Answer = { questionId: string; attemptId: string | null; code: string | null };

function noticeFor(answer: Answer): string {
  if (answer.code === 'OFFLINE') return tr.attempt.queuedOffline;
  return answer.code ? (tr.errors[answer.code] ?? tr.common.error) : tr.common.error;
}

/** Live score of one sent answer; the user may move on while it is being analysed. */
function AnswerScore({ answer }: { answer: Answer }) {
  const detail = useAttempt(answer.attemptId ?? undefined);
  if (!answer.attemptId) return <Body>{noticeFor(answer)}</Body>;
  const data = detail.data;
  if (!data || !isFinal(data)) return <Loading label={tr.interview.waiting} />;
  if (data.attempt.status !== 'COMPLETED' || !data.result) {
    return <Body>{failureText(data.attempt.failureReason)}</Body>;
  }
  return (
    <View style={styles.score}>
      <Body>{`${tr.result.total}: ${data.result.total?.toLocaleString('tr-TR') ?? tr.common.notMeasured}`}</Body>
      <Body muted>{fixText(data.result.priorityFix)}</Body>
      <Button
        label={tr.result.title}
        variant="secondary"
        onPress={() => router.push({ pathname: '/attempt/[id]', params: { id: answer.attemptId as string } })}
      />
    </View>
  );
}

function Summary({ questions, answers }: { questions: Question[]; answers: Answer[] }) {
  const sent = answers.filter((a): a is Answer & { attemptId: string } => a.attemptId !== null);
  const results = useQueries({
    queries: sent.map((a) => ({
      queryKey: ['attempt', a.attemptId],
      queryFn: () => fetchAttempt(a.attemptId),
      refetchInterval: (q: { state: { data: Awaited<ReturnType<typeof fetchAttempt>> | undefined } }) =>
        isFinal(q.state.data) ? false : POLL_INTERVAL_MS,
    })),
  });
  const totalOf = (questionId: string): number | null => {
    const i = sent.findIndex((a) => a.questionId === questionId);
    return i < 0 ? null : (results[i]?.data?.result?.total ?? null);
  };
  const avg = average(questions.map((q) => totalOf(q.id)));
  return (
    <>
      <Title>{tr.interview.summaryTitle}</Title>
      {avg !== null ? <Body>{tr.interview.summaryAverage(avg.toLocaleString('tr-TR'))}</Body> : null}
      {questions.map((q, i) => {
        const total = totalOf(q.id);
        return (
          <Card key={q.id}>
            <Body muted>{tr.interview.questionLabel(i + 1)}</Body>
            <Body>{q.text}</Body>
            <Body>{total !== null ? total.toLocaleString('tr-TR') : tr.interview.pendingScore}</Body>
          </Card>
        );
      })}
      <Button label={tr.common.close} onPress={() => router.back()} />
    </>
  );
}

type Phase = 'prep' | 'answer' | 'review' | 'sent';

function deleteTake(take: Finished | null): void {
  if (!take) return;
  const file = new File(take.fileUri);
  if (file.exists) file.delete();
}

function Session({ questions }: { questions: Question[] }) {
  const theme = useTheme();
  const enqueue = useUploads((s) => s.enqueue);
  const queryClient = useQueryClient();
  const [sessionId] = useState(() => newSessionId());
  const [index, setIndex] = useState(0);
  const [phase, setPhase] = useState<Phase>('prep');
  const [take, setTake] = useState<Finished | null>(null);
  const [answers, setAnswers] = useState<Answer[]>([]);
  const [sending, setSending] = useState(false);
  const [finished, setFinished] = useState(false);
  const question = questions[index];
  const [prepEndsAt, setPrepEndsAt] = useState(() => Date.now() + (questions[0]?.prepSeconds ?? 0) * 1000);
  const [now, setNow] = useState(() => Date.now());

  const onFinished = useCallback((t: Finished) => {
    setTake(t);
    setPhase('review');
  }, []);
  const recorder = useRecorder(MAX_ANSWER_MS, onFinished);
  const startRecording = recorder.start;

  const beginAnswer = useCallback(() => {
    void Speech.stop();
    setPhase('answer');
    void startRecording();
  }, [startRecording]);

  // Thinking time counts down, then recording starts by itself (SPEC 3.3).
  useEffect(() => {
    if (phase !== 'prep') return undefined;
    const timer = setInterval(() => {
      const t = Date.now();
      if (t >= prepEndsAt) {
        clearInterval(timer);
        beginAnswer();
      } else {
        setNow(t);
      }
    }, 250);
    return () => clearInterval(timer);
  }, [phase, prepEndsAt, beginAnswer]);

  useEffect(() => () => void Speech.stop(), []);

  if (!question) return <EmptyState message={tr.interview.noQuestions} />;

  if (finished) return <Summary questions={questions} answers={answers} />;

  const rerecord = () => {
    deleteTake(take);
    setTake(null);
    beginAnswer();
  };

  const send = async () => {
    if (!take) return;
    setSending(true);
    try {
      const outcome = await enqueue({
        idempotencyKey: newIdempotencyKey(),
        type: 'INTERVIEW',
        questionId: question.id,
        sessionId,
        durationMs: take.durationMs,
        fileUri: take.fileUri,
        createdAt: new Date().toISOString(),
      });
      const answer: Answer = {
        questionId: question.id,
        attemptId: outcome?.kind === 'submitted' ? outcome.attemptId : null,
        code:
          outcome?.kind === 'submitted'
            ? null
            : outcome?.kind === 'blocked' || outcome?.kind === 'dropped'
              ? outcome.code
              : 'OFFLINE',
      };
      setAnswers((list) => [...list.filter((a) => a.questionId !== question.id), answer]);
      setTake(null);
      setPhase('sent');
      void queryClient.invalidateQueries({ queryKey: ['attempts'] });
    } finally {
      setSending(false);
    }
  };

  const next = () => {
    const upcoming = questions[index + 1];
    if (!upcoming) {
      setFinished(true);
      return;
    }
    setIndex(index + 1);
    const t = Date.now();
    setNow(t);
    setPrepEndsAt(t + upcoming.prepSeconds * 1000);
    setPhase('prep');
  };

  const answer = answers.find((a) => a.questionId === question.id);
  const seconds = Math.floor(recorder.durationMs / 1000);
  const prepLeft = Math.max(0, Math.ceil((prepEndsAt - now) / 1000));

  return (
    <>
      {questions.length > 1 ? <Body muted>{tr.interview.progress(index + 1, questions.length)}</Body> : null}
      <Card>
        <Text accessibilityRole="header" style={[styles.question, { color: theme.text }]}>
          {question.text}
        </Text>
        {question.reviewStatus === 'DRAFT' ? <Body muted>{tr.interview.draft}</Body> : null}
        <Button
          label={tr.interview.listen}
          variant="secondary"
          onPress={() => Speech.speak(question.text, { language: 'tr-TR' })}
        />
      </Card>

      {phase === 'prep' ? (
        <Card>
          <Text accessibilityLiveRegion="polite" style={[styles.timer, { color: theme.text }]}>
            {tr.interview.prepCountdown(prepLeft)}
          </Text>
          <Body muted>{tr.interview.answerHint}</Body>
          <Button label={tr.interview.skipPrep} onPress={beginAnswer} />
        </Card>
      ) : null}

      {phase === 'answer' ? (
        <Card>
          {recorder.isRecording ? (
            <Text accessibilityLiveRegion="polite" style={[styles.timer, { color: theme.text }]}>
              ● {tr.recorder.recording} · {tr.recorder.elapsed(seconds, MAX_ANSWER_MS / 1000)}
            </Text>
          ) : null}
          <Button
            label={recorder.isRecording ? tr.recorder.stop : tr.recorder.start}
            accessibilityHint={recorder.isRecording ? tr.recorder.stopHint : tr.recorder.startHint}
            onPress={() => void (recorder.isRecording ? recorder.stop() : recorder.start())}
          />
          {recorder.error === 'tooShort' ? <Body>{tr.recorder.tooShort(5)}</Body> : null}
          {recorder.error === 'permission' ? <Body>{tr.consent.micDenied}</Body> : null}
          {recorder.error === 'start' ? <Body>{tr.recorder.failed}</Body> : null}
          {recorder.autoStopped ? <Body muted>{tr.recorder.autoStopped}</Body> : null}
        </Card>
      ) : null}

      {phase === 'review' ? (
        <Card>
          <Body>{tr.interview.review}</Body>
          {sending ? (
            <Loading label={tr.attempt.uploading} />
          ) : (
            <>
              <Button label={tr.interview.send} onPress={() => void send()} />
              <Button label={tr.interview.rerecord} variant="secondary" onPress={rerecord} />
            </>
          )}
        </Card>
      ) : null}

      {phase === 'sent' && answer ? (
        <Card>
          <AnswerScore answer={answer} />
          {answer.code === 'ACCOUNT_REQUIRED' ? (
            <Button label={tr.signIn.title} onPress={() => router.push('/sign-in')} />
          ) : null}
          <Button label={questions[index + 1] ? tr.interview.next : tr.interview.finish} onPress={next} />
        </Card>
      ) : null}
    </>
  );
}

export default function InterviewScreen() {
  const { questionId } = useLocalSearchParams<{ questionId?: string }>();
  const me = useMe();
  const requirements = useConsentRequirements();
  const all = useQuestions(null);
  const [seed] = useState(() => Math.floor(Math.random() * 2 ** 31));
  const role = me.data?.profile?.targetRole ?? null;
  const level = me.data?.profile?.experienceLevel ?? null;

  // Picked once per visit: the seed keeps the set stable while the profile query refreshes.
  const questions = useMemo(() => {
    if (!all.data) return [];
    if (questionId) return all.data.filter((q) => q.id === questionId);
    return pickQuestions(all.data, role, level, seededRandom(seed));
  }, [all.data, role, level, questionId, seed]);

  if (me.isPending || requirements.isPending || all.isPending) return <Screen><Loading /></Screen>;
  if (all.isError || me.isError) {
    return (
      <Screen>
        <ErrorState
          onRetry={() => {
            void all.refetch();
            void me.refetch();
          }}
        />
      </Screen>
    );
  }
  const audio = requirements.data?.find((r) => r.type === 'AUDIO_PROCESSING');
  if (!hasCurrentConsent(me.data, audio)) {
    return (
      <Screen>
        <Card>
          <Body>{tr.errors.CONSENT_REQUIRED}</Body>
          <Button label={tr.common.continue} onPress={() => router.push('/consent')} />
        </Card>
      </Screen>
    );
  }
  return (
    <Screen>
      <Session questions={questions} />
    </Screen>
  );
}

const styles = StyleSheet.create({
  question: { fontSize: 21, fontWeight: '700', lineHeight: 28 },
  timer: { fontSize: 18, fontWeight: '600', textAlign: 'center' },
  score: { gap: spacing.sm },
});
