import * as Notifications from 'expo-notifications';
import { tr } from '../i18n/tr';
import { parseClockTime } from './clockTime';

export const remindersAvailable = true;

/** Show the daily reminder even when it fires while the app is open. */
export function showRemindersWhileOpen(): void {
  Notifications.setNotificationHandler({
    handleNotification: () =>
      Promise.resolve({ shouldShowBanner: true, shouldShowList: true, shouldPlaySound: false, shouldSetBadge: false }),
  });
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
