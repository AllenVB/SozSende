import { AudioModule } from 'expo-audio';
import { useState } from 'react';
import { Linking } from 'react-native';
import { useConsentRequirements, useGrantConsent } from '../api/consents';
import { Body, Button, Card, ErrorState, Heading, Loading, Screen, Title } from '../components/ui';
import { tr } from '../i18n/tr';
import { micBodyText, micDeniedText, onWeb } from '../lib/deviceText';
import { goBack } from '../lib/navigation';

/**
 * Two separate steps (SPEC 8): consent to processing the audio by named providers, then the OS
 * microphone permission. Neither is pre-ticked; declining leaves the app usable without scoring.
 */
export default function ConsentScreen() {
  const requirements = useConsentRequirements();
  const grant = useGrantConsent();
  const [step, setStep] = useState<'consent' | 'mic' | 'declined' | 'micDenied'>('consent');

  if (requirements.isPending) return <Screen><Loading /></Screen>;
  const audio = requirements.data?.find((r) => r.type === 'AUDIO_PROCESSING');
  if (requirements.isError || !audio) {
    return (
      <Screen>
        <ErrorState onRetry={() => void requirements.refetch()} />
      </Screen>
    );
  }

  const askMic = async () => {
    const result = await AudioModule.requestRecordingPermissionsAsync();
    if (result.granted) {
      goBack();
    } else {
      setStep('micDenied');
    }
  };

  if (step === 'mic' || step === 'micDenied') {
    return (
      <Screen>
        <Title>{tr.consent.micTitle}</Title>
        <Body>{step === 'mic' ? micBodyText : micDeniedText}</Body>
        {step === 'mic' ? (
          <Button label={tr.consent.micAsk} onPress={() => void askMic()} />
        ) : onWeb ? null : (
          <Button label={tr.consent.openSettings} onPress={() => void Linking.openSettings()} />
        )}
        <Button label={tr.common.close} variant="secondary" onPress={goBack} />
      </Screen>
    );
  }

  return (
    <Screen>
      <Title>{tr.consent.title}</Title>
      <Body>{tr.consent.intro}</Body>
      <Card>
        <Heading>{tr.consent.processorsTitle}</Heading>
        {audio.processors.length > 0 ? (
          audio.processors.map((p) => <Body key={p}>• {p}</Body>)
        ) : (
          <Body muted>{tr.consent.noProcessors}</Body>
        )}
      </Card>
      <Body>{tr.consent.retention}</Body>
      <Body muted>{tr.consent.version(audio.currentVersion)}</Body>
      {step === 'declined' ? <Body>{tr.consent.declinedInfo}</Body> : null}
      {grant.isError ? <Body>{tr.common.error}</Body> : null}
      <Button
        label={tr.consent.accept}
        disabled={grant.isPending}
        onPress={() =>
          grant.mutate({ type: audio.type, textVersion: audio.currentVersion }, { onSuccess: () => setStep('mic') })
        }
      />
      <Button label={tr.consent.decline} variant="secondary" onPress={() => setStep('declined')} />
    </Screen>
  );
}
