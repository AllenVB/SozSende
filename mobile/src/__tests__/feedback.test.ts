import { failureText, fixText, markedWords } from '../lib/feedback';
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
