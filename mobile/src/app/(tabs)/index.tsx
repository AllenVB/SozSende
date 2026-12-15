import { ApiStatus } from '../../components/ApiStatus';
import { Body, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';

export default function HomeScreen() {
  return (
    <Screen>
      <Title>{tr.tabs.home}</Title>
      <Body muted>{tr.placeholder.home}</Body>
      <ApiStatus />
    </Screen>
  );
}
