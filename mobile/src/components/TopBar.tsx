import { Pressable, StyleSheet, Text, View } from 'react-native';
import { tr } from '../i18n/tr';
import { goBack } from '../lib/navigation';
import { fonts, MIN_TOUCH, useTheme } from '../theme/theme';

/** Exit on the left and one dot per question; the current one is drawn out. */
export function TopBar({ index, count }: { index?: number; count?: number }) {
  const theme = useTheme();
  return (
    <View style={styles.bar}>
      <Pressable accessibilityRole="button" accessibilityLabel={tr.interview.exit} onPress={goBack} style={styles.exit}>
        <Text style={[styles.exitLabel, { color: theme.textMuted }]}>{tr.interview.exit}</Text>
      </Pressable>
      {index !== undefined && count !== undefined && count > 1 ? (
        <View accessible accessibilityLabel={tr.interview.progress(index + 1, count)} style={styles.dots}>
          {Array.from({ length: count }, (_, i) => (
            <View
              key={i}
              style={[styles.dot, i === index && styles.dotNow, { backgroundColor: i <= index ? theme.primary : theme.soft }]}
            />
          ))}
        </View>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  bar: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingHorizontal: 6 },
  exit: { minHeight: MIN_TOUCH, minWidth: MIN_TOUCH, justifyContent: 'center' },
  exitLabel: { fontFamily: fonts.regular, fontSize: 16 },
  dots: { flexDirection: 'row', gap: 6 },
  dot: { width: 10, height: 10, borderRadius: 5 },
  dotNow: { width: 26 },
});
