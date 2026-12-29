import * as Speech from 'expo-speech';

const LANGUAGE = 'tr-TR';

const VOICES_TIMEOUT_MS = 1_000;

let voice: Promise<string | undefined> | null = null;
let generation = 0;
/** Ends the current reading's promise without waiting for the OS to report the stop. */
let finish: (() => void) | null = null;

/** The best Turkish voice installed on the phone; undefined leaves the choice to the system. */
function turkishVoice(): Promise<string | undefined> {
  // A browser without any installed voice never answers, and the interview would wait for ever.
  const none = new Promise<Speech.Voice[]>((resolve) => setTimeout(() => resolve([]), VOICES_TIMEOUT_MS));
  voice ??= Promise.race([Speech.getAvailableVoicesAsync(), none])
    .then((all) => {
      const turkish = all.filter((v) => v.language.replace('_', '-') === LANGUAGE);
      return turkish.find((v) => v.quality === Speech.VoiceQuality.Enhanced)?.identifier;
    })
    .catch(() => undefined);
  return voice;
}

/** Longer than any normal reading, so a lost callback cannot freeze the interview. */
const maxSpeechMs = (text: string) => 5_000 + text.length * 150;

/** Reads the text aloud; resolves when it ends, is stopped or fails. */
export async function speak(text: string): Promise<void> {
  stopSpeaking();
  const mine = generation;
  const identifier = await turkishVoice();
  if (mine !== generation) return;
  await new Promise<void>((resolve) => {
    const end = () => {
      clearTimeout(timer);
      if (finish === end) finish = null;
      resolve();
    };
    const timer = setTimeout(end, maxSpeechMs(text));
    finish = end;
    Speech.speak(text, { language: LANGUAGE, voice: identifier, onDone: end, onStopped: end, onError: end });
  });
}

export function stopSpeaking(): void {
  generation++;
  finish?.();
  void Speech.stop();
}
