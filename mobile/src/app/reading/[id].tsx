import { useQueryClient } from '@tanstack/react-query';
import { router, useLocalSearchParams } from 'expo-router';
import { useCallback, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { hasCurrentConsent, useConsentRequirements, useMe } from '../../api/consents';
import { useReadingText } from '../../api/content';
import { Body, Button, Card, ErrorState, Loading, Screen } from '../../components/ui';
import { LimitAction } from '../../components/LimitAction';
import { tr } from '../../i18n/tr';
import { newIdempotencyKey } from '../../lib/feedback';
import { useRecorder, type Finished } from '../../lib/useRecorder';
import { useUploads } from '../../state/uploads';
import { spacing, useTheme } from '../../theme/theme';

/** SPEC 3.1: reading takes last at most 90 s. */
const MAX_READING_MS = 90_000;

export default function ReadingScreen() {
  const theme = useTheme();
  const { id } = useLocalSearchParams<{ id: string }>();
  const text = useReadingText(id);
  const me = useMe();
  const requirements = useConsentRequirements();
  const enqueue = useUploads((s) => s.enqueue);
  const queryClient = useQueryClient();
  const [notice, setNotice] = useState<string | null>(null);
  const [noticeCode, setNoticeCode] = useState<string | null>(null);
  const [sending, setSending] = useState(false);

  const onFinished = useCallback(
    async (take: Finished) => {
      setSending(true);
      setNotice(null);
      setNoticeCode(null);
      try {
        const outcome = await enqueue({
          idempotencyKey: newIdempotencyKey(),
          type: 'READING',
          readingTextId: id,
          durationMs: take.durationMs,
          fileUri: take.fileUri,
          createdAt: new Date().toISOString(),
        });
        if (outcome?.kind === 'submitted') {
          void queryClient.invalidateQueries({ queryKey: ['attempts'] });
          router.replace({ pathname: '/attempt/[id]', params: { id: outcome.attemptId } });
        } else if (outcome?.kind === 'blocked') {
          setNotice(tr.errors[outcome.code] ?? tr.common.error);
          setNoticeCode(outcome.code);
        } else if (outcome?.kind === 'dropped') {
          setNotice(tr.common.error);
        } else {
          setNotice(tr.attempt.queuedOffline);
        }
      } finally {
        setSending(false);
      }
    },
    [enqueue, id, queryClient],
  );

  const recorder = useRecorder(MAX_READING_MS, (take) => void onFinished(take));

  if (text.isPending || me.isPending || requirements.isPending) return <Screen><Loading /></Screen>;
  if (text.isError || !text.data) return <Screen><ErrorState onRetry={() => void text.refetch()} /></Screen>;

  const audio = requirements.data?.find((r) => r.type === 'AUDIO_PROCESSING');
  const consented = hasCurrentConsent(me.data, audio);
  const seconds = Math.floor(recorder.durationMs / 1000);
  const recorderError =
    recorder.error === 'tooShort'
      ? tr.recorder.tooShort(5)
      : recorder.error === 'permission'
        ? tr.consent.micDenied
        : recorder.error === 'start'
          ? tr.recorder.failed
          : null;

  return (
    <Screen>
      <Card>
        <Text accessibilityRole="header" style={[styles.title, { color: theme.text }]}>
          {text.data.title}
        </Text>
        {text.data.reviewStatus === 'DRAFT' ? <Body muted>{tr.reading.draft}</Body> : null}
        <Text style={[styles.text, { color: theme.text }]}>{text.data.text}</Text>
      </Card>

      {!consented ? (
        <Card>
          <Body>{tr.errors.CONSENT_REQUIRED}</Body>
          <Button label={tr.common.continue} onPress={() => router.push('/consent')} />
        </Card>
      ) : sending ? (
        <Loading label={tr.attempt.uploading} />
      ) : (
        <View style={styles.controls}>
          {!recorder.isRecording ? <Body muted>{tr.reading.instructions}</Body> : null}
          {recorder.isRecording ? (
            <Text
              accessibilityLiveRegion="polite"
              style={[styles.timer, { color: theme.text }]}
            >
              ● {tr.recorder.recording} · {tr.recorder.elapsed(seconds, MAX_READING_MS / 1000)}
            </Text>
          ) : null}
          <Button
            label={recorder.isRecording ? tr.recorder.stop : tr.recorder.start}
            accessibilityHint={recorder.isRecording ? tr.recorder.stopHint : tr.recorder.startHint}
            onPress={() => void (recorder.isRecording ? recorder.stop() : recorder.start())}
          />
          {recorder.autoStopped ? <Body muted>{tr.recorder.autoStopped}</Body> : null}
          {recorderError ? <Body>{recorderError}</Body> : null}
          {notice ? <Body>{notice}</Body> : null}
          <LimitAction code={noticeCode} />
        </View>
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  title: { fontSize: 20, fontWeight: '700' },
  text: { fontSize: 20, lineHeight: 30 },
  controls: { gap: spacing.sm },
  timer: { fontSize: 18, fontWeight: '600', textAlign: 'center' },
});
