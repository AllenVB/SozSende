# Puanlama (scoring v1)

Sürüm: `2026.12-v1`. Ağırlıklar ve eşikler `api/src/main/resources/scoring/scoring-v1.json` dosyasındadır;
kod yalnızca bu dosyayı okur. Her sonuçla birlikte `scoring_version` saklanır. Kod: `com.prova.scoring`
(Spring, IO, saat ve rastgelelik içermez; `ScoringPurityTest` bunu korur). Aynı girdi her zaman aynı puanı verir.

**Bütün puanlar betadır.** Eğitmen puanlarıyla kalibrasyon (SPEC 12) yapılana kadar uygulama “beta” etiketi gösterir.

## Akış

1. Telefon m4a (AAC, mono) kaydeder, imzalı URL ile depolamaya yükler, `submit` çağırır.
2. İş kuyruğu (`analysis_jobs`, `FOR UPDATE SKIP LOCKED`) işi alır; en fazla 3 deneme, bekleme 10 sn × 4ⁿ.
   Okunamayan ses (`AUDIO_UNREADABLE`) tekrar denenmez.
3. ffmpeg → 16 kHz mono 16-bit WAV.
4. VAD (20 ms çerçeve): enerji eşiği `max(-45 dB, min(gürültü p10 + 10 dB, p95 − 6 dB))` ve
   sıfır geçiş oranı ≤ 0,30. 80 ms'den kısa boşluklar birleştirilir, 60 ms'den kısa parçalar atılır.
   SNR = konuşma çerçeveleri p90 − konuşma dışı çerçeveler medyanı; en az 200 ms konuşma dışı ses yoksa SNR bilinmez
   (gürültü nedeniyle reddedilmez).
5. STT (mock veya Azure `tr-TR`), kelime + zaman + güven.
6. Ölçümler → yeterlilik kontrolü → (mülakatta) içerik değerlendirmesi → puan.

## Metin normalleştirme

Türkçe küçük harf (`Locale("tr")`: I→ı, İ→i), noktalama ve kesme işareti atılır, şapka katlanır (â→a),
sayılar yazıya çevrilir (`2024'te` → `iki bin yirmi dörtte`, `%15` → `yüzde on beş`, `3,5` → `üç virgül beş`,
`15.` + küçük harf → `on beşinci`). Tire kelimeyi ikiye böler. Hece sayısı = ünlü sayısı.

## Yeterli ses (SPEC 4.3)

Sırayla kontrol edilir, ilk tutan sebep döner:

| Sebep | Koşul |
|---|---|
| `TOO_NOISY` | SNR < 6 dB |
| `TOO_FEW_WORDS` | dolgu sesleri hariç < 5 kelime |
| `TOO_SHORT` | konuşma süresi (ilk kelime başı → son kelime sonu) < 3 sn |

Yetersiz denemeler puan almaz ve günlük haktan düşülmez.

## Kriterler

Toplam = Σ(kriter puanı × ağırlık) / Σ(ağırlık); her kriter önce 1 ondalığa yuvarlanır, toplam da
1 ondalığa `HALF_UP` yuvarlanır. Ölçülemeyen kriter (`score: null`, ekranda “ölçülmedi”) hem paydan hem
paydadan çıkar.

| Kriter | Okuma | Mülakat |
|---|---|---|
| Doğruluk (ACCURACY) | 35 | – |
| İçerik (CONTENT) | – | 35 |
| Netlik (CLARITY, beta) | 30 | 15 |
| Akıcılık (FLUENCY) | 20 | 25 |
| Hız (TEMPO) | 15 | 10 |
| Kamera (CAMERA) | – | 15 (kamera kapalıysa ölçülmedi) |

### Doğruluk

Beklenen ve tanınan kelimeler kelime düzeyinde Levenshtein ile hizalanır; eşit maliyetli yollar arasında
en çok eşleşmeyi veren seçilir. `doğruluk = eşleşen / beklenen × 100`. Dolgu sesleri hizalamaya girmez.

### Netlik (beta)

Tanınan kelimelerin ortalama STT güveni `c`: `c ≤ 0,50 → 0`, `c ≥ 0,95 → 100`, arası doğrusal.
Azure kelime başına güven vermediği için her kelime kendi cümlesinin güvenini alır.

### Akıcılık

100'den düşülür, alt sınır 0. Oranlar **dakika başına**, `dakika = max(konuşma süresi, 1 dk)`:

| Ceza | Miktar |
|---|---|
| Dolgu sesi (ıı, eee, hım…) | 4 / adet / dk |
| Dolgu kelimesi (yani, şey, işte, hani, aslında) | dakikada 2'yi aşan her adet için 3 |
| Uzun duraklama | 3 / adet / dk (okumada ≥ 0,7 sn, mülakatta ≥ 2,0 sn) |
| Tekrar (aynı kelime art arda) | 3 / adet / dk; ikilemeler (yavaş yavaş, güzel güzel…) hariç |

Okumada noktalama sonrasındaki duraklama ceza almaz. İki kelime arasında 250 ms'den uzun **sesli**
boşluk (VAD ses var ama STT kelime yok) dolgu sesi sayılır ve duraklama sayılmaz.

### Hız

`hece/sn = hece sayısı / konuşma süresi`. Hedef aralık okumada 4,0–6,0, mülakatta 3,5–6,0. Aralık içinde
100; dışında aralığa uzaklığın her 0,1'i için 4 puan düşülür. Etiket: `SLOW` / `GOOD` / `FAST`.

### İçerik (mülakat)

Değerlendirici 5 başlığın her birine 0–20 verir (ilgililik, örnek, yapı, rol uyumu, kısalık); toplam 100.
Kanıt cümlesi cevapta geçmeyen öneriler atılır (Faz 2).

### Kamera (Faz 4)

Göz teması %50, baş sabitliği %25, kadraj %25. Gülümseme yalnızca bilgi amaçlıdır, puana girmez.

Oranlar telefonda hesaplanır (`mobile/src/lib/camera.ts`), saniyede ~5 örnek, yalnız kayıt sürerken:

| Oran | Örnek başına koşul |
|---|---|
| `gazeRatio` | Yüz bulundu, \|yaw\| ≤ 15°, \|pitch\| ≤ 15°, göz bebeği yatay sapması ≤ 0,35 (bebek bulunamazsa yalnız baş pozu) |
| `framingRatio` | Yüz merkezi kenarlardan %15 içeride, yüz genişliği karenin %18–80'i |
| `headStability` | 1 − (ardışık örnekler arası ortalama yaw/pitch/roll değişimi / 8°), 0–1 |
| `smileRatio` | Ağız köşeleri dudak ortasının üstünde olan örneklerin payı (bilgi) |

Ölçülmedi sayılır (puana girmez, 0 verilmez): 15'ten az örnek (~3 sn) ya da yüz örneklerin %30'undan azında bulunduysa. Eşikler cihaz kalibrasyonuna kadar ilk tahmindir.

## Dersler (SPEC 7)

| Ders türü | Puanlama |
|---|---|
| `SUSTAINED_VOICE` (ünite 1, sabit "aaa") | STT yok. `VOICE` = 0,6 × süre + 0,4 × sabitlik. Süre = min(1, en uzun kesintisiz sesli bölüm / 12 sn) × 100. Sabitlik = max(0, 1 − ses yüksekliği değişim katsayısı / 0,6) × 100. 1 sn'den kısa ses → `TOO_SHORT`, düşük SNR → `TOO_NOISY`. Düzeltme: `VOICE_SHORT` (süre < hedef) yoksa `VOICE_UNSTEADY` (sabitlik < 80). |
| `READ_TEXT` | Okuma tablosu (doğruluk, netlik, akıcılık, hız); beklenen metin dersin içeriği. |
| `FREE_SPEECH` | Mülakat tablosu, içerik ve kamera ölçülmez; netlik, akıcılık, hız yeniden ağırlıklandırılır. |
| `ANSWER` | Mülakat tablosu; soru dersin içeriği, rol profilden (yoksa Genel İK). |

70 ve üstü dersi geçirir (`lessonPassScore`). Geçemeyen dersin `review_at` değeri ertesi gün (İstanbul) olur; geçince temizlenir. En iyi puan saklanır.

## Öncelikli düzeltme

Kaybedilen ağırlıklı puanı `(100 − puan) × ağırlık` en büyük olan kriter seçilir; eşitlikte tablo sırası.
API metin değil `code` + `params` döner, Türkçe metin `mobile/src/i18n/tr.ts` içindedir:
`SKIPPED_WORDS`, `WRONG_WORDS`, `INSERTED_WORDS`, `SPEAK_CLEARER`, `FILLER_WORDS{word,count}`,
`FILLER_SOUNDS`, `LONG_PAUSES`, `REPETITIONS`, `TOO_FAST`/`TOO_SLOW{rate,min,max}`,
`CONTENT_<BAŞLIK>`, `CAMERA_GAZE`/`CAMERA_STABILITY`/`CAMERA_FRAMING{percent}`.

## Spesifikasyon örnekleri

`ScorerTest` SPEC 4.1 örneklerini doğrular: 82,5 / 74,7 / 75,5.

## Bilinen sınırlar

- Puanlar eğitmenlerle kalibre edilmedi (beta).
- Netlik STT güvenine dayanır; telaffuz (fonem) puanı yoktur. Zor sesler (r/s/ş/ğ) ayrıca ölçülmez.
- “Metin üzerinde” görünümü normalleştirilmiş kelimeleri gösterir (küçük harf, sayılar yazıyla).
- Mock STT gerçek tanıma yapmaz; ipucu metni sesli bölümlerin üzerine yayar. Mock puanları gerçeği temsil etmez.
