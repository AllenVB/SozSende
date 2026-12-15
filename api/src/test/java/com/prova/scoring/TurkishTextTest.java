package com.prova.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TurkishTextTest {

    @Test
    void shouldLowercaseWithTurkishRules() {
        assertThat(TurkishText.words("IŞIK İSTANBUL Iğdır")).containsExactly("ışık", "istanbul", "ığdır");
    }

    @Test
    void shouldStripPunctuationAndRememberIt() {
        var tokens = TurkishText.tokenize("Merhaba, nasılsın? \"İyiyim\" dedi.");

        assertThat(tokens).extracting(TurkishText.Token::text).containsExactly("merhaba", "nasılsın", "iyiyim", "dedi");
        assertThat(tokens).extracting(TurkishText.Token::followedByPunctuation).containsExactly(true, true, false, true);
    }

    @Test
    void shouldSpellOutNumbers() {
        assertThat(TurkishText.words("2024 yılında 3 kişi")).containsExactly("iki", "bin", "yirmi", "dört", "yılında",
                "üç", "kişi");
        assertThat(TurkishText.words("1.500 lira")).containsExactly("bin", "beş", "yüz", "lira");
        assertThat(TurkishText.words("%25 indirim")).containsExactly("yüzde", "yirmi", "beş", "indirim");
        assertThat(TurkishText.words("3,5 saat")).containsExactly("üç", "virgül", "beş", "saat");
        assertThat(TurkishText.words("1000000")).containsExactly("bir", "milyon");
    }

    @Test
    void shouldJoinApostropheSuffixes() {
        assertThat(TurkishText.words("Ankara'da 2024'te")).containsExactly("ankarada", "iki", "bin", "yirmi", "dörtte");
    }

    @Test
    void shouldTreatNumberWithDotBeforeLowercaseAsOrdinal() {
        assertThat(TurkishText.words("2. sırada geldi")).containsExactly("ikinci", "sırada", "geldi");
        assertThat(TurkishText.words("Saat 5. Sonra")).containsExactly("saat", "beş", "sonra");
    }

    @Test
    void shouldFoldCircumflex() {
        assertThat(TurkishText.words("kâr hâlâ")).containsExactly("kar", "hala");
    }

    @Test
    void shouldCountSyllablesAsVowels() {
        assertThat(TurkishText.syllables("Merhaba dünya")).isEqualTo(5);
        assertThat(TurkishText.syllables("15")).isEqualTo(2); // on beş
    }

    @Test
    void shouldHandleBlankInput() {
        assertThat(TurkishText.tokenize("  ")).isEmpty();
        assertThat(TurkishText.tokenize(null)).isEmpty();
    }
}
