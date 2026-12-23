import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import * as Notifications from 'expo-notifications';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { useEffect, useState } from 'react';
import { ErrorState, Loading, Screen } from '../components/ui';
import { tr } from '../i18n/tr';
import { initErrorReporting } from '../lib/errorReporting';
import { useSession } from '../state/session';
import { startUploadSync } from '../state/uploads';

// Show the daily reminder even when it fires while the app is open.
Notifications.setNotificationHandler({
  handleNotification: () =>
    Promise.resolve({ shouldShowBanner: true, shouldShowList: true, shouldPlaySound: false, shouldSetBadge: false }),
});

// Crash reporting is off unless a DSN is set at build time; reports are scrubbed (lib/errorReporting).
initErrorReporting();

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
  const [queryClient] = useState(
    () => new QueryClient({ defaultOptions: { queries: { staleTime: 30_000 } } }),
  );
  return (
    <QueryClientProvider client={queryClient}>
      <StatusBar style="auto" />
      <SessionGate>
        <Stack screenOptions={{ headerShown: false }}>
          <Stack.Screen name="(tabs)" />
          <Stack.Screen name="consent" options={{ presentation: 'modal' }} />
          <Stack.Screen name="reading/index" options={{ headerShown: true, title: tr.reading.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="reading/[id]" options={{ headerShown: true, title: tr.reading.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="attempt/[id]" options={{ headerShown: true, title: tr.result.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="onboarding" options={{ gestureEnabled: false }} />
          <Stack.Screen name="setup" options={{ headerShown: true, title: tr.setup.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="level-test" options={{ headerShown: true, title: tr.levelTest.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="job-posting" options={{ headerShown: true, title: tr.jobPosting.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="interview/index" options={{ headerShown: true, title: tr.interview.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="compare/[questionId]" options={{ headerShown: true, title: tr.compare.title, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="lesson/[id]" options={{ headerShown: true, title: tr.lessons.screenTitle, headerBackTitle: tr.common.back }} />
          <Stack.Screen name="paywall" options={{ presentation: 'modal', headerShown: true, title: tr.paywall.title }} />
          <Stack.Screen name="sign-in" options={{ presentation: 'modal', headerShown: true, title: tr.signIn.title }} />
        </Stack>
      </SessionGate>
    </QueryClientProvider>
  );
}
