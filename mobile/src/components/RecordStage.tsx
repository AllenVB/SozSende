import { Pressable, StyleSheet, Text, View } from 'react-native';
import { tr } from '../i18n/tr';
import { micDeniedText } from '../lib/deviceText';
import type { useRecorder } from '../lib/useRecorder';
import { fonts, spacing, useTheme, useWide } from '../theme/theme';
import { Icon } from './Icon';
import { Body } from './ui';
import { VoiceShape } from './VoiceShape';

/** 42 s → "0:42" */
export function clock(ms: number): string {
  const s = Math.floor(ms / 1000);
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
}

type Props = {
  recorder: ReturnType<typeof useRecorder>;
  maxMs: number;
  startLabel?: string;
  /** Shown under the clock while recording. */
  hint?: string;
};

/** The breathing record button with its clock and messages; shared by interview, reading and lessons. */
export function RecordStage({ recorder, maxMs, startLabel = tr.recorder.start, hint = tr.recorder.stopHint }: Props) {
  const theme = useTheme();
  const size = useWide() ? 300 : 220;
  const { isRecording, error } = recorder;
  const label = isRecording ? tr.recorder.stop : startLabel;
  return (
    <View style={styles.stage}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityHint={isRecording ? tr.recorder.stopHint : tr.recorder.startHint}
        onPress={() => void (isRecording ? recorder.stop() : recorder.start())}
        style={({ pressed }) => ({ opacity: pressed ? 0.85 : 1 })}
      >
        <VoiceShape size={size} alive={isRecording} level={recorder.level}>
          <Icon name={isRecording ? 'stop' : 'mic'} color={theme.onVoice} size={size * 0.2} />
        </VoiceShape>
      </Pressable>
      {isRecording ? (
        <View accessible accessibilityLabel={tr.recorder.recording} style={styles.texts}>
          <Text style={[styles.clock, { color: theme.text }]}>{clock(recorder.durationMs)}</Text>
          <Body strong>{tr.recorder.listening}</Body>
          <Body muted style={styles.center}>
            {`${hint} ${tr.recorder.limit(clock(maxMs))}`}
          </Body>
        </View>
      ) : (
        <Body strong>{label}</Body>
      )}
      {recorder.autoStopped ? <Body muted>{tr.recorder.autoStopped}</Body> : null}
      {error ? (
        <Body style={styles.center}>
          {error === 'tooShort' ? tr.recorder.tooShort(5) : error === 'permission' ? micDeniedText : tr.recorder.failed}
        </Body>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  stage: { alignItems: 'center', gap: spacing.md, paddingVertical: spacing.md },
  texts: { alignItems: 'center', gap: spacing.xs },
  clock: { fontFamily: fonts.medium, fontSize: 40, lineHeight: 46, fontVariant: ['tabular-nums'] },
  center: { textAlign: 'center' },
});
