import { apiFetch } from './client';
import type { Question } from './types';

export type FollowUp =
  | { status: 'READY'; question: Question }
  | { status: 'PENDING' | 'REPEAT' | 'NONE'; question: null };

const POLL_MS = 1_000;
/** Past this the interviewer moves on; the answer is still analysed in the background. */
export const FOLLOW_UP_TIMEOUT_MS = 45_000;

/**
 * Waits until the server knows what to say after an answer. Any failure means "go on": a follow-up is never
 * worth stopping the interview for.
 */
export async function waitForFollowUp(attemptId: string, cancelled: () => boolean): Promise<FollowUp> {
  const none: FollowUp = { status: 'NONE', question: null };
  const deadline = Date.now() + FOLLOW_UP_TIMEOUT_MS;
  while (!cancelled() && Date.now() < deadline) {
    try {
      const reply = await apiFetch<FollowUp>(`/v1/attempts/${attemptId}/follow-up`, { method: 'POST' });
      if (reply.status !== 'PENDING') return reply;
    } catch {
      return none;
    }
    await new Promise((resolve) => setTimeout(resolve, POLL_MS));
  }
  return none;
}
