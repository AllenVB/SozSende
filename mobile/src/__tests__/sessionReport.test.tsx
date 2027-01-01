import { render, screen, userEvent } from '@testing-library/react-native';
import type { SessionAnswer, SessionReport } from '../api/types';
import { SessionReportView } from '../components/SessionReportView';
import { tr } from '../i18n/tr';

const mockPush = jest.fn();
jest.mock('expo-router', () => ({ router: { push: (to: unknown) => mockPush(to) } }));

const answer = (id: string, over: Partial<SessionAnswer> = {}): SessionAnswer => ({
  attemptId: id, questionId: `q-${id}`, questionText: `Soru ${id}?`, followUp: false, status: 'COMPLETED',
  failureReason: null, total: 60, ...over,
});
const report = (over: Partial<SessionReport> = {}): SessionReport => ({
  sessionId: 's', startedAt: '2026-12-30T10:00:00Z', beta: true, pendingCount: 0, averageTotal: 71.5,
  answers: [answer('a', { total: 83 }), answer('b')],
  weakness: {
    criterion: 'FLUENCY', average: 52.3, belowPass: 2, measured: 2, lowestAttemptId: 'b',
    fix: { criterion: 'FLUENCY', code: 'UNKNOWN', params: {} },
  },
  lesson: { lessonId: 'u5-l1', title: 'Bir dakika anlat' }, bestAttemptId: 'a', retryQuestionId: 'q-b', ...over,
});

describe('SessionReportView', () => {
  beforeEach(() => mockPush.mockClear());

  it('shouldShowTheAverageAndTheSharedWeakness', async () => {
    await render(<SessionReportView report={report()} />);

    expect(screen.getByLabelText(`${tr.report.average}: 71,5`)).toBeOnTheScreen();
    expect(screen.getByText(tr.result.criteria.FLUENCY as string)).toBeOnTheScreen();
    expect(screen.getByText(tr.report.belowPass(2, 2, '52,3'))).toBeOnTheScreen();
    expect(screen.getByText(tr.report.example('Soru b?', tr.fixes.fallback()))).toBeOnTheScreen();
    expect(screen.getByText(tr.report.best)).toBeOnTheScreen();
  });

  it('shouldOpenTheLessonAndTheQuestionToRetry', async () => {
    await render(<SessionReportView report={report()} />);
    const user = userEvent.setup();

    await user.press(screen.getByRole('button', { name: /Bir dakika anlat/ }));
    await user.press(screen.getByRole('button', { name: new RegExp(tr.report.retry) }));

    expect(mockPush.mock.calls.map(([to]) => (to as { params: unknown }).params)).toEqual([
      { id: 'u5-l1' },
      { questionId: 'q-b' },
    ]);
  });

  it('shouldHoldBackNextStepsWhileAnswersAreAnalysed', async () => {
    await render(
      <SessionReportView
        report={report({ pendingCount: 1, answers: [answer('a'), answer('b', { status: 'PROCESSING', total: null })] })}
      />,
    );

    expect(screen.getByText(tr.report.pending(1))).toBeOnTheScreen();
    expect(screen.queryByText(tr.report.nextTitle)).toBeNull();
  });

  it('shouldMarkFollowUpAnswers', async () => {
    await render(<SessionReportView report={report({ answers: [answer('a'), answer('f', { followUp: true })] })} />);

    expect(screen.getByText(tr.voice.followUpLabel)).toBeOnTheScreen();
  });

  it('shouldSayWhenNothingCouldBeScored', async () => {
    const failed = answer('a', { status: 'INSUFFICIENT_AUDIO', failureReason: 'TOO_SHORT', total: null });
    await render(
      <SessionReportView
        report={report({ averageTotal: null, weakness: null, lesson: null, retryQuestionId: null, answers: [failed] })}
      />,
    );

    expect(screen.getByText(tr.report.nothingScored)).toBeOnTheScreen();
    expect(screen.queryByText(tr.report.noWeakness)).toBeNull();
  });
});
