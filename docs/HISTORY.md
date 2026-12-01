# Geliştirme geçmişi

Bu dosya eski geliştirme notlarının **temizlenmiş ve güncel duruma göre düzeltilmiş** özetidir. Eski, artık geçerli olmayan ifadeler ve dış kaynaklı ürün adları kaldırılmıştır.

## 23 Kasım 2026 — Temel

- Hedef: genel DSP ilkelerine dayanan, bağımsız ve açık kaynaklı bir ses efekti projesi.
- `tonekit_core.h` oluşturuldu: 5 bant EQ, harmonik bas/tiz, stereo genişlik, limiter.
- Karar: başka bir uygulamanın kodu/binary'si/disassembly çıktısı/preset dosyası/görsel varlığı temel alınmayacak; ad, UI ve metinler özgün olacak.

## 23–24 Kasım 2026 — Çekirdek genişlemesi ve Android iskeleti

- Çekirdeğe kompresör, reverb ve FFT spektrum analizi eklendi.
- Android projesinde `EffectService`, `DynamicsProcessing` ile EQ/limiter ve durum bildirimi eklendi.
- `CaptureService` ve JNI köprüsü eklendi: `AudioPlaybackCapture` → C++ çekirdek → `AudioTrack`.
- Bilinen riskler not edildi: yakalama orijinal sesi susturmayabilir; DRM'li içerikler sessiz gelebilir.

## 24 Kasım 2026 — Araç zinciri ve ilk başarılı derleme

- Yerel JDK 17, Gradle 8.7, Android SDK 34, NDK 26.1 ve CMake 3.22.1 kuruldu.
- Gradle wrapper eklendi; GitHub Actions `assembleDebug` derlemesi tanımlandı.
- Kotlin importları, nullable preset değerleri, yinelenen etiketler ve bildirim action API'si düzeltildi.
- **Yerel derleme başarılı.**

## 24 Kasım 2026 — Bluetooth ve çekirdek iyileştirmeleri

- Cihaz adresi → preset eşleştirmesi, varsayılan preset, bağlantıda anlık görüntü/kopmada geri yükleme eklendi.
- Çekirdeğe DC blocker, ayarlanabilir kompresör dizdiri/limiter release, Nyquist güvenli filtre kırpma ve `Engine::reset()` eklendi.
- Parametre dizisi 20 → 24 float'a çıkarıldı.
- Harmonik tiz ve stereo genişlik capture yolunda da kullanılabilir oldu.

## 24–25 Kasım 2026 — Gecikme, UI ve tanılama

- Capture okuma bloğu 1024 → 256 kare (~5 ms) indirildi; düşük gecikmeli `AudioTrack` kullanıldı.
- 3 özel kayıt yuvası eklendi (`Kayıt 1/2/3`).
- Kaydırıcılar tutarlı hale getirildi; EQ etiketlerine frekans anlamı eklendi.
- Türkçe metinlerdeki eksik karakterler düzeltildi.
- Bildirimdeki **Kapat**, her iki servisi birlikte durduran broadcast alıcısına bağlandı.
- Arayüz sıkıştırıldı; modern koyu kart yapısı ve alt ortada animasyonlu yuvarlak güç butonu eklendi.
- `Çekirdeği test et` ve capture `giriş / FX çıkış dBFS` tanılaması eklendi.

## 27 Kasım 2026 — Araç modu denemesi

- `CarModeReceiver` eklendi: araç moduna giriş/çıkış ve ses yolu değişimi olayları.
- `EffectService`, araç modunda global/session 0 efektini yeniden kuruyor ve duruma `Araç modu` bilgisini ekliyor.
- Manifest'e automotive özelliği `required=false` olarak eklendi.
- Kısıt netleştirildi: bu değişiklik uygulamayı Android Auto ekranına taşımaz; sistem yakalama AA projeksiyonunda genellikle uygun değildir.

## 27 Kasım 2026 — Açık kaynak düzeni

- MIT lisansı eklendi.
- Özgünlük/lisans notları README ve çekirdek başlığına taşındı.
- Eski dış ürün adı/geçmiş ifadeleri içeren notlar temizlendi.
- `.gitignore`, proje README'si ve Android README'i güncellendi.

## 1 Aralık 2026 — GitHub hazırlığı

- Depo kökü `tonekit-proje` olarak düzenlendi.
- Kök `.github/workflows/build.yml` eklendi; eski iç içe workflow kaldırıldı.
- `docs/FEATURES.md`, `docs/USAGE.md`, `docs/ARCHITECTURE.md`, `docs/LIMITATIONS.md` ve `docs/HISTORY.md` eklendi.
- `CHANGELOG.md`, `CONTRIBUTING.md`, `SECURITY.md` ve issue/PR şablonları eklendi.
- Uygulama içi **Kullanım / yardım** penceresi eklendi.
- Uygulama adı `ToneKit` olarak netleştirildi; sürüm `0.3.0` olarak güncellendi.
- Derleme ve temizlik doğrulandı.

## Gelecek için açık başlıklar

- Cihazda capture FX duyulabilirliği ve gecikme ölçümü.
- Android Auto için gerçek `MediaBrowserService`/car app çalışması.
- iOS ön yüzü ve paylaşılan çekirdek testleri.
- Birim testleri: biquad, kompresör, reverb, parametre eşlemesi.
