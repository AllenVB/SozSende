import type { Question, QuestionHistoryItem, Role } from '../api/types';
import { average, daysUntil, formatTrDate, parseTrDate, pickQuestions } from '../lib/interview';

function q(id: string, role: Role, difficulty: number): Question {
  return { id, role, difficulty, text: id, expectedPoints: [], prepSeconds: 30, reviewStatus: 'DRAFT' };
}

const BANK: Question[] = [
  ...[1, 1, 2, 2, 3, 3].map((d, i) => q(`hr-${i}`, 'GENERAL_HR', d)),
  ...[1, 1, 2, 2, 3, 3].map((d, i) => q(`sw-${i}`, 'SOFTWARE', d)),
];

const fixedRandom = () => 0.42;

describe('pickQuestions', () => {
  it('shouldMixThreeRoleAndTwoGeneralQuestionsWhenRoleIsSpecific', () => {
    const picked = pickQuestions(BANK, 'SOFTWARE', 'MID', [], fixedRandom);

    expect(picked).toHaveLength(5);
    expect(picked.filter((x) => x.role === 'SOFTWARE')).toHaveLength(3);
    expect(new Set(picked.map((x) => x.id)).size).toBe(5);
  });

  it('shouldPreferEasyQuestionsForNewGraduates', () => {
    const picked = pickQuestions(BANK, 'SOFTWARE', 'NEW_GRAD', [], fixedRandom);

    expect(picked.filter((x) => x.difficulty === 3)).toHaveLength(0);
    expect(picked.map((x) => x.difficulty)).toEqual([...picked.map((x) => x.difficulty)].sort());
  });

  it('shouldUseOnlyGeneralQuestionsWhenRoleIsGeneral', () => {
    const picked = pickQuestions(BANK, 'GENERAL_HR', null, [], fixedRandom);

    expect(picked.every((x) => x.role === 'GENERAL_HR')).toBe(true);
    expect(picked).toHaveLength(5);
  });

  it('shouldFillWithGeneralQuestionsWhenRoleHasNone', () => {
    const picked = pickQuestions(BANK, 'SALES', 'JUNIOR', [], fixedRandom);

    expect(picked).toHaveLength(5);
    expect(picked.every((x) => x.role === 'GENERAL_HR')).toBe(true);
  });
});

describe('pickQuestions with a history', () => {
  const now = Date.parse('2026-12-30T12:00:00Z');
  const answered = (questionId: string, lastTotal: number, daysAgo: number): QuestionHistoryItem => ({
    questionId, lastTotal, lastAnsweredAt: new Date(now - daysAgo * 86_400_000).toISOString(),
  });
  const pick = (history: QuestionHistoryItem[], role: Role = 'GENERAL_HR') =>
    pickQuestions(BANK, role, 'NEW_GRAD', history, fixedRandom, now).map((x) => x.id);

  it('shouldAskUnseenQuestionsBeforeRepeatingGoodAnswers', () => {
    // Six general questions, five asked: only the one with a good answer is left out.
    expect(pick([answered('hr-0', 85, 10)])).not.toContain('hr-0');
  });

  it('shouldBringBackOneWeakAnswerAfterThreeDays', () => {
    const history = [answered('sw-4', 40, 5), answered('sw-5', 30, 4)];

    const picked = pick(history, 'SOFTWARE');

    expect(picked).toContain('sw-4');
    expect(picked).not.toContain('sw-5');
  });

  it('shouldNotRepeatAWeakAnswerTooSoon', () => {
    expect(pick([answered('hr-0', 40, 1)])).not.toContain('hr-0');
  });

  it('shouldFallBackToTheOldestAnswersWhenEverythingWasSeen', () => {
    const history = [0, 1, 2, 3, 4, 5].map((i) => answered(`hr-${i}`, 90, 10 - i));

    expect(pick(history).sort()).toEqual(['hr-0', 'hr-1', 'hr-2', 'hr-3', 'hr-4']);
  });
});

describe('dates', () => {
  const today = new Date(2026, 11, 15);

  it('shouldCountDaysToInterview', () => {
    expect(daysUntil('2026-12-15', today)).toBe(0);
    expect(daysUntil('2027-01-14', today)).toBe(30);
  });

  it('shouldReturnNullWhenDateMissingOrPast', () => {
    expect(daysUntil(null, today)).toBeNull();
    expect(daysUntil('2026-12-14', today)).toBeNull();
  });

  it('shouldParseTurkishDateFormat', () => {
    expect(parseTrDate('5.1.2027')).toBe('2027-01-05');
    expect(parseTrDate(' 20.01.2027 ')).toBe('2027-01-20');
    expect(formatTrDate('2027-01-20')).toBe('20.01.2027');
  });

  it('shouldRejectImpossibleDates', () => {
    expect(parseTrDate('31.02.2027')).toBeNull();
    expect(parseTrDate('2027-01-20')).toBeNull();
    expect(parseTrDate('')).toBeNull();
  });
});

describe('average', () => {
  it('shouldIgnoreUnknownScores', () => {
    expect(average([80, null, 71])).toBe(75.5);
    expect(average([undefined, null])).toBeNull();
  });
});
