package com.example.tonekit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Notification actions use a broadcast so stopping works reliably from the background. */
class StopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.stopService(Intent(context, EffectService::class.java))
        context.stopService(Intent(context, CaptureService::class.java))
        context.getSharedPreferences("fx", Context.MODE_PRIVATE)
            .edit().putBoolean("on", false).apply()
        context.sendBroadcast(Intent(Presets.ACTION_CHANGED).setPackage(context.packageName))
    }

    companion object {
        const val ACTION_STOP_ALL = "com.example.tonekit.STOP_ALL"
    }
}
