import { requireNativeView, requireOptionalNativeModule } from 'expo';
import type { ComponentType } from 'react';
import type { StyleProp, ViewStyle } from 'react-native';
import type { FaceSample } from '../../src/lib/camera';

type NativeFaceModule = { requestPermission(): Promise<boolean> };

type NativeProps = {
  active: boolean;
  onSample: (event: { nativeEvent: FaceSample }) => void;
  onUnavailable: () => void;
  style?: StyleProp<ViewStyle>;
};

const native = requireOptionalNativeModule<NativeFaceModule>('ProvaFace');
const NativeFaceView: ComponentType<NativeProps> | null = native ? requireNativeView<NativeProps>('ProvaFace') : null;

/** False in Expo Go, tests and on Android: the camera option is then hidden. */
export const faceTrackingAvailable = NativeFaceView !== null;

export function requestCameraPermission(): Promise<boolean> {
  return native ? native.requestPermission() : Promise.resolve(false);
}

type Props = {
  active: boolean;
  onSample: (sample: FaceSample) => void;
  onUnavailable: () => void;
  style?: StyleProp<ViewStyle>;
};

/** Front-camera preview; frames stay on the phone, only {@link FaceSample} numbers come out. */
export function FaceCamera({ active, onSample, onUnavailable, style }: Props) {
  if (!NativeFaceView) return null;
  return (
    <NativeFaceView
      active={active}
      style={style}
      onSample={(e) => onSample(e.nativeEvent)}
      onUnavailable={onUnavailable}
    />
  );
}
