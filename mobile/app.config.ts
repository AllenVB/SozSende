import type { ExpoConfig } from 'expo/config';
import { tr } from './src/i18n/tr';

/** The brand name comes from one place: APP_NAME env or the translation file. */
const appName = process.env.APP_NAME ?? tr.appName;

/**
 * A store build without an API address would point at localhost and every request would fail. Development
 * builds may still run against a local server.
 */
function requireApiUrlForStoreBuilds(): void {
  const profile = process.env.EAS_BUILD_PROFILE;
  if (profile !== 'production' && profile !== 'preview') return;
  const url = process.env.EXPO_PUBLIC_API_URL;
  if (!url?.startsWith('https://')) {
    throw new Error(`EXPO_PUBLIC_API_URL must be an https:// address for the "${profile}" build (got "${url ?? ''}")`);
  }
}
requireApiUrlForStoreBuilds();

const config: ExpoConfig = {
  name: appName,
  slug: 'prova',
  scheme: 'prova',
  version: '0.1.0',
  orientation: 'portrait',
  icon: './assets/icon.png',
  userInterfaceStyle: 'automatic',
  ios: {
    supportsTablet: false,
    bundleIdentifier: process.env.IOS_BUNDLE_ID ?? 'com.prova.app',
    usesAppleSignIn: true,
    infoPlist: {
      ITSAppUsesNonExemptEncryption: false,
      // Used only by the local face-tracking module (modules/prova-face); no image leaves the phone.
      NSCameraUsageDescription: tr.permissions.camera,
    },
  },
  android: {
    package: 'com.prova.app',
    adaptiveIcon: {
      backgroundColor: '#E8EEF3',
      foregroundImage: './assets/android-icon-foreground.png',
      backgroundImage: './assets/android-icon-background.png',
      monochromeImage: './assets/android-icon-monochrome.png',
    },
  },
  plugins: [
    'expo-router',
    'expo-secure-store',
    'expo-apple-authentication',
    'expo-notifications',
    ['expo-audio', { microphonePermission: tr.permissions.microphone }],
  ],
  experiments: {
    typedRoutes: true,
  },
  extra: {
    apiUrl: process.env.EXPO_PUBLIC_API_URL,
  },
};

export default config;
