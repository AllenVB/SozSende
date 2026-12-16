import { render, screen } from '@testing-library/react-native';
import type { AttemptResult } from '../api/types';
import { ResultView } from '../components/ResultView';
import { tr } from '../i18n/tr';

const result: AttemptResult = {
  total: 82.5,
  beta: true,
  scoringVersion: '2026.12-v1',
  criteria: [
    { criterion: 'ACCURACY', score: 90, weight: 35, label: null },
    { criterion: 'CLARITY', score: null, weight: 30, label: null },
    { criterion: 'TEMPO', score: 70, weight: 15, label: 'FAST' },
  ],
  priorityFix: { criterion: 'TEMPO', code: 'TOO_FAST', params: { rate: 6.8, min: 4, max: 6 } },
  transcript: 'Her sabah evden erken çıkıyorum',
  metrics: {
    syllablesPerSecond: 6.8,
    alignment: [
      { op: 'MATCH', expected: 'her', recognized: 'her' },
      { op: 'SKIPPED', expected: 'sabah', recognized: null },
    ],
  },
};

describe('ResultView', () => {
  it('should show total, beta note and the priority fix', async () => {
    await render(<ResultView result={result} />);

    expect(screen.getByLabelText(`${tr.result.total}: 82,5`)).toBeTruthy();
    expect(screen.getByText(tr.result.betaNote)).toBeTruthy();
    expect(screen.getByText(/Saniyede 6,8 hece/)).toBeTruthy();
  });

  it('should label unmeasured criteria instead of showing zero', async () => {
    await render(<ResultView result={result} />);

    expect(screen.getByLabelText(`${tr.result.criteria.CLARITY}: ${tr.common.notMeasured}`)).toBeTruthy();
    expect(screen.getByLabelText(`${tr.result.criteria.ACCURACY}: 90`)).toBeTruthy();
  });

  it('should show the tempo direction next to the tempo score', async () => {
    await render(<ResultView result={result} />);

    expect(screen.getByText(new RegExp(tr.result.tempoLabels.FAST ?? 'hızlı'))).toBeTruthy();
  });

  it('shouldShowContentEvaluationWithEvidenceAndImprovedAnswer', async () => {
    await render(
      <ResultView
        result={{
          ...result,
          metrics: null,
          evaluation: {
            scores: { relevance: 16, example: 8, structure: 12, roleFit: 14, concision: 15 },
            strengths: [{ text: 'Soruya doğrudan girdin.', evidence: 'üç yıldır destek ekibindeyim' }],
            improvements: [{ text: 'Sonucu rakamla söyle.', evidence: 'müşteri memnun kaldı' }],
            improvedAnswer: 'Üç yıldır destek ekibindeyim; [sonucu rakamla ekle].',
          },
        }}
      />,
    );

    expect(screen.getByText(tr.evaluation.title)).toBeTruthy();
    expect(screen.getByText('8 / 20')).toBeTruthy();
    expect(screen.getByText(tr.evaluation.evidence('müşteri memnun kaldı'))).toBeTruthy();
    expect(screen.getByText(/\[sonucu rakamla ekle\]/)).toBeTruthy();
  });

  it('shouldOmitEvaluationForReadingAttempts', async () => {
    await render(<ResultView result={result} />);

    expect(screen.queryByText(tr.evaluation.title)).toBeNull();
  });

  it('shouldShowCameraRatiosWithSmileAsInformationOnly', async () => {
    await render(
      <ResultView
        result={{
          ...result,
          metrics: {
            syllablesPerSecond: 4.5,
            alignment: null,
            camera: { gazeRatio: 0.8, headStability: 0.92, framingRatio: 1, smileRatio: 0.25 },
          },
        }}
      />,
    );

    expect(screen.getByText(tr.camera.gaze('80'))).toBeTruthy();
    expect(screen.getByText(tr.camera.stability('92'))).toBeTruthy();
    expect(screen.getByText(tr.camera.framing('100'))).toBeTruthy();
    expect(screen.getByText(tr.camera.smile('25'))).toBeTruthy();
  });

  it('shouldHideCameraBlockWhenCameraWasOff', async () => {
    await render(<ResultView result={result} />);

    expect(screen.queryByText(tr.camera.title)).toBeNull();
  });
});
