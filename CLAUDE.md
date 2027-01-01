# prova — Claude Code notları

Türkçe mülakat provası ve konuşma koçu. Şartname: `docs/SPEC.md`. Faz durumu: `docs/PLAN.md`.
Kararlar: `docs/DECISIONS.md` (her küçük karar tek satır). Puanlama: `docs/SCORING.md`.

## Komutlar

| İş | Komut |
|---|---|
| Altyapı + API | `docker compose up --build` (postgres:5432, minio:9000/9001, api:8080) |
| API test | `cd api && ./mvnw verify` (Docker gerekli: Testcontainers) |
| API yerelde | `cd api && ./mvnw spring-boot:run` (postgres + minio compose'dan) |
| Kalibrasyon | `api/tools/calibration/calibrate.sh <klasör> <csv>` (ffmpeg + JDK 21; ayrıntı `api/tools/calibration/README.md`) |
| Mobil bağımlılık | `cd mobile && npm install` |
| Mobil test/lint/tip | `cd mobile && npm test && npm run lint && npm run typecheck` |
| Mobil çalıştır | `cd mobile && npx expo start --dev-client` (development build gerekir) |
| Web çalıştır | `cd mobile && npm run web` (http://localhost:8081; API compose'dan) |
| Web paketi | `cd mobile && npm run build:web` (`dist/`; sunucu bilinmeyen adreste `index.html` dönmeli) |
| iOS derleme | `cd mobile && eas build --profile development --platform ios` (Mac gerekmez) |

## Mimari özeti

- `api/` Spring Boot 4 + Java 21, Maven. Paketler `com.prova.*`:
  - `scoring` **saf** puanlama paketi: Spring/JPA/IO yok, config'ten gelen `ScoringConfig` ile çalışır. `ScoringPurityTest` bunu korur.
  - `analysis` iş kuyruğu (`analysis_jobs`, `FOR UPDATE SKIP LOCKED`), ses dönüştürme (ffmpeg), STT, ölçüm çıkarımı.
  - `stt` `SpeechToTextProvider` (`mock` varsayılan, `azure`). `evaluation` `AnswerEvaluator` (`mock` varsayılan, `claude`).
  - `storage` `ObjectStorage` (S3/MinIO, testte bellek içi).
  - `auth`, `consent`, `content` (seed JSON → DB), `attempt`, `progress`, `privacy`, `subscription`, `jobposting` (ilandan ve özgeçmişten soru), `followup` (cevaba göre takip sorusu).
- `mobile/` Expo SDK 58 + Expo Router + TanStack Query + Zustand. Tüm kullanıcı metinleri `mobile/src/i18n/tr.ts`.
  - `mobile/modules/prova-face` yerel Expo modülü (Swift, Apple Vision): kamera önizlemesi + yüz örnekleri; görüntü saklanmaz. Expo Go/Jest/Android'de yok sayılır (`faceTrackingAvailable`).
  - Web sürümü aynı ekranları kullanır; tarayıcıda çalışmayan parçaların karşılığı `X.web.ts(x)` dosyasında (kayıt, saklama, onay penceresi, satın alma, hatırlatma). Jest `.web` dosyalarını kendisi seçmez, testte açıkça içe aktarılır.
  - Prova raporu: `api` `progress/SessionReview` (saf) + `mobile` `components/SessionReportView`; soru seçimi `lib/interview.ts` `pickQuestions`.
  - Tasarım: renk/yazı `theme/theme.ts`, ortak parçalar `components/ui.tsx`. `fontWeight` kullanma (her ağırlık ayrı font), geniş ekran `useWide()`.
- Hatalar RFC 9457 Problem Details. Tüm uç noktalar `/v1`.

## Kurallar

- Her dış servisin mock'u var ve varsayılan mock (`PROVA_STT_PROVIDER`, `PROVA_EVALUATOR_PROVIDER`, `PROVA_SUBSCRIPTION_PROVIDER`). Mobilde RevenueCat/Sentry yalnız `EXPO_PUBLIC_*` verilirse açılır (`lib/publicConfig.ts`).
- Anahtarlar yalnızca `.env` (git dışı). Mobil uygulamada anahtar yok.
- Kod/değişken/commit İngilizce; kullanıcı metni Türkçe ve tek çeviri dosyasında.
- Ses, cevap metni, e-posta loglanmaz; loglara yalnız kimlik, sayı ve hata sınıfı adı yazılır, ham DTO ya da istisna mesajı yazılmaz. (Ayrı bir `LogSanitizer` sınıfı yok.)
- Puanlama ağırlıkları/eşikleri `api/src/main/resources/scoring/scoring-v*.json`; her sonuçta `scoring_version`.
- Şartnamede olmayan özellik ekleme; belirsiz önemli kararı sor, küçüğü `DECISIONS.md`'ye yaz.
- Çalıştırıp görmediğin şeye "çalışıyor" deme.
