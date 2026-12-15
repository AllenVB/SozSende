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
    home: 'Provaya başlamak için hazırlanıyoruz.',
    lessons: 'Ders yolu yakında burada.',
    history: 'Denemelerin burada görünecek.',
    settings: 'Ayarlar yakında burada.',
  },
} as const;

export type Translations = typeof tr;
