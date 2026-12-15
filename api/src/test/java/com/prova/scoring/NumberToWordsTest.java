package com.prova.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NumberToWordsTest {

    @ParameterizedTest
    @CsvSource({
            "0, sıfır",
            "7, yedi",
            "10, on",
            "100, yüz",
            "101, yüz bir",
            "999, dokuz yüz doksan dokuz",
            "1000, bin",
            "1001, bin bir",
            "2000, iki bin",
            "21345, yirmi bir bin üç yüz kırk beş",
            "1000000, bir milyon",
            "3000000000, üç milyar"
    })
    void shouldSpellCardinals(long value, String expected) {
        assertThat(String.join(" ", NumberToWords.cardinal(value))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"1, birinci", "4, dördüncü", "6, altıncı", "21, yirmi birinci", "100, yüzüncü"})
    void shouldSpellOrdinals(long value, String expected) {
        assertThat(String.join(" ", NumberToWords.ordinal(value))).isEqualTo(expected);
    }
}
