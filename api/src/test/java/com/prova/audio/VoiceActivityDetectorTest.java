package com.prova.audio;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.scoring.Interval;
import com.prova.support.TestAudio;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VoiceActivityDetectorTest {

    @Test
    void shouldFindNoSpeechWhenRecordingIsSilent() {
        AudioFeatures f = VoiceActivityDetector.analyze(TestAudio.builder().silence(3_000).pcm());

        assertThat(f.voiced()).isEmpty();
        assertThat(f.voicedMs()).isZero();
        assertThat(f.snrDb()).isNull();
        assertThat(f.durationMs()).isEqualTo(3_000);
    }

    @Test
    void shouldLocateToneBetweenSilences() {
        AudioFeatures f = VoiceActivityDetector.analyze(
                TestAudio.builder().silence(1_000).tone(2_000).silence(1_000).pcm());

        assertThat(f.voiced()).hasSize(1);
        Interval v = f.voiced().getFirst();
        assertThat(v.startMs()).isBetween(960L, 1_040L);
        assertThat(v.endMs()).isBetween(2_960L, 3_040L);
        assertThat(f.longestVoicedMs()).isBetween(1_920L, 2_080L);
        assertThat(f.snrDb()).isGreaterThan(30.0);
    }

    @Test
    void shouldKeepPausesLongerThanMergeGapAsSeparateSegments() {
        AudioFeatures f = VoiceActivityDetector.analyze(
                TestAudio.builder().tone(1_000).silence(600).tone(1_000).pcm());

        assertThat(f.voiced()).hasSize(2);
    }

    @Test
    void shouldBridgeVeryShortDipsInsideSpeech() {
        AudioFeatures f = VoiceActivityDetector.analyze(
                TestAudio.builder().tone(1_000).silence(40).tone(1_000).pcm());

        assertThat(f.voiced()).hasSize(1);
    }

    @Test
    void shouldReadSixteenBitMonoWav(@TempDir Path dir) throws IOException {
        Path wav = dir.resolve("a.wav");
        Files.write(wav, TestAudio.builder().tone(500).wav());

        PcmAudio audio = WavReader.read(wav);

        assertThat(audio.sampleRate()).isEqualTo(16_000);
        assertThat(audio.durationMs()).isEqualTo(500);
    }

    @Test
    void shouldDetectSpeechWhenRecordingHasNoPauses() {
        AudioFeatures f = VoiceActivityDetector.analyze(TestAudio.builder().tone(3_000).pcm());

        assertThat(f.voicedMs()).isGreaterThanOrEqualTo(2_900);
        assertThat(f.snrDb()).as("no pause to measure noise from").isNull();
    }

    @Test
    void shouldReportLowSnrWhenBackgroundIsLoud() {
        AudioFeatures f = VoiceActivityDetector.analyze(TestAudio.builder()
                .noise(1_000, 0.1).tone(2_000, 0.15).noise(1_000, 0.1).pcm());

        assertThat(f.snrDb()).isNotNull().isLessThan(6.0);
    }
}
