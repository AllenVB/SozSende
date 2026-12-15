package com.prova.audio;

import java.io.IOException;
import java.nio.file.Path;

/** Converts an uploaded recording to 16 kHz mono 16-bit PCM WAV (SPEC 2). */
public interface AudioConverter {

    Path toWav16kMono(Path input, Path outputDir) throws IOException;
}
