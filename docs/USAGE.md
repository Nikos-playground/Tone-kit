# Kullanım kılavuzu

## 1. Kurulum ve izinler

- Android 10 (API 29) veya üzeri bir cihaz kullanın.
- APK'yı kurun ve uygulamayı açın.
- İstenirse **Bildirimler** iznini verin; aksi halde servis durumu görünmez.
- Android 12+ cihazlarda Bluetooth otomatik preset için **Bluetooth bağlanma** izni gerekir.
- **Sistem sesini yakala** modu için `RECORD_AUDIO` ve ekran yakalama izni gerekir.

## 2. Efekti açma / kapama

Ekranın altındaki yuvarlak güç butonu efekti açar/kapatır.

- Açıkken animasyonlu gösterge çalışır.
- Kapalıyken efekt ve yakalama servisleri durdurulur; tercihler korunur.
- Bildirimdeki **Kapat** aynı işlevi arka planda güvenilir şekilde yapar.

Durum satırında şunları görebilirsiniz:

```text
Aktif | bağlı: test sesi | Global oturum: açık
Yakalama aktif | giriş: -12 dBFS | FX çıkış: -9 dBFS
```

## 3. Preset ve özel kayıtlar

1. `Hazır ayar` listesinden bir preset seçin.
2. Kaydırıcıları istediğiniz gibi değiştirin.
3. `Kayıt 1`, `Kayıt 2` veya `Kayıt 3` ile mevcut durumu saklayın.
4. Listeden `Özel 1/2/3` seçerek geri yükleyin.

> Özel kayıtlar cihaz üzerinde `SharedPreferences` içinde tutulur; hesap/giriş gerektirmez.

## 4. EQ ve çekirdek efektleri

- EQ etiketleri hem anlamı hem frekansı gösterir: `Derin bas · 60 Hz`.
- Çekirdek efektleri **yalnızca sistem yakalama modunda** uygulanır.
- Efekt servisinde yalnızca Android'in desteklediği EQ/limiter kısmı çalışır.

Önerilen sıra:

1. Önce **Dengeli** preset ile başlayın.
2. EQ'yu küçük adımlarla ayarlayın.
3. Harmonik bas/tiz miktarını kademeli artırın.
4. Genişlik ve yankıyı son ayarlayın.
5. Her değişiklikten sonra **Test sesi** ile dinleyin.

## 5. Test ve doğrulama

### Test sesi

`Test sesi` düğmesi 2 saniyelik, 5 frekanslı bir döngü üretir ve efekt oturumuna bağlar. Ses geliyorsa efekt servisi çalışıyor demektir.

### Çekirdeği test et

`Çekirdeği test et` C++ DSP çekirdeğini 0,5 saniyelik sentetik sinyal ile çalıştırır ve rapor gösterir:

```text
Çekirdek testi (0.5 sn)
Bas: +3.2 dB | Tiz: +1.8 dB
Kompresör: 4.1 dB düşüş | Yankı: +2.7 dB kuyruk
Stereo genişlik: +5.3 dB yan kanal
```

 Bu rapor, efektlerin sessizce devre dışı kalmadığını doğrulamak içindir.

## 6. Sistem sesini yakala

1. Efekti açın.
2. `Sistem sesini yakala` düğmesine basın.
3. Ekran yakalama iznini onaylayın.
4. Durumda `Yakalama aktif | giriş: ... dBFS | FX çıkış: ... dBFS` görünmelidir.

İpuçları:

- İki modu aynı anda açmayın.
- Çift ses duyarsanız **Çift ses engeli: ALARM çıkışı** seçeneğini açın ve medya sesini biraz kısın.
- `giriş` değeri çok düşükse (`-60 dBFS` vb.) kaynak uygulama yakalamaya izin vermiyor olabilir.
- DRM'li içerikler, bazı tarayıcılar ve Android Auto projeksiyonu genellikle yakalanamaz.

## 7. Bluetooth otomatik preset

1. `Bluetooth bağlanınca otomatik preset` kutusunu işaretleyin.
2. `Bluetooth cihaz / preset eşleştir` düğmesine basın.
3. Eşleştirilmiş cihaz seçin.
4. Uygulanacak preset'i seçin veya eşleştirmeyi silin.
5. İsterseniz `Varsayılan preset` ile eşleşmeyen cihazlar için ortak ayar belirleyin.

Bağlantı kopunca otomatik preset uygulanmadan önceki ayarlar geri yüklenir.

## 8. Araç / Android Auto notu

- Araç moduna girildiğinde efekt servisi global oturumu yeniden kurmayı dener; durum satırında `Araç modu` görünür.
- ToneKit normal telefon uygulamasıdır; Android Auto ekranında medya uygulaması olarak görünmez.
- Sistem yakalama modu Android Auto projeksiyonunda genellikle çalışmaz.

## 9. Sorun giderme

| Belirti | Olası neden | Öneri |
|---|---|---|
| Ses hiç değişmiyor | Efekt kapalı veya kaynak uygulama oturum açığa çıkarmıyor | Güç butonunu açın, `Test sesi` deneyin, capture modunu deneyin |
| Yalnızca test sesinde efekt var | Kaynak uygulama `DynamicsProcessing`'e izin vermiyor | Capture modunu deneyin; platform kısıtı olabilir |
| Çift ses | Yakalama çıkışı ve orijinal medya aynı anda çalıyor | ALARM seçeneğini açın, medya sesini kısın |
| `giriş` dBFS çok düşük | Yakalama engelli/DRM veya yanlış ses yolu | Başka bir uygulamayla deneyin; AA/DRM içeriklerden kaçının |
| Bildirim **Kapat** çalışmıyor | Eski APK sürümü | `Kapat` broadcast alıcısını içeren güncel APK'yı kurun |

Daha fazla platform notu: [LIMITATIONS.md](LIMITATIONS.md).
