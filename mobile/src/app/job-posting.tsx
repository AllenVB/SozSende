import { router } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, TextInput } from 'react-native';
import { useConsentRequirements, useGrantConsent, useMe, hasCurrentConsent } from '../api/consents';
import { ApiError } from '../api/client';
import { useCreateJobQuestions } from '../api/jobQuestions';
import { Body, Button, Card, ErrorState, Loading, Screen, Title } from '../components/ui';
import { tr } from '../i18n/tr';
import { MIN_TOUCH, spacing, useTheme } from '../theme/theme';

/** Server limits (prova.job-posting); the server stays the authority, this only avoids pointless requests. */
export const POSTING_MIN_CHARS = 200;
export const POSTING_MAX_CHARS = 8000;

export default function JobPostingScreen() {
  const theme = useTheme();
  const me = useMe();
  const requirements = useConsentRequirements();
  const grant = useGrantConsent();
  const create = useCreateJobQuestions();
  const [posting, setPosting] = useState('');

  if (me.isPending || requirements.isPending) return <Screen><Loading /></Screen>;
  const requirement = requirements.data?.find((r) => r.type === 'JOB_POSTING');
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
        <Title>{tr.jobPosting.consentTitle}</Title>
        <Body>{tr.jobPosting.consentBody}</Body>
        <Card>
          <Body>{tr.consent.processorsTitle}</Body>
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
        <Button label={tr.consent.decline} variant="secondary" onPress={() => router.back()} />
      </Screen>
    );
  }

  const length = posting.trim().length;
  const tooShort = length < POSTING_MIN_CHARS;
  const tooLong = length > POSTING_MAX_CHARS;
  const code = create.error instanceof ApiError ? create.error.problem?.code : undefined;

  return (
    <Screen>
      <Title>{tr.jobPosting.title}</Title>
      <Body>{tr.jobPosting.intro}</Body>
      <TextInput
        accessibilityLabel={tr.jobPosting.inputLabel}
        placeholder={tr.jobPosting.inputLabel}
        placeholderTextColor={theme.textMuted}
        value={posting}
        onChangeText={setPosting}
        multiline
        textAlignVertical="top"
        style={[styles.input, { color: theme.text, borderColor: theme.border }]}
      />
      <Body muted>
        {tooLong
          ? tr.jobPosting.tooLong(POSTING_MAX_CHARS)
          : tooShort && length > 0
            ? tr.jobPosting.tooShort(POSTING_MIN_CHARS)
            : tr.jobPosting.counter(length)}
      </Body>
      {create.isError ? <Body>{(code && tr.errors[code]) || tr.common.error}</Body> : null}
      <Button
        label={create.isPending ? tr.jobPosting.generating : tr.jobPosting.generate}
        disabled={create.isPending || tooShort || tooLong}
        onPress={() =>
          create.mutate(posting.trim(), {
            onSuccess: () => router.replace({ pathname: '/interview', params: { set: 'job' } }),
          })
        }
      />
      <Body muted>{tr.jobPosting.privacy}</Body>
    </Screen>
  );
}

const styles = StyleSheet.create({
  input: {
    minHeight: MIN_TOUCH * 4,
    borderWidth: 1,
    borderRadius: 10,
    padding: spacing.md,
    fontSize: 16,
  },
});
