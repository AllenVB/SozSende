package com.prova.stt;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.scoring.Word;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class AzureSpeechToTextTest {

    final JsonMapper json = JsonMapper.builder().build();

    @Test
    void shouldGiveEveryWordItsPhraseConfidenceWhenParsingFastTranscription() {
        String raw = """
                {"durationMilliseconds": 4200,
                 "combinedPhrases": [{"text": "Merhaba ben Ayşe. Yazılımcıyım."}],
                 "phrases": [
                   {"offsetMilliseconds": 100, "durationMilliseconds": 1500, "text": "Merhaba ben Ayşe.",
                    "confidence": 0.91, "locale": "tr-TR",
                    "words": [{"text": "Merhaba", "offsetMilliseconds": 100, "durationMilliseconds": 600},
                              {"text": "ben", "offsetMilliseconds": 760, "durationMilliseconds": 300},
                              {"text": "Ayşe", "offsetMilliseconds": 1100, "durationMilliseconds": 500}]},
                   {"offsetMilliseconds": 2000, "durationMilliseconds": 900, "text": "Yazılımcıyım.",
                    "confidence": 0.75,
                    "words": [{"text": "Yazılımcıyım", "offsetMilliseconds": 2000, "durationMilliseconds": 900}]}
                 ]}
                """;

        Transcript t = AzureSpeechToText.parse(raw, json, "azure");

        assertThat(t.text()).isEqualTo("Merhaba ben Ayşe. Yazılımcıyım.");
        assertThat(t.billedMs()).isEqualTo(4200);
        assertThat(t.words()).containsExactly(
                new Word("Merhaba", 100, 700, 0.91),
                new Word("ben", 760, 1060, 0.91),
                new Word("Ayşe", 1100, 1600, 0.91),
                new Word("Yazılımcıyım", 2000, 2900, 0.75));
    }

    @Test
    void shouldReturnEmptyTranscriptWhenNothingWasRecognised() {
        Transcript t = AzureSpeechToText.parse("{}", json, "azure");

        assertThat(t.words()).isEmpty();
        assertThat(t.text()).isEmpty();
        assertThat(t.billedMs()).isZero();
    }

    AzureSpeechToText azure(java.util.List<String> phrases) {
        return new AzureSpeechToText(new SttProperties("azure", "tr-TR", new SttProperties.Azure("test-key",
                "westeurope", null, "2025-10-15", java.time.Duration.ofSeconds(1), 0.36, phrases)), json);
    }

    @Test
    void shouldFavourConfiguredTermsOnlyInFreeSpeech() {
        AzureSpeechToText azure = azure(java.util.List.of("Spring Boot"));

        assertThat(azure.definition(null)).containsEntry("phraseList",
                java.util.Map.of("phrases", java.util.List.of("Spring Boot")));
        assertThat(azure.definition("Okunacak metin")).containsOnlyKeys("locales");
    }

    @Test
    void shouldSendNoPhraseListWhenNoneIsConfigured() {
        assertThat(azure(java.util.List.of()).definition(null)).containsOnlyKeys("locales");
        assertThat(azure(null).definition(null)).containsOnlyKeys("locales");
    }
}
