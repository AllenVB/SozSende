package com.prova.support;

import com.prova.audio.AudioConverter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Tests upload 16 kHz mono WAV already, so "conversion" is a copy (no ffmpeg on the test host). */
public class CopyingAudioConverter implements AudioConverter {

    @Override
    public Path toWav16kMono(Path input, Path outputDir) throws IOException {
        Path output = outputDir.resolve("audio-16k.wav");
        Files.copy(input, output, StandardCopyOption.REPLACE_EXISTING);
        return output;
    }
}
