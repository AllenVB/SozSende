package com.prova.audio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.prova.support.TestAudio;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WavReaderTest {

    @TempDir
    Path dir;

    @Test
    void shouldReadOrdinaryRecording() throws IOException {
        Path wav = dir.resolve("a.wav");
        Files.write(wav, TestAudio.builder().silence(300).speechLike(1_000).wav());

        PcmAudio audio = WavReader.read(wav);

        assertThat(audio.samples().length).isGreaterThan(0);
    }

    @Test
    void shouldRefuseFilesFarLongerThanAnyAllowedRecordingBeforeReadingThem() throws IOException {
        Path huge = dir.resolve("huge.wav");
        try (RandomAccessFile f = new RandomAccessFile(huge.toFile(), "rw")) {
            f.setLength(WavReader.MAX_BYTES + 1);
        }

        assertThatThrownBy(() -> WavReader.read(huge)).isInstanceOf(UnreadableAudioException.class)
                .hasMessageContaining("too long");
    }
}
