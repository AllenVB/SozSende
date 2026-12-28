import { waitForFollowUp } from '../api/followUp';
import { createEndOfSpeechDetector, END_SILENCE_MS } from '../lib/endOfSpeech';
import { speak, stopSpeaking } from '../lib/voice';

type SpeakOptions = { voice?: string; onDone: () => void };
jest.mock('expo-speech', () => ({
  VoiceQuality: { Default: 'Default', Enhanced: 'Enhanced' },
  getAvailableVoicesAsync: jest.fn(() =>
    Promise.resolve([
      { identifier: 'en', language: 'en-US', quality: 'Enhanced' },
      { identifier: 'tr-basic', language: 'tr-TR', quality: 'Default' },
      { identifier: 'tr-best', language: 'tr-TR', quality: 'Enhanced' },
    ]),
  ),
  speak: jest.fn(),
  stop: jest.fn(() => Promise.resolve()),
}));
const mockSpeak = (jest.requireMock('expo-speech') as { speak: jest.Mock<void, [string, SpeakOptions]> }).speak;

/** Feeds [level, duration] stretches in 250 ms steps; returns when the detector fired, or null. */
function run(stretches: [number, number][]): number | null {
  const detector = createEndOfSpeechDetector(5_000);
  let at = 0;
  for (const [level, ms] of stretches) {
    for (const end = at + ms; at < end; ) {
      at += 250;
      if (detector.push(level, at)) return at;
    }
  }
  return null;
}

describe('end of speech', () => {
  it('shouldEndAfterTheSilenceThatFollowsAnAnswer', () => {
    expect(run([[-55, 500], [-20, 8_000], [-55, 10_000]])).toBe(8_500 + END_SILENCE_MS);
  });

  it('shouldTolerateThinkingPauses', () => {
    expect(run([[-20, 4_000], [-55, 2_000], [-20, 4_000], [-55, 2_000], [-20, 3_000]])).toBeNull();
  });

  it('shouldWorkInANoisyRoom', () => {
    expect(run([[-35, 500], [-15, 8_000], [-35, 10_000]])).toBe(8_500 + END_SILENCE_MS);
  });

  it('shouldNotEndBeforeAnyoneSpokeOrAfterAShortNoise', () => {
    expect(run([[-55, 30_000]])).toBeNull();
    expect(run([[-55, 2_000], [-10, 500], [-55, 30_000]])).toBeNull();
  });

  it('shouldNotEndBeforeTheShortestAcceptedRecording', () => {
    expect(run([[-55, 250], [-20, 1_750], [-55, 10_000]])).toBe(5_000);
  });
});

describe('waiting for the interviewer', () => {
  const serve = (...replies: { status: number; body: unknown }[]) => {
    const fetchMock = jest.fn(() => {
      const r = replies.length > 1 ? replies.shift() : replies[0];
      return Promise.resolve({
        ok: (r?.status ?? 500) < 300,
        status: r?.status,
        text: () => Promise.resolve(JSON.stringify(r?.body)),
      } as Response);
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    return fetchMock;
  };

  it('shouldPollUntilTheQuestionIsReady', async () => {
    const calls = serve(
      { status: 200, body: { status: 'PENDING', question: null } },
      { status: 200, body: { status: 'READY', question: { id: 'f-1', text: 'Sonuç ne oldu?' } } },
    );

    const reply = await waitForFollowUp('a1', () => false);

    expect(reply.question?.id).toBe('f-1');
    expect(calls).toHaveBeenCalledTimes(2);
  });

  it('shouldGoOnWhenTheServerFailsOrTheUserLeaves', async () => {
    serve({ status: 503, body: { code: 'X' } });
    expect((await waitForFollowUp('a1', () => false)).status).toBe('NONE');
    const calls = serve({ status: 200, body: { status: 'PENDING' } });
    expect((await waitForFollowUp('a1', () => true)).status).toBe('NONE');
    expect(calls).not.toHaveBeenCalled();
  });
});

describe('speaking', () => {
  it('shouldUseTheBestTurkishVoiceAndResolveWhenDone', async () => {
    mockSpeak.mockImplementationOnce((_text, options) => options.onDone());

    await speak('Merhaba');

    expect(mockSpeak.mock.calls[0]?.[1].voice).toBe('tr-best');
  });

  it('shouldResolveAtOnceWhenStoppedEvenIfTheSystemStaysSilent', async () => {
    const reading = speak('Uzun bir soru');
    await Promise.resolve();
    await Promise.resolve();
    stopSpeaking();

    await expect(reading).resolves.toBeUndefined();
  });
});
