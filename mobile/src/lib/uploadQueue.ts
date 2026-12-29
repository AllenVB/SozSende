import { ApiError, NetworkError } from '../api/client';
import type { AttemptCreated, AttemptSummary, AttemptType, Upload } from '../api/types';
import type { CameraSummary } from './camera';

/**
 * A recording waiting to reach the server. It stays on the phone until the server has accepted it,
 * so nothing is lost when the connection drops (SPEC 3.2).
 */
export type PendingUpload = {
  idempotencyKey: string;
  type: AttemptType;
  readingTextId?: string;
  questionId?: string;
  lessonId?: string;
  /** Groups the answers of one interview prova. */
  sessionId?: string;
  durationMs: number;
  /** The user turned the camera on; {@code camera} is absent when it could not measure. */
  cameraEnabled?: boolean;
  /** Numbers only: no image is ever stored or sent. */
  camera?: CameraSummary;
  fileUri: string;
  createdAt: string;
  attemptId?: string;
  uploaded?: boolean;
  /** Problem code the user has to act on (e.g. DAILY_LIMIT); retried only on demand. */
  blockedBy?: string;
};

/** The audio is gone (cleared browser data, deleted file); sending it can never succeed. */
export class RecordingMissingError extends Error {
  constructor() {
    super('recording missing');
    this.name = 'RecordingMissingError';
  }
}

export type QueueDeps = {
  createAttempt: (item: PendingUpload) => Promise<AttemptCreated>;
  uploadFile: (fileUri: string, upload: Upload) => Promise<number>;
  submitAttempt: (attemptId: string, camera: CameraSummary | undefined) => Promise<AttemptSummary>;
  deleteFile: (fileUri: string) => void;
};

/** {@code key} is the item's idempotency key. */
export type Outcome =
  | { kind: 'submitted'; key: string; attemptId: string }
  | { kind: 'retryLater'; key: string; item: PendingUpload }
  | { kind: 'blocked'; key: string; item: PendingUpload; code: string }
  | { kind: 'dropped'; key: string; code: string };

/** Problems the user must resolve first; the item is kept and retried when they ask. */
const BLOCKING = new Set(['DAILY_LIMIT', 'FREE_LIMIT', 'ACCOUNT_REQUIRED', 'CONSENT_REQUIRED']);

/** Create (idempotent) → PUT the file to the presigned URL → submit. Each step is safe to repeat. */
export async function processUpload(input: PendingUpload, deps: QueueDeps): Promise<Outcome> {
  let item: PendingUpload = { ...input, blockedBy: undefined };
  try {
    let upload: Upload | null = null;
    if (!item.attemptId || !item.uploaded) {
      const created = await deps.createAttempt(item);
      item = { ...item, attemptId: created.attempt.id };
      if (created.attempt.status !== 'CREATED') {
        // Submitted on an earlier run whose response got lost.
        deps.deleteFile(item.fileUri);
        return { kind: 'submitted', key: item.idempotencyKey, attemptId: created.attempt.id };
      }
      upload = created.upload;
    }
    if (!item.uploaded && upload) {
      const status = await deps.uploadFile(item.fileUri, upload);
      if (status < 200 || status >= 300) {
        return { kind: 'retryLater', key: item.idempotencyKey, item };
      }
      item = { ...item, uploaded: true };
    }
    await deps.submitAttempt(item.attemptId as string, item.cameraEnabled ? item.camera : undefined);
    deps.deleteFile(item.fileUri);
    return { kind: 'submitted', key: item.idempotencyKey, attemptId: item.attemptId as string };
  } catch (e) {
    if (e instanceof RecordingMissingError) {
      return { kind: 'dropped', key: item.idempotencyKey, code: 'RECORDING_MISSING' };
    }
    if (e instanceof NetworkError) {
      return { kind: 'retryLater', key: item.idempotencyKey, item };
    }
    if (e instanceof ApiError) {
      const code = e.problem?.code ?? `HTTP_${e.status}`;
      if (code === 'AUDIO_NOT_UPLOADED') {
        return { kind: 'retryLater', key: item.idempotencyKey, item: { ...item, uploaded: false } };
      }
      if (BLOCKING.has(code)) {
        return { kind: 'blocked', key: item.idempotencyKey, item: { ...item, blockedBy: code }, code };
      }
      if (e.status >= 500 || e.status === 429 || e.status === 401) {
        return { kind: 'retryLater', key: item.idempotencyKey, item };
      }
      deps.deleteFile(item.fileUri);
      return { kind: 'dropped', key: item.idempotencyKey, code };
    }
    return { kind: 'retryLater', key: item.idempotencyKey, item };
  }
}
