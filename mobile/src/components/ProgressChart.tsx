import { StyleSheet, Text, View } from 'react-native';
import type { TrendPoint } from '../api/types';
import { tr } from '../i18n/tr';
import { seriesByCriterion } from '../lib/progressChart';
import { fonts, spacing, useTheme } from '../theme/theme';
import { Body, Card, Heading } from './ui';

const BAR_HEIGHT = 48;
const TREND_HEIGHT = 110;

const signed = (n: number) => `${n > 0 ? '+' : ''}${n.toLocaleString('tr-TR')}`;

/** The last few interview answers as rounded bars; the newest one in the voice colour. */
export function ScoreTrend({ scores }: { scores: number[] }) {
  const theme = useTheme();
  const change = signed((scores.at(-1) as number) - (scores[0] as number));
  return (
    <Card from="me">
      <View accessible accessibilityLabel={`${tr.home.trendTitle}: ${scores.join(', ')}. ${tr.home.trendChange(change)}`}>
        <Heading>{tr.home.trendTitle}</Heading>
        <Body muted>{tr.home.trendChange(change)}</Body>
        <View style={styles.trend}>
          {scores.map((score, i) => (
            <View key={i} style={styles.trendColumn}>
              <Text style={[styles.trendValue, { color: theme.textMuted }]}>{score}</Text>
              <View
                style={[
                  styles.trendBar,
                  {
                    height: Math.max(12, (score / 100) * TREND_HEIGHT),
                    backgroundColor: i === scores.length - 1 ? theme.voice : theme.soft,
                  },
                ]}
              />
            </View>
          ))}
        </View>
      </View>
    </Card>
  );
}

/** One small bar row per criterion, oldest left (SPEC 6 history chart). Text summary for VoiceOver. */
export function ProgressChart({ trend }: { trend: TrendPoint[] }) {
  const theme = useTheme();
  const series = seriesByCriterion(trend);
  return (
    <Card from="me">
      <Heading>{tr.progressChart.title}</Heading>
      {series.length === 0 ? <Body muted>{tr.progressChart.empty}</Body> : null}
      {series.map((s) => {
        const name = tr.result.criteria[s.criterion] ?? s.criterion;
        const last = s.last.toLocaleString('tr-TR');
        const change = s.change === null ? '' : signed(s.change);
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
                    {
                      height: Math.max(4, (v / 100) * BAR_HEIGHT),
                      backgroundColor: i === s.values.length - 1 ? theme.primary : theme.soft,
                    },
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
  trend: { flexDirection: 'row', alignItems: 'flex-end', gap: 10, marginTop: spacing.md },
  trendColumn: { flex: 1, alignItems: 'center', gap: 6 },
  trendValue: { fontFamily: fonts.regular, fontSize: 14 },
  trendBar: { width: '100%', maxWidth: 40, borderRadius: 19, borderBottomRightRadius: 6 },
  series: { gap: spacing.xs },
  bars: { flexDirection: 'row', alignItems: 'flex-end', gap: 4, height: BAR_HEIGHT },
  bar: { flex: 1, maxWidth: 16, borderRadius: 8, borderBottomRightRadius: 3 },
});
