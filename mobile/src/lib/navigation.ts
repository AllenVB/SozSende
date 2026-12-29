import { router } from 'expo-router';

/** Goes back, or home when this screen was opened directly from its address (browser). */
export function goBack(): void {
  if (router.canGoBack()) router.back();
  else router.replace('/');
}
