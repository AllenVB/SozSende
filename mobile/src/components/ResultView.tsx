import { StyleSheet, Text, View } from 'react-native';
import type { AttemptResult, CriterionScore, Evaluation, EvaluationItem } from '../api/types';
import { tr } from '../i18n/tr';
import { criterionLabel, fixText, markedWords, transcriptParts, type MarkedWord } from '../lib/feedback';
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

function TranscriptText({ transcript, fillerWords }: { transcript: string; fillerWords: Record<string, number> | null | undefined }) {
  const theme = useTheme();
  const parts = transcriptParts(transcript, fillerWords);
  return (
    <Text style={[styles.marked, { color: theme.text }]}>
      {parts.map((p, i) => (
        <Text key={`${i}-${p.text}`} style={p.filler ? { color: WARNING, fontWeight: '700' as const } : undefined}>
          {p.text}
          {i < parts.length - 1 ? ' ' : ''}
        </Text>
      ))}
    </Text>
  );
}

const CONTENT_MAX_ITEM = 20;
const CONTENT_KEYS = ['relevance', 'example', 'structure', 'roleFit', 'concision'] as const;

function ItemList({ title, items }: { title: string; items: EvaluationItem[] }) {
  const theme = useTheme();
  if (items.length === 0) return null;
  return (
    <View style={styles.criterion}>
      <Text accessibilityRole="header" style={[styles.subheading, { color: theme.text }]}>
        {title}
      </Text>
      {items.map((item) => (
        <View key={`${item.text}|${item.evidence}`} style={styles.item}>
          <Body>• {item.text}</Body>
          <Body muted>{tr.evaluation.evidence(item.evidence)}</Body>
        </View>
      ))}
    </View>
  );
}

/** Content feedback for interview answers: five sub-scores, evidence-backed notes, a better answer. */
export function EvaluationView({ evaluation }: { evaluation: Evaluation }) {
  const theme = useTheme();
  return (
    <Card>
      <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
        {tr.evaluation.title}
      </Text>
      {CONTENT_KEYS.map((key) => (
        <View key={key} style={styles.row}>
          <Body>{tr.evaluation.scores[key]}</Body>
          <Text style={[styles.criterionValue, { color: theme.text }]}>
            {evaluation.scores[key]} / {CONTENT_MAX_ITEM}
          </Text>
        </View>
      ))}
      <ItemList title={tr.evaluation.strengths} items={evaluation.strengths} />
      <ItemList title={tr.evaluation.improvements} items={evaluation.improvements} />
      {evaluation.improvedAnswer ? (
        <View style={styles.criterion}>
          <Text accessibilityRole="header" style={[styles.subheading, { color: theme.text }]}>
            {tr.evaluation.improvedTitle}
          </Text>
          <Body>{evaluation.improvedAnswer}</Body>
          <Body muted>{tr.evaluation.improvedNote}</Body>
        </View>
      ) : null}
    </Card>
  );
}

const percent = (v: number) => Math.round(v * 100).toLocaleString('tr-TR');

/** The four on-device ratios; the smile share is information only (SPEC 4.2). */
function CameraDetails({ camera }: { camera: NonNullable<NonNullable<AttemptResult['metrics']>['camera']> }) {
  const theme = useTheme();
  return (
    <Card>
      <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
        {tr.camera.title}
      </Text>
      <Body>{tr.camera.gaze(percent(camera.gazeRatio))}</Body>
      <Body>{tr.camera.stability(percent(camera.headStability))}</Body>
      <Body>{tr.camera.framing(percent(camera.framingRatio))}</Body>
      {camera.smileRatio !== null ? <Body muted>{tr.camera.smile(percent(camera.smileRatio))}</Body> : null}
    </Card>
  );
}

export function ResultView({ result }: { result: AttemptResult }) {
  const theme = useTheme();
  const words = markedWords(result.metrics?.alignment);
  const hasFillers = Object.keys(result.metrics?.fillerWords ?? {}).length > 0;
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

      {result.metrics?.camera ? <CameraDetails camera={result.metrics.camera} /> : null}

      {result.evaluation ? <EvaluationView evaluation={result.evaluation} /> : null}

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
          <TranscriptText transcript={result.transcript} fillerWords={result.metrics?.fillerWords} />
          {hasFillers ? <Body muted>{tr.result.fillerLegend}</Body> : null}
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
  subheading: { fontSize: 16, fontWeight: '700', marginTop: spacing.sm },
  item: { gap: 2 },
  criterion: { gap: spacing.xs },
  criterionLabel: { fontSize: 16 },
  criterionValue: { fontSize: 16, fontWeight: '600' },
  track: { height: 8, borderRadius: 4, overflow: 'hidden' },
  fill: { height: 8, borderRadius: 4 },
  marked: { fontSize: 18, lineHeight: 28 },
});
