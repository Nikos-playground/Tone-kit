# Katkı rehberi

ToneKit açık kaynaklı bir projedir. Katkınız memnuniyetle karşılanır.

## Başlamadan önce

- [README.md](README.md), [docs/USAGE.md](docs/USAGE.md) ve [docs/LIMITATIONS.md](docs/LIMITATIONS.md) dosyalarını okuyun.
- Yeni bir özellik eklemeden önce ilgili issue'da tartışın; büyük değişiklikler için önce plan paylaşın.
- Başka bir uygulamanın kodu, binary'si, disassembly çıktısı, preset dosyası, ikonu veya metni kopyalanmaz.

## Geliştirme ortamı

- JDK 17
- Android SDK Platform 34 + Build Tools 34.0.0
- NDK 26.1.10909125
- CMake 3.22.1
- Android Studio veya komut satırı Gradle

```bash
cd tonekit-android
./gradlew assembleDebug --no-daemon
```

Windows:

```bat
cd tonekit-android
gradlew.bat assembleDebug --no-daemon
```

## Kurallar

- Değişiklikleri küçük ve odaklı tutun; ilgili `docs/` dosyasını güncelleyin.
- `tonekit_core.h` dosyasını değiştirirseniz Android kopyasını da senkron güncelleyin:
  - `tonekit_core.h`
  - `tonekit-android/app/src/main/cpp/tonekit_core.h`
- Parametre dizisini (`NativeFx` / `CaptureService.buildParams()`) değiştiriyorsanız `docs/ARCHITECTURE.md` tablosunu güncelleyin.
- Yeni ses efekti eklerken hangi modda çalıştığını `docs/FEATURES.md` içinde belirtin.
- Üçüncü taraf bağımlılık/varlık eklemeyin; gerekirse uyumlu lisansı ve kaynağı belgelendirin.
- Kişisel bilgi, anahtar, keystore veya cihaza özel `local.properties` dosyası eklemeyin.

## Pull request

1. `main` üzerinden bir branch açın: `feature/kisa-ad` veya `fix/kisa-ad`.
2. Değişiklikleri açıklayın; mümkünse cihaz/model/Android sürümü ve test adımlarını yazın.
3. DERLEME: `assembleDebug` başarılı olmalıdır.
4. Ses davranışı değişiyorsa `Çekirdeği test et` ve/veya `Test sesi` sonucunu ekleyin.
5. PR şablonunu doldurun.

## Commit mesajları

Açık ve Türkçe olabilir:

```text
EQ kaydırıcı etiketlerini sadeleştir
Capture parametre dizisine limiter release ekle
GitHub CI workflow'unu depo köküne taşı
```

## Hata bildirimi

Issue açarken şunları ekleyin:

- Cihaz modeli ve Android sürümü
- Kullanılan mod: efekt servisi / sistem yakalama
- Ses yolu: hoparlör, kulaklık, Bluetooth, Android Auto
- Beklenen ve gözlenen davranış
- Mümkünse ilgili logcat satırları

Güvenlikle ilgili konular için [SECURITY.md](SECURITY.md) kullanın.
