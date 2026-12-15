import { router } from 'expo-router';
import { ApiStatus } from '../../components/ApiStatus';
import { Body, Button, Card, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { useUploads } from '../../state/uploads';

export default function HomeScreen() {
  const pending = useUploads((s) => s.items);
  const flushing = useUploads((s) => s.flushing);
  const flush = useUploads((s) => s.flush);
  const blocked = pending.find((i) => i.blockedBy)?.blockedBy;

  return (
    <Screen>
      <Title>{tr.home.greeting}</Title>
      <Card>
        <Body>{tr.home.readingTitle}</Body>
        <Body muted>{tr.home.readingBody}</Body>
        <Button label={tr.home.readingCta} onPress={() => router.push('/reading')} />
      </Card>
      {pending.length > 0 ? (
        <Card>
          <Body>{tr.home.pending(pending.length)}</Body>
          {blocked ? <Body muted>{tr.errors[blocked] ?? tr.common.error}</Body> : null}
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
