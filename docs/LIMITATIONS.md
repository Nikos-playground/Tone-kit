# Platform kısıtları ve sınırlar

Bu belge ToneKit'in yapamadıklarını ve nedenlerini açıkça belgeler.

## Android efekt servisi

- `DynamicsProcessing` yalnızca ses oturumuna erişilebildiğinde etkilidir.
- Bazı uygulamalar kendi `AudioEffect` zincirini yönetir veya oturum açığa çıkarmaz.
- YouTube, bazı tarayıcılar, DRM'li oynatıcılar ve bazı oyunlar efekt servisinden etkilenmeyebilir.
- Global/session 0 efekti her cihaz/ROM'da desteklenmez; durum satırında `Global oturum: desteklenmiyor` görülebilir.
- Harmonik bas/tiz, stereo genişlik, kompresör ve yankı Android efekt API'sinin parçası değildir; bu nedenle efekt servisinde uygulanmaz.

## Sistem yakalama

- `AudioPlaybackCapture` Android 10+ deneysel bir yoldur.
- Yakalama izni kullanıcı tarafından her oturumda onaylanır.
- `ALLOW_CAPTURE_BY_NONE` veya DRM korumalı içerikler sessiz yakalanabilir.
- Orijinal ses susturulmadığı için çift ses oluşabilir. `ALARM` çıkışı seçeneği bunu test etmek içindir; medya sesini kısmanız gerekebilir.
- Gecikme hedefi 256 karelik blok (~5 ms @48 kHz)'tür; cihaz tamponlarına bağlı olarak değişir.
- Yakalama ve efekt servisi aynı anda açılmamalıdır.

## Android Auto

- Android Auto, normal telefon uygulamalarını araç ekranına taşımaz.
- Araç ekranında görünmek için `MediaBrowserService` tabanlı bir medya/car uygulaması gerekir. ToneKit şu an bu tür bir uygulama değildir.
- Araç modunda efekt servisi global oturumu yeniden kurmayı dener; bu desteklenen yollarda şansı artırır, garanti vermez.
- Android Auto projeksiyonunda sistem yakalama genellikle uygun değildir.

## iOS

- iOS'ta başka uygulamaların sesi işlenemez.
- `tonekit_core.h` gelecekteki iOS ön yüzü için paylaşılan çekirdek olarak tasarlanmıştır; henüz iOS uygulaması yoktur.

## Özgünlük

- Proje bağımsız geliştirilmiştir.
- Kapalı kaynak eklenti/binary/disassembly/preset/görsel kopyalanmaz.
- Benzer efekt adları (EQ, kompresör, reverb, enhancer vb.) ses DSP alanında yaygındır; ToneKit bunları kendi koduyla uygular.
- Üçüncü taraf kod veya varlık eklerseniz kaynağı ve lisansı belgelendirin.

## Güvenlik / gizlilik

- Ses verisi cihaz dışına gönderilmez; ağ izni yoktur.
- Ayarlar yalnızca cihaz üzerindeki `SharedPreferences` içinde saklanır.
- Ekran yakalama izni yalnızca kullanıcı açıkça onayladığında alınır.
