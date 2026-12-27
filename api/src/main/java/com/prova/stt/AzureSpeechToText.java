package com.prova.stt;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.prova.scoring.Word;
import java.io.IOException;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Azure AI Speech fast transcription REST API. It returns word timings but confidence only per phrase,
 * so each word inherits its phrase's confidence (see docs/DECISIONS.md).
 */
public class AzureSpeechToText implements SpeechToTextProvider {

    private final SttProperties.Azure azure;
    private final String locale;
    private final RestClient client;
    private final JsonMapper json;

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(Long durationMilliseconds, List<Phrase> phrases) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Phrase(Long offsetMilliseconds, Long durationMilliseconds, String text, List<AzureWord> words,
            Double confidence) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    // Boxed: Jackson 3 rejects absent primitives, and Azure omits fields it has no value for.
    record AzureWord(String text, Long offsetMilliseconds, Long durationMilliseconds) {
    }

    public AzureSpeechToText(SttProperties properties, JsonMapper json) {
        this.azure = properties.azure();
        this.locale = properties.locale();
        this.json = json;
        if (azure == null || azure.key() == null || azure.key().isBlank()) {
            throw new IllegalStateException("AZURE_SPEECH_KEY is required when PROVA_STT_PROVIDER=azure");
        }
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build());
        factory.setReadTimeout(azure.timeout());
        this.client = RestClient.builder().baseUrl(azure.baseUrl()).requestFactory(factory).build();
    }

    @Override
    public Transcript transcribe(SttRequest request) throws IOException {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        HttpHeaders audioHeaders = new HttpHeaders();
        audioHeaders.setContentType(MediaType.parseMediaType("audio/wav"));
        body.add("audio", new HttpEntity<>(new FileSystemResource(request.wav()), audioHeaders));
        HttpHeaders definitionHeaders = new HttpHeaders();
        definitionHeaders.setContentType(MediaType.APPLICATION_JSON);
        body.add("definition", new HttpEntity<>(json.writeValueAsString(definition(request.hintText())),
                definitionHeaders));
        String raw;
        try {
            raw = client.post()
                    .uri(uri -> uri.path("/speechtotext/transcriptions:transcribe")
                            .queryParam("api-version", azure.apiVersion()).build())
                    .header("Ocp-Apim-Subscription-Key", azure.key())
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            // The message may contain the response body; keep it out of logs, only the type matters.
            throw new IOException("Azure transcription failed: " + e.getClass().getSimpleName(), e);
        }
        return parse(raw == null ? "{}" : raw, json, id());
    }

    /**
     * Phrase biasing is for free speech only: in a reading exercise it would hide the misreadings that are
     * being scored.
     */
    Map<String, Object> definition(String expectedText) {
        List<String> phrases = azure.phrases();
        if (expectedText != null || phrases == null || phrases.isEmpty()) {
            return Map.of("locales", List.of(locale));
        }
        return Map.of("locales", List.of(locale), "phraseList", Map.of("phrases", phrases));
    }

    static Transcript parse(String raw, JsonMapper json, String providerId) {
        Response response = json.readValue(raw, Response.class);
        List<Word> words = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        if (response.phrases() != null) {
            for (Phrase phrase : response.phrases()) {
                if (phrase.text() != null && !phrase.text().isBlank()) {
                    if (!text.isEmpty()) {
                        text.append(' ');
                    }
                    text.append(phrase.text());
                }
                if (phrase.words() == null) {
                    continue;
                }
                for (AzureWord w : phrase.words()) {
                    if (w.text() == null || w.offsetMilliseconds() == null) {
                        continue;
                    }
                    long start = w.offsetMilliseconds();
                    long length = w.durationMilliseconds() == null ? 0 : w.durationMilliseconds();
                    words.add(new Word(w.text(), start, start + length, phrase.confidence()));
                }
            }
        }
        long billed = response.durationMilliseconds() == null ? 0 : response.durationMilliseconds();
        return new Transcript(text.toString(), List.copyOf(words), providerId, billed);
    }

    @Override
    public String id() {
        return "azure";
    }

    @Override
    public String processorName() {
        return "Microsoft Azure AI Speech";
    }
}
