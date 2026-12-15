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

export function newIdempotencyKey(): string {
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;
}
