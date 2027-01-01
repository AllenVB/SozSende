package com.prova.jobposting;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.jobposting.JobQuestionGenerator.GeneratedQuestion;
import java.util.List;
import org.junit.jupiter.api.Test;

class JobPostingServiceTest {

    final JobPostingService service = new JobPostingService(null, null, new JobPostingProperties(200, 8000, 5, 3),
            null, null, null);

    static GeneratedQuestion q(String text, String... points) {
        return new GeneratedQuestion(text, List.of(points));
    }

    @Test
    void shouldKeepOnlyBoundedDistinctQuestions() {
        List<GeneratedQuestion> out = service.sanitize(List.of(
                q("Bu rolde en zorlandığın teknik sorunu nasıl çözdün?", "durum", "eylem"),
                q("  Bu rolde   en zorlandığın teknik sorunu nasıl çözdün?  "),
                q("Soru değil bu cümle"),
                q("Kısa mı?"),
                q("x".repeat(400) + "?"),
                new GeneratedQuestion(null, List.of()),
                q("Ekip içinde bir anlaşmazlığı nasıl yönettin?")), "SOFTWARE");

        assertThat(out).extracting(GeneratedQuestion::text).containsExactly(
                "Bu rolde en zorlandığın teknik sorunu nasıl çözdün?", "Ekip içinde bir anlaşmazlığı nasıl yönettin?");
    }

    @Test
    void shouldCapTheNumberOfQuestionsAndPoints() {
        List<GeneratedQuestion> raw = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            raw.add(q("Bu pozisyondaki " + i + ". sorumluluğunu nasıl yönetirsin?", "a", "b", "c", "d", "e", " ",
                    "z".repeat(200)));
        }

        List<GeneratedQuestion> out = service.sanitize(raw, "SOFTWARE");

        assertThat(out).hasSize(5);
        assertThat(out.get(0).expectedPoints()).containsExactly("a", "b", "c", "d");
    }

    @Test
    void shouldDropModelOutputThatRepeatsContactDetails() {
        List<GeneratedQuestion> out = service.sanitize(List.of(
                q("ayse@ornek.com adresini neden kullanıyorsun?"),
                q("Son görevinde neleri değiştirdin?", "0532 111 22 33", "somut örnek")), "SOFTWARE");

        assertThat(out).singleElement().satisfies(x -> assertThat(x.expectedPoints()).containsExactly("somut örnek"));
    }

    @Test
    void shouldTolerateMissingLists() {
        assertThat(service.sanitize(null, "SOFTWARE")).isEmpty();
        assertThat(service.sanitize(List.of(new GeneratedQuestion("Kendini kısaca tanıtır mısın?", null)), "SOFTWARE"))
                .singleElement().satisfies(x -> assertThat(x.expectedPoints()).isEmpty());
    }
}
