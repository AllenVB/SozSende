# App Store inceleme kontrol listesi

Kaynak: App Store Review Guidelines, developer.apple.com/app-store/review/guidelines (okunma tarihi 2026-12-16; sayfa "Last Updated: October 16, 2026" diyor). 1.x–4.7 metnin kendisinden, 4.8 ve 5.1.x maddeleri bir özetten okundu: **gönderimden önce 4.8 ve 5.1.1–5.1.3'ün tam metni yeniden okunmalı.**

Durum: ✅ kodda var · 🟡 kısmen / doğrulanmadı · ⬜ gönderim öncesi elle yapılacak

## 1. Güvenlik ve içerik

| Madde | Gereken | Durum |
|---|---|---|
| 1.1.6 Yanlış bilgi | Puanların "kesin/sertifikalı" olduğu söylenmemeli. Sonuç ekranında "beta" rozeti ve açıklaması var; mağaza metni "koç" dilinde. | ✅ |
| 1.2 Kullanıcı içeriği | Kullanıcılar arası paylaşım yok → uygulanmaz. Paylaşım eklenirse filtre/şikâyet/engelleme gerekir. | ✅ (yok) |
| 1.5 Geliştirici bilgisi | Uygulama içinde ve Support URL'de çalışan iletişim yolu. | ⬜ Destek e-postası/URL'si belirlenmedi |
| 1.6 Veri güvenliği | Kayıtlar özel bucket'ta, imzalı kısa ömürlü URL; erişim yalnız sahibine (AuthorizationIT). | ✅ |

## 2. Performans

| Madde | Gereken | Durum |
|---|---|---|
| 2.1(a) Eksiksizlik | Canlı arka uç, demo hesap, gerçek cihazda test, yer tutucu içerik yok. | ⬜ İçerik `DRAFT` (diksiyon eğitmeni onayı bekliyor); demo hesap açılmadı; cihaz testi yapılmadı |
| 2.1(b) Satın alımlar | IAP ürünleri App Store Connect'te tamam ve inceleme ekibine görünür; bulunamıyorsa notta açıkla. | ⬜ Ürünler oluşturulmadı |
| 2.3.1(a) İnceleme notları | Yeni özellikleri somut anlat (aşağıdaki taslak). | 🟡 Taslak aşağıda |
| 2.3.2 / 2.3.3 / 2.3.7 Meta veri | Ekran görüntüleri uygulama kullanımda; meta veri gerçek deneyimle aynı; gizlilik bilgisi doğru. | ⬜ Ekran görüntüleri yok; gizlilik etiketleri `STORE.md` |
| 2.3.6 Yaş derecelendirmesi | Dürüst yanıt (kullanıcı içeriği yok, YZ metin üretiyor). | ⬜ |
| 2.5.4 Arka plan | Yalnız yerel günlük hatırlatma; arka planda ses/konum yok. | ✅ |
| 2.5.14 Kayıt göstergesi | Mikrofon/kamera için açık izin ve görünür gösterge: kayıtta "● Kaydediliyor" + süre; kamerada canlı önizleme. | ✅ |
| 2.5.19 Gizli özellik | Yok. | ✅ |

## 3. İş

| Madde | Gereken | Durum |
|---|---|---|
| 3.1.1 Uygulama içi satın alma | Kilit açan her şey IAP ile; başka ödeme yolu/bağlantısı yok. Geri yükleme düğmesi. | ✅ RevenueCat + StoreKit; "Satın alımları geri yükle" paywall'da; Ayarlar'daki abonelik kartı ücretsiz kullanıcıyı paywall'a götürür. Paywall yalnız gerçekten değişen şeyi vaat eder (günlük analiz sınırı) |
| 3.1.2(a) Abonelik değeri | Süregelen değer (yeni sorular, dersler, sınırsız analiz); en az 7 gün; kullanıcının tüm cihazlarında geçerli. | 🟡 Abonelik hesaba bağlı (sunucu kontrolü) → tüm cihazlarda geçerli. Süre App Store Connect'te ≥ 7 gün seçilmeli |
| 3.1.2(b) Yükseltme/düşürme | Aynı şeyin iki çeşidine yanlışlıkla abone olunamamalı: aylık/yıllık aynı abonelik grubunda olmalı. | ⬜ App Store Connect'te tek grup |
| 3.1.2(c) Satın alma öncesi bilgi | Fiyat, süre, içerik, otomatik yenileme, iptal yolu, EULA ve gizlilik bağlantısı. | 🟡 Paywall metni var; gizlilik bağlantısı yalnız `EXPO_PUBLIC_PRIVACY_URL` verilirse görünür → yayında zorunlu |

Not: Misafirler abone olamıyor, önce giriş istenir (abonelik hesaba bağlı, cihazlar arası geçerli olsun diye). İnceleme notunda bunun gerekçesi yazılmalı; reddedilirse misafir alımı (RevenueCat anonim kimlik + birleştirme) eklenmeli.

## 4. Tasarım

| Madde | Gereken | Durum |
|---|---|---|
| 4.5.4 Bildirimler | Uygulama bildirimsiz çalışır; bildirimde hassas veri yok; tanıtım bildirimi yok. Hatırlatma ayarlardan açılıp kapanır. | ✅ |
| 4.7 Sohbet botu / YZ | Serbest sohbet yok; YZ yalnızca kullanıcının kendi cevabına geri bildirim üretiyor. 4.7.1 kapsamına girmediği inceleme notunda söylenmeli. | 🟡 |
| 4.8 Giriş hizmetleri | Sign in with Apple + e-posta. Başka sosyal giriş eklenirse Apple ile giriş zaten var. | ✅ |

## 5. Gizlilik

| Madde | Gereken | Durum |
|---|---|---|
| 5.1.1(i) Gizlilik politikası | App Store Connect'te ve uygulamada bağlantı; toplanan veri, kullanım, üçüncü taraflar (Azure, Anthropic, RevenueCat, Sentry, Apple), saklama, silme, rızayı geri alma. | 🟡 Taslak `legal/GIZLILIK_POLITIKASI.md`; yayınlanmış URL yok |
| 5.1.1(ii) İzin | Veri toplanmadan önce rıza; ücretli özellik izne bağlanmamalı; izin metinleri açık. | ✅ İlk gönderimden önce açık rıza ekranı, sürüm + tarih saklanıyor; Ayarlar'dan geri alınır. Kamera isteğe bağlı |
| 5.1.1(iii) Veri en aza indirme | Yalnız gereken veri. Kamera görüntüsü cihazda kalır, sunucuya 4 oran gider. | ✅ |
| 5.1.1(v) Hesap | Misafir modu; uygulama içinden hesap silme (depodaki sesler dahil). Apple ile girişte silmede Apple token iptali. | 🟡 Silme var. Apple'a bağlı hesapta uygulama Apple'dan yeni yetki kodu alır, sunucu `/auth/token` + `/auth/revoke` ile iptal eder, sonra siler (`PROVA_APPLE_REVOKER=apple`). Testler sahte Apple sunucusuna karşı; **gerçek Apple ile denenmedi** (anahtar ve cihaz gerekir) |
| 5.1.2(i) Üçüncü taraf YZ ile paylaşım | Kişisel verinin üçüncü taraf YZ ile paylaşıldığı açıkça söylenmeli ve önce izin alınmalı. | ✅ Rıza ekranı sağlayıcıları adıyla listeler (sunucudan gelir) |
| 5.1.3 Sağlık | Uygulanmaz; uygulama tıbbi/terapi aracı olarak tanıtılmamalı ("ses terapisi", "kekemelik tedavisi" deme). | ✅ metinlerde yok |

## Gönderim öncesi yapılacaklar

1. ⬜ Gerçek iPhone'da EAS development build: kayıt, kamera (Faz 4 denemesi), bildirim, satın alma/iptal/geri yükleme (sandbox hesabıyla).
2. ⬜ App Store Connect: abonelik grubu, aylık/yıllık ürün, RevenueCat'te `premium` entitlement ve "current" offering; RevenueCat webhook'u `POST /v1/webhooks/revenuecat` + Authorization değeri.
3. 🟡 Sign in with Apple token iptali kodda var. developer.apple.com → Keys'te Sign in with Apple anahtarı oluşturulmalı; `PROVA_APPLE_REVOKER=apple`, `PROVA_APPLE_TEAM_ID`, `PROVA_APPLE_KEY_ID`, `PROVA_APPLE_PRIVATE_KEY` verilip gerçek cihazda bir Apple hesabı silinerek denenmeli (Apple ID → Uygulamalar listesinden uygulamanın kalktığı görülmeli).
4. ⬜ Gizlilik politikası ve KVKK metinleri hukukçu onayı → yayınlanmış URL → `EXPO_PUBLIC_PRIVACY_URL`.
5. ⬜ İçeriğin (`DRAFT`) diksiyon eğitmeni onayı.
6. ⬜ Demo hesap (e-posta kodu gerektirmeyen bir inceleme yolu ya da inceleme ekibi için sabit kodlu hesap — güvenli tasarlanmalı).
7. ⬜ Ekran görüntüleri, yaş derecelendirmesi, destek URL'si.

## İnceleme notu taslağı (2.3.1)

> Uygulama Türkçe mülakat provası ve konuşma koçudur. Misafir olarak açılır; ilk kayıttan önce ses kaydının hangi hizmetlere (Microsoft Azure AI Speech: konuşmayı yazıya dökme, Anthropic Claude: cevap içeriğine geri bildirim) gönderileceğini anlatan bir rıza ekranı gösterilir. Kamera isteğe bağlıdır; görüntü telefonda Apple Vision ile işlenir, sunucuya yalnızca dört oran gider, görüntü kaydedilmez. YZ serbest sohbet etmez, yalnızca kullanıcının kendi cevabına yapılandırılmış geri bildirim üretir. Ücretsiz planda günde 8 analiz vardır; Premium abonelik (StoreKit, RevenueCat) bu sınırı kaldırır. Abonelik hesaba bağlıdır, bu yüzden satın almadan önce Apple ile giriş istenir. Paywall: Ayarlar > Abonelik > Premium'a geç. Demo hesap: [doldurulacak].
