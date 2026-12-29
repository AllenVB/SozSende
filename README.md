# prova

Türkçe iş görüşmesi provası ve konuşma koçu (iOS). Şartname: [docs/SPEC.md](docs/SPEC.md), plan: [docs/PLAN.md](docs/PLAN.md).

## Gereksinimler

- Docker Desktop
- Java 21 (yalnızca API'yi Docker dışında çalıştırmak için)
- Node.js **22.13+** (Expo SDK 58 şartı; Node 20 ile `expo` komutları çalışmaz)
- iOS derlemesi için: Expo hesabı + `npx eas-cli@latest` (Mac gerekmez)

## Hızlı başlangıç

```bash
cp .env.example .env          # anahtar girmeden de mock sağlayıcılarla çalışır
docker compose up --build     # postgres, minio, api
curl localhost:8080/v1/health # {"status":"UP",...}
```

OpenAPI arayüzü: http://localhost:8080/swagger-ui

### API testleri

```bash
cd api && ./mvnw verify            # yerel Maven Central erişimi varsa
bash api/scripts/test-in-docker.sh # yerel Maven/JDK yoksa veya kurumsal mirror erişilemiyorsa
```

### Mobil

```bash
cd mobile
npm install
npm run lint && npm run typecheck && npm test
```

Uygulama native modüller (ses kaydı, güvenli depolama, Apple ile giriş, kamera) kullandığı için **Expo Go yetmez**, development build gerekir.

#### iOS development build (Mac olmadan, EAS Build)

```bash
cd mobile
npx eas-cli@latest login
npx eas-cli@latest build:configure          # ilk sefer, eas.json zaten var
npx eas-cli@latest device:create             # test iPhone'unu kaydet (ad-hoc)
npx eas-cli@latest build --profile development --platform ios
```

Derleme bitince EAS'ın verdiği bağlantıdan uygulamayı iPhone'a kur. Sonra bilgisayarda:

```bash
EXPO_PUBLIC_API_URL=http://<bilgisayar-ip>:8080 npx expo start --dev-client
```

`.env` içinde `PROVA_S3_PUBLIC_ENDPOINT=http://<bilgisayar-ip>:9000` olmalı, yoksa telefon sesi MinIO'ya yükleyemez.

Tarayıcıda (telefon gerekmez):

```bash
cd mobile && npm run web   # http://localhost:8081
```

Yayında `PROVA_WEB_ORIGINS` web adresine ayarlanır (yalnız https) ve ses deposu bu adresten PUT/GET kabul etmelidir (CORS).

TestFlight için: `npx eas-cli@latest build --profile production --platform ios` ve `npx eas-cli@latest submit --platform ios` (Apple Developer hesabı gerekir).

#### Mac varsa

`npx expo run:ios` ile yerel derleme de yapılabilir.

## Gerçek sağlayıcıları açmak

`.env` içinde:

- `PROVA_STT_PROVIDER=azure`, `AZURE_SPEECH_KEY`, `AZURE_SPEECH_REGION`
- `PROVA_EVALUATOR_PROVIDER=claude`, `ANTHROPIC_API_KEY`, `PROVA_CLAUDE_MODEL`
- `PROVA_APPLE_VERIFIER=apple`, `PROVA_APPLE_AUDIENCE=<bundle id>`
