import NetInfo from '@react-native-community/netinfo';
import { create } from 'zustand';
import { createAttempt, submitAttempt } from '../api/attempts';
import { clearRecordings, discardRecording, readQueue, uploadRecording, writeQueue } from '../lib/recordings';
import { processUpload, type Outcome, type PendingUpload, type QueueDeps } from '../lib/uploadQueue';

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
  uploadFile: uploadRecording,
  submitAttempt,
  deleteFile: discardRecording,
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

/** The stored queue is the truth: in the browser another tab may have added to it. */
function stored(): PendingUpload[] {
  try {
    return JSON.parse(readQueue() ?? '[]') as PendingUpload[];
  } catch {
    return [];
  }
}

function save(items: PendingUpload[]): void {
  writeQueue(JSON.stringify(items));
  useUploads.setState({ items });
}

let running: Promise<Outcome[]> | null = null;

async function drain(includeBlocked: boolean): Promise<Outcome[]> {
  const outcomes: Outcome[] = [];
  const seen = new Set<string>();
  for (;;) {
    const item = stored().find((i) => !seen.has(i.idempotencyKey) && (includeBlocked || !i.blockedBy));
    if (!item) break;
    seen.add(item.idempotencyKey);
    const outcome = await processUpload(item, deps);
    outcomes.push(outcome);
    const rest = stored().filter((i) => i.idempotencyKey !== item.idempotencyKey);
    save('item' in outcome ? [...rest, outcome.item] : rest);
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
    set({ items: stored(), loaded: true });
  },

  enqueue: async (item) => {
    get().load();
    save([...stored().filter((i) => i.idempotencyKey !== item.idempotencyKey), item]);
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
    await clearRecordings();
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
