/** A web page cannot remind anyone while it is closed, so Settings hides the reminder in the browser. */
export const remindersAvailable = false;

export function showRemindersWhileOpen(): void {}

export async function scheduleDailyReminder(_time: string): Promise<boolean> {
  return false;
}

export async function cancelDailyReminder(): Promise<void> {}
