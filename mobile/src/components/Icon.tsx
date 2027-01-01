import Svg, { Circle, Path } from 'react-native-svg';

const PATHS = {
  home: 'M4 11.5C4 7 7.5 4 12 4s8 3 8 7.500-3.500 7.500-8 7.500c-1 0-2-.1-2.900-.4L5 20l1-3.300C4.700 15.300 4 13.500 4 11.500z',
  lessons: 'M5 20c0-5 14-3 14-8S5 9 5 4',
  history: 'M4 15c2 0 2-6 4-6s2 9 4 9 2-12 4-12 2 6 4 6',
  settings: 'M4 8h9M17 8h3M4 16h3M11 16h9',
  wave: 'M5 10v4M9 7v10M13 9v6M17 5v14M21 10v4',
  posting: 'M7 4h7l4 4v12H7zM14 4v4h4M10 13h5M10 16.500h3',
  cv: 'M6 4h12v16H6zM12 11a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM9 15.500c.5-1.500 1.600-2 3-2s2.500.5 3 2',
  reading: 'M4 6c3-1 6-1 8 1 2-2 5-2 8-1v12c-3-1-6-1-8 1-2-2-5-2-8-1zM12 7v12',
  locked: 'M7 11V8a5 5 0 0 1 10 0v3M6 11h12v8H6z',
  open: 'M10 7l6 5-6 5z',
  done: 'M5 12.500l4.500 4.500L19 7.500',
  mic: 'M12 4a3 3 0 0 0-3 3v4a3 3 0 0 0 6 0V7a3 3 0 0 0-3-3zM6 11a6 6 0 0 0 12 0M12 17v3',
  stop: 'M8 8h8v8H8z',
} as const;

export type IconName = keyof typeof PATHS;

/** Decorative only: the control around it carries the accessible name. */
export function Icon({ name, color, size = 22 }: { name: IconName; color: string; size?: number }) {
  return (
    <Svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill={name === 'stop' ? color : 'none'}
      stroke={color}
      strokeWidth={2}
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <Path d={PATHS[name]} />
      {name === 'settings' ? <Circle cx={15} cy={8} r={2} /> : null}
      {name === 'settings' ? <Circle cx={9} cy={16} r={2} /> : null}
    </Svg>
  );
}
