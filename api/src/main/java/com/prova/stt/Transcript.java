package com.prova.stt;

import com.prova.scoring.Word;
import java.util.List;

public record Transcript(String text, List<Word> words, String provider, long billedMs) {
}
