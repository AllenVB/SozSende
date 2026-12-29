/** People pause to think in an interview, so the turn ends only after a clearly longer silence. */
export const END_SILENCE_MS = 2_500;
/** A cough or a chair must not count as an answer. */
const MIN_SPEECH_MS = 1_500;
const MARGIN_DB = 10;
const FLOOR_MIN_DB = -60;
const FLOOR_MAX_DB = -30;

/**
 * Decides from the recorder's level meter when the speaker has finished. The quietest level heard so far is
 * taken as the room's noise, so the same rule works in a quiet room and next to a fan.
 */
export function createEndOfSpeechDetector(minDurationMs: number) {
  let floor = FLOOR_MAX_DB;
  let speechMs = 0;
  let lastSpeechAt = 0;
  let previousAt = 0;

  return {
    /** Feeds one level (dBFS) at a recording time; true once the answer is over. */
    push(levelDb: number, atMs: number): boolean {
      const step = Math.max(0, atMs - previousAt);
      previousAt = atMs;
      floor = Math.max(FLOOR_MIN_DB, Math.min(floor, levelDb));
      if (levelDb >= floor + MARGIN_DB) {
        speechMs += step;
        lastSpeechAt = atMs;
        return false;
      }
      return speechMs >= MIN_SPEECH_MS && atMs >= minDurationMs && atMs - lastSpeechAt >= END_SILENCE_MS;
    },
  };
}

/** Maps normal speech (about -50 to -10 dBFS) to 0..1. */
export function loudness(dbfs: number | undefined): number {
  if (dbfs === undefined) return 0;
  return Math.max(0, Math.min(1, (dbfs + 50) / 40));
}
