import { router } from 'expo-router';
import { useState } from 'react';
import { StyleSheet } from 'react-native';
import { useConsentRequirements, useGrantConsent, useMe, hasCurrentConsent } from '../api/consents';
import { ApiError } from '../api/client';
import { useCreateOwnQuestions, type OwnSource } from '../api/ownQuestions';
import { tr } from '../i18n/tr';
import { goBack } from '../lib/navigation';
import { MIN_TOUCH } from '../theme/theme';
import { Body, Button, Card, ErrorState, Field, Heading, Loading, Screen, Title } from './ui';

const SOURCES = {
  job: { consent: 'JOB_POSTING', text: tr.jobPosting },
  cv: { consent: 'CV', text: tr.cv },
} as const;

/** Server limits (prova.job-posting); the server stays the authority, this only avoids pointless requests. */
export const TEXT_MIN_CHARS = 200;
export const TEXT_MAX_CHARS = 8000;

/** Consent, then a box to paste a job posting or a CV, then the interview with the questions made from it. */
export function OwnQuestionsForm({ source }: { source: OwnSource }) {
  const { consent, text } = SOURCES[source];
  const me = useMe();
  const requirements = useConsentRequirements();
  const grant = useGrantConsent();
  const create = useCreateOwnQuestions(source);
  const [pasted, setPasted] = useState('');

  if (me.isPending || requirements.isPending) return <Screen><Loading /></Screen>;
  const requirement = requirements.data?.find((r) => r.type === consent);
  if (me.isError || requirements.isError || !requirement) {
    return (
      <Screen>
        <ErrorState
          onRetry={() => {
            void me.refetch();
            void requirements.refetch();
          }}
        />
      </Screen>
    );
  }

  if (!hasCurrentConsent(me.data, requirement)) {
    return (
      <Screen>
        <Title>{text.consentTitle}</Title>
        <Body>{text.consentBody}</Body>
        <Card>
          <Heading>{tr.consent.processorsTitle}</Heading>
          {requirement.processors.length > 0 ? (
            requirement.processors.map((p) => <Body key={p}>• {p}</Body>)
          ) : (
            <Body muted>{tr.consent.noProcessors}</Body>
          )}
        </Card>
        <Body muted>{tr.consent.version(requirement.currentVersion)}</Body>
        {grant.isError ? <Body>{tr.common.error}</Body> : null}
        <Button
          label={tr.consent.accept}
          disabled={grant.isPending}
          onPress={() => grant.mutate({ type: requirement.type, textVersion: requirement.currentVersion })}
        />
        <Button label={tr.consent.decline} variant="secondary" onPress={goBack} />
      </Screen>
    );
  }

  const length = pasted.trim().length;
  const tooShort = length < TEXT_MIN_CHARS;
  const tooLong = length > TEXT_MAX_CHARS;
  const code = create.error instanceof ApiError ? create.error.problem?.code : undefined;

  return (
    <Screen>
      <Title>{text.title}</Title>
      <Body>{text.intro}</Body>
      <Card>
        <Field
          label={text.inputLabel}
          value={pasted}
          onChangeText={setPasted}
          multiline
          textAlignVertical="top"
          style={styles.input}
        />
        <Body muted>
          {tooLong
            ? text.tooLong(TEXT_MAX_CHARS)
            : tooShort && length > 0
              ? text.tooShort(TEXT_MIN_CHARS)
              : text.counter(length)}
        </Body>
      </Card>
      {create.isError ? <Body>{(code && tr.errors[code]) || tr.common.error}</Body> : null}
      <Button
        label={create.isPending ? text.generating : text.generate}
        disabled={create.isPending || tooShort || tooLong}
        onPress={() =>
          create.mutate(pasted.trim(), {
            onSuccess: () => router.replace({ pathname: '/interview', params: { set: source } }),
          })
        }
      />
      <Body muted>{text.privacy}</Body>
    </Screen>
  );
}

const styles = StyleSheet.create({
  input: { minHeight: MIN_TOUCH * 4 },
});
