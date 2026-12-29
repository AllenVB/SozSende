import type { TrendPoint } from '../api/types';
import { lastInterviewScores, seriesByCriterion } from '../lib/progressChart';
import { formatClockTime, parseClockTime, toApiTime } from '../lib/clockTime';

function point(criteria: TrendPoint['criteria']): TrendPoint {
  return { attemptId: 'a', type: 'INTERVIEW', completedAt: '2026-12-16T10:00:00Z', total: 70, criteria };
}

describe('seriesByCriterion', () => {
  it('shouldBuildOldestFirstSeriesWithChange', () => {
    const series = seriesByCriterion([
      point({ CLARITY: 60, CONTENT: 50 }),
      point({ CLARITY: 70 }),
      point({ CLARITY: 75.5, CONTENT: 62 }),
    ]);

    expect(series.map((s) => s.criterion)).toEqual(['CONTENT', 'CLARITY']);
    expect(series[1]).toEqual({ criterion: 'CLARITY', values: [60, 70, 75.5], last: 75.5, change: 15.5 });
  });

  it('shouldSkipCriteriaMeasuredOnce', () => {
    expect(seriesByCriterion([point({ TEMPO: 80 }), point({ CLARITY: 70 })])).toEqual([]);
  });
});

describe('clock times', () => {
  it('shouldParseApiAndShortFormats', () => {
    expect(parseClockTime('19:00:00')).toEqual({ hour: 19, minute: 0 });
    expect(parseClockTime('9:05')).toEqual({ hour: 9, minute: 5 });
    expect(toApiTime('9:05')).toBe('09:05:00');
    expect(formatClockTime('21:30:00')).toBe('21:30');
  });

  it('shouldRejectInvalidTimes', () => {
    expect(parseClockTime('24:00')).toBeNull();
    expect(parseClockTime(null)).toBeNull();
    expect(formatClockTime('x')).toBeNull();
  });
});

describe('lastInterviewScores', () => {
  it('shouldKeepTheNewestSevenScoredInterviewAnswers', () => {
    const scored = (total: number | null, type: TrendPoint['type'] = 'INTERVIEW') => ({ ...point({}), total, type });
    const trend = [10, 52.4, 58, 55, 63, 61, 68, 71.6].map((t) => scored(t));

    expect(lastInterviewScores([...trend, scored(null), scored(90, 'READING')])).toEqual([52, 58, 55, 63, 61, 68, 72]);
  });
});
