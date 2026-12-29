import { useQueryClient } from '@tanstack/react-query';
import { router, useLocalSearchParams } from 'expo-router';
import { useCallback, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { hasCurrentConsent, useConsentRequirements, useMe } from '../../api/consents';
import { useLesson } from '../../api/progress';
import { Body, Button, Card, ErrorState, Loading, Screen, Title } from '../../components/ui';
import { LimitAction } from '../../components/LimitAction';
import { RecordStage } from '../../components/RecordStage';
import { tr } from '../../i18n/tr';
import { queuedOfflineText } from '../../lib/deviceText';
import { newIdempotencyKey } from '../../lib/feedback';
import { useRecorder, type Finished } from '../../lib/useRecorder';
import { useUploads } from '../../state/uploads';
import { fonts, spacing, useTheme } from '../../theme/theme';

export default function LessonScreen() {
  const theme = useTheme();
  const { id } = useLocalSearchParams<{ id: string }>();
  const lesson = useLesson(id);
  const me = useMe();
  const requirements = useConsentRequirements();
  const enqueue = useUploads((s) => s.enqueue);
  const queryClient = useQueryClient();
  const [notice, setNotice] = useState<string | null>(null);
  const [noticeCode, setNoticeCode] = useState<string | null>(null);
  const [sending, setSending] = useState(false);
  const maxMs = (lesson.data?.maxSeconds ?? 60) * 1000;

  const onFinished = useCallback(
    async (take: Finished) => {
      setSending(true);
      setNotice(null);
      setNoticeCode(null);
      try {
        const outcome = await enqueue({
          idempotencyKey: newIdempotencyKey(),
          type: 'LESSON',
          lessonId: id,
          durationMs: take.durationMs,
          fileUri: take.fileUri,
          createdAt: new Date().toISOString(),
        });
        if (outcome?.kind === 'submitted') {
          void queryClient.invalidateQueries({ queryKey: ['attempts'] });
          router.replace({ pathname: '/attempt/[id]', params: { id: outcome.attemptId } });
        } else if (outcome?.kind === 'blocked' || outcome?.kind === 'dropped') {
          setNotice(tr.errors[outcome.code] ?? tr.common.error);
          setNoticeCode(outcome.code);
        } else {
          setNotice(queuedOfflineText);
        }
      } finally {
        setSending(false);
      }
    },
    [enqueue, id, queryClient],
  );

  const recorder = useRecorder(maxMs, (take) => void onFinished(take));

  if (lesson.isPending || me.isPending || requirements.isPending) return <Screen><Loading /></Screen>;
  if (lesson.isError || !lesson.data) return <Screen><ErrorState onRetry={() => void lesson.refetch()} /></Screen>;

  const l = lesson.data;
  const audio = requirements.data?.find((r) => r.type === 'AUDIO_PROCESSING');
  const consented = hasCurrentConsent(me.data, audio);

  return (
    <Screen>
      <Body muted>{tr.lessons.kinds[l.kind] ?? l.kind}</Body>
      <Title>{l.title}</Title>
      {l.reviewStatus === 'DRAFT' ? <Body muted>{tr.lessons.draft}</Body> : null}
      <Card>
        <Body>{l.instructions}</Body>
        <Body muted>{tr.lessons.targetSeconds(l.maxSeconds)}</Body>
      </Card>
      {l.content ? (
        <Card>
          {l.kind === 'FREE_SPEECH' ? <Body muted>{tr.lessons.topic}</Body> : null}
          <Text style={[styles.content, { color: theme.text }]}>{l.content}</Text>
        </Card>
      ) : null}

      {l.status === 'LOCKED' ? (
        <Body>{tr.lessons.lockedHint}</Body>
      ) : !consented ? (
        <Card>
          <Body>{tr.errors.CONSENT_REQUIRED}</Body>
          <Button label={tr.common.continue} onPress={() => router.push('/consent')} />
        </Card>
      ) : sending ? (
        <Loading label={tr.attempt.uploading} />
      ) : (
        <View style={styles.controls}>
          <RecordStage recorder={recorder} maxMs={maxMs} startLabel={tr.lessons.start} />
          {notice ? <Body>{notice}</Body> : null}
          <LimitAction code={noticeCode} />
        </View>
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  content: { fontFamily: fonts.regular, fontSize: 21, lineHeight: 33 },
  controls: { gap: spacing.sm },
});
