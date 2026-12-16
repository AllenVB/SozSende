import { router } from 'expo-router';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useProgress, useUnits } from '../../api/progress';
import type { Lesson, Unit } from '../../api/types';
import { Body, Card, EmptyState, ErrorState, Loading, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { MIN_TOUCH, spacing, useTheme } from '../../theme/theme';

const MARK: Record<Lesson['status'], string> = { LOCKED: '🔒', OPEN: '○', COMPLETED: '✓' };

function LessonRow({ lesson, due }: { lesson: Lesson; due: boolean }) {
  const theme = useTheme();
  const locked = lesson.status === 'LOCKED';
  const status = tr.lessons.status[lesson.status] ?? lesson.status;
  const best = lesson.bestScore !== null ? tr.lessons.best(lesson.bestScore.toLocaleString('tr-TR')) : null;
  const label = [lesson.title, status, best, due ? tr.lessons.reviewToday : null].filter(Boolean).join(', ');
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      accessibilityHint={locked ? tr.lessons.lockedHint : undefined}
      accessibilityState={{ disabled: locked }}
      disabled={locked}
      onPress={() => router.push({ pathname: '/lesson/[id]', params: { id: lesson.id } })}
      style={({ pressed }) => [styles.lesson, { opacity: locked ? 0.5 : pressed ? 0.7 : 1 }]}
    >
      <Text style={[styles.mark, { color: theme.primary }]}>{MARK[lesson.status]}</Text>
      <View style={styles.lessonText}>
        <Text style={[styles.lessonTitle, { color: theme.text }]}>{lesson.title}</Text>
        <Body muted>{[status, best, due ? tr.lessons.reviewToday : null].filter(Boolean).join(' · ')}</Body>
      </View>
    </Pressable>
  );
}

function UnitCard({ unit, due }: { unit: Unit; due: Set<string> }) {
  const theme = useTheme();
  return (
    <Card>
      <Text accessibilityRole="header" style={[styles.unitTitle, { color: theme.text }]}>
        {`${unit.position}. ${unit.title}`}
      </Text>
      <Body muted>{unit.description}</Body>
      <Body muted>{tr.lessons.unitProgress(unit.completedCount, unit.lessons.length)}</Body>
      {unit.lessons.map((l) => (
        <LessonRow key={l.id} lesson={l} due={due.has(l.id)} />
      ))}
    </Card>
  );
}

export default function LessonsScreen() {
  const units = useUnits();
  const progress = useProgress();
  if (units.isPending) return <Screen><Loading /></Screen>;
  if (units.isError) return <Screen><ErrorState onRetry={() => void units.refetch()} /></Screen>;
  const due = new Set(progress.data?.reviewDue ?? []);
  return (
    <Screen>
      <Title>{tr.lessons.title}</Title>
      <Body muted>{tr.lessons.intro}</Body>
      {units.data.length === 0 ? <EmptyState /> : null}
      {units.data.map((u) => (
        <UnitCard key={u.id} unit={u} due={due} />
      ))}
    </Screen>
  );
}

const styles = StyleSheet.create({
  unitTitle: { fontSize: 19, fontWeight: '700' },
  lesson: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, minHeight: MIN_TOUCH, paddingVertical: spacing.xs },
  mark: { fontSize: 18, width: 24, textAlign: 'center' },
  lessonText: { flex: 1 },
  lessonTitle: { fontSize: 16, fontWeight: '600' },
});
