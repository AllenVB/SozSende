import { StyleSheet, Text, View } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import type { AttemptResult, CriterionScore, Evaluation, EvaluationItem } from '../api/types';
import { tr } from '../i18n/tr';
import { criterionLabel, fixText, markedWords, transcriptParts, type MarkedWord } from '../lib/feedback';
import { fonts, spacing, useTheme, useWide } from '../theme/theme';
import { Body, Card, Columns, Heading } from './ui';
import { PEBBLE_A } from './VoiceShape';

/** Mirrors the lesson pass score: below it a bar takes the warmer colour, never a red alarm (SPEC 6). */
const WEAK_BELOW = 70;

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
          <View style={[styles.fill, { width: `${Math.max(0, Math.min(100, item.score))}%`, backgroundColor: item.score < WEAK_BELOW ? theme.voice : theme.primary }]} />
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
            ? { color: theme.good }
            : w.kind === 'wrong'
              ? { color: theme.warning, fontFamily: fonts.semibold }
              : w.kind === 'skipped'
                ? { color: theme.textMuted, textDecorationLine: 'line-through' as const }
                : { color: theme.warning };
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
        <Text key={`${i}-${p.text}`} style={p.filler ? { color: theme.warning, fontFamily: fonts.semibold } : undefined}>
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
      <Heading>{tr.evaluation.title}</Heading>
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
  return (
    <Card>
      <Heading>{tr.camera.title}</Heading>
      <Body>{tr.camera.gaze(percent(camera.gazeRatio))}</Body>
      <Body>{tr.camera.stability(percent(camera.headStability))}</Body>
      <Body>{tr.camera.framing(percent(camera.framingRatio))}</Body>
      {camera.smileRatio !== null ? <Body muted>{tr.camera.smile(percent(camera.smileRatio))}</Body> : null}
    </Card>
  );
}

function Score({ result, headline }: { result: AttemptResult; headline: string }) {
  const theme = useTheme();
  const total = result.total === null ? tr.common.notMeasured : result.total.toLocaleString('tr-TR');
  return (
    <View style={styles.score}>
      <View style={styles.pebble}>
        <Svg style={StyleSheet.absoluteFill} viewBox="0 0 100 100">
          <Path d={PEBBLE_A} fill={theme.primary} />
        </Svg>
        <Text
          accessibilityLabel={`${tr.result.total}: ${total}`}
          adjustsFontSizeToFit
          numberOfLines={1}
          style={[result.total === null ? styles.unmeasured : styles.total, { color: theme.onPrimary }]}
        >
          {total}
        </Text>
      </View>
      <View style={styles.scoreText}>
        <Text accessibilityRole="header" style={[styles.headline, { color: theme.text }]}>
          {headline}
        </Text>
        {result.beta ? <Body muted>{tr.result.betaNote}</Body> : null}
      </View>
    </View>
  );
}

type ResultProps = {
  result: AttemptResult;
  /** Replaces "Toplam puan" when there is something better to say, e.g. progress since the first try. */
  headline?: string;
};

export function ResultView({ result, headline = tr.result.total }: ResultProps) {
  const theme = useTheme();
  const wide = useWide();
  const words = markedWords(result.metrics?.alignment);
  const hasFillers = Object.keys(result.metrics?.fillerWords ?? {}).length > 0;

  const summary = (
    <>
      <Score result={result} headline={headline} />
      <Card tone="voice">
        <Body muted color={theme.onVoiceSoft}>{tr.result.priorityTitle}</Body>
        <Text style={[styles.fix, { color: theme.onVoiceSoft }]}>{fixText(result.priorityFix)}</Text>
      </Card>
      {result.criteria && result.criteria.length > 0 ? (
        <Card from="me">
          <Heading>{tr.result.criteriaTitle}</Heading>
          {result.criteria.map((c) => (
            <CriterionBar key={c.criterion} item={c} />
          ))}
        </Card>
      ) : null}
      {result.metrics?.camera ? <CameraDetails camera={result.metrics.camera} /> : null}
    </>
  );
  const hasDetails = Boolean(result.evaluation) || words.length > 0 || Boolean(result.transcript);
  const details = (
    <>
      {result.evaluation ? <EvaluationView evaluation={result.evaluation} /> : null}
      {words.length > 0 ? (
        <Card from="me">
          <Heading>{tr.result.markedTitle}</Heading>
          <MarkedText words={words} />
          <Body muted>{tr.result.legend}</Body>
        </Card>
      ) : null}
      {result.transcript ? (
        <Card from="me">
          <Heading>{tr.result.transcriptTitle}</Heading>
          <TranscriptText transcript={result.transcript} fillerWords={result.metrics?.fillerWords} />
          {hasFillers ? <Body muted>{tr.result.fillerLegend}</Body> : null}
        </Card>
      ) : null}
    </>
  );
  if (wide && hasDetails) return <Columns left={summary} right={details} />;
  return (
    <View style={styles.stack}>
      {summary}
      {details}
    </View>
  );
}

const styles = StyleSheet.create({
  stack: { gap: 14 },
  row: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: spacing.sm },
  score: { flexDirection: 'row', alignItems: 'center', gap: 20, paddingHorizontal: 6 },
  pebble: { width: 128, height: 128, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 14 },
  total: { fontFamily: fonts.medium, fontSize: 46 },
  unmeasured: { fontFamily: fonts.medium, fontSize: 18 },
  scoreText: { flex: 1, gap: spacing.xs },
  headline: { fontFamily: fonts.medium, fontSize: 25, lineHeight: 30 },
  fix: { fontFamily: fonts.medium, fontSize: 18, lineHeight: 26 },
  subheading: { fontFamily: fonts.medium, fontSize: 16, marginTop: spacing.sm },
  item: { gap: 2 },
  criterion: { gap: 6 },
  criterionLabel: { fontFamily: fonts.regular, fontSize: 16, flexShrink: 1 },
  criterionValue: { fontFamily: fonts.medium, fontSize: 16 },
  track: { height: 12, borderRadius: 6, overflow: 'hidden' },
  fill: { height: 12, borderRadius: 6 },
  marked: { fontFamily: fonts.regular, fontSize: 18, lineHeight: 29 },
});
