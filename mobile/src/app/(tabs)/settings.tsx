import { useQueryClient } from '@tanstack/react-query';
import { File, Paths } from 'expo-file-system';
import { router } from 'expo-router';
import { useState } from 'react';
import { Alert, Linking, Share, StyleSheet, Text } from 'react-native';
import { deleteAccount, exportData, useUpdateProfile } from '../../api/account';
import { ApiError } from '../../api/client';
import { hasCurrentConsent, useConsentRequirements, useMe, useRevokeConsent } from '../../api/consents';
import { useDeleteRecordings } from '../../api/progress';
import { useSubscription } from '../../api/subscription';
import { Body, Button, Card, Choice, ChoiceRow, ErrorState, Loading, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';
import { appleAuthorizationCode } from '../../lib/appleReauth';
import { formatTrDate } from '../../lib/interview';
import { MANAGE_SUBSCRIPTIONS_URL } from '../../lib/purchases';
import { cancelDailyReminder, formatClockTime, scheduleDailyReminder, toApiTime } from '../../lib/reminders';
import { useSession } from '../../state/session';
import { useUploads } from '../../state/uploads';
import { spacing, useTheme } from '../../theme/theme';

function Heading({ children }: { children: string }) {
  const theme = useTheme();
  return (
    <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
      {children}
    </Text>
  );
}

export default function SettingsScreen() {
  const me = useMe();
  const requirements = useConsentRequirements();
  const revoke = useRevokeConsent();
  const updateProfile = useUpdateProfile();
  const deleteRecordings = useDeleteRecordings();
  const subscription = useSubscription();
  const restartAsGuest = useSession((s) => s.restartAsGuest);
  const clearUploads = useUploads((s) => s.clearAll);
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<string | null>(null);

  if (me.isPending) return <Screen><Loading /></Screen>;
  if (me.isError) return <Screen><ErrorState onRetry={() => void me.refetch()} /></Screen>;
  const account = me.data;
  const audio = requirements.data?.find((r) => r.type === 'AUDIO_PROCESSING');
  const consented = hasCurrentConsent(account, audio);
  const jobPosting = requirements.data?.find((r) => r.type === 'JOB_POSTING');
  const jobConsented = hasCurrentConsent(account, jobPosting);
  const followUpConsented = hasCurrentConsent(
    account,
    requirements.data?.find((r) => r.type === 'FOLLOW_UP'),
  );
  const profile = account.profile;

  const share = async () => {
    setBusy(true);
    setMessage(null);
    // The copy is written to the cache only for the share sheet and removed right after.
    const file = new File(Paths.cache, 'prova-verilerim.json');
    try {
      const json = await exportData();
      if (file.exists) file.delete();
      file.create();
      file.write(json);
      await Share.share({ url: file.uri, title: tr.settings.export });
    } catch {
      setMessage(tr.settings.exportFailed);
    } finally {
      if (file.exists) file.delete();
      setBusy(false);
    }
  };

  const reminder = formatClockTime(profile?.dailyReminder);

  // The time is kept in the profile so it survives reinstalling; the notification itself is local.
  const setReminder = async (time: string | null) => {
    setMessage(null);
    if (time !== null && !(await scheduleDailyReminder(time))) {
      setMessage(tr.reminders.denied);
      return;
    }
    if (time === null) await cancelDailyReminder();
    updateProfile.mutate({
      targetRole: profile?.targetRole ?? null,
      experienceLevel: profile?.experienceLevel ?? null,
      interviewDate: profile?.interviewDate ?? null,
      dailyReminder: time === null ? null : toApiTime(time),
    });
  };

  const confirmDeleteRecordings = () =>
    Alert.alert(tr.settings.deleteRecordingsTitle, tr.settings.deleteRecordingsBody, [
      { text: tr.common.cancel, style: 'cancel' },
      {
        text: tr.settings.deleteRecordings,
        style: 'destructive',
        onPress: () =>
          deleteRecordings.mutate(undefined, {
            onSuccess: () => setMessage(tr.settings.recordingsDeleted),
            onError: () => setMessage(tr.common.error),
          }),
      },
    ]);

  const confirmRevoke = () =>
    Alert.alert(tr.settings.revokeConfirmTitle, tr.settings.revokeConfirmBody, [
      { text: tr.common.cancel, style: 'cancel' },
      { text: tr.settings.revokeConsent, style: 'destructive', onPress: () => revoke.mutate('AUDIO_PROCESSING') },
    ]);

  const removeAccount = async () => {
    setBusy(true);
    setMessage(null);
    try {
      let appleCode: string | undefined;
      if (account.appleLinked) {
        const code = await appleAuthorizationCode();
        if (code === null) return;
        appleCode = code;
      }
      await deleteAccount(appleCode);
      queryClient.clear();
      await clearUploads();
      await cancelDailyReminder();
      await restartAsGuest();
      Alert.alert(tr.settings.deleted);
    } catch (e) {
      const code = e instanceof ApiError ? e.problem?.code : undefined;
      setMessage((code && tr.errors[code]) || tr.common.error);
    } finally {
      setBusy(false);
    }
  };

  const confirmDelete = () =>
    Alert.alert(
      tr.settings.deleteConfirmTitle,
      account.appleLinked
        ? `${tr.settings.deleteConfirmBody}\n\n${tr.settings.deleteAppleNote}`
        : tr.settings.deleteConfirmBody,
      [
        { text: tr.common.cancel, style: 'cancel' },
        { text: tr.settings.deleteConfirm, style: 'destructive', onPress: () => void removeAccount() },
      ],
    );

  return (
    <Screen>
      <Title>{tr.settings.title}</Title>

      <Card>
        <Heading>{tr.settings.account}</Heading>
        {account.guest ? <Body>{tr.settings.guest}</Body> : null}
        {account.email ? <Body>{tr.settings.signedInEmail(account.email)}</Body> : null}
        {account.appleLinked ? <Body>{tr.settings.signedInApple}</Body> : null}
        {account.guest ? <Button label={tr.signIn.title} onPress={() => router.push('/sign-in')} /> : null}
      </Card>

      <Card>
        <Heading>{tr.settings.profile}</Heading>
        {profile?.targetRole ? <Body>{tr.setup.roles[profile.targetRole]}</Body> : null}
        {profile?.experienceLevel ? <Body>{tr.setup.levels[profile.experienceLevel]}</Body> : null}
        {profile?.interviewDate ? <Body>{formatTrDate(profile.interviewDate)}</Body> : null}
        <Button label={tr.settings.editProfile} variant="secondary" onPress={() => router.push('/setup')} />
      </Card>

      {subscription.data ? (
        <Card>
          <Heading>{tr.subscription.title}</Heading>
          <Body>
            {subscription.data.premium
              ? tr.subscription.premium
              : tr.subscription.free(subscription.data.freeDailyAnalyses)}
          </Body>
          {subscription.data.premium && subscription.data.expiresAt ? (
            <Body muted>{tr.subscription.until(formatTrDate(subscription.data.expiresAt.slice(0, 10)))}</Body>
          ) : null}
          {subscription.data.premium ? (
            <Button
              label={tr.subscription.manage}
              variant="secondary"
              onPress={() => void Linking.openURL(MANAGE_SUBSCRIPTIONS_URL)}
            />
          ) : (
            <Button label={tr.subscription.upgrade} onPress={() => router.push('/paywall')} />
          )}
        </Card>
      ) : null}

      <Card>
        <Heading>{tr.reminders.title}</Heading>
        <Body muted>{reminder ? tr.reminders.at(reminder) : tr.reminders.off}</Body>
        <ChoiceRow>
          {tr.reminders.times.map((t) => (
            <Choice key={t} label={t} selected={reminder === t} onPress={() => void setReminder(t)} />
          ))}
        </ChoiceRow>
        {reminder ? (
          <Button label={tr.reminders.disable} variant="secondary" onPress={() => void setReminder(null)} />
        ) : null}
      </Card>

      <Card>
        <Heading>{tr.settings.privacy}</Heading>
        <Body>{consented ? tr.settings.consentActive : tr.settings.consentMissing}</Body>
        {consented ? (
          <Button
            label={tr.settings.revokeConsent}
            variant="secondary"
            disabled={revoke.isPending}
            onPress={confirmRevoke}
          />
        ) : (
          <Button label={tr.settings.giveConsent} variant="secondary" onPress={() => router.push('/consent')} />
        )}
        {jobConsented ? (
          <>
            <Body>{tr.settings.jobConsentActive}</Body>
            <Button
              label={tr.settings.jobRevokeConsent}
              variant="secondary"
              disabled={revoke.isPending}
              onPress={() => revoke.mutate('JOB_POSTING')}
            />
          </>
        ) : null}
        {followUpConsented ? (
          <>
            <Body>{tr.settings.followUpConsentActive}</Body>
            <Button
              label={tr.settings.followUpRevokeConsent}
              variant="secondary"
              disabled={revoke.isPending}
              onPress={() => revoke.mutate('FOLLOW_UP')}
            />
          </>
        ) : null}
        <Button label={tr.settings.export} variant="secondary" disabled={busy} onPress={() => void share()} />
        <Button
          label={tr.settings.deleteRecordings}
          variant="secondary"
          disabled={busy || deleteRecordings.isPending}
          onPress={confirmDeleteRecordings}
        />
        <Button label={tr.settings.deleteAccount} variant="secondary" disabled={busy} onPress={confirmDelete} />
        {busy ? <Loading /> : null}
        {message ? <Body>{message}</Body> : null}
      </Card>
    </Screen>
  );
}

const styles = StyleSheet.create({
  heading: { fontSize: 18, fontWeight: '700', marginBottom: spacing.xs },
});
