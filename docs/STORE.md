# Mağaza metinleri ve gizlilik etiketleri

> Marka adı henüz kesin değil (`APP_NAME`); aşağıda "Prova" geçici ad. Fiyatlar App Store Connect'te belirlenir, metinde yazılmaz.

## App Store metinleri (tr)

- **Ad (30):** Prova: Mülakat ve Diksiyon
- **Alt başlık (30):** Konuş, dinle, puanını gör
- **Tanıtım metni (170):** Mülakata hazırlanırken cevaplarını sesli prova et. Netlik, akıcılık, hız ve içerik için anlaşılır geri bildirim al; en çok kazandıracak tek düzeltmeyle başla.
- **Anahtar kelimeler (100):** mülakat,iş görüşmesi,diksiyon,konuşma,tekerleme,sunum,özgüven,kariyer,staj,ses
- **Açıklama:**

  Prova, iş görüşmesine hazırlanan herkes için Türkçe konuşma koçudur.

  • Mülakat provası: Hedef rolüne ve deneyimine göre seçilen sorulara sesli cevap ver. Düşünme süresi, kayıt ve sonra puan.
  • Anlaşılır geri bildirim: Netlik, akıcılık, konuşma hızı ve cevabın içeriği ayrı ayrı puanlanır; "eee" gibi dolgu sesleri, uzun duraklamalar ve tekrarlar işaretlenir. Her denemede en önemli tek düzeltme önerilir.
  • İçerik değerlendirmesi: Cevabın soruya uygunluğu, somut örnek, düzen ve öz anlatım açısından incelenir; senin cümlelerinden alıntıyla ne iyi gitti, ne geliştirilebilir gösterilir.
  • Ders yolu: Nefes ve ses, zor sesler, tekerlemeler, metin okuma, serbest konuşma ve cevap kurma üniteleri. Zayıf olduğun kritere göre ders önerisi ve tekrar planı.
  • İlerleme: Günlük seri, kriter bazında gelişim grafiği, ilk ve son denemeni karşılaştırma.
  • İsteğe bağlı kamera: Göz teması ve kadraj telefonunda ölçülür; görüntü kaydedilmez, telefondan çıkmaz.

  Gizlilik: Ses kaydın yalnızca senin onayınla işlenir, ham kayıtlar 30 gün sonra silinir; kayıtlarını ya da hesabını uygulamanın içinden istediğin an silebilirsin.

  Premium abonelik günlük analiz sınırını kaldırır. Abonelik, dönem bitmeden en az 24 saat önce iptal edilmezse otomatik yenilenir; App Store hesap ayarlarından yönetilir.

  Puanlar bir koçluk aracıdır; resmî bir değerlendirme ya da tıbbi/terapötik bir hizmet değildir.

- **Yenilikler (ilk sürüm):** İlk sürüm: mülakat provası, sesli okuma, ders yolu ve ilerleme takibi.
- **Kategori:** Eğitim (ikincil: İş)
- **Gizlilik politikası URL'si / Destek URL'si:** ⬜ belirlenecek

## Gizlilik etiketleri (App Store Connect "App Privacy")

İzleme (tracking): **Hayır** — reklam yok, veri komisyoncusu yok, IDFA kullanılmıyor.

| Veri türü (Apple adı) | Toplanıyor mu | Amaç | Kimliğe bağlı | Not |
|---|---|---|---|---|
| Contact Info › Email Address | Evet (e-postayla giriş) | App Functionality | Evet | Loglanmaz |
| User Content › Audio Data | Evet | App Functionality | Evet | STT sağlayıcısına gider; 30 gün sonra silinir |
| User Content › Other User Content | Evet (cevap metni, puanlar) | App Functionality | Evet | YZ değerlendiricisine gider |
| Identifiers › User ID | Evet | App Functionality | Evet | Sunucu UUID'si; RevenueCat müşteri kimliği olarak da kullanılır |
| Purchases › Purchase History | Evet | App Functionality | Evet | RevenueCat/Apple |
| Usage Data › Product Interaction | Evet (deneme geçmişi, ders ilerlemesi, seri) | App Functionality | Evet | Analitik SDK yok |
| Diagnostics › Crash Data | Evet (DSN verilirse) | App Functionality | Hayır | Sentry; `scrubEvent` kullanıcıyı, istek gövdesini, konsol çıktısını ve URL sorgularını siler |
| Diagnostics › Performance Data | Hayır | | | `tracesSampleRate: 0` |
| Sensitive Info / Health / Location / Contacts | Hayır | | | |
| Kamera görüntüsü | **Toplanmıyor** | | | Cihazda işlenir; sunucuya yalnız 4 sayısal oran gider (Product Interaction kapsamında) |

İzin metinleri (Info.plist): `NSMicrophoneUsageDescription`, `NSCameraUsageDescription` → `mobile/src/i18n/tr.ts` `permissions`.
