import type { AttemptSummary } from '../api/types';
import { groupHistory } from '../lib/history';

function attempt(id: string, over: Partial<AttemptSummary> = {}): AttemptSummary {
  return {
    id, type: 'INTERVIEW', status: 'COMPLETED', readingTextId: null, questionId: `q-${id}`, lessonId: null,
    sessionId: 's1', durationMs: 20_000, cameraEnabled: false, failureReason: null,
    createdAt: `2026-12-30T10:0${id}:00Z`, completedAt: null, total: 70, ...over,
  };
}

describe('groupHistory', () => {
  it('shouldShowOneEntryPerProvaWithItsAverage', () => {
    const entries = groupHistory(
      [attempt('5', { type: 'READING', sessionId: null }), attempt('3', { total: 80 }), attempt('2')],
      false,
    );

    expect(entries.map((e) => e.kind)).toEqual(['attempt', 'session']);
    expect(entries[1]).toEqual({
      kind: 'session', sessionId: 's1', startedAt: '2026-12-30T10:02:00Z', answerCount: 2, average: 75, pending: false,
    });
  });

  it('shouldKeepSingleAnswersAndUnsentRecordingsAsTheyAre', () => {
    const entries = groupHistory(
      [attempt('4', { sessionId: 's2' }), attempt('3', { status: 'CREATED', total: null }), attempt('2'), attempt('1')],
      false,
    );

    expect(entries.map((e) => (e.kind === 'attempt' ? e.item.id : e.sessionId))).toEqual(['4', '3', 's1']);
  });

  it('shouldHideCountAndAverageWhileTheRestOfTheProvaIsNotLoaded', () => {
    const [entry] = groupHistory([attempt('3'), attempt('2')], true);

    expect(entry).toMatchObject({ kind: 'session', answerCount: null, average: null });
  });

  it('shouldUseTheNewestAnswerOfARepeatedQuestion', () => {
    const [entry] = groupHistory(
      [attempt('3', { questionId: 'q', total: 90 }), attempt('2', { questionId: 'q', total: 10 })],
      false,
    );

    expect(entry).toMatchObject({ answerCount: 1, average: 90 });
  });
});
