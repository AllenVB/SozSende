import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, userEvent } from '@testing-library/react-native';
import type { ReactNode } from 'react';
import type { Progress, Unit } from '../../api/types';
import LessonsScreen from '../../app/(tabs)/lessons';
import { ProgressChart } from '../../components/ProgressChart';
import { tr } from '../../i18n/tr';

jest.mock('expo-router', () => ({ router: { push: jest.fn() } }));
const mockRouter = (jest.requireMock('expo-router') as { router: Record<string, jest.Mock> }).router;

const UNITS: Unit[] = [
  {
    id: 'u2',
    position: 2,
    title: 'Zor sesler',
    description: 'r, s, ş, ğ',
    focus: 'CLARITY',
    reviewStatus: 'DRAFT',
    completedCount: 1,
    lessons: [
      { id: 'u2-l1', unitId: 'u2', position: 1, title: 'R sesi', kind: 'READ_TEXT', instructions: '', content: 'x',
        maxSeconds: 45, reviewStatus: 'DRAFT', status: 'COMPLETED', bestScore: 82.5, reviewAt: null },
      { id: 'u2-l2', unitId: 'u2', position: 2, title: 'S sesi', kind: 'READ_TEXT', instructions: '', content: 'x',
        maxSeconds: 45, reviewStatus: 'DRAFT', status: 'OPEN', bestScore: 61, reviewAt: '2026-12-16' },
      { id: 'u2-l3', unitId: 'u2', position: 3, title: 'Ş sesi', kind: 'READ_TEXT', instructions: '', content: 'x',
        maxSeconds: 45, reviewStatus: 'DRAFT', status: 'LOCKED', bestScore: null, reviewAt: null },
    ],
  },
];
const PROGRESS: Progress = { streak: 2, practicedToday: true, recommendation: null, reviewDue: ['u2-l2'], trend: [] };

function serve() {
  globalThis.fetch = jest.fn((url: string) => {
    const body = JSON.stringify(url.endsWith('/v1/units') ? UNITS : PROGRESS);
    return Promise.resolve({ ok: true, status: 200, text: () => Promise.resolve(body) } as Response);
  }) as unknown as typeof fetch;
}

function wrapper({ children }: { children: ReactNode }) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}

describe('LessonsScreen', () => {
  beforeEach(() => jest.clearAllMocks());

  it('shouldShowStatusBestScoreAndReviewDue', async () => {
    serve();
    await render(<LessonsScreen />, { wrapper });

    expect(await screen.findByText(tr.lessons.unitProgress(1, 3))).toBeTruthy();
    expect(
      await screen.findByRole('button', {
        name: `S sesi, ${tr.lessons.status.OPEN}, ${tr.lessons.best('61')}, ${tr.lessons.reviewToday}`,
      }),
    ).toBeTruthy();
  });

  it('shouldOpenUnlockedLessonAndIgnoreLockedOne', async () => {
    serve();
    const user = userEvent.setup();
    await render(<LessonsScreen />, { wrapper });

    await user.press(await screen.findByRole('button', { name: `Ş sesi, ${tr.lessons.status.LOCKED}` }));
    expect(mockRouter.push).not.toHaveBeenCalled();

    await user.press(screen.getByRole('button', { name: new RegExp(`^R sesi, ${tr.lessons.status.COMPLETED}`) }));
    expect(mockRouter.push).toHaveBeenCalledWith({ pathname: '/lesson/[id]', params: { id: 'u2-l1' } });
  });
});

describe('ProgressChart', () => {
  it('shouldSummariseEachCriterionForScreenReaders', async () => {
    await render(
      <ProgressChart
        trend={[
          { attemptId: 'a', type: 'READING', completedAt: '', total: 70, criteria: { CLARITY: 60 } },
          { attemptId: 'b', type: 'READING', completedAt: '', total: 75, criteria: { CLARITY: 72 } },
        ]}
      />,
    );

    expect(
      screen.getByLabelText(`${tr.result.criteria.CLARITY}: ${tr.progressChart.last('72')}, ${tr.progressChart.change('+12')}`),
    ).toBeTruthy();
  });

  it('shouldExplainWhenThereIsTooLittleData', async () => {
    await render(<ProgressChart trend={[]} />);

    expect(screen.getByText(tr.progressChart.empty)).toBeTruthy();
  });
});
