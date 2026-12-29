import { discardRecording, keepRecording, readQueue, uploadRecording, writeQueue } from '../lib/recordings.web';
import { exclusively, getItem, onChangedElsewhere, setItem } from '../lib/tokenStore.web';
import type { Upload } from '../api/types';
import { RecordingMissingError } from '../lib/uploadQueue';

const upload: Upload = { url: 'https://s3.test/put', method: 'PUT', headers: { 'Content-Type': 'audio/mp4' }, expiresAt: 'x' };

/** Just enough of IndexedDB for one object store. */
function fakeIndexedDb(blobs: Map<string, unknown>) {
  const answer = (result: unknown) => {
    const request: { result: unknown; onsuccess?: () => void; onupgradeneeded?: () => void } = { result };
    queueMicrotask(() => request.onsuccess?.());
    return request;
  };
  const store = {
    put: (value: unknown, key: string) => answer(void blobs.set(key, value)),
    get: (key: string) => answer(blobs.get(key)),
    delete: (key: string) => answer(void blobs.delete(key)),
  };
  const db = {
    close: () => undefined,
    transaction: () => {
      const tx: { objectStore: () => typeof store; oncomplete?: () => void } = { objectStore: () => store };
      setTimeout(() => tx.oncomplete?.(), 0);
      return tx;
    },
  };
  return { open: () => answer(db) };
}

describe('browser storage', () => {
  const blobs = new Map<string, unknown>();
  const values = new Map<string, string>();
  const globals = globalThis as unknown as Record<string, unknown>;
  const before = { ...globals };

  beforeEach(() => {
    blobs.clear();
    values.clear();
    globals.indexedDB = fakeIndexedDb(blobs);
    globals.localStorage = {
      getItem: (k: string) => values.get(k) ?? null,
      setItem: (k: string, v: string) => void values.set(k, v),
    };
    Object.defineProperty(globalThis, 'crypto', { value: { randomUUID: () => 'take-1' }, configurable: true });
    URL.revokeObjectURL = jest.fn();
  });

  afterAll(() => {
    globals.indexedDB = before.indexedDB;
    globals.localStorage = before.localStorage;
  });

  it('shouldKeepATakeAndSendTheSameAudio', async () => {
    const audio = { size: 3 };
    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({ blob: () => Promise.resolve(audio) })
      .mockResolvedValueOnce({ status: 200 });
    globals.fetch = fetchMock;

    const uri = await keepRecording('blob:http://localhost/1');

    expect(uri).toBe('idb:take-1');
    expect(await uploadRecording(uri, upload)).toBe(200);
    expect(fetchMock).toHaveBeenLastCalledWith(upload.url, { method: 'PUT', headers: upload.headers, body: audio });
  });

  it('shouldReportAMissingTakeInsteadOfRetryingForEver', async () => {
    await expect(uploadRecording('idb:gone', upload)).rejects.toBeInstanceOf(RecordingMissingError);
  });

  it('shouldDeleteADiscardedTake', async () => {
    blobs.set('take-1', {});

    discardRecording('idb:take-1');
    await new Promise((resolve) => setTimeout(resolve, 5));

    expect(blobs.size).toBe(0);
  });

  it('shouldKeepTheQueueAndTheTokenAcrossVisits', async () => {
    writeQueue('[1]');
    await setItem('k', 'v');

    expect(readQueue()).toBe('[1]');
    expect(await getItem('k')).toBe('v');
  });

  it('shouldRefreshInsideTheSharedLock', async () => {
    const request = jest.fn((_name: string, work: () => Promise<string>) => work());
    Object.defineProperty(globalThis, 'navigator', { value: { locks: { request } }, configurable: true });

    expect(await exclusively(() => Promise.resolve('done'))).toBe('done');
    expect(request).toHaveBeenCalledWith('prova.session', expect.any(Function));
  });

  it('shouldTellWhenAnotherTabChangesTheUser', () => {
    let fire: (e: { key: string; newValue: string }) => void = () => undefined;
    globals.window = { addEventListener: (_type: string, listener: typeof fire) => void (fire = listener) };
    const changed = jest.fn();

    onChangedElsewhere('user', changed);
    fire({ key: 'other', newValue: 'x' });
    fire({ key: 'user', newValue: 'u2' });

    expect(changed.mock.calls).toEqual([['u2']]);
  });
});
