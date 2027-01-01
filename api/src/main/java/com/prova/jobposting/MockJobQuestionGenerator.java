package com.prova.jobposting;

import java.util.List;

/** Fixed questions used without an API key; it never reads the pasted text, so it cannot be steered by it. */
public class MockJobQuestionGenerator implements JobQuestionGenerator {

    @Override
    public List<GeneratedQuestion> generate(QuestionSource source, String text) {
        return source == QuestionSource.CV ? forCv() : forPosting();
    }

    private static List<GeneratedQuestion> forCv() {
        return List.of(
                new GeneratedQuestion("Özgeçmişindeki en son görevinde günlük sorumlulukların nelerdi?",
                        List.of("görev tanımı", "somut örnek")),
                new GeneratedQuestion("Özgeçmişindeki projelerden birinde senin payın tam olarak neydi?",
                        List.of("projenin amacı", "kendi katkın", "sonuç")),
                new GeneratedQuestion("Yazdığın becerilerden birini en son nerede kullandın, anlatır mısın?",
                        List.of("durum", "kullandığın beceri", "sonuç")),
                new GeneratedQuestion("Bir işten diğerine geçerken kararını ne belirledi?",
                        List.of("gerekçe", "öğrendiklerin", "hedef")),
                new GeneratedQuestion("Özgeçmişindeki en zorlandığın deneyimde neyi farklı yapardın?",
                        List.of("zorluk", "eylem", "çıkarılan ders")));
    }

    private static List<GeneratedQuestion> forPosting() {
        return List.of(
                new GeneratedQuestion("Bu pozisyona neden başvurduğunu ve seni bu işe uygun yapan şeyi anlatır mısın?",
                        List.of("motivasyon", "ilgili deneyim", "somut örnek")),
                new GeneratedQuestion("İlandaki sorumluluklardan hangisinde kendini en güçlü görüyorsun? Bir örnek verir misin?",
                        List.of("somut durum", "yaptığın eylem", "sonuç")),
                new GeneratedQuestion("Bu rolde karşılaşabileceğin en zor durum sence ne olur ve nasıl yönetirsin?",
                        List.of("öngörü", "çözüm yaklaşımı")),
                new GeneratedQuestion("Önceki bir işinde bir hedefi nasıl aştığını anlatır mısın?",
                        List.of("hedef", "eylem", "ölçülebilir sonuç")),
                new GeneratedQuestion("İlk 90 günde bu pozisyonda neleri başarmayı hedeflersin?",
                        List.of("öncelikler", "öğrenme planı", "ölçüt")));
    }

    @Override
    public String processorName() {
        return null;
    }
}
