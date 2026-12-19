import { failureText, fixText, markedWords, newSessionId, seededRandom, transcriptParts } from '../lib/feedback';
import { tr } from '../i18n/tr';

describe('fixText', () => {
  it('should fill parameters into the Turkish advice', () => {
    const text = fixText({ criterion: 'FLUENCY', code: 'FILLER_WORDS', params: { word: 'yani', count: 6 } });

    expect(text).toContain('“yani”');
    expect(text).toContain('6 kez');
  });

  it('should list example words for accuracy problems', () => {
    const text = fixText({
      criterion: 'ACCURACY',
      code: 'SKIPPED_WORDS',
      params: { count: 3, examples: ['sabah', 'park'] },
    });

    expect(text).toContain('“sabah”, “park”');
  });

  it('should format tempo with a Turkish decimal comma', () => {
    const text = fixText({ criterion: 'TEMPO', code: 'TOO_FAST', params: { rate: 6.8, min: 4, max: 6 } });

    expect(text).toContain('6,8');
  });

  it('should fall back to general advice for unknown codes', () => {
    expect(fixText({ criterion: 'CLARITY', code: 'SOMETHING_NEW', params: {} })).toBe(tr.fixes.fallback());
    expect(fixText(null)).toBe(tr.fixes.fallback());
  });
});

describe('markedWords', () => {
  it('should mark each alignment step', () => {
    const words = markedWords([
      { op: 'MATCH', expected: 'her', recognized: 'her' },
      { op: 'WRONG', expected: 'sabah', recognized: 'saba' },
      { op: 'SKIPPED', expected: 'evden', recognized: null },
      { op: 'INSERTED', expected: null, recognized: 'şey' },
    ]);

    expect(words.map((w) => w.kind)).toEqual(['ok', 'wrong', 'skipped', 'extra']);
    expect(words[3]?.text).toBe('şey');
  });
});

describe('failureText', () => {
  it('should explain known reasons and fall back otherwise', () => {
    expect(failureText('TOO_NOISY')).toBe(tr.attempt.failureReasons.TOO_NOISY);
    expect(failureText(null)).toBe(tr.attempt.failureReasons.ANALYSIS_FAILED);
  });
});

describe('ids', () => {
  it('shouldProduceUuidV4ShapedSessionIds', () => {
    expect(newSessionId()).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
  });

  it('shouldRepeatSequenceForSameSeed', () => {
    const a = seededRandom(7);
    const b = seededRandom(7);

    expect([a(), a(), a()]).toEqual([b(), b(), b()]);
    expect(a()).toBeGreaterThanOrEqual(0);
  });
});

describe('transcriptParts', () => {
  it('shouldFlagCountedFillerWordsIgnoringPunctuationAndCase', () => {
    const parts = transcriptParts('Yani, ben şey çok çalıştım. İşte.', { yani: 1, şey: 1, işte: 1 });

    expect(parts.filter((p) => p.filler).map((p) => p.text)).toEqual(['Yani,', 'şey', 'İşte.']);
    expect(parts).toHaveLength(6);
  });

  it('shouldFlagNothingWhenNoFillersWereCounted', () => {
    expect(transcriptParts('Merhaba dünya', null).some((p) => p.filler)).toBe(false);
    expect(transcriptParts('', { yani: 2 })).toEqual([]);
  });
});
