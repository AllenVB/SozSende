import { StyleSheet, Text, View } from 'react-native';
import type { TrendPoint } from '../api/types';
import { tr } from '../i18n/tr';
import { seriesByCriterion } from '../lib/progressChart';
import { spacing, useTheme } from '../theme/theme';
import { Body, Card } from './ui';

const BAR_HEIGHT = 48;

/** One small bar row per criterion, oldest left (SPEC 6 history chart). Text summary for VoiceOver. */
export function ProgressChart({ trend }: { trend: TrendPoint[] }) {
  const theme = useTheme();
  const series = seriesByCriterion(trend);
  return (
    <Card>
      <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
        {tr.progressChart.title}
      </Text>
      {series.length === 0 ? <Body muted>{tr.progressChart.empty}</Body> : null}
      {series.map((s) => {
        const name = tr.result.criteria[s.criterion] ?? s.criterion;
        const last = s.last.toLocaleString('tr-TR');
        const change = s.change === null ? '' : `${s.change > 0 ? '+' : ''}${s.change.toLocaleString('tr-TR')}`;
        const summary = `${name}: ${tr.progressChart.last(last)}, ${tr.progressChart.change(change)}`;
        return (
          <View key={s.criterion} accessible accessibilityLabel={summary} style={styles.series}>
            <Body>{`${name} · ${tr.progressChart.last(last)} (${change})`}</Body>
            <View style={styles.bars}>
              {s.values.map((v, i) => (
                <View
                  key={i}
                  style={[
                    styles.bar,
                    { height: Math.max(2, (v / 100) * BAR_HEIGHT), backgroundColor: theme.primary },
                  ]}
                />
              ))}
            </View>
          </View>
        );
      })}
    </Card>
  );
}

const styles = StyleSheet.create({
  heading: { fontSize: 18, fontWeight: '700' },
  series: { gap: spacing.xs },
  bars: { flexDirection: 'row', alignItems: 'flex-end', gap: 3, height: BAR_HEIGHT },
  bar: { flex: 1, maxWidth: 14, borderRadius: 2 },
});
