package com.prova.stt;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class SttConfiguration {

    @Bean
    SpeechToTextProvider speechToTextProvider(SttProperties properties, JsonMapper jsonMapper) {
        return switch (properties.provider()) {
            case "mock" -> new MockSpeechToText();
            case "azure" -> new AzureSpeechToText(properties, jsonMapper);
            default -> throw new IllegalStateException("Unknown PROVA_STT_PROVIDER: " + properties.provider());
        };
    }
}
