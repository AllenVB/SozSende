import { render, screen, userEvent } from '@testing-library/react-native';
import { clock, RecordStage } from '../components/RecordStage';
import { tr } from '../i18n/tr';
import { loudness } from '../lib/endOfSpeech';
import type { useRecorder } from '../lib/useRecorder';

type Recorder = ReturnType<typeof useRecorder>;
const recorder = (over: Partial<Recorder> = {}): Recorder => ({
  level: 0, isRecording: false, durationMs: 0, error: null, autoStopped: false,
  start: jest.fn(() => Promise.resolve()), stop: jest.fn(() => Promise.resolve()), ...over,
});

describe('RecordStage', () => {
  it('shouldStartWhenTheShapeIsPressed', async () => {
    const r = recorder();
    await render(<RecordStage recorder={r} maxMs={120_000} />);

    await userEvent.setup().press(screen.getByRole('button', { name: tr.recorder.start }));

    expect(r.start).toHaveBeenCalled();
  });

  it('shouldShowTheClockAndStopWhileRecording', async () => {
    const r = recorder({ isRecording: true, durationMs: 42_300 });
    await render(<RecordStage recorder={r} maxMs={120_000} />);

    expect(screen.getByText('0:42')).toBeOnTheScreen();
    await userEvent.setup().press(screen.getByRole('button', { name: tr.recorder.stop }));

    expect(r.stop).toHaveBeenCalled();
  });

  it('shouldExplainARefusedMicrophone', async () => {
    await render(<RecordStage recorder={recorder({ error: 'permission' })} maxMs={90_000} />);

    expect(screen.getByText(tr.consent.micDenied)).toBeOnTheScreen();
  });

  it('shouldFormatMinutesAndClampLoudness', () => {
    expect([clock(0), clock(65_000)]).toEqual(['0:00', '1:05']);
    expect([loudness(undefined), loudness(-90), loudness(-30), loudness(0)]).toEqual([0, 0, 0.5, 1]);
  });
});
