package com.prova.stt;

import java.io.IOException;

public interface SpeechToTextProvider {

    Transcript transcribe(SttRequest request) throws IOException;

    /** Short id stored with transcripts, e.g. "mock" or "azure". */
    String id();

    /** Human-readable name of the external processor for the consent screen; null when none. */
    String processorName();
}
