import NetInfo from '@react-native-community/netinfo';
import { Directory, File, Paths } from 'expo-file-system';
import { create } from 'zustand';
import { createAttempt, submitAttempt } from '../api/attempts';
import { processUpload, type Outcome, type PendingUpload, type QueueDeps } from '../lib/uploadQueue';

const queueFile = () => new File(Paths.document, 'upload-queue.json');
export const recordingsDir = () => new Directory(Paths.document, 'recordings');

const deps: QueueDeps = {
  createAttempt: (item) =>
    createAttempt({
      type: item.type,
      readingTextId: item.readingTextId,
      questionId: item.questionId,
      lessonId: item.lessonId,
      sessionId: item.sessionId,
      idempotencyKey: item.idempotencyKey,
      durationMs: item.durationMs,
      cameraEnabled: item.cameraEnabled ?? false,
    }),
  uploadFile: async (fileUri, upload) => {
    const result = await new File(fileUri).upload(upload.url, { httpMethod: 'PUT', headers: upload.headers });
    return result.status;
  },
  submitAttempt,
  deleteFile: (fileUri) => {
    const file = new File(fileUri);
    if (file.exists) file.delete();
  },
};

type UploadsState = {
  items: PendingUpload[];
  loaded: boolean;
  flushing: boolean;
  load: () => void;
  /** Persists the recording first, then tries to send it right away. */
  enqueue: (item: PendingUpload) => Promise<Outcome | undefined>;
  /** Sends queued items in order; blocked ones (e.g. daily limit) only when asked explicitly. */
  flush: (includeBlocked?: boolean) => Promise<Outcome[]>;
  /** Forgets every unsent recording on this phone (account deletion). Waits for a running send first. */
  clearAll: () => Promise<void>;
};

function persist(items: PendingUpload[]): void {
  const file = queueFile();
  if (!file.exists) file.create();
  file.write(JSON.stringify(items));
}

let running: Promise<Outcome[]> | null = null;

async function drain(includeBlocked: boolean): Promise<Outcome[]> {
  const outcomes: Outcome[] = [];
  const seen = new Set<string>();
  for (;;) {
    const item = useUploads
      .getState()
      .items.find((i) => !seen.has(i.idempotencyKey) && (includeBlocked || !i.blockedBy));
    if (!item) break;
    seen.add(item.idempotencyKey);
    const outcome = await processUpload(item, deps);
    outcomes.push(outcome);
    const rest = useUploads.getState().items.filter((i) => i.idempotencyKey !== item.idempotencyKey);
    const next = 'item' in outcome ? [...rest, outcome.item] : rest;
    persist(next);
    useUploads.setState({ items: next });
    if (outcome.kind === 'retryLater') break; // offline: the rest would fail the same way
  }
  return outcomes;
}

export const useUploads = create<UploadsState>((set, get) => ({
  items: [],
  loaded: false,
  flushing: false,

  load: () => {
    if (get().loaded) return;
    const file = queueFile();
    let items: PendingUpload[] = [];
    if (file.exists) {
      try {
        items = JSON.parse(file.textSync()) as PendingUpload[];
      } catch {
        items = [];
      }
    }
    set({ items, loaded: true });
  },

  enqueue: async (item) => {
    get().load();
    const items = [...get().items.filter((i) => i.idempotencyKey !== item.idempotencyKey), item];
    persist(items);
    set({ items });
    const outcomes = await get().flush();
    // Undefined when an older item could not be sent either: this one stays queued.
    return outcomes.find((o) => o.key === item.idempotencyKey);
  },

  flush: async (includeBlocked = false) => {
    // Serialise runs; a run started while another is going waits and then looks at the queue again.
    const previous: Promise<unknown> = (running ?? Promise.resolve([])).catch(() => []);
    const run = previous.then(() => drain(includeBlocked));
    running = run;
    set({ flushing: true });
    try {
      return await run;
    } finally {
      if (running === run) {
        running = null;
        set({ flushing: false });
      }
    }
  },

  clearAll: async () => {
    await (running ?? Promise.resolve([])).catch(() => []);
    const dir = recordingsDir();
    if (dir.exists) dir.delete();
    const file = queueFile();
    if (file.exists) file.delete();
    set({ items: [], loaded: true });
  },
}));

/** Sends waiting recordings whenever the phone comes back online. Returns the unsubscribe function. */
export function startUploadSync(): () => void {
  useUploads.getState().load();
  return NetInfo.addEventListener((state) => {
    if (state.isConnected && useUploads.getState().items.some((i) => !i.blockedBy)) {
      void useUploads.getState().flush();
    }
  });
}
