import { useAudioPlayer, useAudioPlayerStatus } from 'expo-audio';
import { router, useLocalSearchParams } from 'expo-router';
import { useEffect, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { isFinal, useAttempt, useComparison, useDeleteAttempt } from '../../api/attempts';
import { ResultView } from '../../components/ResultView';
import { Body, Button, Card, ErrorState, Loading, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { VoiceShape } from '../../components/VoiceShape';
import { confirm } from '../../lib/confirm';
import { failureText } from '../../lib/feedback';
import { goBack } from '../../lib/navigation';
import { spacing } from '../../theme/theme';

/** After this long the user may leave; the result shows up in history later (SPEC 3.5). */
const SLOW_AFTER_MS = 60_000;

function Playback({ url }: { url: string }) {
  const player = useAudioPlayer(url);
  const status = useAudioPlayerStatus(player);
  return (
    <Button
      variant="secondary"
      label={status.playing ? tr.result.stopPlayback : tr.result.playback}
      onPress={() => {
        if (status.playing) {
          player.pause();
        } else {
          void player.seekTo(0);
          player.play();
        }
      }}
    />
  );
}

/** Mirrors `lessonPassScore` in the API's scoring config (SPEC 7). */
const LESSON_PASS_SCORE = 70;

export default function AttemptScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const attempt = useAttempt(id);
  const remove = useDeleteAttempt();
  const interviewQuestion = attempt.data?.result ? (attempt.data.attempt.questionId ?? undefined) : undefined;
  const first = useComparison(interviewQuestion).data?.first;
  const [slow, setSlow] = useState(false);

  useEffect(() => {
    const timer = setTimeout(() => setSlow(true), SLOW_AFTER_MS);
    return () => clearTimeout(timer);
  }, []);

  if (attempt.isPending) return <Screen><Loading /></Screen>;
  if (attempt.isError) return <Screen><ErrorState onRetry={() => void attempt.refetch()} /></Screen>;

  const detail = attempt.data;
  const gain =
    first && first.attempt.id !== detail.attempt.id && first.result?.total != null && detail.result?.total != null
      ? Math.round(detail.result.total - first.result.total)
      : 0;
  const headline = gain > 0 ? tr.result.betterThanFirst(String(gain)) : undefined;
  const retake = () => {
    const { readingTextId, questionId, lessonId } = detail.attempt;
    if (lessonId) router.replace({ pathname: '/lesson/[id]', params: { id: lessonId } });
    else if (readingTextId) router.replace({ pathname: '/reading/[id]', params: { id: readingTextId } });
    else if (questionId) router.replace({ pathname: '/interview', params: { questionId } });
    else goBack();
  };

  if (!isFinal(detail)) {
    const stage = detail.stage ? tr.attempt.stages[detail.stage] : undefined;
    return (
      <Screen>
        <View style={styles.waiting}>
          <VoiceShape size={220} alive />
          <Title>{tr.attempt.waitingTitle}</Title>
          <View accessible accessibilityLiveRegion="polite">
            <Body muted>{stage ?? tr.attempt.stages.QUEUED}</Body>
          </View>
        </View>
        {slow ? (
          <>
            <Body muted>{tr.attempt.slow}</Body>
            <Button label={tr.attempt.leave} variant="secondary" onPress={goBack} />
          </>
        ) : null}
      </Screen>
    );
  }

  if (detail.attempt.status !== 'COMPLETED' || !detail.result) {
    return (
      <Screen>
        <Title>{tr.attempt.failedTitle}</Title>
        <Card>
          <Body>{failureText(detail.attempt.failureReason)}</Body>
          <Body muted>{tr.attempt.notCounted}</Body>
        </Card>
        <Button label={tr.attempt.tryAgain} onPress={retake} />
      </Screen>
    );
  }

  return (
    <Screen wide>
      <ResultView result={detail.result} headline={headline} />
      <View style={styles.actions}>
      {detail.audioUrl ? <Playback url={detail.audioUrl} /> : null}
      {detail.attempt.type === 'LESSON' && detail.result.total !== null ? (
        <Card>
          <Body>{detail.result.total >= LESSON_PASS_SCORE ? tr.lessons.passed : tr.lessons.notPassed}</Body>
        </Card>
      ) : null}
      {detail.attempt.type === 'LESSON' ? <Button label={tr.lessons.again} onPress={retake} /> : null}
      {detail.attempt.type === 'READING' ? <Button label={tr.result.again} onPress={retake} /> : null}
      {detail.attempt.type === 'INTERVIEW' && detail.attempt.questionId ? (
        <>
          <Button label={tr.interview.rerecord} onPress={retake} />
          <Button
            label={tr.interview.compare}
            variant="secondary"
            onPress={() =>
              router.push({ pathname: '/compare/[questionId]', params: { questionId: detail.attempt.questionId as string } })
            }
          />
        </>
      ) : null}
      <Button
        label={tr.result.delete}
        variant="secondary"
        disabled={remove.isPending}
        onPress={() =>
          confirm({
            title: tr.result.deleteConfirmTitle,
            body: tr.result.deleteConfirmBody,
            action: tr.result.deleteConfirm,
            onConfirm: () => remove.mutate(detail.attempt.id, { onSuccess: goBack }),
          })
        }
      />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  waiting: { alignItems: 'center', gap: spacing.md, paddingVertical: spacing.xl },
  actions: { width: '100%', maxWidth: 520, alignSelf: 'center', gap: 12, marginTop: spacing.sm },
});
