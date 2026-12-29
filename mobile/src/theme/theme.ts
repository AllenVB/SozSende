import { useColorScheme, useWindowDimensions } from 'react-native';

/**
 * Pistachio ground, moss for actions, apricot for the voice. Moss is the one main colour (SPEC 6: calm, adult
 * design); apricot marks only what the user says or should do next.
 */
export type Palette = {
  primary: string;
  onPrimary: string;
  background: string;
  surface: string;
  /** A deeper ground for the main card, quiet buttons and icon circles. */
  soft: string;
  text: string;
  textMuted: string;
  track: string;
  voice: string;
  voiceSoft: string;
  onVoice: string;
  onVoiceSoft: string;
  /** Marked words in a transcript. */
  good: string;
  warning: string;
};

export const palettes: { light: Palette; dark: Palette } = {
  light: {
    primary: '#3F5B3A',
    onPrimary: '#F6F8EC',
    background: '#E6EBD5',
    surface: '#F6F8EC',
    soft: '#CFDAB4',
    text: '#26321F',
    textMuted: '#525F47',
    track: '#D3DBBE',
    voice: '#F3AE82',
    voiceSoft: '#F9D8BF',
    onVoice: '#4A2A14',
    onVoiceSoft: '#4A2A14',
    good: '#3B6B2E',
    warning: '#A0440C',
  },
  dark: {
    primary: '#BDD095',
    onPrimary: '#1F2A19',
    background: '#1A2117',
    surface: '#262F21',
    soft: '#394831',
    text: '#EDF1DF',
    textMuted: '#AEBB9C',
    track: '#3A4632',
    voice: '#E79B6D',
    voiceSoft: '#4A3426',
    onVoice: '#33190A',
    onVoiceSoft: '#F9DFCB',
    good: '#A8D18C',
    warning: '#F2AC7E',
  },
};

export const spacing = { xs: 4, sm: 8, md: 16, lg: 24, xl: 32 } as const;

/** One family everywhere; each weight is its own font file, so never combine these with fontWeight. */
export const fonts = {
  regular: 'Rubik_400Regular',
  medium: 'Rubik_500Medium',
  semibold: 'Rubik_600SemiBold',
} as const;

/**
 * Cards are speech bubbles: the tight corner points at who is speaking. The app and the interviewer speak from
 * the left, the user's own results from the right.
 */
export const bubble = {
  app: { borderRadius: 28, borderBottomLeftRadius: 8 },
  me: { borderRadius: 28, borderBottomRightRadius: 8 },
} as const;

/** Apple HIG minimum hit target. */
export const MIN_TOUCH = 44;

/** From this width on, the menu moves to the side and screens use two columns. */
export const WIDE_FROM = 900;

export function useTheme(): Palette {
  const scheme = useColorScheme();
  return scheme === 'dark' ? palettes.dark : palettes.light;
}

export function useWide(): boolean {
  return useWindowDimensions().width >= WIDE_FROM;
}
