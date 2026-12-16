package com.prova.tools.calibration;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.support.CopyingAudioConverter;
import com.prova.support.TestAudio;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** End to end with the mock providers and a pass-through converter (no ffmpeg in the test image). */
class CalibrationCliTest {

    @TempDir
    Path dir;

    @Test
    void shouldScoreRecordingsAndPrintPerCriterionAgreement() throws Exception {
        for (String name : List.of("r1.wav", "r2.wav", "r3.wav")) {
            Files.write(dir.resolve(name), TestAudio.builder().silence(300).speechLike(25_000).silence(300).wav());
        }
        Files.write(dir.resolve("short.wav"), TestAudio.builder().speechLike(500).wav());
        Path csv = dir.resolve("scores.csv");
        Files.write(csv, List.of(
                "file,mode,reference,rater,total,clarity",
                "r1.wav,READING,rt-1-01,ayse,80,70",
                "r1.wav,READING,rt-1-01,mehmet,84,74",
                "r2.wav,READING,rt-1-02,ayse,60,55",
                "r3.wav,INTERVIEW,q-hr-01,ayse,75,",
                "short.wav,READING,rt-1-01,ayse,50,50",
                "missing.wav,READING,rt-1-01,ayse,50,50",
                "../escape.wav,READING,rt-1-01,ayse,50,50"), StandardCharsets.UTF_8);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();

        int code = CalibrationCli.run(dir, csv, Map.of(), new CopyingAudioConverter(),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));

        String report = out.toString(StandardCharsets.UTF_8);
        String warnings = err.toString(StandardCharsets.UTF_8);
        assertThat(code).isZero();
        assertThat(report).contains("Recordings: 6, scored by the app: 3");
        assertThat(report).containsPattern("(?m)^TOTAL\\s+3\\s");
        assertThat(report).containsPattern("(?m)^CLARITY\\s+2\\s");
        assertThat(report).contains("short.wav: not scored (");
        assertThat(warnings).contains("mock").contains("skip missing.wav").contains("skip ../escape.wav");
    }
}
