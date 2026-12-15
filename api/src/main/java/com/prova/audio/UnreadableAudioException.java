package com.prova.audio;

import java.io.IOException;

/** The upload is not decodable audio. Retrying cannot help, so the attempt fails at once. */
public class UnreadableAudioException extends IOException {

    public UnreadableAudioException(String message) {
        super(message);
    }
}
