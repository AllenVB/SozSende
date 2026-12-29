import { useEffect, useState, type ReactNode } from 'react';
import { AccessibilityInfo, Animated, Easing, Platform, StyleSheet, View } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import { useTheme } from '../theme/theme';

/** Two uneven rounds in a 100 × 100 box; turning them against each other gives the soft, living edge. */
export const PEBBLE_A = 'M0,46 A58,46 0 0 1 58,0 A42,57 0 0 1 100,57 A47,43 0 0 1 53,100 A53,54 0 0 1 0,46 Z';
export const PEBBLE_B = 'M0,55 A44,55 0 0 1 44,0 A56,44 0 0 1 100,44 A57,56 0 0 1 43,100 A43,45 0 0 1 0,55 Z';

const useNativeDriver = Platform.OS !== 'web';

function useReducedMotion(): boolean {
  const [reduced, setReduced] = useState(false);
  useEffect(() => {
    void AccessibilityInfo.isReduceMotionEnabled().then(setReduced, () => undefined);
    const listener = AccessibilityInfo.addEventListener('reduceMotionChanged', setReduced);
    return () => listener.remove();
  }, []);
  return reduced;
}

/** 0 → 1 → 0 for ever, or a still 0 when motion is off. */
function useBreath(on: boolean, ms: number): Animated.Value {
  const [value] = useState(() => new Animated.Value(0));
  useEffect(() => {
    if (!on) return undefined;
    const half = (toValue: number) =>
      Animated.timing(value, { toValue, duration: ms / 2, easing: Easing.inOut(Easing.sin), useNativeDriver });
    const loop = Animated.loop(Animated.sequence([half(1), half(0)]));
    loop.start();
    return () => loop.stop();
  }, [on, ms, value]);
  return value;
}

type Props = {
  size: number;
  /** Loudness 0..1; the outer rounds swell with it. */
  level?: number;
  /** Breathes slowly while true. */
  alive?: boolean;
  children?: ReactNode;
};

/** The voice of the app: a soft shape that breathes while it listens and swells when the user speaks. */
export function VoiceShape({ size, level = 0, alive = false, children }: Props) {
  const theme = useTheme();
  const reduced = useReducedMotion();
  const moving = alive && !reduced;
  const slow = useBreath(moving, 7_000);
  const quick = useBreath(moving, 5_000);
  const [loud] = useState(() => new Animated.Value(0));
  useEffect(() => {
    const rise = Animated.timing(loud, {
      toValue: moving ? level : 0,
      duration: 240,
      easing: Easing.out(Easing.quad),
      useNativeDriver,
    });
    rise.start();
    return () => rise.stop();
  }, [level, moving, loud]);

  const layer = (breath: Animated.Value, turn: string, swell: number) => ({
    transform: [
      { rotate: breath.interpolate({ inputRange: [0, 1], outputRange: ['0deg', turn] }) },
      {
        scale: Animated.add(
          breath.interpolate({ inputRange: [0, 1], outputRange: [0.94, 1] }),
          loud.interpolate({ inputRange: [0, 1], outputRange: [0, swell] }),
        ),
      },
    ],
  });

  return (
    <View style={{ width: size, height: size }}>
      <Animated.View style={[StyleSheet.absoluteFill, layer(slow, '14deg', 0.1)]}>
        <Svg width="100%" height="100%" viewBox="0 0 100 100">
          <Path d={PEBBLE_A} fill={theme.voiceSoft} />
        </Svg>
      </Animated.View>
      <Animated.View style={[styles.middle, layer(quick, '-18deg', 0.16)]}>
        <Svg width="100%" height="100%" viewBox="0 0 100 100">
          <Path d={PEBBLE_B} fill={theme.voice} fillOpacity={0.55} />
        </Svg>
      </Animated.View>
      <View style={styles.core}>
        <Svg width="100%" height="100%" viewBox="0 0 100 100">
          <Path d={PEBBLE_A} fill={theme.voice} />
        </Svg>
      </View>
      <View style={[StyleSheet.absoluteFill, styles.center]}>{children}</View>
    </View>
  );
}

const styles = StyleSheet.create({
  middle: { position: 'absolute', top: '12%', left: '12%', right: '12%', bottom: '12%' },
  core: { position: 'absolute', top: '25%', left: '25%', right: '25%', bottom: '25%' },
  center: { alignItems: 'center', justifyContent: 'center' },
});
