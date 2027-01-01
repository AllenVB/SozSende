package com.prova.jobposting;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PersonalDetailsTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "ayse.yilmaz@ornek.com.tr", "0532 111 22 33", "+90 532 111 22 33", "+905321112233", "(0532) 111 22 33",
        "0 (212) 555 44 33", "5321112233", "+44 7700 900123", "12345678901", "https://ornek.com/ayse",
        "www.ornek.com", "linkedin.com/in/ayse-yilmaz", "tr.linkedin.com/in/ayse", "Doğum Tarihi: 01.02.1995",
        "MEDENİ DURUMU: Bekar", "• Adres: Gül Sokak 5, Ankara", "Askerlik: Tamamlandı", "Ad Soyad: Ayşe Yılmaz",
        "T.C. Kimlik No: 123", "Yaş: 29"
    })
    void shouldRemoveContactAndIdentityDetails(String detail) {
        String out = PersonalDetails.remove("Satış uzmanı\n" + detail + "\n2019-2021 mağaza sorumlusu");

        assertThat(out.replaceAll("[\\s•()]+", " ")).isEqualTo("Satış uzmanı 2019-2021 mağaza sorumlusu");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "2015-2019 Anadolu Üniversitesi, 2019 - 2021 2021-2024", "Ciroyu 1.250.000 TL'den 2.400.000 TL'ye çıkardım",
        "01.09.2019 - 15.06.2021 arasında 12 kişilik ekip", "Adresleme sistemi: 3 depo", "Dinleme becerisi: güçlü",
        "Node.js, Spring Boot 3.4 ve ISO 27001", "Yaşam boyu öğrenme: 4 sertifika"
    })
    void shouldKeepExperienceDatesAndNumbers(String line) {
        assertThat(PersonalDetails.remove(line)).isEqualTo(line);
    }

    @Test
    void shouldTellWhetherDetailsArePresent() {
        assertThat(PersonalDetails.present("0532 111 22 33 numarası senin mi?")).isTrue();
        assertThat(PersonalDetails.present("2019-2021 arasında neler öğrendin?")).isFalse();
    }
}
