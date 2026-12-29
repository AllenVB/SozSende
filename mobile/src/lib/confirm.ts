import { Alert } from 'react-native';
import { tr } from '../i18n/tr';

export type Confirmation = { title: string; body?: string; action: string; onConfirm: () => void };

/** Asks before something that cannot be undone. The system dialog on phones, ConfirmHost in the browser. */
export function confirm({ title, body, action, onConfirm }: Confirmation): void {
  Alert.alert(title, body, [
    { text: tr.common.cancel, style: 'cancel' },
    { text: action, style: 'destructive', onPress: onConfirm },
  ]);
}

export function notify(title: string): void {
  Alert.alert(title);
}
