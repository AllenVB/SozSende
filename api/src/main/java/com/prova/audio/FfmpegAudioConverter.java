package com.prova.audio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class FfmpegAudioConverter implements AudioConverter {

    private static final long TIMEOUT_SECONDS = 60;

    @Override
    public Path toWav16kMono(Path input, Path outputDir) throws IOException {
        if (Files.size(input) == 0) {
            throw new UnreadableAudioException("empty upload");
        }
        Path output = outputDir.resolve("audio-16k.wav");
        List<String> command = List.of("ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "error", "-y",
                "-i", input.toString(), "-ac", "1", "-ar", "16000", "-sample_fmt", "s16", "-f", "wav",
                output.toString());
        Process process = new ProcessBuilder(command).redirectErrorStream(true)
                .redirectOutput(outputDir.resolve("ffmpeg.log").toFile()).start();
        try {
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IOException("ffmpeg timed out");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new IOException("ffmpeg interrupted", e);
        }
        if (process.exitValue() != 0 || !Files.exists(output)) {
            throw new UnreadableAudioException("ffmpeg failed with exit code " + process.exitValue());
        }
        return output;
    }
}
