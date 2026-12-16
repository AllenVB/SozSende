import type { ContentScores, ExperienceLevel, Question, Role } from '../api/types';

export const QUESTIONS_PER_PROVA = 5;
/** SPEC 3.3: an interview answer lasts at most 2 minutes. */
export const MAX_ANSWER_MS = 120_000;
export const LEVEL_TEST_QUESTION_ID = 'q-hr-01';
export const LEVEL_TEST_READING_ID = 'rt-2-01';

const TARGET_DIFFICULTY: Record<ExperienceLevel, number> = {
  NEW_GRAD: 1,
  JUNIOR: 1.5,
  MID: 2,
  SENIOR: 2.5,
};

/** Fisher–Yates with an injectable random source so tests are deterministic. */
function shuffled<T>(items: readonly T[], random: () => number): T[] {
  const copy = [...items];
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(random() * (i + 1));
    [copy[i], copy[j]] = [copy[j] as T, copy[i] as T];
  }
  return copy;
}

function closestFirst(pool: readonly Question[], target: number, random: () => number): Question[] {
  return shuffled(pool, random).sort((a, b) => Math.abs(a.difficulty - target) - Math.abs(b.difficulty - target));
}

/**
 * Five questions for one prova: three from the target role and two general ones (all five from the
 * general pool when that is the role), nearest to the user's level first. Order is easy → hard.
 */
export function pickQuestions(
  questions: readonly Question[],
  role: Role | null,
  level: ExperienceLevel | null,
  random: () => number = Math.random,
): Question[] {
  const target = TARGET_DIFFICULTY[level ?? 'JUNIOR'];
  const general = questions.filter((q) => q.role === 'GENERAL_HR');
  const own = role && role !== 'GENERAL_HR' ? questions.filter((q) => q.role === role) : [];
  const fromRole = closestFirst(own, target, random).slice(0, own.length > 0 ? 3 : 0);
  const fromGeneral = closestFirst(general, target, random).slice(0, QUESTIONS_PER_PROVA - fromRole.length);
  return [...fromRole, ...fromGeneral].sort((a, b) => a.difficulty - b.difficulty);
}

/** Whole days from {@code today} to an ISO date; null when there is no date or it has passed. */
export function daysUntil(isoDate: string | null | undefined, today: Date = new Date()): number | null {
  if (!isoDate) return null;
  const [y, m, d] = isoDate.split('-').map(Number);
  if (!y || !m || !d) return null;
  const target = Date.UTC(y, m - 1, d);
  const start = Date.UTC(today.getFullYear(), today.getMonth(), today.getDate());
  const days = Math.round((target - start) / 86_400_000);
  return days < 0 ? null : days;
}

/** "GG.AA.YYYY" → "YYYY-MM-DD"; null when malformed or not a real calendar day. */
export function parseTrDate(input: string): string | null {
  const match = /^(\d{1,2})\.(\d{1,2})\.(\d{4})$/.exec(input.trim());
  if (!match) return null;
  const [, dd, mm, yyyy] = match;
  const day = Number(dd);
  const month = Number(mm);
  const year = Number(yyyy);
  const date = new Date(Date.UTC(year, month - 1, day));
  if (date.getUTCFullYear() !== year || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day) return null;
  return `${yyyy}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
}

export function formatTrDate(isoDate: string | null | undefined): string {
  if (!isoDate) return '';
  const [y, m, d] = isoDate.split('-');
  return `${d}.${m}.${y}`;
}

export function contentTotal(scores: ContentScores): number {
  return scores.relevance + scores.example + scores.structure + scores.roleFit + scores.concision;
}

/** Average of the scores that are known, rounded to one decimal; null when none is. */
export function average(values: readonly (number | null | undefined)[]): number | null {
  const known = values.filter((v): v is number => typeof v === 'number');
  if (known.length === 0) return null;
  return Math.round((known.reduce((a, b) => a + b, 0) / known.length) * 10) / 10;
}
