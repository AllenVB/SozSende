import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, Text, TextInput } from 'react-native';
import { useUpdateProfile } from '../api/account';
import { useMe } from '../api/consents';
import { EXPERIENCE_LEVELS, ROLES, type ExperienceLevel, type Me, type Role } from '../api/types';
import { Body, Button, Card, Choice, ChoiceRow, ErrorState, Loading, Screen, Title } from '../components/ui';
import { tr } from '../i18n/tr';
import { daysUntil, formatTrDate, parseTrDate } from '../lib/interview';
import { MIN_TOUCH, spacing, useTheme } from '../theme/theme';

function SetupForm({ me, first }: { me: Me; first: boolean }) {
  const theme = useTheme();
  const update = useUpdateProfile();
  const [role, setRole] = useState<Role | null>(me.profile?.targetRole ?? null);
  const [level, setLevel] = useState<ExperienceLevel | null>(me.profile?.experienceLevel ?? null);
  const [date, setDate] = useState(formatTrDate(me.profile?.interviewDate));
  const [dateError, setDateError] = useState(false);

  const save = () => {
    const trimmed = date.trim();
    const iso = trimmed === '' ? null : parseTrDate(trimmed);
    if (trimmed !== '' && (iso === null || daysUntil(iso) === null)) {
      setDateError(true);
      return;
    }
    setDateError(false);
    update.mutate(
      {
        targetRole: role,
        experienceLevel: level,
        interviewDate: iso,
        dailyReminder: me.profile?.dailyReminder ?? null,
      },
      { onSuccess: () => (first ? router.replace('/level-test') : router.back()) },
    );
  };

  return (
    <>
      <Title>{tr.setup.title}</Title>
      <Body muted>{tr.setup.intro}</Body>
      <Card>
        <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
          {tr.setup.roleTitle}
        </Text>
        <ChoiceRow>
          {ROLES.map((r) => (
            <Choice key={r} label={tr.setup.roles[r] ?? r} selected={role === r} onPress={() => setRole(r)} />
          ))}
        </ChoiceRow>
      </Card>
      <Card>
        <Text accessibilityRole="header" style={[styles.heading, { color: theme.text }]}>
          {tr.setup.levelTitle}
        </Text>
        <ChoiceRow>
          {EXPERIENCE_LEVELS.map((l) => (
            <Choice key={l} label={tr.setup.levels[l] ?? l} selected={level === l} onPress={() => setLevel(l)} />
          ))}
        </ChoiceRow>
      </Card>
      <Card>
        <Text style={[styles.heading, { color: theme.text }]}>{tr.setup.dateTitle}</Text>
        <TextInput
          accessibilityLabel={tr.setup.dateTitle}
          value={date}
          onChangeText={setDate}
          placeholder={tr.setup.datePlaceholder}
          placeholderTextColor={theme.textMuted}
          keyboardType="numbers-and-punctuation"
          style={[styles.input, { color: theme.text, borderColor: dateError ? '#B3261E' : theme.border }]}
        />
        {dateError ? <Body>{tr.setup.dateInvalid}</Body> : null}
      </Card>
      {update.isError ? <Body>{tr.common.error}</Body> : null}
      <Button label={tr.setup.save} disabled={update.isPending} onPress={save} />
      {first ? <Button label={tr.common.skip} variant="secondary" onPress={() => router.replace('/')} /> : null}
    </>
  );
}

export default function SetupScreen() {
  const { first } = useLocalSearchParams<{ first?: string }>();
  const me = useMe();
  if (me.isPending) return <Screen><Loading /></Screen>;
  if (me.isError) return <Screen><ErrorState onRetry={() => void me.refetch()} /></Screen>;
  return (
    <Screen>
      <SetupForm me={me.data} first={first === '1'} />
    </Screen>
  );
}

const styles = StyleSheet.create({
  heading: { fontSize: 17, fontWeight: '700' },
  input: { minHeight: MIN_TOUCH, borderWidth: 1, borderRadius: 10, paddingHorizontal: spacing.md, fontSize: 17 },
});
