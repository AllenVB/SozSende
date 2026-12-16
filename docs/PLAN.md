# Faz planı

Durum işaretleri: `[x]` yapıldı ve testle/çalıştırarak doğrulandı, `[~]` kod var ama gerçek cihaz/servisle doğrulanmadı, `[ ]` yapılmadı.

## Şartnamedeki en önemli 5 risk/çelişki

1. **Ders 1 ve 2 mevcut puanlamayla ölçülemiyor.** "Sabit aaa" kelime içermez; 4.3'teki "5 kelimeden az → INSUFFICIENT_AUDIO" kuralı bu dersi her zaman reddeder. "r, s, ş, ğ" dersi ses birimi ölçümü ister ama netlik bir telaffuz ölçümü değil ve kesin ses hatası bildirmek yasak. → Karar: Ünite 1 için ayrı `SUSTAINED_VOICE` puanlayıcı (sesli süre + ses seviyesi kararlılığı, kelime şartı yok); Ünite 2 okuma puanlamasıyla (accuracy+clarity) puanlanır, ses-özel geri bildirim verilmez.
2. **Netlik için kelime güveni Azure'da yok.** Azure fast transcription kelime zamanlarını veriyor ama güven değerini yalnız cümle (phrase) düzeyinde veriyor. → Her kelime ait olduğu cümlenin güvenini alır; netlik bu yüzden kaba bir göstergedir ("beta"). Gerçek ölçüm için `ClarityScorer` ileride değiştirilmeli.
3. **Tempo ve akıcılıkta çift ceza + sayı sorunu.** Tempo ilk-son kelime arası süreyle hesaplandığından uzun duraklamalar hem tempoyu hem akıcılığı düşürür. STT sayıları rakamla yazar ("2024") → ünlü sayımı eksik çıkar. Sesli boşluk (voiced) tespiti nefes/gürültüde yanlış pozitif verebilir. → Hece sayımından önce sayılar yazıya çevrilir; çift ceza şartnameye uygun bırakıldı, kalibrasyonda izlenecek.
4. **KVKK yurt dışı aktarım ve App Store 5.1.2(i).** Ses Azure'a, metin Anthropic'e gidiyor: bu yurt dışına aktarım ve üçüncü taraf yapay zekâ ile paylaşım. Açık rıza + aydınlatma + sağlayıcı adları zorunlu; hukukçu kontrolü olmadan yayın yapılmamalı. Azure bölgesi ve Anthropic veri saklama ayarları ayrıca seçilmeli.
5. **Faz 4 kamera en büyük teslim riski.** Expo'da yüz noktası tespiti native modül (frame processor + Vision/MediaPipe) ister; aynı anda ses kaydıyla performans riski var ve Mac olmadan native iOS hata ayıklama çok zor (yalnız EAS Build). → Faz 4 ayrı bir native modül olarak tasarlandı, gerçek cihazda ölçülmeden "tamam" sayılmaz.

Süreç notu: Şartname 0.2 "tek faz yap, onay bekle" diyor; kullanıcı sohbette "dur diyene kadar tüm fazları bitir" dedi. Son talimat uygulanıyor.

## Faz 0: İskelet
- [x] Klasör yapısı, `.gitignore`, `.env.example`
- [x] docker-compose: postgres, minio, api (`docker compose up` → `/v1/health` UP, doğrulandı)
- [x] Spring Boot iskeleti, Flyway (tüm şema V1), `/v1/health`, OpenAPI, Problem Details
- [~] Mobil: Expo Router, boş sekmeler, API durum göstergesi (birim testte doğrulandı; cihazda çalıştırılmadı, Node 22 + dev build gerekir)
- [~] CI: API test, mobil test + lint + typecheck (workflow yazıldı; GitHub'da push sonrası koşacak)
- Kabul: `docker compose up` ile API açılıyor; mobil API durumunu gösteriyor

## Faz 1: Kayıt ve okuma puanı
- [x] Misafir giriş, access/refresh token (dönüşümlü, tekrar kullanımda aile iptali)
- [x] Rıza (sürüm + tarih, geri alma)
- [x] Ses kaydı, imzalı yükleme, `submit` idempotent
- [x] PostgreSQL iş kuyruğu, 3 deneme, artan bekleme
- [x] Mock + Azure STT (Azure yalnız yanıt ayrıştırma testiyle; gerçek anahtarla denenmedi)
- [x] Saf puanlama paketi (4.1 örnekleri testte)
- [~] Okuma sonucu ekranı, çevrimdışı kuyruk (kod + birim testleri; cihazda çalıştırılmadı)
- Kabul: 4.1 örnekleri geçiyor ✔; mock ile uçtan uca okuma ✔ (`AttemptFlowIT` + compose duman testi, MinIO + ffmpeg);
  sessiz kayıt puan almıyor ✔; ağ kesilince kayıt kaybolmuyor: kuyruk mantığı testli, cihazda doğrulanmadı

## Faz 2: Mülakat provası
- [x] Kurulum, seviye testi, soru bankası (6×15)
- [x] İçerik değerlendirme (mock + Claude), enjeksiyon testi
- [x] Sonuç, karşılaştırma, geçmiş
- [x] Sign in with Apple + e-posta kodu, misafir → hesap
- [x] Hesap silme (DB + depolama), dışa aktarma
- [x] Hız limiti (kullanıcı/IP), her uç için yetki testi, ham ses saklama işi
- Kabul: 5 soruluk prova; enjeksiyon testi; hesap silinince veri ve ses siliniyor
- Durum: API testleri yeşil (enjeksiyon: mock + kanıt filtresi; canlı Claude testi `PROVA_LIVE_CLAUDE=true` ile, çalıştırılmadı). Mobil tsc/eslint/jest yeşil; cihazda çalıştırılmadı. Gerçek e-posta gönderimi yok (karar bekliyor).

## Faz 3: Dersler
- [x] 6 ünite × 5 ders seed, ders yolu
- [x] Zayıf kritere göre öneri, tekrar planı, günlük seri, yerel bildirim
- [x] Kriter bazında gelişim grafiği, "kayıtlarımı sil" (Faz 2'den kalan şartname maddeleri)
- Kabul: Düşük kriter doğru ünitedeki dersi öneriyor
- Durum: `LessonRecommenderTest` + `LessonFlowIT` (içerik düşük → ünite 6, netlik düşük → ünite 2) yeşil. Bildirim ve ders ekranları cihazda denenmedi.

## Faz 4: Kamera
- [ ] Teknik deneme kararı (DECISIONS.md) — Apple Vision seçildi; cihazda deneme YAPILMADI (Mac/iPhone yok)
- [x] Cihaz içi ölçüm → yalnız sayısal metrikler sunucuya (`modules/prova-face` + `lib/camera.ts`)
- [x] Kamera kapalıyken oranlama (`CameraIT`, `ScorerTest`)
- Kabul: görüntü cihazdan çıkmıyor; orta seviye iPhone'da takılma yok
- Durum: Sunucu ve TypeScript tarafı test edildi. Swift modülü bu ortamda derlenmedi ve hiçbir cihazda çalıştırılmadı; EAS development build + gerçek iPhone denemesi yapılmadan faz kapanmış sayılmaz. Bakınız DECISIONS.

## Faz 5: Abonelik ve yayın
- [x] StoreKit/RevenueCat, geri yükleme, ücretsiz sınır (sunucu doğrulamalı)
- [x] Gizlilik etiketi, mağaza metinleri (`docs/STORE.md`), hata takibi (Sentry, DSN ile)
- [x] `docs/APP_REVIEW.md`, KVKK taslakları (`docs/legal/`, "hukukçu kontrolü gerekir")
- Kabul: Sandbox satın alma/iptal/geri yükleme; APP_REVIEW listesi tamam
- Durum: Sunucu tarafı (`SubscriptionIT`, webhook, ücretsiz sınır) ve mobil mantık test edildi. **Sandbox satın alma/iptal/geri yükleme denenmedi** (App Store Connect ürünü, RevenueCat projesi, cihaz yok). APP_REVIEW listesinde ⬜ maddeler açık: Apple token iptali, gizlilik URL'si, demo hesap, içerik onayı.

## Puan doğrulama
- [x] `api/tools/calibration` komutu (`calibrate.sh`, `CalibrationCli`; mock sağlayıcılarla ffmpeg'li gerçek çalıştırma denendi)
- [ ] 30 kayıt × 2 eğitmen (kullanıcı tarafında)
