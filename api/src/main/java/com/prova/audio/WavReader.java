package com.prova.audio;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Reads 16-bit PCM WAV (any channel count) into mono floats. */
public final class WavReader {

    /** 16 kHz mono for the longest recording is under 5 MB; anything near this is not a recording. */
    static final long MAX_BYTES = 32L * 1024 * 1024;

    private WavReader() {
    }

    public static PcmAudio read(Path wav) throws IOException {
        if (Files.size(wav) > MAX_BYTES) {
            throw new UnreadableAudioException("Audio is too long");
        }
        try (InputStream raw = new BufferedInputStream(Files.newInputStream(wav));
                AudioInputStream in = AudioSystem.getAudioInputStream(raw)) {
            AudioFormat format = in.getFormat();
            if (format.getEncoding() != AudioFormat.Encoding.PCM_SIGNED || format.getSampleSizeInBits() != 16) {
                throw new UnreadableAudioException("Expected 16-bit signed PCM, got " + format);
            }
            byte[] bytes = in.readAllBytes();
            int channels = format.getChannels();
            boolean bigEndian = format.isBigEndian();
            int frames = bytes.length / (2 * channels);
            float[] mono = new float[frames];
            for (int f = 0; f < frames; f++) {
                float sum = 0;
                for (int c = 0; c < channels; c++) {
                    int idx = (f * channels + c) * 2;
                    int lo = bytes[bigEndian ? idx + 1 : idx] & 0xff;
                    int hi = bytes[bigEndian ? idx : idx + 1];
                    sum += (short) ((hi << 8) | lo) / 32768f;
                }
                mono[f] = sum / channels;
            }
            return new PcmAudio(mono, (int) format.getSampleRate());
        } catch (UnsupportedAudioFileException e) {
            throw new UnreadableAudioException("Unsupported audio file");
        }
    }
}
