import * as Notifications from 'expo-notifications';
import { tr } from '../i18n/tr';

export type ClockTime = { hour: number; minute: number };

/** "19:00" or "19:00:00" → {19, 0}; null when malformed. */
export function parseClockTime(value: string | null | undefined): ClockTime | null {
  const match = /^(\d{1,2}):(\d{2})(?::\d{2})?$/.exec(value ?? '');
  if (!match) return null;
  const hour = Number(match[1]);
  const minute = Number(match[2]);
  if (hour > 23 || minute > 59) return null;
  return { hour, minute };
}

/** "19:00" → "19:00:00", the API's LocalTime format. */
export function toApiTime(value: string): string {
  const t = parseClockTime(value);
  if (!t) throw new Error(`bad time ${value}`);
  return `${String(t.hour).padStart(2, '0')}:${String(t.minute).padStart(2, '0')}:00`;
}

export function formatClockTime(value: string | null | undefined): string | null {
  const t = parseClockTime(value);
  return t ? `${String(t.hour).padStart(2, '0')}:${String(t.minute).padStart(2, '0')}` : null;
}

/**
 * Replaces the single local daily reminder (SPEC phase 3). Notifications stay on the phone; nothing is
 * sent to a push service. Returns false when the user declines the permission.
 */
export async function scheduleDailyReminder(time: string): Promise<boolean> {
  const t = parseClockTime(time);
  if (!t) return false;
  const current = await Notifications.getPermissionsAsync();
  const permission = current.granted ? current : await Notifications.requestPermissionsAsync();
  if (!permission.granted) return false;
  await Notifications.cancelAllScheduledNotificationsAsync();
  await Notifications.scheduleNotificationAsync({
    content: { title: tr.reminders.notificationTitle, body: tr.reminders.notificationBody },
    trigger: { type: Notifications.SchedulableTriggerInputTypes.DAILY, hour: t.hour, minute: t.minute },
  });
  return true;
}

export function cancelDailyReminder(): Promise<void> {
  return Notifications.cancelAllScheduledNotificationsAsync();
}
