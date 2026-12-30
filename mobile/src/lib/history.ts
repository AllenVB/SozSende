import type { AttemptSummary } from '../api/types';
import { average } from './interview';

export type HistoryEntry =
  | { kind: 'attempt'; item: AttemptSummary }
  | {
      kind: 'session';
      sessionId: string;
      startedAt: string;
      /** null while the rest of this prova is on a page that is not loaded yet. */
      answerCount: number | null;
      average: number | null;
      pending: boolean;
    };

/**
 * One entry per prova instead of one per answer. Provas with a single answer, and recordings that were
 * never sent, stay as they are. {@code items} are newest first.
 */
export function groupHistory(items: readonly AttemptSummary[], hasMore: boolean): HistoryEntry[] {
  const sessions = new Map<string, AttemptSummary[]>();
  for (const item of items) {
    if (item.type !== 'INTERVIEW' || !item.sessionId || item.status === 'CREATED') continue;
    sessions.set(item.sessionId, [...(sessions.get(item.sessionId) ?? []), item]);
  }
  const lastSession = items.at(-1)?.sessionId;
  const done = new Set<string>();
  const entries: HistoryEntry[] = [];
  for (const item of items) {
    const group = item.sessionId && item.status !== 'CREATED' ? sessions.get(item.sessionId) : undefined;
    if (!item.sessionId || !group || group.length < 2) {
      entries.push({ kind: 'attempt', item });
      continue;
    }
    if (done.has(item.sessionId)) continue;
    done.add(item.sessionId);
    // Newest first, so the first one per question is the answer the report uses too.
    const latest = group.filter((a, i) => group.findIndex((b) => b.questionId === a.questionId) === i);
    const cut = hasMore && item.sessionId === lastSession;
    entries.push({
      kind: 'session',
      sessionId: item.sessionId,
      startedAt: (group.at(-1) as AttemptSummary).createdAt,
      answerCount: cut ? null : latest.length,
      average: cut ? null : average(latest.map((a) => a.total)),
      pending: latest.some((a) => a.status === 'UPLOADED' || a.status === 'PROCESSING'),
    });
  }
  return entries;
}
