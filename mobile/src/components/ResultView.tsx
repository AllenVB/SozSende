import { StyleSheet, Text, View } from 'react-native';
import type { AttemptResult, CriterionScore } from '../api/types';
import { tr } from '../i18n/tr';
import { criterionLabel, fixText, markedWords, type MarkedWord } from '../lib/feedback';
import { spacing, useTheme } from '../theme/theme';
import { Body, Card } from './ui';

const WARNING = '#C26A00';
const GOOD = '#2E7D4F';

export function CriterionBar({ item }: { item: CriterionScore }) {
  const theme = useTheme();
  const label = criterionLabel(item.criterion);
  const tempo = item.criterion === 'TEMPO' && item.label ? ` · ${tr.result.tempoLabels[item.label] ?? ''}` : '';
  const value = item.score === null ? tr.common.notMeasured : `${Math.round(item.score)}`;
  return (
    <View accessible accessibilityLabel={`${label}: ${value}`} style={styles.criterion}>
      <View style={styles.row}>
        <Text style={[styles.criterionLabel, { color: theme.text }]}>
          {label}
          {tempo}
        </Text>
        <Text style={[styles.criterionValue, { color: item.score === null ? theme.textMuted : theme.text }]}>
          {value}
        </Text>
      </View>
      <View style={[styles.track, { backgroundColor: theme.track }]}>
        {item.score !== null ? (
          <View style={[styles.fill, { width: `${Math.max(0, Math.min(100, item.score))}%`, backgroundColor: theme.primary }]} />
        ) : null}
      </View>
    </View>
  );
}

export function MarkedText({ words }: { words: MarkedWord[] }) {
  const theme = useTheme();
  if (words.length === 0) return null;
  return (
    <Text style={[styles.marked, { color: theme.text }]}>
      {words.map((w, i) => {
        const style =
          w.kind === 'ok'
            ? { color: GOOD }
            : w.kind === 'wrong'
              ? { color: WARNING, fontWeight: '700' as const }
              : w.kind === 'skipped'
                ? { color: theme.textMuted, textDecorationLine: 'line-through' as const }
                : { color: WARNING };
        const text = w.kind === 'extra' ? `[${w.text}]` : w.text;
        return (
          <Text key={`${i}-${w.text}`} style={style}>
            {text}
            {i < words.length - 1 ? ' ' : ''}
          </Text>
        );
      })}
    </Text>
  );
}

export function ResultView({ result }: { result: AttemptResult }) {
  const theme = useTheme();
  const words = markedWords(result.metrics?.alignment);
  const total = result.total === null ? tr.common.notMeasured : result.total.toLocaleString('tr-TR');
  return (
    <View style={styles.stack}>
      <Card>
        <View style={styles.row}>
          <Body muted>{tr.result.total}</Body>
          {result.beta ? (
            <Text style={[styles.badge, { color: theme.primary, borderColor: theme.primary }]}>{tr.beta}</Text>
          ) : null}
        </View>
        <Text accessibilityLabel={`${tr.result.total}: ${total}`} style={[styles.total, { color: theme.text }]}>
          {total}
        </Text>
        {result.beta ? <Body muted>{tr.result.betaNote}</Body> : null}
      </Card>

      <Card>
        <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
          {tr.result.priorityTitle}
        </Text>
        <Body>{fixText(result.priorityFix)}</Body>
      </Card>

      {result.criteria && result.criteria.length > 0 ? (
        <Card>
          <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
            {tr.result.criteriaTitle}
          </Text>
          {result.criteria.map((c) => (
            <CriterionBar key={c.criterion} item={c} />
          ))}
        </Card>
      ) : null}

      {words.length > 0 ? (
        <Card>
          <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
            {tr.result.markedTitle}
          </Text>
          <MarkedText words={words} />
          <Body muted>{tr.result.legend}</Body>
        </Card>
      ) : null}

      {result.transcript ? (
        <Card>
          <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
            {tr.result.transcriptTitle}
          </Text>
          <Body>{result.transcript}</Body>
        </Card>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  stack: { gap: spacing.md },
  row: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  total: { fontSize: 48, fontWeight: '700' },
  badge: {
    borderWidth: 1,
    borderRadius: 6,
    paddingHorizontal: spacing.sm,
    fontSize: 13,
    fontWeight: '600',
    textTransform: 'uppercase',
  },
  heading: { fontSize: 18, fontWeight: '700' },
  criterion: { gap: spacing.xs },
  criterionLabel: { fontSize: 16 },
  criterionValue: { fontSize: 16, fontWeight: '600' },
  track: { height: 8, borderRadius: 4, overflow: 'hidden' },
  fill: { height: 8, borderRadius: 4 },
  marked: { fontSize: 18, lineHeight: 28 },
});
