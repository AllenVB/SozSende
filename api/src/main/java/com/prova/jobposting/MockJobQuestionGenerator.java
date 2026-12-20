package com.prova.jobposting;

import java.util.List;

/** Fixed questions used without an API key; it never reads the posting, so it cannot be steered by it. */
public class MockJobQuestionGenerator implements JobQuestionGenerator {

    @Override
    public List<GeneratedQuestion> generate(String posting) {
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
