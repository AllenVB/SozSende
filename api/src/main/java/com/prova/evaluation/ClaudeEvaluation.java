package com.prova.evaluation;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.List;

/** Wire schema the model must fill (SPEC 5); field names follow the specification. */
public record ClaudeEvaluation(
        @JsonPropertyDescription("0-20: cevap soruyu ne kadar doğrudan yanıtlıyor") int relevance,
        @JsonPropertyDescription("0-20: somut örnek, durum, eylem ve sonuç var mı") int example,
        @JsonPropertyDescription("0-20: giriş, gelişme ve sonuç düzeni") int structure,
        @JsonProperty("role_fit") @JsonPropertyDescription("0-20: hedef role ve seviyeye uygunluk") int roleFit,
        @JsonPropertyDescription("0-20: gereksiz tekrar olmadan öz anlatım") int concision,
        List<Item> strengths,
        List<Item> improvements,
        @JsonProperty("improved_answer")
        @JsonPropertyDescription("Kullanıcının söylediklerine dayanan geliştirilmiş cevap; eksik bilgi yerine "
                + "[sonucu rakamla ekle] gibi köşeli parantezli boşluk")
        String improvedAnswer) {

    public record Item(
            @JsonPropertyDescription("Somut, davranışa dayalı geri bildirim") String text,
            @JsonPropertyDescription("Cevaptan kelimesi kelimesine alıntı") String evidence) {
    }
}
