import { StyleSheet, View } from 'react-native';
import { useHealth } from '../api/health';
import { tr } from '../i18n/tr';
import { useTheme } from '../theme/theme';
import { Body } from './ui';

export function ApiStatus() {
  const theme = useTheme();
  const { data, isPending, isError } = useHealth();

  let label: string;
  let color: string;
  if (isPending) {
    label = tr.common.loading;
    color = theme.textMuted;
  } else if (isError || !data) {
    label = tr.status.down;
    color = theme.warning;
  } else if (data.status === 'UP') {
    label = tr.status.up;
    color = theme.good;
  } else {
    label = tr.status.degraded;
    color = theme.warning;
  }

  return (
    <View style={styles.status}>
      <View style={styles.row} accessible accessibilityLabel={`${tr.status.title}: ${label}`}>
        <View style={[styles.dot, { backgroundColor: color }]} />
        <Body muted>{`${tr.status.title}: ${label}`}</Body>
      </View>
      {data ? <Body muted>{tr.status.version(data.version)}</Body> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  status: { paddingHorizontal: 22, gap: 2 },
  row: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  dot: { width: 10, height: 10, borderRadius: 5 },
});
