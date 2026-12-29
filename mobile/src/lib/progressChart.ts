import type { Criterion, TrendPoint } from '../api/types';

export type Series = {
  criterion: Criterion;
  /** Oldest first; only attempts where the criterion was measured. */
  values: number[];
  last: number;
  /** Last minus first, one decimal; null with a single value. */
  change: number | null;
};

const ORDER: Criterion[] = ['ACCURACY', 'CONTENT', 'CLARITY', 'FLUENCY', 'TEMPO', 'CAMERA'];

/** Per-criterion score lines for the history chart; criteria with fewer than two values are left out. */
export function seriesByCriterion(trend: readonly TrendPoint[]): Series[] {
  const result: Series[] = [];
  for (const criterion of ORDER) {
    const values = trend
      .map((p) => p.criteria[criterion])
      .filter((v): v is number => typeof v === 'number');
    if (values.length < 2) continue;
    const first = values[0] as number;
    const last = values[values.length - 1] as number;
    result.push({ criterion, values, last, change: Math.round((last - first) * 10) / 10 });
  }
  return result;
}

const TREND_LENGTH = 7;

/** Rounded totals of the newest scored interview answers, oldest first; other types are not comparable. */
export function lastInterviewScores(trend: readonly TrendPoint[]): number[] {
  return trend
    .filter((p) => p.type === 'INTERVIEW')
    .map((p) => p.total)
    .filter((v): v is number => v !== null)
    .slice(-TREND_LENGTH)
    .map(Math.round);
}
