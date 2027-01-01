import { Redirect, router } from 'expo-router';
import { StyleSheet, Text, View } from 'react-native';
import { useAttemptHistory } from '../../api/attempts';
import { useMe } from '../../api/consents';
import { useProgress } from '../../api/progress';
import { Icon } from '../../components/Icon';
import { ScoreTrend } from '../../components/ProgressChart';
import { Body, Button, Card, Columns, LinkRow, Screen } from '../../components/ui';
import { VoiceShape } from '../../components/VoiceShape';
import { tr } from '../../i18n/tr';
import { daysUntil } from '../../lib/interview';
import { lastInterviewScores } from '../../lib/progressChart';
import { useSession } from '../../state/session';
import { useUploads } from '../../state/uploads';
import { fonts, spacing, useTheme, useWide } from '../../theme/theme';

/** The one thing to do now, next to the breathing voice shape. */
function Hero({ title, ready, levelTest }: { title: string; ready: boolean; levelTest: boolean }) {
  const theme = useTheme();
  const wide = useWide();
  return (
    <Card tone="soft" style={[styles.hero, wide && styles.heroWide]}>
      <View pointerEvents="none" style={wide ? styles.shapeWide : styles.shape}>
        <VoiceShape size={wide ? 230 : 190} alive>
          <Icon name="wave" color={theme.onVoice} size={wide ? 44 : 36} />
        </VoiceShape>
      </View>
      <Text accessibilityRole="header" style={[styles.heroTitle, wide && styles.heroTitleWide, { color: theme.text }]}>
        {title}
      </Text>
      <Body style={wide ? styles.heroBodyWide : styles.heroBody}>{tr.home.interviewBody}</Body>
      <View style={wide ? styles.heroActionsWide : styles.heroActions}>
        {ready ? (
          <Button label={tr.home.interviewCta} onPress={() => router.push('/interview')} />
        ) : (
          <Button label={tr.home.setupCta} onPress={() => router.push({ pathname: '/setup', params: { first: '1' } })} />
        )}
        {levelTest ? (
          <Text
            accessibilityRole="link"
            onPress={() => router.push('/level-test')}
            style={[styles.link, { color: theme.text }]}
          >
            {tr.home.levelTestCta}
          </Text>
        ) : null}
      </View>
    </Card>
  );
}

function PendingCard() {
  const pending = useUploads((s) => s.items);
  const flushing = useUploads((s) => s.flushing);
  const flush = useUploads((s) => s.flush);
  const theme = useTheme();
  if (pending.length === 0) return null;
  const blocked = pending.find((i) => i.blockedBy)?.blockedBy;
  return (
    <Card tone="voice">
      <Body strong color={theme.onVoiceSoft}>{tr.home.pending(pending.length)}</Body>
      {blocked ? <Body color={theme.onVoiceSoft}>{tr.errors[blocked] ?? tr.common.error}</Body> : null}
      {blocked === 'ACCOUNT_REQUIRED' ? (
        <Button label={tr.signIn.title} onPress={() => router.push('/sign-in')} />
      ) : null}
      <Button label={tr.home.sendPending} variant="secondary" disabled={flushing} onPress={() => void flush(true)} />
    </Card>
  );
}

export default function HomeScreen() {
  const theme = useTheme();
  const wide = useWide();
  const onboarded = useSession((s) => s.onboarded);
  const me = useMe();
  const recent = useAttemptHistory();
  const progress = useProgress();

  if (!onboarded) return <Redirect href="/onboarding" />;

  const profile = me.data?.profile ?? null;
  const days = daysUntil(profile?.interviewDate);
  const hasAttempts = (recent.data?.pages[0]?.items.length ?? 0) > 0;
  const ready = Boolean(profile?.targetRole);
  const rec = progress.data?.recommendation ?? null;
  const trend = lastInterviewScores(progress.data?.trend ?? []);
  const streak = progress.data
    ? progress.data.practicedToday
      ? tr.streak.today
      : tr.streak.days(progress.data.streak)
    : null;

  return (
    <Screen wide>
      <View style={styles.top}>
        {wide ? null : <Text style={[styles.brand, { color: theme.text }]}>{tr.appName}</Text>}
        {streak ? <Body muted style={styles.streak}>{streak}</Body> : null}
      </View>
      <PendingCard />
      <Hero
        title={days !== null ? tr.home.daysLeft(days) : tr.home.greeting}
        ready={ready}
        levelTest={ready && !hasAttempts && recent.isSuccess}
      />
      <Columns
        left={
          <>
            <LinkRow
              icon="posting"
              tone="voice"
              title={tr.jobPosting.homeTitle}
              subtitle={tr.jobPosting.homeBody}
              onPress={() => router.push('/job-posting')}
            />
            <LinkRow
              icon="cv"
              title={tr.cv.homeTitle}
              subtitle={tr.cv.homeBody}
              onPress={() => router.push('/cv')}
            />
            {rec ? (
              <LinkRow
                icon="lessons"
                title={`${tr.recommendation.title}: ${rec.title}`}
                subtitle={[
                  tr.recommendation.reasons[rec.reason],
                  rec.criterion
                    ? tr.recommendation.weakCriterion(tr.result.criteria[rec.criterion] ?? rec.criterion)
                    : null,
                ].filter(Boolean).join(' ')}
                onPress={() => router.push({ pathname: '/lesson/[id]', params: { id: rec.lessonId } })}
              />
            ) : null}
            <LinkRow
              icon="reading"
              title={tr.home.readingTitle}
              subtitle={tr.home.readingBody}
              onPress={() => router.push('/reading')}
            />
          </>
        }
        right={trend.length > 1 ? <ScoreTrend scores={trend} /> : null}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  top: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: spacing.md, paddingHorizontal: 6 },
  brand: { fontFamily: fonts.semibold, fontSize: 24 },
  streak: { flexShrink: 1 },
  hero: { overflow: 'hidden', borderRadius: 36, borderBottomLeftRadius: 10, padding: 24, paddingTop: 30, gap: 14 },
  heroWide: { borderRadius: 44, borderBottomLeftRadius: 12, padding: 40, gap: 18, minHeight: 302, justifyContent: 'center' },
  shape: { position: 'absolute', right: -62, top: 48 },
  shapeWide: { position: 'absolute', right: 44, top: 36 },
  heroTitle: { fontFamily: fonts.medium, fontSize: 36, lineHeight: 41, maxWidth: 250 },
  heroTitleWide: { fontSize: 44, lineHeight: 50, maxWidth: 310 },
  heroBody: { maxWidth: 175 },
  heroBodyWide: { maxWidth: 340 },
  heroActions: { marginTop: 24, gap: spacing.xs },
  heroActionsWide: { width: 300, gap: spacing.xs },
  link: { fontFamily: fonts.medium, fontSize: 16, lineHeight: 44, textAlign: 'center', textDecorationLine: 'underline' },
});
