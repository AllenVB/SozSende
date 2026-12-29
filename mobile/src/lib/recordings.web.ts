import type { Upload } from '../api/types';
import { RecordingMissingError } from './uploadQueue';

/**
 * Browser version of recordings.ts: the audio waits in IndexedDB (a blob: address dies with the page) and the
 * queue in localStorage, so an unsent answer survives a reload just as it does on the phone.
 */
const DB_NAME = 'prova';
const STORE = 'recordings';
const QUEUE_KEY = 'prova.uploadQueue';
const PREFIX = 'idb:';

function settled<T>(request: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error ?? new Error('indexeddb'));
  });
}

async function withStore<T>(mode: IDBTransactionMode, work: (store: IDBObjectStore) => IDBRequest<T>): Promise<T> {
  const open = indexedDB.open(DB_NAME, 1);
  open.onupgradeneeded = () => open.result.createObjectStore(STORE);
  const db = await settled(open);
  try {
    const tx = db.transaction(STORE, mode);
    const committed = new Promise<void>((resolve, reject) => {
      tx.oncomplete = () => resolve();
      tx.onabort = () => reject(tx.error ?? new Error('indexeddb'));
    });
    const [result] = await Promise.all([settled(work(tx.objectStore(STORE))), committed]);
    return result;
  } finally {
    db.close();
  }
}

export async function keepRecording(uri: string): Promise<string> {
  const blob = await (await fetch(uri)).blob();
  URL.revokeObjectURL(uri);
  const key = crypto.randomUUID();
  await withStore('readwrite', (s) => s.put(blob, key));
  return PREFIX + key;
}

export function discardRecording(uri: string): void {
  if (!uri.startsWith(PREFIX)) {
    URL.revokeObjectURL(uri);
    return;
  }
  // A leftover blob is only wasted space; it goes with clearRecordings.
  withStore('readwrite', (s) => s.delete(uri.slice(PREFIX.length))).catch(() => undefined);
}

export async function uploadRecording(uri: string, upload: Upload): Promise<number> {
  const blob = await withStore('readonly', (s) => s.get(uri.slice(PREFIX.length)) as IDBRequest<Blob | undefined>);
  if (!blob) throw new RecordingMissingError();
  const response = await fetch(upload.url, { method: 'PUT', headers: upload.headers, body: blob });
  return response.status;
}

export function readQueue(): string | null {
  return localStorage.getItem(QUEUE_KEY);
}

export function writeQueue(json: string): void {
  localStorage.setItem(QUEUE_KEY, json);
}

export async function clearRecordings(): Promise<void> {
  localStorage.removeItem(QUEUE_KEY);
  await withStore('readwrite', (s) => s.clear());
}
