import { EmptyState, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';

export default function SettingsScreen() {
  return (
    <Screen>
      <Title>{tr.tabs.settings}</Title>
      <EmptyState message={tr.placeholder.settings} />
    </Screen>
  );
}
