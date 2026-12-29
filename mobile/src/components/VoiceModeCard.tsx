import { useState } from 'react';
import { hasCurrentConsent, useConsentRequirements, useGrantConsent, useMe } from '../api/consents';
import { tr } from '../i18n/tr';
import { Body, Button, Card, Heading } from './ui';

type Props = {
  on: boolean;
  onChange: (on: boolean) => void;
  /** True while the consent text is open, so the thinking time can wait for the reader. */
  onReading: (reading: boolean) => void;
};

/** Turns the spoken interview on or off; the first time it asks for the FOLLOW_UP consent. */
export function VoiceModeCard({ on, onChange, onReading }: Props) {
  const me = useMe();
  const requirement = useConsentRequirements().data?.find((r) => r.type === 'FOLLOW_UP');
  const grant = useGrantConsent();
  const [asking, setAsking] = useState(false);
  const ask = (open: boolean) => {
    setAsking(open);
    onReading(open);
  };
  if (!requirement) return null;

  if (asking) {
    return (
      <Card>
        <Heading>{tr.voice.consentTitle}</Heading>
        <Body>{tr.voice.consentBody}</Body>
        <Body muted>
          {requirement.processors.length > 0
            ? `${tr.consent.processorsTitle}: ${requirement.processors.join(', ')}`
            : tr.consent.noProcessors}
        </Body>
        <Body muted>{tr.consent.version(requirement.currentVersion)}</Body>
        {grant.isError ? <Body>{tr.common.error}</Body> : null}
        <Button
          label={tr.consent.accept}
          disabled={grant.isPending}
          onPress={() =>
            grant.mutate(
              { type: requirement.type, textVersion: requirement.currentVersion },
              {
                onSuccess: () => {
                  ask(false);
                  onChange(true);
                },
              },
            )
          }
        />
        <Button label={tr.consent.decline} variant="secondary" onPress={() => ask(false)} />
      </Card>
    );
  }

  return (
    <Card>
      <Button
        label={on ? tr.voice.turnOff : tr.voice.turnOn}
        variant="secondary"
        onPress={() => {
          if (on) onChange(false);
          else if (hasCurrentConsent(me.data, requirement)) onChange(true);
          else ask(true);
        }}
      />
      <Body muted>{on ? tr.voice.activeHint : tr.voice.hint}</Body>
    </Card>
  );
}
