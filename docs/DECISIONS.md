# Kararlar

Her satır tek karar. Tarih: YYYY-MM-DD.

- 2026-12-15 Backend: Java 21 (yerelde kurulu LTS) + Spring Boot 4.2.0 (Maven Central'daki son sürüm), Maven + wrapper.
- 2026-12-15 Jackson 3 (`tools.jackson`) Spring Boot 4 varsayılanı; Anthropic Java SDK kendi Jackson 2'sini kullanır, çakışmaz.
- 2026-12-15 Mobil: Expo SDK 58 (npm `latest`). SDK 58 Node ^22.13 istiyor; geliştirme makinesinde Node 22 LTS kurulmalı (bkz. README).
- 2026-12-15 Puanlama paketi ayrı Maven modülü değil, `com.prova.scoring` Java paketi; Spring/IO bağımlılığı olmadığı testle korunuyor.
- 2026-12-15 Netlik: Azure fast transcription kelime güveni vermiyor; her kelime kendi cümlesinin güvenini alıyor.
- 2026-12-15 Azure STT için fast transcription REST API (`2024-11-15`) kullanılıyor: 120 sn'lik dosya, kelime zamanları, SDK gerekmiyor.
- 2026-12-15 Claude: resmi `anthropic-java` SDK, varsayılan model `claude-opus-5-5` (`PROVA_CLAUDE_MODEL` ile değişir), yapılandırılmış çıktı + sunucu tarafı refusal fallback.
- 2026-12-15 Ünite 1 (sabit "aaa") için ayrı `SUSTAINED_VOICE` puanlayıcı; 5 kelime kuralı bu derse uygulanmaz.
- 2026-12-15 Ünite 2 (zor sesler) okuma puanlamasıyla puanlanır; ses-özel hata bildirimi yok.
- 2026-12-15 Git: commit'ler faz başına zincirlenen feature branch'lere (`feat/phase-N-*`); push kullanıcıda.
- 2026-12-15 Şema tek seferde V1'de (SPEC 9'un tamamı); sonraki fazlar yalnız ek migration ekler.
- 2026-12-15 JWT HS256, `PROVA_JWT_SECRET` yoksa geçici anahtar + uyarı (yerel geliştirme kolaylığı).
- 2026-12-15 Yerel Maven kurumsal mirror'a bağlı; testler `api/scripts/test-in-docker.sh` ile Maven konteynerinde koşuluyor.
- 2026-12-15 Mobil lint `eslint .` (expo lint Node 22 istiyor); config `eslint-config-expo/flat`.
- 2026-12-15 iOS izin metinleri `app.config.ts` üzerinden `src/i18n/tr.ts`'ten okunuyor (tek çeviri dosyası kuralı).
- 2026-12-15 Misafir 2 puanlı deneme yapabilir (seviye testi: okuma + "Kendinden bahseder misin?"); sonrasında hesap gerekir (`ACCOUNT_REQUIRED`).
- 2026-12-15 Günlük limit yalnız bugün (Europe/Istanbul) gönderilen UPLOADED/PROCESSING/COMPLETED denemeleri sayar; yetersiz ve başarısızlar sayılmaz.
- 2026-12-15 Öncelikli düzeltme API'de kod + parametre; Türkçe metin mobilde `tr.ts`.
- 2026-12-15 Akıcılık cezaları dakika başına, dakika = max(konuşma süresi, 1).
- 2026-12-15 İş en fazla 3 kez denenir (toplam); okunamayan ses hiç tekrar denenmez (`AUDIO_UNREADABLE`).
- 2026-12-15 VAD eşiği p95 − 6 dB ile sınırlı (duraksız kayıt sessiz sayılmasın); 200 ms'den az konuşma dışı ses varsa SNR bilinmez.
- 2026-12-15 JSON sütunları JdbcClient ile `cast(:x as jsonb)` yazılıyor; Hibernate JSON eşlemesi (Jackson 3) kullanılmıyor.
- 2026-12-15 Jackson 3 yok sayılan primitive alanları reddediyor; istek ve dış servis DTO'larında isteğe bağlı alanlar kutulu tip.
- 2026-12-15 Başkasının denemesi 404 döner (403 değil), kimlik tahmini bilgi sızdırmasın.
- 2026-12-15 Mobil kayıt: AAC m4a mono 64 kbps, belge dizinine taşınır; yükleme kuyruğu `upload-queue.json` dosyasında, NetInfo ile bağlantı gelince gönderilir.
- 2026-12-15 Yalnızca refresh token Keychain'de (expo-secure-store); access token bellekte. Refresh tek seferde bir (dönüşümlü token).
