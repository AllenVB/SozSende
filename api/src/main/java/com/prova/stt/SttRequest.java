package com.prova.stt;

import com.prova.audio.AudioFeatures;
import java.nio.file.Path;

/**
 * {@code hintText} is the text the user was asked to read (reading) or null. Real providers ignore it;
 * the mock uses it to produce a plausible transcript.
 */
public record SttRequest(Path wav, String locale, String hintText, AudioFeatures features) {
}
