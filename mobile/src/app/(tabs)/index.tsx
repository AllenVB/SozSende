import { Redirect, router } from 'expo-router';
import { useAttemptHistory } from '../../api/attempts';
import { useMe } from '../../api/consents';
import { ApiStatus } from '../../components/ApiStatus';
import { Body, Button, Card, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { daysUntil } from '../../lib/interview';
import { useSession } from '../../state/session';
import { useUploads } from '../../state/uploads';

export default function HomeScreen() {
  const onboarded = useSession((s) => s.onboarded);
  const me = useMe();
  const recent = useAttemptHistory();
  const pending = useUploads((s) => s.items);
  const flushing = useUploads((s) => s.flushing);
  const flush = useUploads((s) => s.flush);
  const blocked = pending.find((i) => i.blockedBy)?.blockedBy;

  if (!onboarded) return <Redirect href="/onboarding" />;

  const profile = me.data?.profile ?? null;
  const days = daysUntil(profile?.interviewDate);
  const lastScored = recent.data?.pages[0]?.items.find((a) => a.total !== null);
  const hasAttempts = (recent.data?.pages[0]?.items.length ?? 0) > 0;

  return (
    <Screen>
      <Title>{tr.home.greeting}</Title>
      {days !== null ? <Body>{tr.home.daysLeft(days)}</Body> : null}
      {lastScored?.total != null ? (
        <Body muted>{tr.home.lastScore(lastScored.total.toLocaleString('tr-TR'))}</Body>
      ) : null}
      <Card>
        <Body>{tr.home.interviewTitle}</Body>
        <Body muted>{tr.home.interviewBody}</Body>
        {profile?.targetRole ? (
          <Button label={tr.home.interviewCta} onPress={() => router.push('/interview')} />
        ) : (
          <Button label={tr.home.setupCta} onPress={() => router.push({ pathname: '/setup', params: { first: '1' } })} />
        )}
        {profile?.targetRole && !hasAttempts && recent.isSuccess ? (
          <Button label={tr.home.levelTestCta} variant="secondary" onPress={() => router.push('/level-test')} />
        ) : null}
      </Card>
      <Card>
        <Body>{tr.home.readingTitle}</Body>
        <Body muted>{tr.home.readingBody}</Body>
        <Button label={tr.home.readingCta} variant="secondary" onPress={() => router.push('/reading')} />
      </Card>
      {pending.length > 0 ? (
        <Card>
          <Body>{tr.home.pending(pending.length)}</Body>
          {blocked ? <Body muted>{tr.errors[blocked] ?? tr.common.error}</Body> : null}
          {blocked === 'ACCOUNT_REQUIRED' ? (
            <Button label={tr.signIn.title} onPress={() => router.push('/sign-in')} />
          ) : null}
          <Button
            label={tr.home.sendPending}
            variant="secondary"
            disabled={flushing}
            onPress={() => void flush(true)}
          />
        </Card>
      ) : null}
      <ApiStatus />
    </Screen>
  );
}
