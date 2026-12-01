ToneKit Android uygulaması (Android 10+ / API 29)

Bu klasör Kotlin UI, Android servisleri ve JNI/C++ çekirdek bağlantısını içerir.
Depo kökündeki README.md, docs/ klasörü ve LICENSE dosyasını da okuyun.

Gereksinimler:
  - JDK 17
  - Android SDK Platform 34 + Build Tools 34.0.0
  - NDK 26.1.10909125
  - CMake 3.22.1
  - Gradle wrapper (depoda dahil)

Ortam:
  ANDROID_HOME / ANDROID_SDK_ROOT ayarlı olmalıdır.
  Alternatif: local.properties dosyasında sdk.dir=... tanımlayın.
  Ornek dosya: local.properties.example

Derleme:
  Windows: gradlew.bat assembleDebug --no-daemon
  Linux/macOS: ./gradlew assembleDebug --no-daemon

APK cikti:
  app\build\outputs\apk\debug\app-debug.apk

CI:
  Depo kokundeki .github/workflows/build.yml her push ve pull request'ta
  debug APK derler ve artifact olarak yukler.

Modlar:
  (1) EffectService = Android DynamicsProcessing (5 bant EQ + limiter).
      Diger uygulamalarin sesine oturum bazli baglanir.
  (2) CaptureService = deneysel AudioPlaybackCapture + C++ cekirdek
      (harmonik bas/tiz, stereo genislik, kompresor, yanki, DC blocker,
      limiter, spektrum). Iki modu ayni anda acmayin.

Kullanim:
  - Guç butonu efekti acar/kapatir.
  - Hazir ayarlar ve Kayit 1/2/3 ile presetler.
  - Test sesi / Cekirdegi test et / Kullanim - yardim dugmeleri.
  - Bluetooth otomatik preset: cihaz adresi -> preset eslestirmesi.
  - Bildirimdeki Kapat her iki servisi de durdurur.

Bilinen sinirlar: ../docs/LIMITATIONS.md dosyasina bakin.
Kullanim kilavuzu: ../docs/USAGE.md
