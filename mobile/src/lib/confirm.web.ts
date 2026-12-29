import { create } from 'zustand';
import type { Confirmation } from './confirm';

export type { Confirmation };

/** Alert.alert does nothing in react-native-web; ConfirmHost draws the open question instead. */
type DialogState = { open: Confirmation | { title: string } | null };
export const useDialog = create<DialogState>(() => ({ open: null }));

export function confirm(question: Confirmation): void {
  useDialog.setState({ open: question });
}

export function notify(title: string): void {
  useDialog.setState({ open: { title } });
}
