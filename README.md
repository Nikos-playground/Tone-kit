# ToneKit

ToneKit, Android için geliştirilen **açık kaynaklı, bağımsız ve deneysel** bir ses işleme projesidir. Amacı; genel DSP yöntemlerini kullanarak anlaşılır, değiştirilebilir ve şeffaf bir ses efekti uygulaması sunmaktır.

[![Lisans: MIT](https://img.shields.io/badge/lisans-MIT-green.svg)](LICENSE)
[![Platform: Android](https://img.shields.io/badge/platform-Android-3DDC84.svg)](https://developer.android.com/)
[![Durum: Deneysel](https://img.shields.io/badge/durum-deneysel-orange.svg)](docs/LIMITATIONS.md)
[![Build APK](https://github.com/Nikos-playground/Tone-kit/actions/workflows/build.yml/badge.svg)](https://github.com/Nikos-playground/Tone-kit/actions/workflows/build.yml)

> Satış ürünü değildir. MIT lisansı ile kullanım, değiştirme, dağıtım ve ticari kullanım serbesttir; tek koşul lisans/telif bildiriminin korunmasıdır. Kod, arayüz, metinler ve presetler özgün tutulur; üçüncü taraf kapalı kaynak eklenti/binary/varlık kopyalanmaz.
>
> **Yapımcı:** [Nikos-playground](https://github.com/Nikos-playground) · **Depo:** [Nikos-playground/Tone-kit](https://github.com/Nikos-playground/Tone-kit)

## Neler yapar?

ToneKit iki ana yolla çalışır:

| Mod | Kullanım | Kapsam |
|---|---|---|
| **Efekt servisi** | Android `DynamicsProcessing` ile oturum/cihaz bazlı EQ + limiter | Diğer uygulamaların sesine oturum açığa çıkardığında bağlanır |
| **Sistem yakalama** | `AudioPlaybackCapture` + C++ `tonekit_core.h` | Deneysel; diğer uygulamaların sesini yakalar, işler ve yeniden çalar |

Ayrıntılar: [docs/FEATURES.md](docs/FEATURES.md) ve [docs/USAGE.md](docs/USAGE.md).

## Özellikler

- 6 hazır preset + 3 kullanıcı kayıt yuvası (`Kayıt 1/2/3`)
- 5 bant EQ: 60 Hz, 250 Hz, 1 kHz, 4 kHz, 12 kHz
- Harmonik bas, harmonik tiz, stereo genişlik, kompresör, yankı
- DC blocker, yumuşak limiter, spektrum analizi
- Bluetooth cihaza göre otomatik preset ve bağlantı kopunca eski ayarlara dönüş
- Araç modunda efekt servisini yeniden bağlama denemesi
- Uygulama içi **Kullanım / yardım** penceresi
- Çekirdek self-test ve capture `giriş / FX çıkış dBFS` tanılaması
- Bildirimdeki **Kapat** ile tüm servisleri durdurma
- GitHub Actions ile otomatik debug APK derleme

## Hızlı başlangıç

1. Android 10+ cihaza debug APK'yı kurun.
2. İlk açılışta bildirim ve Bluetooth izinlerini verin.
3. Alttaki yuvarlak güç butonuyla efekti açın.
4. Bir hazır ayar seçin veya mevcut ayarları `Kayıt 1/2/3` ile saklayın.
5. Doğrulama için **Test sesi** veya **Çekirdeği test et** düğmesini kullanın.
6. Sistem genelinde denemek için **Sistem sesini yakala** düğmesini kullanın; ekran yakalama iznini onaylayın.
7. Çift ses olursa **Çift ses engeli: ALARM çıkışı** seçeneğini açıp medya sesini kısın.

Adım adım anlatım: [docs/USAGE.md](docs/USAGE.md).

## Bilinen sınırlar

- Android ses yolu kısıtları nedeniyle her uygulama/ses akışı aynı şekilde etkilenmez.
- `AudioPlaybackCapture` deneyseldir; DRM'li veya yakalamaya kapalı içerikler sessiz gelebilir.
- Android Auto, normal telefon uygulamasını araç ekranına medya uygulaması gibi taşımaz; tam AA entegrasyonu ayrı bir car/media çalışması gerektirir.
- İki mod aynı anda açılmamalıdır.

Ayrıntılar: [docs/LIMITATIONS.md](docs/LIMITATIONS.md).

## Depo yapısı

```text
tonekit-proje/
├─ README.md                  # Genel bakış ve hızlı başlangıç
├─ LICENSE                    # MIT lisansı
├─ CHANGELOG.md               # Sürüm değişiklikleri
├─ CONTRIBUTING.md            # Katkı kuralları
├─ SECURITY.md                # Güvenlik bildirimi
├─ tonekit_core.h             # Bağımsız C++17 DSP çekirdeği
├─ docs/
│  ├─ FEATURES.md             # Özellik ve parametre ayrıntıları
│  ├─ USAGE.md                # Kullanım kılavuzu
│  ├─ ARCHITECTURE.md         # Mimari ve veri akışı
│  ├─ HISTORY.md              # Temizlenmiş geliştirme geçmişi
│  └─ LIMITATIONS.md          # Platform kısıtları ve sorun giderme
├─ .github/                   # Issue/PR şablonları ve CI
│  └─ workflows/build.yml
└─ tonekit-android/           # Android uygulaması (Kotlin + JNI + CMake)
```

CI workflow dosyası depo kökündedir: `.github/workflows/build.yml`.

## Derleme

Gereksinimler:

- JDK 17
- Android SDK Platform 34 + Build Tools 34.0.0
- NDK 26.1.10909125
- CMake 3.22.1
- Gradle wrapper (depoda dahil)

`ANDROID_HOME` / `ANDROID_SDK_ROOT` tanımlıysa veya `tonekit-android/local.properties` dosyasında `sdk.dir` ayarlıysa:

```bash
cd tonekit-android
./gradlew assembleDebug --no-daemon
```

Windows:

```bat
cd tonekit-android
gradlew.bat assembleDebug --no-daemon
```

Çıktı:

```text
tonekit-android/app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions her `push`, `pull_request` ve manuel tetiklemede aynı derlemeyi yapar ve APK'yi artifact olarak yükler.

## Katkı

Hata bildirirken cihaz modeli, Android sürümü, ses yolu (hoparlör / Bluetooth / Android Auto), kullanılan mod ve mümkünse logcat ekleyin. Kurallar: [CONTRIBUTING.md](CONTRIBUTING.md).

## Lisans

MIT — herkes kullanabilir, değiştirebilir, dağıtabilir ve **ticari olarak kullanabilir**. Tek koşul telif hakkı ve lisans bildiriminin korunmasıdır.

- Lisans metni: [LICENSE](LICENSE)
- Yapımcı: [Nikos-playground](https://github.com/Nikos-playground)
- Depo: [Nikos-playground/Tone-kit](https://github.com/Nikos-playground/Tone-kit)
