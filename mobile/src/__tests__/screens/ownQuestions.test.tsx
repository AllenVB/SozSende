import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, userEvent, waitFor } from '@testing-library/react-native';
import type { ReactNode } from 'react';
import CvScreen from '../../app/cv';
import JobPostingScreen from '../../app/job-posting';
import type { ConsentRequirement, Me } from '../../api/types';
import { tr } from '../../i18n/tr';

const requirement: ConsentRequirement = { type: 'JOB_POSTING', currentVersion: 'v1', processors: ['Anthropic (Claude)'] };
let mockConsented = false;
const mockGrant = jest.fn();
jest.mock('../../api/consents', () => ({
  useMe: () => ({ isPending: false, isError: false, data: { consents: [] } as unknown as Me, refetch: jest.fn() }),
  useConsentRequirements: () => ({ isPending: false, isError: false, data: [requirement, { ...requirement, type: 'CV', currentVersion: 'v2' }], refetch: jest.fn() }),
  useGrantConsent: () => ({ mutate: mockGrant, isPending: false, isError: false }),
  hasCurrentConsent: () => mockConsented,
}));
jest.mock('expo-router', () => ({ router: { replace: jest.fn(), back: jest.fn() } }));
const mockReplace = (jest.requireMock('expo-router') as { router: { replace: jest.Mock } }).router.replace;

function serve(status: number, body: unknown): { paths: string[]; bodies: unknown[] } {
  const seen = { paths: [] as string[], bodies: [] as unknown[] };
  globalThis.fetch = jest.fn((url: string, init?: { body?: string }) => {
    seen.paths.push(new URL(url).pathname);
    seen.bodies.push(init?.body ? JSON.parse(init.body) : undefined);
    return Promise.resolve({ ok: status < 300, status, text: () => Promise.resolve(JSON.stringify(body)) } as Response);
  }) as unknown as typeof fetch;
  return seen;
}

function wrapper({ children }: { children: ReactNode }) {
  return <QueryClientProvider client={new QueryClient()}>{children}</QueryClientProvider>;
}

const POSTING = 'Satış temsilcisi arıyoruz. '.repeat(12);

describe('own questions from a posting or a CV', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    mockConsented = false;
  });

  it('shouldAskForConsentBeforeShowingTheInput', async () => {
    await render(<JobPostingScreen />, { wrapper });

    expect(screen.getByText(tr.jobPosting.consentTitle)).toBeOnTheScreen();
    expect(screen.getByText('• Anthropic (Claude)')).toBeOnTheScreen();
    expect(screen.queryByLabelText(tr.jobPosting.inputLabel)).toBeNull();
    await userEvent.setup().press(screen.getByRole('button', { name: tr.consent.accept }));
    expect(mockGrant).toHaveBeenCalledWith({ type: 'JOB_POSTING', textVersion: 'v1' });
  });

  it('shouldKeepGenerateDisabledUntilThePostingIsLongEnough', async () => {
    mockConsented = true;
    await render(<JobPostingScreen />, { wrapper });

    await fireEvent.changeText(screen.getByLabelText(tr.jobPosting.inputLabel), 'kısa');

    expect(screen.getByRole('button', { name: tr.jobPosting.generate })).toBeDisabled();
    expect(screen.getByText(tr.jobPosting.tooShort(200))).toBeOnTheScreen();
  });

  it('shouldSendThePostingAndOpenTheInterviewWithTheJobSet', async () => {
    mockConsented = true;
    const seen = serve(201, [{ id: 'u-1' }]);
    await render(<JobPostingScreen />, { wrapper });

    await fireEvent.changeText(screen.getByLabelText(tr.jobPosting.inputLabel), POSTING);
    await userEvent.setup().press(screen.getByRole('button', { name: tr.jobPosting.generate }));

    await waitFor(() => expect(mockReplace).toHaveBeenCalledWith({ pathname: '/interview', params: { set: 'job' } }));
    expect(seen.paths).toContain('/v1/me/job-questions');
    expect(seen.bodies[0]).toEqual({ posting: POSTING.trim() });
  });

  it('shouldAskForTheCvConsentSeparately', async () => {
    await render(<CvScreen />, { wrapper });

    expect(screen.getByText(tr.cv.consentTitle)).toBeOnTheScreen();
    await userEvent.setup().press(screen.getByRole('button', { name: tr.consent.accept }));
    expect(mockGrant).toHaveBeenCalledWith({ type: 'CV', textVersion: 'v2' });
  });

  it('shouldSendTheCvAndOpenTheInterviewWithTheCvSet', async () => {
    mockConsented = true;
    const seen = serve(201, [{ id: 'u-1' }]);
    await render(<CvScreen />, { wrapper });

    await fireEvent.changeText(screen.getByLabelText(tr.cv.inputLabel), POSTING);
    await userEvent.setup().press(screen.getByRole('button', { name: tr.cv.generate }));

    await waitFor(() => expect(mockReplace).toHaveBeenCalledWith({ pathname: '/interview', params: { set: 'cv' } }));
    expect(seen.paths).toEqual(['/v1/me/cv-questions']);
    expect(seen.bodies[0]).toEqual({ cv: POSTING.trim() });
  });

  it('shouldShowTheServerReasonWhenTheDailyLimitIsReached', async () => {
    mockConsented = true;
    serve(429, { status: 429, code: 'JOB_POSTING_LIMIT' });
    await render(<JobPostingScreen />, { wrapper });

    await fireEvent.changeText(screen.getByLabelText(tr.jobPosting.inputLabel), POSTING);
    await userEvent.setup().press(screen.getByRole('button', { name: tr.jobPosting.generate }));

    expect(await screen.findByText(String(tr.errors.JOB_POSTING_LIMIT))).toBeOnTheScreen();
    expect(mockReplace).not.toHaveBeenCalled();
  });
});
