import { Directory, File, Paths } from 'expo-file-system';
import type { Upload } from '../api/types';
import { RecordingMissingError } from './uploadQueue';

/** Where unsent recordings and their queue live on the phone. The browser version is recordings.web.ts. */
const recordingsDir = () => new Directory(Paths.document, 'recordings');
const queueFile = () => new File(Paths.document, 'upload-queue.json');

/** Moves a take into the app's documents, so the OS cannot clear it before upload; returns its new address. */
export async function keepRecording(uri: string): Promise<string> {
  const dir = recordingsDir();
  if (!dir.exists) dir.create({ intermediates: true, idempotent: true });
  const file = new File(uri);
  await file.move(dir);
  return file.uri;
}

export function discardRecording(uri: string): void {
  const file = new File(uri);
  if (file.exists) file.delete();
}

/** Sends the file to the presigned address; resolves to the HTTP status. */
export async function uploadRecording(uri: string, upload: Upload): Promise<number> {
  const file = new File(uri);
  if (!file.exists) throw new RecordingMissingError();
  const result = await file.upload(upload.url, { httpMethod: 'PUT', headers: upload.headers });
  return result.status;
}

export function readQueue(): string | null {
  const file = queueFile();
  return file.exists ? file.textSync() : null;
}

export function writeQueue(json: string): void {
  const file = queueFile();
  if (!file.exists) file.create();
  file.write(json);
}

/** Removes every unsent recording and the queue. */
export async function clearRecordings(): Promise<void> {
  const dir = recordingsDir();
  if (dir.exists) dir.delete();
  const file = queueFile();
  if (file.exists) file.delete();
}
