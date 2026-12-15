import { StyleSheet, View } from 'react-native';
import { useHealth } from '../api/health';
import { tr } from '../i18n/tr';
import { Body, Card } from './ui';

export function ApiStatus() {
  const { data, isPending, isError } = useHealth();

  let label: string;
  let color: string;
  if (isPending) {
    label = tr.common.loading;
    color = '#9AA5AF';
  } else if (isError || !data) {
    label = tr.status.down;
    color = '#B5651D';
  } else if (data.status === 'UP') {
    label = tr.status.up;
    color = '#2E7D5B';
  } else {
    label = tr.status.degraded;
    color = '#B5651D';
  }

  return (
    <Card>
      <View style={styles.row} accessible accessibilityLabel={`${tr.status.title}: ${label}`}>
        <View style={[styles.dot, { backgroundColor: color }]} />
        <Body>{`${tr.status.title}: ${label}`}</Body>
      </View>
      {data ? <Body muted>{tr.status.version(data.version)}</Body> : null}
    </Card>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  dot: { width: 10, height: 10, borderRadius: 5 },
});
