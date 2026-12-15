package com.prova.stt;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.audio.AudioFeatures;
import com.prova.audio.VoiceActivityDetector;
import com.prova.scoring.Word;
import com.prova.support.TestAudio;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MockSpeechToTextTest {

    final MockSpeechToText stt = new MockSpeechToText();

    static SttRequest request(TestAudio audio, String hint) {
        AudioFeatures f = VoiceActivityDetector.analyze(audio.pcm());
        return new SttRequest(Path.of("unused.wav"), "tr-TR", hint, f);
    }

    @Test
    void shouldReturnNoWordsForSilence() {
        Transcript t = stt.transcribe(request(TestAudio.builder().silence(5_000), "Bir iki üç"));

        assertThat(t.words()).isEmpty();
        assertThat(t.text()).isEmpty();
    }

    @Test
    void shouldLayHintTextOverVoicedPartsInOrder() {
        Transcript t = stt.transcribe(request(TestAudio.builder().silence(500).tone(3_000).silence(500),
                "Bugün hava çok güzel"));

        assertThat(t.words()).extracting(Word::text).containsExactly("Bugün", "hava", "çok", "güzel");
        assertThat(t.words().getFirst().startMs()).isGreaterThanOrEqualTo(450);
        for (int i = 1; i < t.words().size(); i++) {
            assertThat(t.words().get(i).startMs()).isGreaterThanOrEqualTo(t.words().get(i - 1).endMs());
        }
        assertThat(t.provider()).isEqualTo("mock");
    }

    @Test
    void shouldLimitWordsToWhatFitsInVoicedTime() {
        Transcript t = stt.transcribe(request(TestAudio.builder().tone(900), "bir iki üç dört beş altı"));

        assertThat(t.words()).hasSize(3);
    }

    @Test
    void shouldUseCannedAnswerWhenNoHintIsGiven() {
        Transcript t = stt.transcribe(request(TestAudio.builder().tone(4_000), null));

        assertThat(t.text()).startsWith("Merhaba");
    }

    @Test
    void shouldBeDeterministic() {
        TestAudio audio = TestAudio.builder().speechLike(6_000);

        assertThat(stt.transcribe(request(audio, null))).isEqualTo(stt.transcribe(request(audio, null)));
    }
}
