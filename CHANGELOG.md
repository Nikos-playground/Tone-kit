# Değişiklik günlüğü

Bu proje “[Keep a Changelog](https://keepachangelog.com/tr/1.1.0/)” biçimini ve [Semantic Versioning](https://semver.org/lang/tr/) yaklaşımını takip eder.

## [0.3.0] - 2026-12-01

### Added

- GitHub deposu için kök `README.md`, `LICENSE`, `CHANGELOG.md`, `CONTRIBUTING.md`, `SECURITY.md`.
- `docs/FEATURES.md`, `docs/USAGE.md`, `docs/ARCHITECTURE.md`, `docs/LIMITATIONS.md`, `docs/HISTORY.md`.
- Kök `.github/workflows/build.yml`: push, pull request ve manuel tetiklemede debug APK derlemesi.
- Issue ve pull request şablonları.
- Uygulama içi **Kullanım / yardım** penceresi.

### Changed

- Uygulama etiketi netleştirildi ve sürüm `0.3.0` olarak güncellendi.
- README'de MIT lisansı ile kullanım, değiştirme, dağıtım ve ticari kullanımın serbest olduğu açıkça belirtildi.
- `LICENSE` telif satırı ve README lisans bölümü yapımcı GitHub bilgisiyle netleştirildi; ticari kullanım serbestliği vurgulandı.
- Eski geliştirme notları temizlenip `docs/HISTORY.md` altına taşındı.
- Android README'i depo kökündeki belgelerle uyumlu hale getirildi.
- `.gitignore` GitHub için genişletildi.

### Fixed

- CI workflow dosyası depo köküne taşındı; `working-directory: tonekit-android` eklendi.
- CI'daki `android-actions/setup-android` v4'e yükseltildi; SDK paketleri doğrudan kurularak Android SDK kurulum hatası giderildi.
- Derleme talimatlarında depo dışındaki yerel araç zinciri betiklerine yapılan referanslar kaldırıldı.
- Geçmiş belgelerdeki artık geçerli olmayan/ifade karmaşası yaratan notlar temizlendi.

## [0.2.0] - 2026-11-27

### Added

- Araç modu algılama ve efekt servisini yeniden bağlama denemesi.
- Çekirdek self-test ve capture `giriş / FX çıkış dBFS` tanılaması.
- Modern koyu arayüz ve animasyonlu güç butonu.

### Changed

- Capture bloğu 256 kareye indirilerek gecikme azaltıldı.
- Parametre dizisi 24 float'a çıkarıldı.

## [0.1.0] - 2026-11-24

### Added

- C++17 `tonekit_core.h`: EQ, harmonik bas/tiz, stereo genişlik, kompresör, reverb, limiter, spektrum.
- Android `EffectService` ve deneysel `CaptureService`.
- Bluetooth cihaz bazlı otomatik preset ve 3 özel kayıt yuvası.
- İlk başarılı `assembleDebug` derlemesi.
