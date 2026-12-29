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
