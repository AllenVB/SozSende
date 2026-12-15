import { useColorScheme } from 'react-native';

/** One primary color, light and dark palettes (SPEC 6: calm, adult design). */
const primary = { light: '#1F5F8B', dark: '#7FB3D9' };

export type Palette = {
  primary: string;
  onPrimary: string;
  background: string;
  surface: string;
  text: string;
  textMuted: string;
  border: string;
  track: string;
};

export const palettes: { light: Palette; dark: Palette } = {
  light: {
    primary: primary.light,
    onPrimary: '#FFFFFF',
    background: '#F6F7F9',
    surface: '#FFFFFF',
    text: '#14202B',
    textMuted: '#55636F',
    border: '#D9DEE3',
    track: '#E4E8EC',
  },
  dark: {
    primary: primary.dark,
    onPrimary: '#0B1A26',
    background: '#0E1419',
    surface: '#172029',
    text: '#EEF2F5',
    textMuted: '#A3B0BB',
    border: '#2A3640',
    track: '#24303A',
  },
};

export const spacing = { xs: 4, sm: 8, md: 16, lg: 24, xl: 32 } as const;

/** Apple HIG minimum hit target. */
export const MIN_TOUCH = 44;

export function useTheme(): Palette {
  const scheme = useColorScheme();
  return scheme === 'dark' ? palettes.dark : palettes.light;
}
