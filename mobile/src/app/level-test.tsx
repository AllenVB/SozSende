import { router } from 'expo-router';
import { Body, Button, Card, Heading, Screen, Title } from '../components/ui';
import { tr } from '../i18n/tr';
import { LEVEL_TEST_QUESTION_ID, LEVEL_TEST_READING_ID } from '../lib/interview';

/** SPEC 3: a short reading plus "Kendinden bahseder misin?" sets the starting point. */
export default function LevelTestScreen() {
  return (
    <Screen>
      <Title>{tr.levelTest.title}</Title>
      <Body muted>{tr.levelTest.intro}</Body>
      <Card>
        <Heading>{tr.levelTest.readingStep}</Heading>
        <Button
          label={tr.levelTest.start}
          onPress={() => router.push({ pathname: '/reading/[id]', params: { id: LEVEL_TEST_READING_ID } })}
        />
      </Card>
      <Card>
        <Heading>{tr.levelTest.questionStep}</Heading>
        <Button
          label={tr.levelTest.start}
          onPress={() => router.push({ pathname: '/interview', params: { questionId: LEVEL_TEST_QUESTION_ID } })}
        />
      </Card>
      <Button label={tr.common.continue} variant="secondary" onPress={() => router.replace('/')} />
    </Screen>
  );
}
