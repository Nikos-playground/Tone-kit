package com.example.tonekit

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.os.Build
import android.os.IBinder

/** Foreground service: keeps the effect alive and shows the status-bar notification. */
class EffectService : Service() {
    companion object {
        const val ACTION_UPDATE = "com.example.tonekit.UPDATE"
        const val ACTION_STOP = "com.example.tonekit.STOP"
        const val ACTION_PREFS_CHANGED = Presets.ACTION_CHANGED
        const val EXTRA_CAR_MODE = "car_mode"
        private const val CH_ID = "fx"
        private const val NOTIF_ID = 1
        @Volatile var testSession = 0
        @Volatile var status = "Kapalı"
    }

    private val effects = HashMap<Int, DynamicsProcessing>()
    private val owners = HashMap<Int, String>()
    private var global: DynamicsProcessing? = null
    private var globalNote = ""
    private lateinit var prefs: SharedPreferences

    /** Keeps the live effects in sync with preset/slider changes. */
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        applyPrefsToEffects()
        refreshStatus()
    }

    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val s = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
            if (s <= 0) return
            if (i.action == AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION) {
                owners[s] = i.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: "?"
                attach(s)
            } else detach(s)
            refreshStatus()
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("fx", MODE_PRIVATE)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_ID, "Ses efekti", NotificationManager.IMPORTANCE_LOW))
        val f = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(rx, f, Context.RECEIVER_EXPORTED)
        else registerReceiver(rx, f)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            prefs.edit().putBoolean("on", false).apply()
            stopSelf()
            return START_NOT_STICKY
        }
        val carMode = intent?.getBooleanExtra(EXTRA_CAR_MODE, false) == true || CarModeReceiver.isCarMode(this)
        refreshStatus()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(NOTIF_ID, notif(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(NOTIF_ID, notif())

        // On car/AA routes, session 0/global effect can become stale; recreate it.
        if (carMode) {
            try { global?.release() } catch (_: Throwable) {}
            global = null
        }
        if (global == null) {
            global = create(0)
            globalNote = when {
                global != null && carMode -> "Global oturum: açık (araç modu)"
                global != null -> "Global oturum: açık"
                carMode -> "Global oturum: desteklenmiyor (araç modu)"
                else -> "Global oturum: desteklenmiyor"
            }
        } else configure(global!!)
        if (testSession != 0) attach(testSession)
        effects.values.forEach { configure(it) }
        refreshStatus()
        return START_STICKY
    }

    private fun create(session: Int): DynamicsProcessing? = try {
        val cfg = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
            false, 0, false, 0, true, 5, true
        ).build()
        DynamicsProcessing(0, session, cfg).also { configure(it); it.enabled = true }
    } catch (e: Throwable) { null }

    private fun configure(dp: DynamicsProcessing) {
        try {
            val cut = floatArrayOf(120f, 500f, 2000f, 8000f, 20000f)  // band upper edges, Hz
            for (ch in 0 until 2) {
                for (b in 0 until 5) dp.setPostEqBandByChannelIndex(
                    ch, b, DynamicsProcessing.EqBand(true, cut[b], prefs.getInt("b$b", 0).toFloat()))
                dp.setLimiterByChannelIndex(ch,
                    DynamicsProcessing.Limiter(true, true, 0, 1f, 120f, 10f, -1f, 0f))
            }
            dp.setInputGainAllChannelsTo(prefs.getInt("pre", 0).toFloat())
        } catch (e: Throwable) { }
    }

    private fun attach(session: Int) {
        val existing = effects[session]
        if (existing != null) { configure(existing); return }
        create(session)?.let { effects[session] = it }
    }

    private fun detach(session: Int) {
        effects.remove(session)?.let { try { it.release() } catch (e: Throwable) { } }
        owners.remove(session)
    }

    private fun applyPrefsToEffects() {
        effects.values.forEach { configure(it) }
        global?.let { configure(it) }
    }

    private fun refreshStatus() {
        val apps = effects.keys.joinToString { s ->
            if (s == testSession) "test sesi" else owners[s] ?: "oturum $s"
        }
        val bt = prefs.getString(Presets.LAST_KEY, null)
        val car = if (CarModeReceiver.isCarMode(this)) " | Araç modu" else ""
        status = "Aktif | " + (if (apps.isEmpty()) "bağlı uygulama yok" else "bağlı: $apps") +
            " | $globalNote$car" + if (bt.isNullOrBlank()) "" else " | BT: $bt"
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notif())
    }

    private fun notif(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getBroadcast(this, 1,
            Intent(StopReceiver.ACTION_STOP_ALL).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this, CH_ID)
            .setSmallIcon(android.R.drawable.stat_sys_headset)
            .setContentTitle("Ses efekti aktif")
            .setContentText(status)
            .setStyle(Notification.BigTextStyle().bigText(status))
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(
                this, android.R.drawable.ic_menu_close_clear_cancel), "Kapat", stop).build())
            .build()
    }

    override fun onDestroy() {
        try { unregisterReceiver(rx) } catch (e: Throwable) { }
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        effects.values.forEach { try { it.release() } catch (e: Throwable) { } }
        effects.clear(); owners.clear()
        try { global?.release() } catch (e: Throwable) { }
        global = null
        status = "Kapalı"
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}
