import { ApiError, NetworkError } from '../api/client';
import type { AttemptCreated, AttemptStatus, AttemptSummary } from '../api/types';
import { processUpload, RecordingMissingError, type PendingUpload, type QueueDeps } from '../lib/uploadQueue';

function summary(status: AttemptStatus): AttemptSummary {
  return {
    id: 'a1',
    type: 'READING',
    status,
    readingTextId: 'rt-1-01',
    questionId: null,
    lessonId: null,
    sessionId: null,
    durationMs: 20000,
    cameraEnabled: false,
    failureReason: null,
    createdAt: '2026-12-15T10:00:00Z',
    completedAt: null,
    total: null,
  };
}

function created(status: AttemptStatus = 'CREATED'): AttemptCreated {
  return {
    attempt: summary(status),
    upload:
      status === 'CREATED'
        ? { url: 'https://s3.test/put', method: 'PUT', headers: { 'Content-Type': 'audio/mp4' }, expiresAt: 'x' }
        : null,
  };
}

const item: PendingUpload = {
  idempotencyKey: 'k1',
  type: 'READING',
  readingTextId: 'rt-1-01',
  durationMs: 20000,
  fileUri: 'file:///doc/recordings/k1.m4a',
  createdAt: '2026-12-15T10:00:00Z',
};

function deps(overrides: Partial<QueueDeps> = {}): jest.Mocked<QueueDeps> {
  return {
    createAttempt: jest.fn().mockResolvedValue(created()),
    uploadFile: jest.fn().mockResolvedValue(200),
    submitAttempt: jest.fn().mockResolvedValue(summary('UPLOADED')),
    deleteFile: jest.fn(),
    ...overrides,
  } as jest.Mocked<QueueDeps>;
}

describe('processUpload', () => {
  it('shouldSendCameraRatiosWithSubmitOnlyWhenCameraWasOn', async () => {
    const camera = { gazeRatio: 0.8, headStability: 0.9, framingRatio: 1, smileRatio: null };
    const on = deps();
    const off = deps();

    await processUpload({ ...item, cameraEnabled: true, camera }, on);
    await processUpload({ ...item, cameraEnabled: false, camera }, off);

    expect(on.submitAttempt).toHaveBeenCalledWith('a1', camera);
    expect(off.submitAttempt).toHaveBeenCalledWith('a1', undefined);
  });

  it('should create, upload, submit and delete the local file when online', async () => {
    const d = deps();

    const outcome = await processUpload(item, d);

    expect(outcome).toEqual({ kind: 'submitted', key: 'k1', attemptId: 'a1' });
    expect(d.uploadFile).toHaveBeenCalledWith(item.fileUri, created().upload);
    expect(d.submitAttempt).toHaveBeenCalledWith('a1', undefined);
    expect(d.deleteFile).toHaveBeenCalledWith(item.fileUri);
  });

  it('should keep the recording for later when the network is down', async () => {
    const d = deps({ createAttempt: jest.fn().mockRejectedValue(new NetworkError(new Error('offline'))) });

    const outcome = await processUpload(item, d);

    expect(outcome.kind).toBe('retryLater');
    expect(d.deleteFile).not.toHaveBeenCalled();
  });

  it('should skip the upload on retry when the file already reached storage', async () => {
    const d = deps();

    await processUpload({ ...item, attemptId: 'a1', uploaded: true }, d);

    expect(d.createAttempt).not.toHaveBeenCalled();
    expect(d.uploadFile).not.toHaveBeenCalled();
    expect(d.submitAttempt).toHaveBeenCalledWith('a1', undefined);
  });

  it('should remember a finished upload when submit fails offline', async () => {
    const d = deps({ submitAttempt: jest.fn().mockRejectedValue(new NetworkError(new Error('offline'))) });

    const outcome = await processUpload(item, d);

    expect(outcome).toMatchObject({ kind: 'retryLater', item: { attemptId: 'a1', uploaded: true } });
  });

  it('should treat an already submitted attempt as done', async () => {
    const d = deps({ createAttempt: jest.fn().mockResolvedValue(created('PROCESSING')) });

    const outcome = await processUpload(item, d);

    expect(outcome.kind).toBe('submitted');
    expect(d.uploadFile).not.toHaveBeenCalled();
    expect(d.submitAttempt).not.toHaveBeenCalled();
  });

  it('should keep the item blocked when the daily limit is reached', async () => {
    const d = deps({
      submitAttempt: jest.fn().mockRejectedValue(new ApiError(429, { code: 'DAILY_LIMIT' })),
    });

    const outcome = await processUpload(item, d);

    expect(outcome).toMatchObject({ kind: 'blocked', code: 'DAILY_LIMIT', item: { blockedBy: 'DAILY_LIMIT' } });
    expect(d.deleteFile).not.toHaveBeenCalled();
  });

  it('should upload again when the server did not find the audio', async () => {
    const d = deps({
      submitAttempt: jest.fn().mockRejectedValue(new ApiError(409, { code: 'AUDIO_NOT_UPLOADED' })),
    });

    const outcome = await processUpload(item, d);

    expect(outcome).toMatchObject({ kind: 'retryLater', item: { uploaded: false } });
  });

  it('should drop a request the server rejects as invalid', async () => {
    const d = deps({
      createAttempt: jest.fn().mockRejectedValue(new ApiError(400, { code: 'INVALID_DURATION' })),
    });

    const outcome = await processUpload(item, d);

    expect(outcome).toEqual({ kind: 'dropped', key: 'k1', code: 'INVALID_DURATION' });
    expect(d.deleteFile).toHaveBeenCalled();
  });

  it('should retry later when storage answers with an error status', async () => {
    const d = deps({ uploadFile: jest.fn().mockResolvedValue(503) });

    const outcome = await processUpload(item, d);

    expect(outcome.kind).toBe('retryLater');
    expect(d.submitAttempt).not.toHaveBeenCalled();
  });

  it('shouldDropTheItemWhenItsAudioIsGone', async () => {
    const d = deps({ uploadFile: jest.fn().mockRejectedValue(new RecordingMissingError()) });

    const outcome = await processUpload(item, d);

    expect(outcome).toEqual({ kind: 'dropped', key: 'k1', code: 'RECORDING_MISSING' });
    expect(d.submitAttempt).not.toHaveBeenCalled();
  });
});
