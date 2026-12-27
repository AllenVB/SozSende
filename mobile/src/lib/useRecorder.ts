import {
  AudioModule,
  RecordingPresets,
  setAudioModeAsync,
  useAudioRecorder,
  useAudioRecorderState,
  type RecordingOptions,
} from 'expo-audio';
import { File } from 'expo-file-system';
import { useCallback, useEffect, useRef, useState } from 'react';
import { createEndOfSpeechDetector } from './endOfSpeech';
import { recordingsDir } from '../state/uploads';

/** AAC in .m4a, mono: speech needs one channel and it halves the upload (SPEC 2). */
export const SPEECH_PRESET: RecordingOptions = {
  ...RecordingPresets.HIGH_QUALITY,
  numberOfChannels: 1,
  bitRate: 64_000,
  directory: 'document',
  isMeteringEnabled: true,
};

export const MIN_RECORDING_MS = 5_000;

export type Finished = { fileUri: string; durationMs: number };

export type RecorderError = 'permission' | 'start' | 'tooShort';

/**
 * Records one take. Stops by itself at {@code maxMs}; a take shorter than 5 s is discarded.
 * With {@code endOnSilence} it also stops once the speaker has clearly finished.
 * The file is moved into the app's documents so the OS cannot clear it before upload.
 */
export function useRecorder(maxMs: number, onFinished: (take: Finished) => void, endOnSilence = false) {
  const recorder = useAudioRecorder(SPEECH_PRESET);
  const state = useAudioRecorderState(recorder, 250);
  const [error, setError] = useState<RecorderError | null>(null);
  const [autoStopped, setAutoStopped] = useState(false);
  const stopping = useRef(false);
  const detector = useRef(createEndOfSpeechDetector(MIN_RECORDING_MS));

  const start = useCallback(async () => {
    setError(null);
    setAutoStopped(false);
    const permission = await AudioModule.requestRecordingPermissionsAsync();
    if (!permission.granted) {
      setError('permission');
      return;
    }
    try {
      await setAudioModeAsync({ allowsRecording: true, playsInSilentMode: true });
      await recorder.prepareToRecordAsync();
      detector.current = createEndOfSpeechDetector(MIN_RECORDING_MS);
      recorder.record();
    } catch {
      setError('start');
    }
  }, [recorder]);

  const stop = useCallback(async (auto = false) => {
    if (stopping.current) return;
    stopping.current = true;
    try {
      const durationMs = recorder.getStatus().durationMillis;
      await recorder.stop();
      setAutoStopped(auto);
      await setAudioModeAsync({ allowsRecording: false, playsInSilentMode: true });
      const uri = recorder.uri;
      if (!uri) {
        setError('start');
        return;
      }
      const file = new File(uri);
      if (durationMs < MIN_RECORDING_MS) {
        if (file.exists) file.delete();
        setError('tooShort');
        return;
      }
      const dir = recordingsDir();
      if (!dir.exists) dir.create({ intermediates: true, idempotent: true });
      await file.move(dir);
      onFinished({ fileUri: file.uri, durationMs: Math.min(Math.round(durationMs), maxMs) });
    } finally {
      stopping.current = false;
    }
  }, [recorder, onFinished, maxMs]);

  useEffect(() => {
    if (state.isRecording && state.durationMillis >= maxMs) {
      void stop(true);
    }
  }, [state.isRecording, state.durationMillis, maxMs, stop]);

  useEffect(() => {
    if (!endOnSilence || !state.isRecording || state.metering === undefined) return;
    if (detector.current.push(state.metering, state.durationMillis)) void stop(false);
  }, [endOnSilence, state.isRecording, state.metering, state.durationMillis, stop]);

  return {
    isRecording: state.isRecording,
    durationMs: state.durationMillis,
    error,
    autoStopped,
    start,
    stop: () => stop(false),
  };
}
