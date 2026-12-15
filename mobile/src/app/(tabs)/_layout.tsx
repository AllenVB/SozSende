import { Tabs } from 'expo-router';
import { tr } from '../../i18n/tr';
import { useTheme } from '../../theme/theme';

export default function TabLayout() {
  const theme = useTheme();
  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: theme.primary,
        tabBarInactiveTintColor: theme.textMuted,
        tabBarStyle: { backgroundColor: theme.surface, borderTopColor: theme.border },
      }}
    >
      <Tabs.Screen name="index" options={{ title: tr.tabs.home, tabBarAccessibilityLabel: tr.tabs.home }} />
      <Tabs.Screen name="lessons" options={{ title: tr.tabs.lessons, tabBarAccessibilityLabel: tr.tabs.lessons }} />
      <Tabs.Screen name="history" options={{ title: tr.tabs.history, tabBarAccessibilityLabel: tr.tabs.history }} />
      <Tabs.Screen name="settings" options={{ title: tr.tabs.settings, tabBarAccessibilityLabel: tr.tabs.settings }} />
    </Tabs>
  );
}
