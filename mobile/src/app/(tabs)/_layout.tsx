import { Tabs } from 'expo-router';
import { NavBar } from '../../components/NavBar';
import { tr } from '../../i18n/tr';
import { useTheme, useWide } from '../../theme/theme';

export default function TabLayout() {
  const theme = useTheme();
  const wide = useWide();
  return (
    <Tabs
      tabBar={(props) => <NavBar {...props} />}
      screenOptions={{
        headerShown: false,
        tabBarPosition: wide ? 'left' : 'bottom',
        sceneStyle: { backgroundColor: theme.background },
      }}
    >
      <Tabs.Screen name="index" options={{ title: tr.tabs.home }} />
      <Tabs.Screen name="lessons" options={{ title: tr.tabs.lessons }} />
      <Tabs.Screen name="history" options={{ title: tr.tabs.history }} />
      <Tabs.Screen name="settings" options={{ title: tr.tabs.settings }} />
    </Tabs>
  );
}
