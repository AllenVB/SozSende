package com.prova.support;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/** Builds 16 kHz mono 16-bit WAV files from tone and silence segments. */
public final class TestAudio {

    public static final int SAMPLE_RATE = 16_000;

    private final ByteArrayOutputStream pcm = new ByteArrayOutputStream();
    private final Random random = new Random(42);

    public static TestAudio builder() {
        return new TestAudio();
    }

    /** Voiced-like segment: a 180 Hz tone with harmonics, so the zero-crossing rate stays low. */
    public TestAudio tone(long ms) {
        return tone(ms, 0.3);
    }

    public TestAudio tone(long ms, double amplitude) {
        int samples = (int) (ms * SAMPLE_RATE / 1000);
        for (int i = 0; i < samples; i++) {
            double t = (double) i / SAMPLE_RATE;
            double v = amplitude * (0.7 * Math.sin(2 * Math.PI * 180 * t) + 0.3 * Math.sin(2 * Math.PI * 360 * t));
            write(v);
        }
        return this;
    }

    /** Near silence with a faint noise floor (about -70 dBFS). */
    public TestAudio silence(long ms) {
        int samples = (int) (ms * SAMPLE_RATE / 1000);
        for (int i = 0; i < samples; i++) {
            write(random.nextGaussian() * 0.0003);
        }
        return this;
    }

    /** Hiss-like white noise; its high zero-crossing rate keeps it out of the voiced frames. */
    public TestAudio noise(long ms, double amplitude) {
        int samples = (int) (ms * SAMPLE_RATE / 1000);
        for (int i = 0; i < samples; i++) {
            write(random.nextGaussian() * amplitude);
        }
        return this;
    }

    /** Speech every {@code wordMs}, separated by short gaps, for {@code totalMs}. */
    public TestAudio speechLike(long totalMs) {
        long done = 0;
        while (done < totalMs) {
            long chunk = Math.min(900, totalMs - done);
            tone(chunk);
            done += chunk;
            if (done < totalMs) {
                long gap = Math.min(120, totalMs - done);
                silence(gap);
                done += gap;
            }
        }
        return this;
    }

    public com.prova.audio.PcmAudio pcm() {
        byte[] data = pcm.toByteArray();
        float[] samples = new float[data.length / 2];
        for (int i = 0; i < samples.length; i++) {
            short v = (short) ((data[2 * i] & 0xff) | (data[2 * i + 1] << 8));
            samples[i] = v / 32768f;
        }
        return new com.prova.audio.PcmAudio(samples, SAMPLE_RATE);
    }

    public byte[] wav() {
        byte[] data = pcm.toByteArray();
        ByteBuffer b = ByteBuffer.allocate(44 + data.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + data.length).put("WAVE".getBytes());
        b.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(SAMPLE_RATE)
                .putInt(SAMPLE_RATE * 2).putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes()).putInt(data.length).put(data);
        return b.array();
    }

    private void write(double v) {
        short s = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(v * Short.MAX_VALUE)));
        pcm.write(s & 0xff);
        pcm.write((s >> 8) & 0xff);
    }
}
