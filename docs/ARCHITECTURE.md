# Mimari

## Katmanlar

```text
Kotlin UI (MainActivity)
   ├─ Sunar: preset, kaydırıcı, tanılama, Bluetooth eşleştirme, yardım
   └─ Yazar: SharedPreferences("fx")

Android servisleri
   ├─ EffectService  -> DynamicsProcessing (oturum/global EQ + limiter)
   ├─ CaptureService -> AudioPlaybackCapture -> NativeFx -> AudioTrack
   └─ StopReceiver   -> iki servisi birlikte durdurur

JNI köprüsü
   └─ NativeFx.kt -> native_bridge.cpp -> tonekit_core.h

DSP çekirdeği
   └─ tonekit_core.h (tek kaynak; Android kopyası ile senkron tutulur)
```

## Veri akışı

1. Kullanıcı kaydırıcıyı değiştirir veya preset seçer.
2. Değerler `SharedPreferences("fx")` içine yazılır.
3. `EffectService`, `OnSharedPreferenceChangeListener` ile ayarları canlı uygular.
4. `CaptureService`, aynı tercihlerden 24 float'lık parametre dizisi oluşturur ve JNI üzerinden çekirdeğe verir.
5. `NativeFx.process()` çağrısı ses bloğunu yerinde işler.

## Parametre dizisi (24 float)

`CaptureService.buildParams()` ve `native_bridge.cpp` aynı sırayı kullanmalıdır:

| Index | Parametre | Not |
|---:|---|---|
| 0 | `outputGainDb` | Ön kazanç |
| 1 | `bassAmount` | 0…1 |
| 2 | `bassFreq` | Varsayılan 80 Hz |
| 3 | `trebleAmount` | 0…1 |
| 4 | `trebleFreq` | Varsayılan 6000 Hz |
| 5 | `width` | 1 = değişmez |
| 6…10 | `eqGainDb[5]` | 60 / 250 / 1k / 4k / 12k Hz |
| 11 | `compThresholdDb` | Varsayılan -24 dB |
| 12 | `compRatio` | 1…20 |
| 13 | `compAttackMs` | Varsayılan 10 ms |
| 14 | `compReleaseMs` | Varsayılan 120 ms |
| 15 | `compMakeupDb` | Kompresör açıksa 6 dB |
| 16 | `reverbMix` | 0…1 |
| 17 | `reverbSize` | 0…1 |
| 18 | `reverbDamp` | 0…1 |
| 19 | `limiterCeilingDb` | Varsayılan -1 dB |
| 20 | `compKneeDb` | Varsayılan 6 dB |
| 21 | `dcBlockerHz` | Varsayılan 25 Hz |
| 22 | `limiterReleaseMs` | Varsayılan 120 ms |
| 23 | reserved | Gelecek kullanım |

## DSP bileşenleri

`tonekit_core.h` içinde:

- **Biquad:** RBJ cookbook, transposed direct form II
- **Compressor:** dB domain, soft knee, linked peak, attack/release, makeup
- **Reverb:** damped comb filter'lar + seri allpass
- **Harmonic bass/treble:** `tanh` doyurma + bandlama
- **Width:** mid/side
- **Spectrum:** Hann penceresi + radix-2 FFT, 16 log bant
- **Limiter/DC blocker:** yumuşak release, hard ceiling

## Threading

- UI yalnızca tercih yazar; DSP çağrısı yapmaz.
- `EffectService`, Android efekt nesnelerini ana/servis thread'inde günceller.
- `CaptureService`, `tonekit-capture` adlı yüksek öncelikli thread'de okuma/işleme/yazma yapar.
- `NativeFx.setParams()` ve `NativeFx.process()` aynı thread'den çağrılmalıdır.

## Senkron kuralı

Kök `tonekit_core.h` ve `tonekit-android/app/src/main/cpp/tonekit_core.h` **bitwise aynı** tutulmalıdır. Birinde değişiklik yapıldığında diğerine de uygulanmalıdır.
