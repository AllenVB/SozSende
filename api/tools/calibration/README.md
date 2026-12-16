# Puan kalibrasyonu (SPEC 12)

Uygulamanın puanını diksiyon eğitmenlerinin puanıyla karşılaştırır: kriter bazında ortalama fark ve korelasyon.

## Hazırlık
1. En az **30 kayıt**; her biri **2 eğitmen** tarafından 0–100 puanlanır. Kayıtlar tek klasörde (m4a/wav, ffmpeg'in açtığı her biçim).
2. `scores-template.csv` biçiminde CSV: her satır bir kayıt × bir eğitmen.
   - `mode`: `READING` (`reference` = okuma metni id'si, ör. `rt-1-01`) ya da `INTERVIEW` (`reference` = soru id'si, ör. `q-hr-01`).
   - Puan sütunları (`total`, `accuracy`, `clarity`, `fluency`, `tempo`, `content`) isteğe bağlı; boş bırakılan karşılaştırılmaz. Excel'in `;` ayracı ve ondalık virgülü kabul edilir.
   - Eğitmenlere uygulamanın puanı **gösterilmemeli** (önyargı).
3. Kayıtları alırken konuşanlardan kayıt ve değerlendirme için ayrıca yazılı izin alın (KVKK). Bu klasör depoya **eklenmez**.

## Çalıştırma
Gerçek sağlayıcılarla (mock'ta transkript uydurmadır, sonuç anlamsızdır):

```bash
PROVA_STT_PROVIDER=azure AZURE_SPEECH_KEY=... AZURE_SPEECH_REGION=westeurope \
PROVA_EVALUATOR_PROVIDER=claude ANTHROPIC_API_KEY=... \
api/tools/calibration/calibrate.sh ~/kalibrasyon/kayitlar ~/kalibrasyon/puanlar.csv
```

ffmpeg ve JDK 21 gerekir. Çıktıda yalnız dosya adları ve sayılar vardır; transkript yazılmaz.

## Çıktı
| Sütun | Anlamı |
|---|---|
| `n` | Uygulamanın ve en az bir eğitmenin puanladığı kayıt sayısı |
| `mean diff` | uygulama − eğitmen ortalaması; artı = uygulama cömert |
| `mean \|d\|` | ortalama mutlak fark |
| `r` | uygulama ile eğitmen ortalaması arasındaki Pearson korelasyonu |
| `raters r` | iki eğitmenin kendi arasındaki korelasyon (uygulamadan beklenebilecek üst sınır fikri verir) |

Önerilen hedef (ekip kararı): her kriterde ≥ 30 kayıt, `r ≥ 0,7` ve `mean |d| ≤ 10`. Hedef tutunca `PROVA_SCORES_BETA=false` ile "beta" etiketi kalkar; tutmayan kriterde eşikler `scoring-v*.json`'da yeni sürümle ayarlanır ve araç yeniden çalıştırılır.
