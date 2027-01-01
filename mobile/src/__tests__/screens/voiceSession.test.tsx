import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, render, screen, userEvent, waitFor } from '@testing-library/react-native';
import type { ReactNode } from 'react';
import InterviewScreen from '../../app/interview/index';
import type { FollowUp } from '../../api/followUp';
import type { Question } from '../../api/types';
import { tr } from '../../i18n/tr';
import type { Finished } from '../../lib/useRecorder';

const question = (id: string, text: string): Question => ({
  id, role: 'GENERAL_HR', difficulty: 1, text, expectedPoints: [], prepSeconds: 60, reviewStatus: 'APPROVED',
});
const mockMain = question('q1', 'Kendini tanıtır mısın?');
let mockConsented = true;
jest.mock('../../api/consents', () => ({
  useMe: () => ({ isPending: false, isError: false, data: { profile: null } }),
  useConsentRequirements: () => ({
    isPending: false,
    data: ['AUDIO_PROCESSING', 'FOLLOW_UP'].map((type) => ({ type, currentVersion: 'v1', processors: [] })),
  }),
  useGrantConsent: () => ({ mutate: jest.fn(), isPending: false, isError: false }),
  hasCurrentConsent: (_me: unknown, r: { type: string }) => r.type === 'AUDIO_PROCESSING' || mockConsented,
}));
jest.mock('../../api/content', () => ({
  useQuestions: () => ({ isPending: false, isError: false, data: [] }),
  useQuestion: () => ({ isPending: false, isError: false, data: mockMain }),
}));
jest.mock('../../api/ownQuestions', () => ({ useLatestOwnQuestions: () => ({ isPending: false, data: [] }) }));
const mockWait = jest.fn<Promise<FollowUp>, [string, () => boolean]>();
const mockReport = {
  sessionId: 's1', startedAt: '2026-12-30T10:00:00Z', beta: true, pendingCount: 0, averageTotal: 72.5,
  answers: [], weakness: null, lesson: null, bestAttemptId: null, retryQuestionId: null,
};
jest.mock('../../api/sessions', () => ({
  useQuestionHistory: () => ({ isLoading: false, data: undefined }),
  useSessionReport: (id?: string) => ({ data: id ? mockReport : undefined, isError: false }),
}));
jest.mock('../../api/followUp', () => ({
  waitForFollowUp: (id: string, cancelled: () => boolean) => mockWait(id, cancelled),
}));
jest.mock('../../api/attempts', () => ({
  POLL_INTERVAL_MS: 1500,
  isFinal: () => false,
  useAttempt: () => ({ data: undefined }),
}));
jest.mock('expo-router', () => ({
  router: { back: jest.fn(), push: jest.fn(), canGoBack: () => true },
  useLocalSearchParams: () => ({ questionId: 'q1' }),
}));
jest.mock('../../lib/recordings', () => ({ discardRecording: jest.fn() }));
jest.mock('../../../modules/prova-face', () => ({
  FaceCamera: () => null, faceTrackingAvailable: false, requestCameraPermission: jest.fn(),
}));
const mockSpeak = jest.fn((_text: string) => Promise.resolve());
jest.mock('../../lib/voice', () => ({ speak: (text: string) => mockSpeak(text), stopSpeaking: jest.fn() }));
const mockEnqueue = jest.fn((item: { questionId: string }) =>
  Promise.resolve({ kind: 'submitted', attemptId: `attempt-${item.questionId}` }),
);
jest.mock('../../state/uploads', () => ({
  useUploads: (select: (s: { enqueue: typeof mockEnqueue }) => unknown) => select({ enqueue: mockEnqueue }),
}));
const mockStart = jest.fn(() => Promise.resolve());
const mockRecorder: { finish: (t: Finished) => void; endOnSilence: boolean } = {
  finish: () => undefined,
  endOnSilence: false,
};
jest.mock('../../lib/useRecorder', () => ({
  useRecorder: (_max: number, onFinished: (t: Finished) => void, endOnSilence: boolean) => {
    Object.assign(mockRecorder, { finish: onFinished, endOnSilence });
    return { isRecording: true, durationMs: 0, error: null, autoStopped: false, level: 0, start: mockStart, stop: jest.fn() };
  },
}));

function wrapper({ children }: { children: ReactNode }) {
  return <QueryClientProvider client={new QueryClient()}>{children}</QueryClientProvider>;
}

const press = (name: string) => userEvent.setup().press(screen.getByRole('button', { name }));
const finishAnswer = () =>
  act(async () => {
    mockRecorder.finish({ fileUri: 'file://take.m4a', durationMs: 9_000 });
    await Promise.resolve();
  });

describe('spoken interview', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    mockConsented = true;
  });

  it('shouldSendTheAnswerSpeakTheFollowUpAndListenAgain', async () => {
    mockWait
      .mockResolvedValueOnce({ status: 'READY', question: question('f1', 'Sonucu ne oldu?') })
      .mockResolvedValueOnce({ status: 'NONE', question: null });
    await render(<InterviewScreen />, { wrapper });
    await press(tr.voice.turnOn);
    expect(mockSpeak).toHaveBeenLastCalledWith(mockMain.text);
    expect(mockRecorder.endOnSilence).toBe(true);
    await press(tr.interview.skipPrep);

    await finishAnswer();

    await waitFor(() => expect(mockStart).toHaveBeenCalledTimes(2));
    expect(mockSpeak).toHaveBeenLastCalledWith('Sonucu ne oldu?');
    expect(screen.getByText('Sonucu ne oldu?')).toBeOnTheScreen();

    await finishAnswer();

    expect(await screen.findByText(tr.report.title)).toBeOnTheScreen();
    expect(mockEnqueue.mock.calls.map(([item]) => item.questionId)).toEqual(['q1', 'f1']);
  });

  it('shouldAskToRepeatOnlyOnce', async () => {
    mockWait.mockResolvedValue({ status: 'REPEAT', question: null });
    await render(<InterviewScreen />, { wrapper });
    await press(tr.voice.turnOn);
    await press(tr.interview.skipPrep);

    await finishAnswer();
    await waitFor(() => expect(mockStart).toHaveBeenCalledTimes(2));
    expect(mockSpeak).toHaveBeenLastCalledWith(tr.voice.repeat);
    await finishAnswer();

    expect(await screen.findByText(tr.report.title)).toBeOnTheScreen();
  });

  it('shouldKeepTheReviewStepWhenTheSpokenInterviewIsOff', async () => {
    await render(<InterviewScreen />, { wrapper });
    await press(tr.interview.skipPrep);

    await finishAnswer();

    expect(screen.getByRole('button', { name: tr.interview.send })).toBeOnTheScreen();
    expect(mockEnqueue).not.toHaveBeenCalled();
    expect(mockRecorder.endOnSilence).toBe(false);
  });

  it('shouldAskForConsentBeforeTurningOn', async () => {
    mockConsented = false;
    await render(<InterviewScreen />, { wrapper });

    await press(tr.voice.turnOn);

    expect(screen.getByText(tr.voice.consentBody)).toBeOnTheScreen();
    expect(mockRecorder.endOnSilence).toBe(false);
  });
});
