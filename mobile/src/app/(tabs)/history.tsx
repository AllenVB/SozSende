import { EmptyState, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';

export default function HistoryScreen() {
  return (
    <Screen>
      <Title>{tr.tabs.history}</Title>
      <EmptyState message={tr.placeholder.history} />
    </Screen>
  );
}
