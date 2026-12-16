import { MIN_SAMPLES, summarizeCamera, type FaceSample } from '../lib/camera';

function sample(over: Partial<FaceSample> = {}): FaceSample {
  return {
    t: 0,
    face: true,
    yaw: 0,
    pitch: 0,
    roll: 0,
    x: 0.5,
    y: 0.45,
    width: 0.4,
    height: 0.5,
    pupilOffset: 0,
    smile: false,
    ...over,
  };
}

const many = (n: number, over: Partial<FaceSample> = {}) => Array.from({ length: n }, () => sample(over));

describe('summarizeCamera', () => {
  it('shouldGiveFullMarksForSteadyCentredFaceLookingAtLens', () => {
    expect(summarizeCamera(many(20))).toEqual({ gazeRatio: 1, headStability: 1, framingRatio: 1, smileRatio: 0 });
  });

  it('shouldCountTurnedHeadAndOffCentreFaceAgainstTheirRatios', () => {
    const samples = [...many(10), ...many(5, { yaw: 30 }), ...many(5, { x: 0.05 })];

    const s = summarizeCamera(samples);

    expect(s?.gazeRatio).toBe(0.75);
    expect(s?.framingRatio).toBe(0.75);
  });

  it('shouldLowerStabilityWithHeadMovement', () => {
    const samples = many(20).map((s, i) => ({ ...s, yaw: i % 2 === 0 ? 0 : 4 }));

    // 0 → 4 → 0 … : yaw changes 4° each step, pitch and roll 0 → mean 4/3°
    expect(summarizeCamera(samples)?.headStability).toBeCloseTo(1 - 4 / 3 / 8, 3);
  });

  it('shouldIgnoreLookingAwayWithEyesWhenPupilsAreMissing', () => {
    expect(summarizeCamera(many(20, { pupilOffset: null }))?.gazeRatio).toBe(1);
    expect(summarizeCamera(many(20, { pupilOffset: 0.8 }))?.gazeRatio).toBe(0);
  });

  it('shouldReportSmileShareOnlyAmongMeasuredFaces', () => {
    const samples = [...many(10, { smile: true }), ...many(10, { smile: false }), ...many(5, { smile: null })];

    expect(summarizeCamera(samples)?.smileRatio).toBe(0.5);
  });

  it('shouldNotMeasureShortTakesOrMissingFaces', () => {
    expect(summarizeCamera(many(MIN_SAMPLES - 1))).toBeNull();
    expect(summarizeCamera([...many(5), ...many(20, { face: false })])).toBeNull();
  });

  it('shouldCountFaceLostFramesAsNotLookingAndNotFramed', () => {
    const s = summarizeCamera([...many(16), ...many(4, { face: false, yaw: null })]);

    expect(s?.gazeRatio).toBe(0.8);
    expect(s?.framingRatio).toBe(0.8);
  });
});
