import { useQueries, useQueryClient } from '@tanstack/react-query';
import { router, useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { fetchAttempt, isFinal, POLL_INTERVAL_MS, useAttempt } from '../../api/attempts';
import { hasCurrentConsent, useConsentRequirements, useMe } from '../../api/consents';
import { useQuestion, useQuestions } from '../../api/content';
import { waitForFollowUp } from '../../api/followUp';
import { useJobQuestions } from '../../api/jobQuestions';
import type { Question } from '../../api/types';
import { Icon } from '../../components/Icon';
import { RecordStage } from '../../components/RecordStage';
import { TopBar } from '../../components/TopBar';
import { Body, Button, Card, Columns, EmptyState, ErrorState, Heading, Loading, Screen, Title } from '../../components/ui';
import { LimitAction } from '../../components/LimitAction';
import { VoiceShape } from '../../components/VoiceShape';
import { VoiceModeCard } from '../../components/VoiceModeCard';
import { tr } from '../../i18n/tr';
import { summarizeCamera, type CameraSummary, type FaceSample } from '../../lib/camera';
import { queuedOfflineText } from '../../lib/deviceText';
import { failureText, fixText, newIdempotencyKey, newSessionId, seededRandom } from '../../lib/feedback';
import { goBack } from '../../lib/navigation';
import { average, MAX_ANSWER_MS, pickQuestions } from '../../lib/interview';
import { discardRecording } from '../../lib/recordings';
import { useRecorder, type Finished } from '../../lib/useRecorder';
import { speak, stopSpeaking } from '../../lib/voice';
import { useUploads } from '../../state/uploads';
import { fonts, spacing, useTheme, useWide } from '../../theme/theme';
import { FaceCamera, faceTrackingAvailable, requestCameraPermission } from '../../../modules/prova-face';

/** One sent answer: an attempt id, or the problem code that kept it on the phone. */
type Answer = { questionId: string; attemptId: string | null; code: string | null };

function noticeFor(answer: Answer): string {
  if (answer.code === 'OFFLINE') return queuedOfflineText;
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

/** Follow-ups that were asked, by the id of the main question they belong to. */
type FollowUps = Record<string, Question[]>;

function Summary({ main, followUps, answers }: { main: Question[]; followUps: FollowUps; answers: Answer[] }) {
  const questions = main.flatMap((q, i) => [
    { ...q, label: tr.interview.questionLabel(i + 1) },
    ...(followUps[q.id] ?? []).map((f) => ({ ...f, label: tr.voice.followUpLabel })),
  ]);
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
      <TopBar />
      <Title>{tr.interview.summaryTitle}</Title>
      {avg !== null ? <Body strong>{tr.interview.summaryAverage(avg.toLocaleString('tr-TR'))}</Body> : null}
      {questions.map((q) => {
        const total = totalOf(q.id);
        return (
          <Card key={q.id} from="me">
            <Body muted>{q.label}</Body>
            <Body>{q.text}</Body>
            <Body strong>{total !== null ? total.toLocaleString('tr-TR') : tr.interview.pendingScore}</Body>
          </Card>
        );
      })}
      <Button label={tr.common.close} onPress={goBack} />
    </>
  );
}

/** thinking and asking exist only in the spoken interview: waiting for, then hearing, the interviewer. */
type Phase = 'prep' | 'answer' | 'review' | 'sent' | 'thinking' | 'asking';

function deleteTake(take: Finished | null): void {
  if (take) discardRecording(take.fileUri);
}

function Session({ questions }: { questions: Question[] }) {
  const theme = useTheme();
  const wide = useWide();
  const enqueue = useUploads((s) => s.enqueue);
  const queryClient = useQueryClient();
  const [sessionId] = useState(() => newSessionId());
  const [index, setIndex] = useState(0);
  const [phase, setPhase] = useState<Phase>('prep');
  const [take, setTake] = useState<Finished | null>(null);
  const [answers, setAnswers] = useState<Answer[]>([]);
  const [sending, setSending] = useState(false);
  const [finished, setFinished] = useState(false);
  const [voice, setVoice] = useState(false);
  const [followUp, setFollowUp] = useState<Question | null>(null);
  const [followUps, setFollowUps] = useState<FollowUps>({});
  const [repeated, setRepeated] = useState(false);
  const [prepPaused, setPrepPaused] = useState(false);
  const mainQuestion = questions[index];
  const question = followUp ?? mainQuestion;
  // Every spoken turn holds the number it started with; leaving or stopping raises it and ends the turn.
  const turn = useRef(0);
  const [prepEndsAt, setPrepEndsAt] = useState(() => Date.now() + (questions[0]?.prepSeconds ?? 0) * 1000);
  const [now, setNow] = useState(() => Date.now());
  // Optional camera (SPEC phase 4): samples stay in memory; only the summary ratios are sent.
  const [cameraOn, setCameraOn] = useState(false);
  const [cameraNote, setCameraNote] = useState<string | null>(null);
  const [cameraSummary, setCameraSummary] = useState<CameraSummary | null>(null);
  const samples = useRef<FaceSample[]>([]);
  const recordingRef = useRef(false);

  /** Set while the spoken interview is on: sends without the review step. */
  const spokenSend = useRef<((t: Finished, camera: CameraSummary | null) => Promise<void>) | null>(null);

  const onFinished = useCallback((t: Finished) => {
    recordingRef.current = false;
    const summary = summarizeCamera(samples.current);
    setCameraSummary(summary);
    samples.current = [];
    setTake(t);
    if (spokenSend.current) {
      setPhase('thinking');
      void spokenSend.current(t, summary);
    } else {
      setPhase('review');
    }
  }, []);
  const recorder = useRecorder(MAX_ANSWER_MS, onFinished, voice);
  const startRecording = recorder.start;

  const beginAnswer = useCallback(() => {
    stopSpeaking();
    samples.current = [];
    setCameraSummary(null);
    setPhase('answer');
    recordingRef.current = true;
    void startRecording();
  }, [startRecording]);

  const onSample = useCallback((sample: FaceSample) => {
    if (recordingRef.current) samples.current.push(sample);
  }, []);

  const toggleCamera = async () => {
    setCameraNote(null);
    if (cameraOn) {
      setCameraOn(false);
      return;
    }
    if (await requestCameraPermission()) setCameraOn(true);
    else setCameraNote(tr.camera.denied);
  };

  // Thinking time counts down, then recording starts by itself (SPEC 3.3).
  useEffect(() => {
    if (phase !== 'prep' || prepPaused) return undefined;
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
  }, [phase, prepPaused, prepEndsAt, beginAnswer]);

  useEffect(
    () => () => {
      turn.current++;
      stopSpeaking();
    },
    [],
  );

  const rerecord = () => {
    deleteTake(take);
    setTake(null);
    beginAnswer();
  };

  const send = async (t: Finished, camera: CameraSummary | null): Promise<Answer | null> => {
    if (!question) return null;
    setSending(true);
    try {
      const outcome = await enqueue({
        idempotencyKey: newIdempotencyKey(),
        type: 'INTERVIEW',
        questionId: question.id,
        sessionId,
        durationMs: t.durationMs,
        cameraEnabled: cameraOn,
        camera: cameraOn ? (camera ?? undefined) : undefined,
        fileUri: t.fileUri,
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
      void queryClient.invalidateQueries({ queryKey: ['attempts'] });
      return answer;
    } finally {
      setSending(false);
    }
  };

  const submitTake = async () => {
    if (take && (await send(take, cameraSummary))) setPhase('sent');
  };

  const next = () => {
    const upcoming = questions[index + 1];
    setFollowUp(null);
    setRepeated(false);
    if (!upcoming) {
      if (voice) void speak(tr.voice.closing);
      setFinished(true);
      return;
    }
    if (voice) void speak(`${tr.voice.nextIntro} ${upcoming.text}`);
    setIndex(index + 1);
    const t = Date.now();
    setNow(t);
    setPrepEndsAt(t + upcoming.prepSeconds * 1000);
    setPhase('prep');
  };

  /** One interviewer turn: wait for the reply, say it, then listen again (or go on to the next question). */
  const respond = async (attemptId: string) => {
    const mine = turn.current;
    const reply = await waitForFollowUp(attemptId, () => turn.current !== mine);
    if (turn.current !== mine) return;
    let say: string;
    if (reply.status === 'READY' && mainQuestion) {
      const asked = reply.question;
      setFollowUps((all) => ({ ...all, [mainQuestion.id]: [...(all[mainQuestion.id] ?? []), asked] }));
      setFollowUp(asked);
      setRepeated(false);
      say = asked.text;
    } else if (reply.status === 'REPEAT' && !repeated) {
      setRepeated(true);
      say = tr.voice.repeat;
    } else {
      next();
      return;
    }
    setPhase('asking');
    await speak(say);
    if (turn.current === mine) beginAnswer();
  };

  const sendSpoken = async (t: Finished, camera: CameraSummary | null) => {
    const mine = turn.current;
    try {
      const sent = await send(t, camera);
      if (turn.current !== mine) return;
      if (sent?.attemptId) await respond(sent.attemptId);
      else setPhase('sent');
    } catch {
      if (turn.current === mine) setPhase('review');
    }
  };
  useEffect(() => {
    spokenSend.current = voice ? sendSpoken : null;
  });

  const changeVoice = (on: boolean) => {
    setVoice(on);
    if (on && question) void speak(question.text);
    else stopSpeaking();
  };

  /** The thinking time starts over after the consent text is closed. */
  const pausePrep = (reading: boolean) => {
    setPrepPaused(reading);
    if (reading) return;
    const t = Date.now();
    setNow(t);
    setPrepEndsAt(t + (question?.prepSeconds ?? 0) * 1000);
  };

  /** Leaves the spoken interview mid-turn; the sent answer keeps being analysed. */
  const stopVoice = () => {
    turn.current++;
    stopSpeaking();
    setVoice(false);
    setPhase(phase === 'asking' ? 'answer' : 'sent');
  };

  if (!question) {
    return (
      <>
        <TopBar />
        <EmptyState message={tr.interview.noQuestions} />
      </>
    );
  }

  if (finished) return <Summary main={questions} followUps={followUps} answers={answers} />;

  const answer = answers.find((a) => a.questionId === question.id);
  const prepLeft = Math.max(0, Math.ceil((prepEndsAt - now) / 1000));

  const shapeSize = wide ? 300 : 200;
  const voiceCard =
    phase === 'prep' ? <VoiceModeCard on={voice} onChange={changeVoice} onReading={pausePrep} /> : null;
  const questionSide = (
    <>
      <Card>
        <Body muted>{followUp ? tr.voice.followUpLabel : tr.interview.interviewer}</Body>
        <Text
          accessibilityRole="header"
          style={[styles.question, wide && styles.questionWide, { color: theme.text }]}
        >
          {question.text}
        </Text>
        {question.reviewStatus === 'DRAFT' ? <Body muted>{tr.interview.draft}</Body> : null}
        <View style={styles.listen}>
          <Button
            label={tr.interview.listen}
            icon="wave"
            variant="secondary"
            onPress={() => void speak(question.text)}
          />
        </View>
      </Card>

      {cameraOn && (phase === 'prep' || phase === 'answer') ? (
        <View accessible accessibilityLabel={tr.camera.previewLabel} style={styles.preview}>
          <FaceCamera
            active
            style={StyleSheet.absoluteFill}
            onSample={onSample}
            onUnavailable={() => {
              setCameraOn(false);
              setCameraNote(tr.camera.unavailable);
            }}
          />
        </View>
      ) : null}

      {wide ? voiceCard : null}

      {phase === 'prep' && faceTrackingAvailable ? (
        <Card>
          <Button
            label={cameraOn ? tr.camera.turnOff : tr.camera.turnOn}
            variant="secondary"
            onPress={() => void toggleCamera()}
          />
          <Body muted>{tr.camera.privacy}</Body>
        </Card>
      ) : null}
      {cameraNote ? <Body>{cameraNote}</Body> : null}

    </>
  );

  const stage = (
    <>
      {phase === 'prep' ? (
        <View style={styles.stage}>
          <VoiceShape size={shapeSize} alive>
            <Text
              accessibilityLiveRegion="polite"
              accessibilityLabel={tr.interview.prepCountdown(prepLeft)}
              style={[styles.countdown, { color: theme.onVoice }]}
            >
              {prepLeft}
            </Text>
          </VoiceShape>
          <Heading>{tr.interview.prepTitle}</Heading>
          <Body muted style={styles.centered}>{tr.interview.answerHint}</Body>
          <Button label={tr.interview.skipPrep} onPress={beginAnswer} />
        </View>
      ) : null}

      {phase === 'answer' ? (
        <RecordStage recorder={recorder} maxMs={MAX_ANSWER_MS} hint={voice ? tr.voice.stopHint : undefined} />
      ) : null}

      {phase === 'thinking' ? (
        <View style={styles.stage}>
          <VoiceShape size={shapeSize} alive />
          <Loading label={sending ? tr.attempt.uploading : tr.voice.thinking} />
          {sending ? null : <Button label={tr.voice.stop} variant="secondary" onPress={stopVoice} />}
        </View>
      ) : null}

      {phase === 'asking' ? (
        <View style={styles.stage}>
          <VoiceShape size={shapeSize} alive level={0.4}>
            <Icon name="wave" color={theme.onVoice} size={shapeSize * 0.2} />
          </VoiceShape>
          <Heading>{tr.voice.asking}</Heading>
          <Button label={tr.voice.answerNow} onPress={stopSpeaking} />
          <Button label={tr.voice.stop} variant="secondary" onPress={stopVoice} />
        </View>
      ) : null}

      {phase === 'review' ? (
        <Card from="me">
          <Body>{tr.interview.review}</Body>
          {cameraOn && cameraSummary === null ? <Body muted>{tr.camera.notMeasured}</Body> : null}
          {sending ? (
            <Loading label={tr.attempt.uploading} />
          ) : (
            <>
              <Button label={tr.interview.send} onPress={() => void submitTake()} />
              <Button label={tr.interview.rerecord} variant="secondary" onPress={rerecord} />
            </>
          )}
        </Card>
      ) : null}

      {phase === 'sent' && answer ? (
        <Card from="me">
          <AnswerScore answer={answer} />
          <LimitAction code={answer.code} />
          <Button label={questions[index + 1] ? tr.interview.next : tr.interview.finish} onPress={next} />
        </Card>
      ) : null}
    </>
  );

  return (
    <>
      <TopBar index={index} count={questions.length} />
      <Columns left={questionSide} right={stage} center />
      {wide ? null : voiceCard}
    </>
  );
}

export default function InterviewScreen() {
  const { questionId, set } = useLocalSearchParams<{ questionId?: string; set?: string }>();
  const jobSet = set === 'job';
  const me = useMe();
  const requirements = useConsentRequirements();
  const bank = useQuestions(null);
  const single = useQuestion(questionId);
  const jobQuestions = useJobQuestions(true);
  // The job set is the newest posting's questions, already in order; the bank is the default.
  const all = jobSet ? jobQuestions : bank;
  const source = questionId ? single : all;
  const [seed] = useState(() => Math.floor(Math.random() * 2 ** 31));
  const role = me.data?.profile?.targetRole ?? null;
  const level = me.data?.profile?.experienceLevel ?? null;

  // Picked once per visit: the seed keeps the set stable while the profile query refreshes.
  const questions = useMemo(() => {
    if (questionId) return single.data ? [single.data] : [];
    if (!all.data) return [];
    if (jobSet) return all.data;
    return pickQuestions(all.data, role, level, seededRandom(seed));
  }, [all.data, single.data, role, level, questionId, seed, jobSet]);

  if (me.isPending || requirements.isPending || source.isPending) return <Screen><TopBar /><Loading /></Screen>;
  if (source.isError || me.isError) {
    return (
      <Screen>
        <TopBar />
        <ErrorState
          onRetry={() => {
            void source.refetch();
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
        <TopBar />
        <Card>
          <Body>{tr.errors.CONSENT_REQUIRED}</Body>
          <Button label={tr.common.continue} onPress={() => router.push('/consent')} />
        </Card>
      </Screen>
    );
  }
  return (
    <Screen wide>
      <Session questions={questions} />
    </Screen>
  );
}

const styles = StyleSheet.create({
  question: { fontFamily: fonts.medium, fontSize: 23, lineHeight: 31 },
  questionWide: { fontSize: 31, lineHeight: 41 },
  listen: { alignItems: 'flex-start' },
  stage: { alignItems: 'center', gap: spacing.md, paddingVertical: spacing.md },
  countdown: { fontFamily: fonts.medium, fontSize: 40, fontVariant: ['tabular-nums'] },
  centered: { textAlign: 'center' },
  score: { gap: spacing.sm },
  preview: { height: 200, borderRadius: 28, borderBottomRightRadius: 8, overflow: 'hidden' },
});
