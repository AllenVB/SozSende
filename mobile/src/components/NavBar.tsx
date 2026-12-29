import type { Tabs } from 'expo-router';
import type { ComponentProps } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { tr } from '../i18n/tr';
import { fonts, spacing, useTheme, useWide } from '../theme/theme';
import { Icon, type IconName } from './Icon';

type BarProps = Parameters<NonNullable<ComponentProps<typeof Tabs>['tabBar']>>[0];

const ITEMS: Record<string, { label: string; icon: IconName }> = {
  index: { label: tr.tabs.home, icon: 'home' },
  lessons: { label: tr.tabs.lessons, icon: 'lessons' },
  history: { label: tr.tabs.history, icon: 'history' },
  settings: { label: tr.tabs.settings, icon: 'settings' },
};

/** Floating pill at the bottom of a phone; the same four places down the side of a wide screen. */
export function NavBar({ state, emitter, navigateToTab }: BarProps) {
  const theme = useTheme();
  const wide = useWide();
  const insets = useSafeAreaInsets();
  const items = state.routes.map((route, i) => {
    const item = ITEMS[route.name];
    if (!item) return null;
    const selected = state.index === i;
    const color = selected ? theme.onPrimary : wide ? theme.text : theme.textMuted;
    return (
      <Pressable
        key={route.key}
        accessibilityRole="tab"
        accessibilityLabel={item.label}
        accessibilityState={{ selected }}
        onPress={() => {
          const event = emitter.emit({ type: 'tabPress', target: route.key, canPreventDefault: true });
          if (!selected && !event.defaultPrevented) navigateToTab(route.key);
        }}
        style={({ pressed }) => [
          styles.item,
          wide ? styles.itemWide : selected && styles.itemSelected,
          { backgroundColor: selected ? theme.primary : 'transparent', opacity: pressed ? 0.8 : 1 },
        ]}
      >
        <Icon name={item.icon} color={color} />
        {wide || selected ? (
          <Text numberOfLines={1} style={[styles.label, { color }]}>
            {item.label}
          </Text>
        ) : null}
      </Pressable>
    );
  });

  if (wide) {
    return (
      <View accessibilityRole="tablist" style={[styles.side, { backgroundColor: theme.background }]}>
        <Text style={[styles.brand, { color: theme.text }]}>{tr.appName}</Text>
        {items}
      </View>
    );
  }
  return (
    <View style={{ backgroundColor: theme.background, paddingBottom: Math.max(insets.bottom, 12) }}>
      <View accessibilityRole="tablist" style={[styles.bar, { backgroundColor: theme.surface }]}>
        {items}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  bar: { flexDirection: 'row', justifyContent: 'space-between', marginHorizontal: 18, marginTop: spacing.sm, padding: 6, borderRadius: 32 },
  item: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: spacing.sm, height: 52, minWidth: 56, borderRadius: 26 },
  itemSelected: { paddingHorizontal: 18 },
  itemWide: { justifyContent: 'flex-start', gap: 12, paddingHorizontal: 20 },
  label: { fontFamily: fonts.medium, fontSize: 15 },
  side: { width: 248, paddingLeft: spacing.xl, paddingTop: 44, gap: 6 },
  brand: { fontFamily: fonts.semibold, fontSize: 28, paddingHorizontal: 20, paddingBottom: 22 },
});
