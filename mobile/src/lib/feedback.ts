import type { AlignmentStep, PriorityFix } from '../api/types';
import { tr, type FixParams } from '../i18n/tr';

type FixKey = Exclude<keyof typeof tr.fixes, 'fallback'>;

/** Turkish advice for the API's priority-fix code; unknown codes fall back to general advice. */
export function fixText(fix: PriorityFix | null | undefined): string {
  if (!fix) return tr.fixes.fallback();
  const render = (tr.fixes as Record<string, ((p: FixParams) => string) | undefined>)[fix.code as FixKey];
  return render ? render(fix.params ?? {}) : tr.fixes.fallback();
}

export function criterionLabel(criterion: string): string {
  return tr.result.criteria[criterion] ?? criterion;
}

export function failureText(reason: string | null): string {
  return (reason ? tr.attempt.failureReasons[reason] : undefined) ?? tr.attempt.failureReasons.ANALYSIS_FAILED ?? tr.common.error;
}

export type MarkedWord = { text: string; kind: 'ok' | 'wrong' | 'skipped' | 'extra' };

/** Reading text annotated with what the recogniser heard (SPEC 6 result screen). */
export function markedWords(steps: AlignmentStep[] | null | undefined): MarkedWord[] {
  if (!steps) return [];
  return steps.map((s) => {
    switch (s.op) {
      case 'MATCH':
        return { text: s.expected ?? '', kind: 'ok' };
      case 'WRONG':
        return { text: s.expected ?? '', kind: 'wrong' };
      case 'SKIPPED':
        return { text: s.expected ?? '', kind: 'skipped' };
      default:
        return { text: s.recognized ?? '', kind: 'extra' };
    }
  });
}

export type TranscriptPart = { text: string; filler: boolean };

const edgePunctuation = /^[\s.,;:!?"'“”‘’()-]+|[\s.,;:!?"'“”‘’()-]+$/g;

/** Splits a transcript into words, flagging the filler words the scorer counted so they can be highlighted. */
export function transcriptParts(transcript: string, fillerWords: Record<string, number> | null | undefined): TranscriptPart[] {
  const fillers = new Set(Object.keys(fillerWords ?? {}).map((w) => w.toLocaleLowerCase('tr-TR')));
  return transcript
    .split(/\s+/)
    .filter((t) => t.length > 0)
    .map((text) => ({ text, filler: fillers.has(text.replace(edgePunctuation, '').toLocaleLowerCase('tr-TR')) }));
}

export function newIdempotencyKey(): string {
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;
}

/** RFC 4122 v4 layout. Only groups answers of one prova, so Math.random is good enough here. */
export function newSessionId(random: () => number = Math.random): string {
  const hex = (n: number) => Array.from({ length: n }, () => Math.floor(random() * 16).toString(16)).join('');
  const variant = (8 + Math.floor(random() * 4)).toString(16);
  return `${hex(8)}-${hex(4)}-4${hex(3)}-${variant}${hex(3)}-${hex(12)}`;
}

/** Small seeded PRNG (mulberry32) so a picked question set stays stable across renders. */
export function seededRandom(seed: number): () => number {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
