import { StyleSheet, Text, View } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import { tr } from '../i18n/tr';
import { fonts, spacing, useTheme } from '../theme/theme';
import { Body } from './ui';
import { PEBBLE_A } from './VoiceShape';

type Props = { score: number | null; label: string; headline: string; beta: boolean };

/** The big score at the top of a result or a report. */
export function ScorePebble({ score, label, headline, beta }: Props) {
  const theme = useTheme();
  const text = score === null ? tr.common.notMeasured : score.toLocaleString('tr-TR');
  return (
    <View style={styles.score}>
      <View style={styles.pebble}>
        <Svg style={StyleSheet.absoluteFill} viewBox="0 0 100 100">
          <Path d={PEBBLE_A} fill={theme.primary} />
        </Svg>
        <Text
          accessibilityLabel={`${label}: ${text}`}
          adjustsFontSizeToFit
          numberOfLines={1}
          style={[score === null ? styles.unmeasured : styles.total, { color: theme.onPrimary }]}
        >
          {text}
        </Text>
      </View>
      <View style={styles.scoreText}>
        <Text accessibilityRole="header" style={[styles.headline, { color: theme.text }]}>
          {headline}
        </Text>
        {beta ? <Body muted>{tr.result.betaNote}</Body> : null}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  score: { flexDirection: 'row', alignItems: 'center', gap: 20, paddingHorizontal: 6 },
  pebble: { width: 128, height: 128, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 14 },
  total: { fontFamily: fonts.medium, fontSize: 46 },
  unmeasured: { fontFamily: fonts.medium, fontSize: 18 },
  scoreText: { flex: 1, gap: spacing.xs },
  headline: { fontFamily: fonts.medium, fontSize: 25, lineHeight: 30 },
});
