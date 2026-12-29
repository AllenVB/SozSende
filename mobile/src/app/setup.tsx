import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { useUpdateProfile } from '../api/account';
import { useMe } from '../api/consents';
import { EXPERIENCE_LEVELS, ROLES, type ExperienceLevel, type Me, type Role } from '../api/types';
import { Body, Button, Card, Choice, ChoiceRow, ErrorState, Field, Heading, Loading, Screen, Title } from '../components/ui';
import { tr } from '../i18n/tr';
import { goBack } from '../lib/navigation';
import { daysUntil, formatTrDate, parseTrDate } from '../lib/interview';

function SetupForm({ me, first }: { me: Me; first: boolean }) {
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
      { onSuccess: () => (first ? router.replace('/level-test') : goBack()) },
    );
  };

  return (
    <>
      <Title>{tr.setup.title}</Title>
      <Body muted>{tr.setup.intro}</Body>
      <Card>
        <Heading>{tr.setup.roleTitle}</Heading>
        <ChoiceRow>
          {ROLES.map((r) => (
            <Choice key={r} label={tr.setup.roles[r] ?? r} selected={role === r} onPress={() => setRole(r)} />
          ))}
        </ChoiceRow>
      </Card>
      <Card>
        <Heading>{tr.setup.levelTitle}</Heading>
        <ChoiceRow>
          {EXPERIENCE_LEVELS.map((l) => (
            <Choice key={l} label={tr.setup.levels[l] ?? l} selected={level === l} onPress={() => setLevel(l)} />
          ))}
        </ChoiceRow>
      </Card>
      <Card>
        <Heading>{tr.setup.dateTitle}</Heading>
        <Field
          label={tr.setup.dateTitle}
          value={date}
          onChangeText={setDate}
          placeholder={tr.setup.datePlaceholder}
          keyboardType="numbers-and-punctuation"
          invalid={dateError}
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
