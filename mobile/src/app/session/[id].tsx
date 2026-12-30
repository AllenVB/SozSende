import { useLocalSearchParams } from 'expo-router';
import { ApiError } from '../../api/client';
import { useSessionReport } from '../../api/sessions';
import { SessionReportView } from '../../components/SessionReportView';
import { EmptyState, ErrorState, Loading, Screen, Title } from '../../components/ui';
import { tr } from '../../i18n/tr';

export default function SessionScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const report = useSessionReport(id);
  // Checked first: once every answer is deleted, the report that is still in memory is out of date.
  if (report.error instanceof ApiError && report.error.status === 404) {
    return <Screen><EmptyState message={tr.report.gone} /></Screen>;
  }
  if (report.isPending) return <Screen><Loading /></Screen>;
  if (!report.data) return <Screen><ErrorState onRetry={() => void report.refetch()} /></Screen>;
  return (
    <Screen wide>
      <Title>{tr.report.title}</Title>
      <SessionReportView report={report.data} />
    </Screen>
  );
}
