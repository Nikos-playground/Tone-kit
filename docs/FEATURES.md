# Özellikler

Bu belge ToneKit'in kullanıcıya görünen özelliklerini ve bunların hangi modda çalıştığını açıklar.

## Modlar

| Özellik | Efekt servisi | Sistem yakalama | Açıklama |
|---|---:|---:|---|
| 5 bant EQ | Evet | Evet | `DynamicsProcessing` veya C++ biquad'lar ile uygulanır |
| Ön kazanç | Evet | Evet | Giriş kazancı; çıkışta limiter korur |
| Limiter | Evet | Evet | Efekt servisinde Android limiter, capture'da C++ linked limiter |
| Harmonik bas | Hayır | Evet | Düşük bandı doyurup düşük harmonikleri ekler |
| Harmonik tiz | Hayır | Evet | Yüksek bandı doyurup parlaklık/air ekler |
| Stereo genişlik | Hayır | Evet | Mid/side oranı; `%100` değişmez |
| Kompresör | Hayır | Evet | Eşik/oran saldırı/bırakış, soft knee ve makeup |
| Yankı | Hayır | Evet | Schroeder tarzı reverb; mix/size/damp |
| DC blocker | Hayır | Evet | Çok düşük frekansları ve DC ofsetini azaltır |
| Spektrum | Hayır | Evet | 16 log bant, FFT tabanlı görselleştirme altyapısı |
| Bluetooth otomatik preset | Evet | Evet | Ayarlar her iki modda da aynı `SharedPreferences` alanını kullanır |
| Araç modu yeniden bağlama | Evet | Hayır | Global/session 0 efektini yeniden kurar |
| Tanılama metinleri | Kısmi | Evet | Durum satırı ve bildirimde bağlı oturum / dBFS bilgisi |

## Hazır ayarlar

| Preset | Kullanım amacı |
|---|---|
| Dengeli | Nötr başlangıç noktası |
| Bas güçlü | Daha dolgun düşük frekanslar |
| Vokal | Orta bantları öne çıkaran ayar |
| Yolculuk | Daha geniş stereo ve parlak tiz |
| Gece | Daha düşük bas, daha kontrolü seviye |
| Kulaklık | Hafif genişlik ve tiz düzeltmesi |
| Özel 1 / 2 / 3 | Kullanıcının kaydettiği anlık ayarlar |

## Kaydırıcılar

### Dengeleyici

| Etiket | Frekans | Aralık |
|---|---|---|
| Derin bas | 60 Hz | -12…+12 dB |
| Alt bas | 250 Hz | -12…+12 dB |
| Vokal | 1 kHz | -12…+12 dB |
| Parlaklık | 4 kHz | -12…+12 dB |
| Tiz | 12 kHz | -12…+12 dB |
| Ön kazanç | — | -12…+12 dB |

### Çekirdek efektleri

| Etiket | Aralık | Davranış |
|---|---|---|
| Harmonik bas | 0…100% | Doyurma miktarı; yüksek değerler bası daha kalın/agresif yapabilir |
| Harmonik tiz | 0…100% | Tiz parlaklığı; yüksek değerler sertleşebilir |
| Stereo genişlik | 0…200% | `100%` nötr, `0%` mono, `200%` geniş yan kanallar |
| Kompresör | 0…100% | Oran yaklaşık 1…20 arası değişir; `0` kapalı |
| Yankı | 0…100% | Wet/dry karışımı; yüksek değerler mekan hissi artırır |

## Bluetooth otomatik preset

- **Bluetooth bağlanınca otomatik preset** seçeneği açılmalıdır.
- **Bluetooth cihaz / preset eşleştir** ile cihaz adresi → preset eşleştirmesi yapılır.
- Eşleşmeyen cihazlar için varsayılan preset seçilebilir.
- Bağlanınca mevcut ayarların anlık görüntüsü saklanır; bağlantı kopunca geri yüklenir.
- Android 12+ için `BLUETOOTH_CONNECT` izni gerekir.

## Tanılama

- **Test sesi:** 60 Hz, 250 Hz, 1 kHz, 4 kHz ve 12 kHz tonlarını üretir; efektin kendi oturumuna bağlanmasını sağlar.
- **Çekirdeği test et:** C++ çekirdeğin bas/tiz/kompresör/yankı/genişlik değişimini ölçer ve metin raporu gösterir.
- **Yakalama durumu:** `giriş` ve `FX çıkış` dBFS değerlerini yaklaşık 2 kez/saniye günceller. Giriş çok düşükse kaynak uygulama yakalanamıyor olabilir.

## Uygulama içi yardım

`Yakalama ve cihaz` kartındaki **Kullanım / yardım** düğmesi, modlar ve yaygın sorunlar için kısa bir rehber açar. Ayrıntılı belge: [USAGE.md](USAGE.md).
