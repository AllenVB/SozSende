/**
 * On-device camera measurement (SPEC 4.2, phase 4). The native face tracker sends a few samples per second;
 * only the four ratios below ever leave the phone. Thresholds are first guesses until device calibration.
 */
export type FaceSample = {
  /** Milliseconds since the camera started. */
  t: number;
  face: boolean;
  /** Head pose in degrees; null when the face tracker gives none. */
  yaw: number | null;
  pitch: number | null;
  roll: number | null;
  /** Face box centre and size as fractions of the frame. */
  x: number;
  y: number;
  width: number;
  height: number;
  /** Average horizontal pupil offset from the eye centre, -1..1; null when pupils were not found. */
  pupilOffset: number | null;
  smile: boolean | null;
};

export type CameraSummary = {
  gazeRatio: number;
  headStability: number;
  framingRatio: number;
  smileRatio: number | null;
};

/** Head turned no further than this counts as facing the lens. */
export const GAZE_MAX_DEGREES = 15;
export const PUPIL_MAX_OFFSET = 0.35;
/** Mean pose change between samples at which stability reaches 0. */
export const STABILITY_ZERO_DEGREES = 8;
export const FRAME_MARGIN = 0.15;
export const FACE_MIN_WIDTH = 0.18;
export const FACE_MAX_WIDTH = 0.8;
/** Fewer samples than this (about 3 s) or a face in fewer than this share of them → not measured. */
export const MIN_SAMPLES = 15;
export const MIN_FACE_SHARE = 0.3;

const clamp01 = (v: number) => Math.max(0, Math.min(1, v));
const round3 = (v: number) => Math.round(v * 1000) / 1000;

function inFrame(s: FaceSample): boolean {
  return (
    s.face &&
    s.x >= FRAME_MARGIN &&
    s.x <= 1 - FRAME_MARGIN &&
    s.y >= FRAME_MARGIN &&
    s.y <= 1 - FRAME_MARGIN &&
    s.width >= FACE_MIN_WIDTH &&
    s.width <= FACE_MAX_WIDTH
  );
}

function facingLens(s: FaceSample): boolean {
  if (!s.face || s.yaw === null) return false;
  const pitchOk = s.pitch === null || Math.abs(s.pitch) <= GAZE_MAX_DEGREES;
  const pupilOk = s.pupilOffset === null || Math.abs(s.pupilOffset) <= PUPIL_MAX_OFFSET;
  return Math.abs(s.yaw) <= GAZE_MAX_DEGREES && pitchOk && pupilOk;
}

function poseChange(a: FaceSample, b: FaceSample): number | null {
  const parts: number[] = [];
  for (const k of ['yaw', 'pitch', 'roll'] as const) {
    const va = a[k];
    const vb = b[k];
    if (va !== null && vb !== null) parts.push(Math.abs(vb - va));
  }
  if (parts.length === 0) return null;
  return parts.reduce((x, y) => x + y, 0) / parts.length;
}

/**
 * Ratios for one answer, or null when the camera could not measure it: a too-short take or a face that
 * was mostly not found (dark room, covered lens). Unmeasured is never scored as 0 (SPEC 4.1).
 */
export function summarizeCamera(samples: readonly FaceSample[]): CameraSummary | null {
  if (samples.length < MIN_SAMPLES) return null;
  const faces = samples.filter((s) => s.face);
  if (faces.length / samples.length < MIN_FACE_SHARE) return null;

  const changes: number[] = [];
  for (let i = 1; i < faces.length; i += 1) {
    const c = poseChange(faces[i - 1] as FaceSample, faces[i] as FaceSample);
    if (c !== null) changes.push(c);
  }
  const meanChange = changes.length === 0 ? 0 : changes.reduce((x, y) => x + y, 0) / changes.length;
  const smiles = faces.filter((s) => s.smile !== null);

  return {
    gazeRatio: round3(samples.filter(facingLens).length / samples.length),
    headStability: round3(clamp01(1 - meanChange / STABILITY_ZERO_DEGREES)),
    framingRatio: round3(samples.filter(inFrame).length / samples.length),
    smileRatio: smiles.length === 0 ? null : round3(smiles.filter((s) => s.smile).length / smiles.length),
  };
}
