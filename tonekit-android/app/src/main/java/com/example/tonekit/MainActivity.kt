package com.example.tonekit

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.*
import android.media.projection.MediaProjectionManager
import android.os.*
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*
import kotlin.math.PI
import kotlin.math.sin

class MainActivity : Activity() {
    private data class SliderUi(
        val title: TextView, val value: TextView, val bar: SeekBar,
        val lo: Int, val hi: Int, val unit: String, val name: String,
    )

    private lateinit var prefs: SharedPreferences
    private lateinit var power: PowerButtonView
    private lateinit var statusView: TextView
    private lateinit var testBtn: Button
    private lateinit var capBtn: Button
    private lateinit var btAuto: CheckBox
    private lateinit var presetSpinner: Spinner
    private lateinit var coreTestView: TextView
    private var track: AudioTrack? = null
    private var updatingUi = false
    private var lastPresetPos = -1
    private val ui = Handler(Looper.getMainLooper())
    private val sliders = LinkedHashMap<String, SliderUi>()

    private val bg0 = Color.parseColor("#0A0F14")
    private val bg1 = Color.parseColor("#111922")
    private val card = Color.parseColor("#151F2B")
    private val card2 = Color.parseColor("#1A2633")
    private val stroke = Color.parseColor("#25374A")
    private val accent = Color.parseColor("#63F2C7")
    private val accent2 = Color.parseColor("#5BC0FF")
    private val textC = Color.parseColor("#EDF3F8")
    private val subC = Color.parseColor("#93A7BA")

    private val prefsReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { refreshUi() }
    }
    private val tick = object : Runnable {
        override fun run() {
            statusView.text = EffectService.status + "\n" + CaptureService.status
            capBtn.text = if (CaptureService.running) "Yakalamayı durdur" else "Sistem sesini yakala"
            capBtn.background = pill(if (CaptureService.running) Color.parseColor("#FF6B6B") else accent2)
            ui.postDelayed(this, 1000)
        }
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        prefs = getSharedPreferences("fx", MODE_PRIVATE)
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT >= 31) perms += Manifest.permission.BLUETOOTH_CONNECT
        if (perms.isNotEmpty()) requestPermissions(perms.toTypedArray(), 1)

        val root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(bg0, bg1))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { bottomMargin = dp(170) }
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(24))
        }

        col.addView(TextView(this).apply {
            text = "ToneKit"; textSize = 30f; setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
            setTextColor(textC)
        })
        col.addView(TextView(this).apply {
            text = "Modern ses işleme ve sistem yakalama"; textSize = 12f; setTextColor(subC)
            setPadding(0, dp(2), 0, dp(14))
        })

        statusView = TextView(this).apply {
            textSize = 11f; setTextColor(subC); setPadding(dp(2), 0, dp(2), dp(10))
        }
        col.addView(statusView)

        col.addView(card().apply {
            addView(section("Hazır ayar"))
            presetSpinner = Spinner(this@MainActivity).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, Presets.allNames)
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(p: AdapterView<*>, v: View?, pos: Int, id: Long) {
                        if (updatingUi || pos == lastPresetPos) return
                        lastPresetPos = pos; applyPreset(Presets.allNames[pos])
                    }
                    override fun onNothingSelected(p: AdapterView<*>) {}
                }
            }
            addView(presetSpinner)
            val saveRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) }
            }
            for (slot in 1..3) saveRow.addView(ghostBtn("Kayıt $slot") {
                Presets.saveCustom(prefs, slot); applyPreset("Özel $slot")
                Toast.makeText(this@MainActivity, "Özel $slot kaydedildi", Toast.LENGTH_SHORT).show()
            }.apply {
                textSize = 11f
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { if (slot > 1) marginStart = dp(6) }
            })
            addView(saveRow)
        })

        col.addView(card().apply {
            addView(section("Dengeleyici"))
            slider(this, "Derin bas · 60 Hz", "b0")
            slider(this, "Alt bas · 250 Hz", "b1")
            slider(this, "Vokal · 1 kHz", "b2")
            slider(this, "Parlaklık · 4 kHz", "b3")
            slider(this, "Tiz · 12 kHz", "b4")
            slider(this, "Ön kazanç", "pre")
        })

        col.addView(card().apply {
            addView(section("Çekirdek efektleri"))
            addView(TextView(this@MainActivity).apply {
                text = "Sadece “Sistem sesini yakala” modunda uygulanır."; textSize = 11f
                setTextColor(Color.parseColor("#FFD27A")); setPadding(0, 0, 0, dp(6))
            })
            slider(this, "Harmonik bas", "bass", 0, 100, "%")
            slider(this, "Harmonik tiz", "treble", 0, 100, "%")
            slider(this, "Stereo genişlik", "width", 0, 200, "%")
            slider(this, "Kompresör", "comp", 0, 100, "%")
            slider(this, "Yankı", "rev", 0, 100, "%")
            addView(ghostBtn("Çekirdeği test et") { runCoreTest() }.apply {
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) }
            })
            coreTestView = TextView(this@MainActivity).apply { textSize = 11f; setTextColor(subC); setPadding(0, dp(6), 0, 0) }
            addView(coreTestView)
        })

        col.addView(card().apply {
            addView(section("Yakalama ve cihaz"))
            val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
            testBtn = ghostBtn("Test sesi") { toggleTest() }.apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) }
            capBtn = Button(this@MainActivity).apply {
                text = "Sistem sesini yakala"; textSize = 12f; isAllCaps = false; setTextColor(Color.parseColor("#071018"))
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                background = pill(accent2)
                layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.5f).apply { marginStart = dp(8) }
                setOnClickListener { toggleCapture() }
            }
            row.addView(testBtn); row.addView(capBtn); addView(row)
            addView(check("Çift ses engeli: ALARM çıkışı", "alt"))
            btAuto = check("Bluetooth bağlanınca otomatik preset", Presets.AUTO_KEY).also { addView(it) }
            addView(ghostBtn("Bluetooth cihaz / preset eşleştir") { configureBluetooth() }.apply {
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(6) }
            })
            addView(ghostBtn("Kullanım / yardım") { showHelp() }.apply {
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(6) }
            })
        })

        scroll.addView(col)
        root.addView(scroll)

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(8), dp(20), dp(20))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, Color.argb(235, 10, 15, 20), Color.argb(255, 10, 15, 20)))
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM)
        }
        power = PowerButtonView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(132), dp(132))
            onToggle = { on -> setEffectEnabled(on) }
        }
        bottom.addView(power)
        bottom.addView(TextView(this).apply {
            text = "Efekti aç / kapat"; textSize = 11f; setTextColor(subC); setPadding(0, dp(4), 0, 0)
        })
        root.addView(bottom)

        refreshUi()
        setContentView(root)
    }

    private fun setEffectEnabled(on: Boolean) {
        prefs.edit().putBoolean("on", on).apply()
        if (on) pushUpdate() else {
            stopService(Intent(this, EffectService::class.java))
            stopService(Intent(this, CaptureService::class.java))
        }
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            colors = intArrayOf(card2, card)
            setStroke(dp(1), stroke)
        }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(12) }
    }
    private fun section(t: String) = TextView(this).apply {
        text = t; textSize = 12f; letterSpacing = 0.08f; setTypeface(null, Typeface.BOLD)
        setTextColor(accent); setPadding(0, 0, 0, dp(8))
    }
    private fun pill(color: Int) = RippleDrawable(
        ColorStateList.valueOf(Color.parseColor("#33FFFFFF")),
        GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(color) },
        GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.WHITE) }
    ).also { _ -> }
    private fun ghostBtn(label: String, click: () -> Unit) = Button(this).apply {
        text = label; textSize = 12f; isAllCaps = false; setTextColor(textC)
        minimumHeight = 0; minimumWidth = 0; setPadding(dp(10), dp(8), dp(10), dp(8))
        background = RippleDrawable(ColorStateList.valueOf(Color.parseColor("#22FFFFFF")),
            GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#1E2A38")); setStroke(dp(1), stroke) },
            GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.WHITE) })
        setOnClickListener { click() }
    }
    private fun check(label: String, key: String) = CheckBox(this).apply {
        text = label; textSize = 12f; setTextColor(textC)
        isChecked = prefs.getBoolean(key, false)
        buttonTintList = ColorStateList.valueOf(accent)
        setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean(key, c).apply() }
    }

    private fun slider(parent: LinearLayout, name: String, key: String, lo: Int = -12, hi: Int = 12, unit: String = "dB") {
        val value = TextView(this).apply {
            textSize = 11f; gravity = Gravity.END; setTextColor(accent2)
            layoutParams = LinearLayout.LayoutParams(dp(48), WRAP_CONTENT)
        }
        val title = TextView(this).apply {
            text = name; textSize = 12f; setTextColor(textC); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        }
        val labelRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(2) }
        }
        labelRow.addView(title); labelRow.addView(value)

        val bar = SeekBar(this).apply {
            max = hi - lo
            progress = prefs.getInt(key, if (key == "width") 100 else 0).coerceIn(lo, hi) - lo
            splitTrack = false
            minimumHeight = 0
            setPadding(dp(2), dp(4), dp(2), dp(4))
            thumbTintList = ColorStateList.valueOf(accent)
            progressTintList = ColorStateList.valueOf(accent)
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#31465B"))
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(4) }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar, p: Int, user: Boolean) {
                    if (!user) return
                    val v = p + lo; prefs.edit().putInt(key, v).apply(); value.text = formatValue(v, unit); pushUpdate()
                }
                override fun onStartTrackingTouch(sb: SeekBar) {}
                override fun onStopTrackingTouch(sb: SeekBar) {}
            })
        }
        parent.addView(labelRow)
        parent.addView(bar)
        val v = prefs.getInt(key, if (key == "width") 100 else 0).coerceIn(lo, hi)
        value.text = formatValue(v, unit)
        sliders[key] = SliderUi(title, value, bar, lo, hi, unit, name)
    }

    private fun runCoreTest() {
        coreTestView.text = "Test çalışıyor..."
        Thread {
            val report = try { NativeFx.selfTest() } catch (e: Throwable) { "Test hatası: ${e.message}" }
            ui.post { coreTestView.text = report }
        }.start()
    }
    private fun formatValue(v: Int, unit: String) = if (unit == "dB") (if (v > 0) "+$v dB" else "$v dB") else "$v %"
    private fun applyPreset(name: String) { Presets.write(prefs, name); refreshUi(); Toast.makeText(this, "$name uygulandı", Toast.LENGTH_SHORT).show() }

    private fun refreshUi() {
        updatingUi = true
        power.setActiveSilent(prefs.getBoolean("on", false))
        btAuto.isChecked = prefs.getBoolean(Presets.AUTO_KEY, false)
        val current = prefs.getString(Presets.CURRENT_KEY, "Dengeli")
        val pos = Presets.allNames.indexOf(current).let { if (it < 0) 0 else it }
        presetSpinner.setSelection(pos); lastPresetPos = pos
        sliders.forEach { (key, s) ->
            val v = prefs.getInt(key, if (key == "width") 100 else 0).coerceIn(s.lo, s.hi)
            s.bar.progress = v - s.lo; s.value.text = formatValue(v, s.unit)
        }
        updatingUi = false
    }

    private fun safeName(d: BluetoothDevice?) = try { d?.name } catch (e: SecurityException) { null }
    private fun configureBluetooth() {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 4); return
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        val devices = try { adapter?.bondedDevices?.toList().orEmpty() } catch (e: SecurityException) { emptyList() }
        if (devices.isEmpty()) { Toast.makeText(this, "Eşleştirilmiş Bluetooth cihaz yok", Toast.LENGTH_SHORT).show(); return }
        val labels = devices.map { safeName(it) ?: it.address }
        val opts = Presets.allNames + "Eşleştirmeyi sil"
        AlertDialog.Builder(this).setTitle("Bluetooth cihazı seçin")
            .setItems(labels.toTypedArray()) { _, which ->
                val dev = devices[which]
                val current = Presets.decodeMap(prefs.getString(Presets.MAP_KEY, "").orEmpty())[dev.address]
                val start = Presets.allNames.indexOf(current).let { if (it < 0) 0 else it }
                AlertDialog.Builder(this).setTitle("${labels[which]} → preset")
                    .setSingleChoiceItems(opts.toTypedArray(), start) { dlg, idx ->
                        if (idx == Presets.allNames.size) Presets.setDevicePreset(prefs, dev.address, null)
                        else Presets.setDevicePreset(prefs, dev.address, Presets.allNames[idx])
                        dlg.dismiss(); Toast.makeText(this, "Eşleştirme kaydedildi", Toast.LENGTH_SHORT).show()
                    }.setNegativeButton("İptal", null).show()
            }.setNeutralButton("Varsayılan preset") { _, _ -> chooseDefaultPreset() }
            .setNegativeButton("İptal", null).show()
    }
    private fun chooseDefaultPreset() {
        val opts = Presets.allNames + "Varsayılan yok"
        val current = prefs.getString(Presets.DEFAULT_KEY, null)
        val start = Presets.allNames.indexOf(current).let { if (it < 0) 0 else it }
        AlertDialog.Builder(this).setTitle("Eşleşmeyen cihazlar için preset")
            .setSingleChoiceItems(opts.toTypedArray(), start) { dlg, idx ->
                if (idx == Presets.allNames.size) prefs.edit().remove(Presets.DEFAULT_KEY).apply()
                else prefs.edit().putString(Presets.DEFAULT_KEY, Presets.allNames[idx]).apply()
                dlg.dismiss(); Toast.makeText(this, "Varsayılan preset kaydedildi", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("İptal", null).show()
    }

    override fun onResume() {
        super.onResume()
        val f = IntentFilter(EffectService.ACTION_PREFS_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(prefsReceiver, f, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(prefsReceiver, f)
        refreshUi(); ui.post(tick)
    }
    override fun onPause() { ui.removeCallbacks(tick); try { unregisterReceiver(prefsReceiver) } catch (e: Throwable) {}; super.onPause() }
    override fun onDestroy() { stopTest(); super.onDestroy() }

    private fun toggleCapture() {
        if (CaptureService.running) { startService(Intent(this, CaptureService::class.java).setAction(CaptureService.ACTION_STOP)); return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2); return }
        startActivityForResult(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(), 3)
    }
    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(rc, p, r)
        when (rc) {
            2 -> if (r.firstOrNull() == PackageManager.PERMISSION_GRANTED) toggleCapture()
            4 -> if (r.firstOrNull() == PackageManager.PERMISSION_GRANTED) configureBluetooth()
        }
    }
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (rc == 3 && res == RESULT_OK && data != null)
            startForegroundService(Intent(this, CaptureService::class.java).setAction(CaptureService.ACTION_START)
                .putExtra(CaptureService.EXTRA_CODE, res).putExtra(CaptureService.EXTRA_DATA, data))
    }
    private fun pushUpdate() {
        if (!prefs.getBoolean("on", false)) return
        startForegroundService(Intent(this, EffectService::class.java).setAction(EffectService.ACTION_UPDATE))
    }
    private fun showHelp() {
        val body = """
            GÜÇ BUTONU
            Alttaki yuvarlak buton efekti açar/kapatır. Bildirimdeki Kapat düğmesi her iki servisi de durdurur.

            PRESET VE KAYITLAR
            Hazır ayarlardan birini seçin. Kaydırıcıları değiştirdikten sonra Kayıt 1/2/3 ile saklayın; listeden Özel 1/2/3 olarak geri yükleyin.

            İKİ MOD
            1) Efekt servisi: Android DynamicsProcessing ile EQ/limiter uygular. Bazı uygulamalar desteklenmez.
            2) Sistem yakalama: Deneyseldir. C++ çekirdeğin harmonik bas/tiz, genişlik, kompresör ve yankı efektleri bu modda çalışır.

            DOĞRULAMA
            Test sesi, efekt oturumunu kontrol eder. Çekirdeği test et, DSP çekirdeğinin efektlerini ölçer. Yakalama durumundaki giriş/FX çıkış dBFS değerleri sesin gerçekten işlendiğini gösterir.

            ÇİFT SES
            Yakalama modunda çift ses duyarsanız Çift ses engeli: ALARM çıkışı seçeneğini açın ve medya sesini kısın.

            BLUETOOTH
            Bluetooth bağlanınca otomatik preset seçeneğini açın, cihazı bir preset ile eşleştirin. Bağlantı kopunca önceki ayarlar geri yüklenir.

            ARAÇ / ANDROID AUTO
            Araç modunda efekt yeniden bağlanmayı dener. ToneKit normal telefon uygulamasıdır; Android Auto ekranında medya uygulaması olarak görünmez. Sistem yakalama AA projeksiyonunda genellikle çalışmaz.
        """.trimIndent()
        val box = ScrollView(this).apply {
            addView(TextView(this@MainActivity).apply {
                text = body
                textSize = 13f
                setTextColor(textC)
                setPadding(dp(20), dp(12), dp(20), dp(12))
            })
        }
        AlertDialog.Builder(this)
            .setTitle("ToneKit kullanımı")
            .setView(box)
            .setPositiveButton("Tamam", null)
            .show()
    }

    private fun stopTest() { track?.let { try { it.stop() } catch (e: Throwable) {}; it.release() }; track = null; EffectService.testSession = 0; testBtn.text = "Test sesi" }
    private fun toggleTest() {
        if (track != null) { stopTest(); pushUpdate(); return }
        val sr = 44100; val n = sr * 2
        val freqs = doubleArrayOf(60.0, 250.0, 1000.0, 4000.0, 12000.0)
        val buf = ShortArray(n * 2)
        for (i in 0 until n) {
            var v = 0.0; for (f in freqs) v += 0.12 * sin(2 * PI * f * i / sr)
            val s = (v * 32767).toInt().toShort(); buf[2 * i] = s; buf[2 * i + 1] = s
        }
        val at = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(buf.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
        at.write(buf, 0, buf.size); at.setLoopPoints(0, n, -1)
        track = at; EffectService.testSession = at.audioSessionId
        pushUpdate(); at.play(); testBtn.text = "Testi durdur"
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
