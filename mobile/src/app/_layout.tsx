import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Rubik_400Regular } from '@expo-google-fonts/rubik/400Regular';
import { Rubik_500Medium } from '@expo-google-fonts/rubik/500Medium';
import { Rubik_600SemiBold } from '@expo-google-fonts/rubik/600SemiBold';
import { useFonts } from 'expo-font';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { useEffect, useState } from 'react';
import { Platform } from 'react-native';
import { ConfirmHost } from '../components/ConfirmHost';
import { ErrorState, Loading, Screen } from '../components/ui';
import { tr } from '../i18n/tr';
import { initErrorReporting } from '../lib/errorReporting';
import { showRemindersWhileOpen } from '../lib/reminders';
import { useSession } from '../state/session';
import { startUploadSync } from '../state/uploads';
import { fonts, palettes, useTheme } from '../theme/theme';

showRemindersWhileOpen();

// Crash reporting is off unless a DSN is set at build time; reports are scrubbed (lib/errorReporting).
initErrorReporting();

/** Screens opened straight from their address (browser) still get the tabs behind them to go back to. */
export const unstable_settings = { anchor: '(tabs)' };

function SessionGate({ children }: { children: React.ReactNode }) {
  const status = useSession((s) => s.status);
  const bootstrap = useSession((s) => s.bootstrap);

  useEffect(() => {
    void bootstrap();
  }, [bootstrap]);

  useEffect(() => {
    if (status !== 'ready') return undefined;
    return startUploadSync();
  }, [status]);

  if (status === 'ready') return <>{children}</>;
  return (
    <Screen scroll={false}>
      {status === 'error' ? (
        <ErrorState message={tr.session.failed} onRetry={() => void bootstrap()} />
      ) : (
        <Loading label={tr.session.starting} />
      )}
    </Screen>
  );
}

export default function RootLayout() {
  const theme = useTheme();
  // A failed font load must not block the app; the system font is used then.
  const [fontsLoaded, fontError] = useFonts({ Rubik_400Regular, Rubik_500Medium, Rubik_600SemiBold });
  const [queryClient] = useState(
    () => new QueryClient({ defaultOptions: { queries: { staleTime: 30_000 } } }),
  );
  // The browser draws scrollbars and the overscroll area itself.
  useEffect(() => {
    if (Platform.OS !== 'web') return;
    document.documentElement.style.colorScheme = theme === palettes.dark ? 'dark' : 'light';
    document.documentElement.style.setProperty('scrollbar-color', `${theme.track} transparent`);
    document.body.style.backgroundColor = theme.background;
  }, [theme]);
  if (!fontsLoaded && !fontError) return null;
  return (
    <QueryClientProvider client={queryClient}>
      <StatusBar style="auto" />
      <SessionGate>
        <Stack
          screenOptions={{
            headerShown: false,
            headerStyle: { backgroundColor: theme.background },
            headerShadowVisible: false,
            headerTintColor: theme.text,
            headerTitleStyle: { fontFamily: fonts.medium, fontSize: 18 },
            headerBackTitleStyle: { fontFamily: fonts.regular },
            contentStyle: { backgroundColor: theme.background },
          }}
        >
          <Stack.Screen name="(tabs)" />
          <Stack.Screen name="consent" options={{ presentation: 'modal' }} />
          <Stack.Screen name="reading/index" options={{ headerShown: true, title: tr.reading.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="reading/[id]" options={{ headerShown: true, title: tr.reading.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="attempt/[id]" options={{ headerShown: true, title: tr.result.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="session/[id]" options={{ headerShown: true, title: tr.report.title, headerTitle: '', headerBackTitle: tr.common.back }} />
          <Stack.Screen name="onboarding" options={{ gestureEnabled: false }} />
          <Stack.Screen name="setup" options={{ headerShown: true, title: tr.setup.title, headerTitle: '', headerBackTitle: tr.common.back }} />
          <Stack.Screen name="level-test" options={{ headerShown: true, title: tr.levelTest.title, headerTitle: '', headerBackTitle: tr.common.back }} />
          <Stack.Screen name="cv" options={{ headerShown: true, title: tr.cv.title, headerTitle: '', headerBackTitle: tr.common.back }} />
          <Stack.Screen name="job-posting" options={{ headerShown: true, title: tr.jobPosting.title, headerTitle: '', headerBackTitle: tr.common.back }} />
          <Stack.Screen name="interview/index" options={{ title: tr.interview.title }} />
          <Stack.Screen name="compare/[questionId]" options={{ headerShown: true, title: tr.compare.title, headerTitle: '', headerBackTitle: tr.common.back }} />
          <Stack.Screen name="lesson/[id]" options={{ headerShown: true, title: tr.lessons.screenTitle, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="paywall" options={{ presentation: 'modal', headerShown: true, title: tr.paywall.title, headerTitle: '' }} />
          <Stack.Screen name="sign-in" options={{ presentation: 'modal', headerShown: true, title: tr.signIn.title, headerTitle: '' }} />
        </Stack>
      </SessionGate>
      <ConfirmHost />
    </QueryClientProvider>
  );
}
