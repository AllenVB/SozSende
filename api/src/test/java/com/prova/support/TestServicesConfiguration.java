package com.prova.support;

import com.prova.audio.AudioConverter;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Replaces S3 and ffmpeg in integration tests. */
@TestConfiguration(proxyBeanMethods = false)
public class TestServicesConfiguration {

    @Bean
    @Primary
    InMemoryObjectStorage inMemoryObjectStorage() {
        return new InMemoryObjectStorage();
    }

    @Bean
    @Primary
    AudioConverter copyingAudioConverter() {
        return new CopyingAudioConverter();
    }

    @Bean
    @Primary
    RecordingMailSender recordingMailSender() {
        return new RecordingMailSender();
    }

    @Bean
    @Primary
    ScriptedInterviewer.Generator scriptedFollowUps() {
        return new ScriptedInterviewer.Generator();
    }

    @Bean
    @Primary
    ScriptedInterviewer.Evaluator scriptedEvaluator() {
        return new ScriptedInterviewer.Evaluator();
    }
}
