import { EmptyState, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';

export default function LessonsScreen() {
  return (
    <Screen>
      <Title>{tr.tabs.lessons}</Title>
      <EmptyState message={tr.placeholder.lessons} />
    </Screen>
  );
}
