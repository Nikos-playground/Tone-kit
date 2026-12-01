package com.example.tonekit

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.*
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max

/**
 * EXPERIMENTAL system-wide path: captures other apps' playback (AudioPlaybackCapture, Android 10+),
 * runs it through the native ToneKit engine and plays the result.
 */
class CaptureService : Service() {
    companion object {
        const val ACTION_START = "com.example.tonekit.CAP_START"
        const val ACTION_STOP = "com.example.tonekit.CAP_STOP"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        private const val CH_ID = "cap"
        private const val NOTIF_ID = 2
        private const val SR = 48000
        private const val CHUNK = 256  // frames per read (~5 ms) - keeps capture latency low
        @Volatile var running = false
        @Volatile var status = "Yakalama kapalı"
        @Volatile var testStatus = ""
    }

    private lateinit var prefs: SharedPreferences
    private var projection: MediaProjection? = null
    private var worker: Thread? = null
    @Volatile private var stopFlag = false
    @Volatile private var dirty = true
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "on" && !prefs.getBoolean("on", true)) {
            stopFlag = true
            stopSelf()
        } else dirty = true
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("fx", MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CH_ID, "Ses yakalama", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        if (intent?.action != ACTION_START || running) return START_NOT_STICKY

        // Must be in the foreground with the mediaProjection type BEFORE getMediaProjection (Android 14).
        startForeground(NOTIF_ID, notif("Başlatılıyor..."), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)

        val code = intent.getIntExtra(EXTRA_CODE, 0)
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java) else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_DATA)
        if (data == null) { fail("İzin verisi yok"); return START_NOT_STICKY }

        try {
            val mp = getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data)
            mp.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopSelf() }
            }, Handler(Looper.getMainLooper()))
            projection = mp
        } catch (e: Throwable) { fail("Projection hatası: ${e.message}"); return START_NOT_STICKY }

        running = true; stopFlag = false
        worker = Thread({ loop() }, "tonekit-capture").also { it.priority = Thread.MAX_PRIORITY; it.start() }
        return START_NOT_STICKY
    }

    private fun fail(msg: String) { status = msg; stopSelf() }

    private fun buildParams(): FloatArray {
        fun i(k: String, def: Int = 0) = prefs.getInt(k, def)
        val ratio = 1f + i("comp") * 0.19f           // 0..100 -> 1..20
        return floatArrayOf(
            i("pre").toFloat(),                      // 0 output gain dB
            i("bass") / 100f, 80f,                   // 1,2 harmonic bass amount, freq
            i("treble") / 100f, 6000f,               // 3,4 harmonic treble amount, freq
            i("width", 100) / 100f,                  // 5 stereo width (1 = unchanged)
            i("b0").toFloat(), i("b1").toFloat(), i("b2").toFloat(), i("b3").toFloat(), i("b4").toFloat(), // 6..10
            -24f, ratio, 10f, 120f,                  // 11..14 compressor threshold/ratio/attack/release
            if (ratio > 1.001f) 6f else 0f,          // 15 makeup dB
            i("rev") / 100f, 0.6f, 0.5f,             // 16..18 reverb
            -1f,                                     // 19 limiter ceiling dB
            6f, 25f, 120f, 0f                        // 20..23 knee, DC blocker, limiter release, reserved
        )
    }

    private fun loop() {
        var rec: AudioRecord? = null
        var track: AudioTrack? = null
        try {
            val cfg = AudioPlaybackCaptureConfiguration.Builder(projection!!)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()
            val inFmt = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build()
            val minIn = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
            val inBytes = max(minIn, CHUNK * 2 * 4)
            rec = AudioRecord.Builder().setAudioFormat(inFmt).setAudioPlaybackCaptureConfig(cfg)
                .setBufferSizeInBytes(inBytes * 2).build()
            if (rec.state != AudioRecord.STATE_INITIALIZED) { post("AudioRecord başlamadı (RECORD_AUDIO izni?)"); return }

            // Alt mode: play on the ALARM stream so media volume can be turned down (double-sound test).
            val alt = prefs.getBoolean("alt", false)
            val attrs = AudioAttributes.Builder()
                .setUsage(if (alt) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE)  // never re-capture our own output
                .build()
            val outFmt = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
            val minOut = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
            track = AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(outFmt)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setBufferSizeInBytes(max(minOut, CHUNK * 2 * 4)).build()

            NativeFx.create(SR, 2)
            NativeFx.setParams(buildParams())   // first block must already use the saved settings
            val buf = FloatArray(CHUNK * 2)
            rec.startRecording(); track.play()
            var peak = 0f; var frames = 0
            var fxSum = 0.0; var fxN = 0
            post("Yakalama aktif | çekirdek başlatıldı")

            while (!stopFlag) {
                if (dirty) { dirty = false; NativeFx.setParams(buildParams()) }
                val n = rec.read(buf, 0, buf.size, AudioRecord.READ_BLOCKING)
                if (n <= 0) { if (n < 0) { post("Okuma hatası $n"); break }; continue }
                for (k in 0 until n) peak = max(peak, abs(buf[k]))
                NativeFx.process(buf, n / 2)
                for (k in 0 until n) fxSum += abs(buf[k]).toDouble()
                fxN += n
                track.write(buf, 0, n, AudioTrack.WRITE_BLOCKING)
                frames += n / 2
                if (frames >= SR / 2) {   // twice a second: diagnostic for "is anything being captured?"
                    val db = 20 * log10(max(peak, 1e-5f))
                    val fxDb = 20 * log10(max((fxSum / max(1, fxN)).toFloat(), 1e-5f))
                    post("Yakalama aktif | giriş: ${"%.0f".format(db)} dBFS | FX çıkış: ${"%.0f".format(fxDb)} dBFS" +
                        if (alt) " | çıkış: ALARM" else "")
                    peak = 0f; frames = 0; fxSum = 0.0; fxN = 0
                }
            }
        } catch (e: Throwable) {
            post("Hata: ${e.javaClass.simpleName}: ${e.message}")
        } finally {
            try { rec?.stop() } catch (e: Throwable) {}
            rec?.release()
            try { track?.stop() } catch (e: Throwable) {}
            track?.release()
            NativeFx.destroy()
        }
    }

    private fun post(msg: String) {
        status = msg
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notif(msg))
    }

    private fun notif(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getBroadcast(this, 2,
            Intent(StopReceiver.ACTION_STOP_ALL).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this, CH_ID)
            .setSmallIcon(android.R.drawable.stat_sys_headset)
            .setContentTitle("ToneKit sistem sesi")
            .setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
            .setOngoing(true).setContentIntent(open)
            .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(
                this, android.R.drawable.ic_menu_close_clear_cancel), "Kapat", stop).build())
            .build()
    }

    override fun onDestroy() {
        stopFlag = true
        try { worker?.join(1500) } catch (e: Throwable) {}
        try { projection?.stop() } catch (e: Throwable) {}
        projection = null
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        running = false
        if (!status.startsWith("Hata") && !status.contains("hatası") && !status.contains("başlamadı")) status = "Yakalama kapalı"
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}
