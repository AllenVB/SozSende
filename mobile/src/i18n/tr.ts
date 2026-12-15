/**
 * Every user-visible string lives here (SPEC 0.6). Native permission strings
 * are read from this file by app.config.ts as well.
 */
export const tr = {
  appName: 'prova',
  beta: 'beta',
  common: {
    loading: 'Yükleniyor…',
    retry: 'Tekrar dene',
    error: 'Bir şeyler ters gitti. Lütfen tekrar dene.',
    offline: 'İnternet bağlantısı yok. Kayıtların telefonda saklanıyor, bağlantı gelince gönderebilirsin.',
    empty: 'Henüz burada bir şey yok.',
    cancel: 'Vazgeç',
    continue: 'Devam et',
    save: 'Kaydet',
    close: 'Kapat',
    skip: 'Atla',
    back: 'Geri',
    notMeasured: 'ölçülmedi',
  },
  permissions: {
    microphone:
      'Prova cevaplarını kaydedip puanlayabilmek için mikrofonunu kullanır. Kayıt yalnızca sen başlattığında alınır.',
    camera:
      'İsteğe bağlı kamera modunda göz teması ve kadrajı telefonunda ölçmek için ön kamerayı kullanır. Görüntü kaydedilmez ve telefondan çıkmaz.',
  },
  tabs: {
    home: 'Ana sayfa',
    lessons: 'Dersler',
    history: 'Geçmiş',
    settings: 'Ayarlar',
  },
  status: {
    title: 'Sunucu durumu',
    up: 'Bağlı',
    degraded: 'Kısmen çalışıyor',
    down: 'Bağlanılamadı',
    version: (v: string) => `Sürüm ${v}`,
  },
  placeholder: {
    lessons: 'Ders yolu yakında burada.',
    settings: 'Ayarlar yakında burada.',
  },
  home: {
    greeting: 'Bugün ne çalışalım?',
    readingTitle: 'Sesli okuma',
    readingBody: 'Kısa bir metni sesli oku; doğruluk, netlik, akıcılık ve hızına bak.',
    readingCta: 'Okumaya başla',
    pending: (n: number) => `${n} kayıt gönderilmeyi bekliyor.`,
    sendPending: 'Şimdi gönder',
  },
  session: {
    starting: 'Hazırlanıyor…',
    failed: 'Sunucuya ulaşılamadı. İnternet bağlantını kontrol edip tekrar dene.',
  },
  consent: {
    title: 'Ses kaydın nasıl işlenir?',
    intro:
      'Okuman veya cevabın puanlanabilmesi için ses kaydın sunucumuza gönderilir ve aşağıdaki hizmet sağlayıcılarla yazıya dökülür.',
    processorsTitle: 'Veriyi işleyen hizmetler',
    noProcessors: 'Şu an yalnızca deneme (test) hizmetleri kullanılıyor; veri dışarı gönderilmiyor.',
    retention: 'Ham ses kaydın 30 gün sonra otomatik silinir. İstediğin an tek tek ya da tamamen silebilirsin.',
    version: (v: string) => `Metin sürümü: ${v}`,
    accept: 'Kabul ediyorum',
    decline: 'Şimdi değil',
    declinedInfo: 'Onay vermeden kayıt puanlanamaz. Onayı daha sonra Ayarlar’dan verebilirsin.',
    micTitle: 'Mikrofon izni',
    micBody: 'Şimdi telefonun mikrofon iznini soracak. Kayıt yalnızca sen başlattığında alınır.',
    micAsk: 'Mikrofon iznini ver',
    micDenied: 'Mikrofon izni verilmedi. Telefonun Ayarlar > Prova bölümünden açabilirsin.',
    openSettings: 'Ayarları aç',
  },
  reading: {
    title: 'Sesli okuma',
    level: (n: number) => `Seviye ${n}`,
    levelNames: { 1: 'Kolay', 2: 'Orta', 3: 'Zor' } as Record<number, string>,
    words: (n: number) => `${n} kelime`,
    draft: 'Taslak metin',
    instructions: 'Hazır olduğunda kayda başla ve metni doğal hızında, net bir sesle oku.',
  },
  recorder: {
    start: 'Kayda başla',
    stop: 'Bitir',
    recording: 'Kaydediliyor',
    elapsed: (s: number, max: number) => `${s} / ${max} sn`,
    tooShort: (min: number) => `Kayıt en az ${min} saniye olmalı. Tekrar dene.`,
    autoStopped: 'Süre doldu, kayıt durduruldu.',
    failed: 'Kayıt başlatılamadı. Mikrofon iznini kontrol et.',
    startHint: 'Mikrofonla kaydı başlatır',
    stopHint: 'Kaydı bitirir ve gönderir',
  },
  attempt: {
    waitingTitle: 'Kaydın inceleniyor',
    stages: {
      QUEUED: 'Sırada bekliyor',
      CONVERTING: 'Ses hazırlanıyor',
      TRANSCRIBING: 'Konuşma yazıya dökülüyor',
      SCORING: 'Puan hesaplanıyor',
      EVALUATING: 'Cevabın değerlendiriliyor',
      DONE: 'Tamamlandı',
    } as Record<string, string>,
    uploading: 'Kayıt gönderiliyor',
    queuedOffline: 'İnternet yok. Kaydın telefonda saklandı; bağlantı gelince otomatik gönderilecek.',
    slow: 'Bu beklenenden uzun sürdü. Ayrılabilirsin, sonuç hazır olunca Geçmiş’te görünecek.',
    leave: 'Sonra bakarım',
    failedTitle: 'Analiz yapılamadı',
    failureReasons: {
      TOO_SHORT: 'Konuşma çok kısaydı. En az birkaç saniye konuşmalısın.',
      TOO_FEW_WORDS: 'Yeterince kelime anlaşılamadı. Daha yakından ve net konuşmayı dene.',
      TOO_NOISY: 'Ortam çok gürültülüydü. Daha sessiz bir yerde tekrar dene.',
      AUDIO_UNREADABLE: 'Ses dosyası okunamadı. Lütfen tekrar kaydet.',
      ANALYSIS_FAILED: 'Sunucuda bir sorun oluştu. Lütfen daha sonra tekrar dene.',
    } as Record<string, string>,
    notCounted: 'Bu deneme günlük hakkından düşülmedi.',
    tryAgain: 'Tekrar kaydet',
  },
  result: {
    title: 'Sonucun',
    total: 'Toplam puan',
    betaNote: 'Puanlar beta: henüz eğitmen değerlendirmeleriyle kalibre edilmedi, yaklaşık kabul et.',
    criteriaTitle: 'Ölçütler',
    priorityTitle: 'Önce şunu düzelt',
    markedTitle: 'Metin üzerinde',
    legend: 'Yeşil: doğru • Turuncu: farklı okundu • Üstü çizili: atlandı • [köşeli]: fazladan',
    transcriptTitle: 'Senin söylediğin',
    criteria: {
      ACCURACY: 'Doğruluk',
      CONTENT: 'İçerik',
      CLARITY: 'Netlik (beta)',
      FLUENCY: 'Akıcılık',
      TEMPO: 'Hız',
      CAMERA: 'Kamera',
    } as Record<string, string>,
    tempoLabels: { SLOW: 'yavaş', GOOD: 'iyi', FAST: 'hızlı' } as Record<string, string>,
    playback: 'Kaydını dinle',
    stopPlayback: 'Durdur',
    delete: 'Bu denemeyi sil',
    deleteConfirmTitle: 'Deneme silinsin mi?',
    deleteConfirmBody: 'Puan, metin ve ses kaydı kalıcı olarak silinir. Bu geri alınamaz.',
    deleteConfirm: 'Sil',
    again: 'Tekrar oku',
  },
  fixes: {
    SKIPPED_WORDS: (p: FixParams) =>
      `${num(p.count)} kelimede sorun var; özellikle atlanan kelimeler${examples(p)}. Satırı parmağınla takip ederek oku.`,
    WRONG_WORDS: (p: FixParams) =>
      `${num(p.count)} kelimede sorun var; bazı kelimeler farklı okundu${examples(p)}. Acele etmeden, kelimenin sonunu da söyle.`,
    INSERTED_WORDS: (p: FixParams) =>
      `Metinde olmayan ${num(p.count)} kelime eklendi. Yalnızca yazanı okumaya odaklan.`,
    SPEAK_CLEARER: () => 'Kelimeleri daha net söyle: ağzını biraz daha aç ve hece sonlarını yutma.',
    FILLER_WORDS: (p: FixParams) =>
      `“${String(p.word ?? '')}” kelimesini ${num(p.count)} kez kullandın. Onun yerine kısa bir sessiz duraklama yap.`,
    FILLER_SOUNDS: (p: FixParams) =>
      `${num(p.count)} kez “ıı/eee” gibi dolgu sesi çıktı. Düşünürken sessizce dur; sessizlik doğal görünür.`,
    LONG_PAUSES: (p: FixParams) =>
      `${num(p.count)} uzun duraklama var. Cümle sonlarında nefes al, cümle ortasında durmamaya çalış.`,
    REPETITIONS: (p: FixParams) => `${num(p.count)} kelimeyi art arda tekrarladın. Cümleye başlamadan önce kısa bir an düşün.`,
    TOO_FAST: (p: FixParams) =>
      `Saniyede ${num(p.rate)} hece konuştun; hedef ${num(p.min)}–${num(p.max)}. Biraz yavaşla, virgüllerde kısa dur.`,
    TOO_SLOW: (p: FixParams) =>
      `Saniyede ${num(p.rate)} hece konuştun; hedef ${num(p.min)}–${num(p.max)}. Biraz daha akıcı ve hızlı oku.`,
    CONTENT_RELEVANCE: () => 'Cevabın soruya tam odaklanmıyor. İlk cümlede soruyu doğrudan yanıtla.',
    CONTENT_EXAMPLE: () => 'Somut bir örnek ekle: durum, ne yaptığın ve sonuç (mümkünse rakamla).',
    CONTENT_STRUCTURE: () => 'Cevabı düzenle: önce ana fikir, sonra örnek, en sonda kısa bir sonuç.',
    CONTENT_ROLEFIT: () => 'Cevabı başvurduğun role bağla: bu deneyim o işte sana nasıl yardım eder?',
    CONTENT_CONCISION: () => 'Daha kısa ve öz anlat; tekrar eden cümleleri çıkar.',
    CAMERA_GAZE: (p: FixParams) => `Sürenin %${num(p.percent)}’inde kameraya baktın. Lense daha sık bak.`,
    CAMERA_STABILITY: () => 'Başını daha sabit tut; telefonu bir yere dayayabilirsin.',
    CAMERA_FRAMING: () => 'Yüzünü kadrajın ortasında tut; telefonu göz hizasına getir.',
    fallback: () => 'Bu denemede öne çıkan tek bir sorun yok. Aynı metni bir kez daha oku ve farkı gör.',
  },
  history: {
    title: 'Geçmiş',
    empty: 'Henüz deneme yok. İlk okumanı yaptığında burada görünecek.',
    types: { READING: 'Sesli okuma', INTERVIEW: 'Mülakat', LESSON: 'Ders' } as Record<string, string>,
    statuses: {
      CREATED: 'Gönderilmedi',
      UPLOADED: 'Sırada',
      PROCESSING: 'İnceleniyor',
      COMPLETED: 'Tamamlandı',
      INSUFFICIENT_AUDIO: 'Yetersiz ses',
      FAILED: 'Başarısız',
    } as Record<string, string>,
    more: 'Daha fazla göster',
  },
  errors: {
    DAILY_LIMIT: 'Bugünkü analiz hakkın doldu. Yarın tekrar deneyebilirsin.',
    ACCOUNT_REQUIRED: 'Ücretsiz deneme hakkın bitti. Devam etmek için hesap oluştur.',
    CONSENT_REQUIRED: 'Kaydın puanlanabilmesi için ses işleme onayı gerekiyor.',
  } as Record<string, string>,
} as const;

export type FixParams = Record<string, unknown>;

function num(v: unknown): string {
  return typeof v === 'number' ? v.toLocaleString('tr-TR') : String(v ?? '');
}

function examples(p: FixParams): string {
  const list = Array.isArray(p.examples) ? p.examples.filter((x): x is string => typeof x === 'string') : [];
  return list.length > 0 ? ` (${list.map((w) => `“${w}”`).join(', ')})` : '';
}

export type Translations = typeof tr;
