import Constants from 'expo-constants';

/**
 * API base URL. Set EXPO_PUBLIC_API_URL (e.g. http://192.168.1.20:8080) for a
 * phone on the same network; the simulator can use localhost.
 */
export function apiBaseUrl(): string {
  const fromEnv = process.env.EXPO_PUBLIC_API_URL;
  const fromConfig = (Constants.expoConfig?.extra as { apiUrl?: string } | undefined)?.apiUrl;
  return (fromEnv ?? fromConfig ?? 'http://localhost:8080').replace(/\/$/, '');
}
