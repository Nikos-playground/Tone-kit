package com.example.tonekit

import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration

/** Re-attaches the effect service when the device enters car mode or audio route changes. */
class CarModeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("fx", Context.MODE_PRIVATE)
        val action = intent.action ?: return
        val carMode = isCarMode(context) || action == UiModeManager.ACTION_ENTER_CAR_MODE
        if (action == UiModeManager.ACTION_EXIT_CAR_MODE) {
            context.sendBroadcast(Intent(Presets.ACTION_CHANGED).setPackage(context.packageName))
            return
        }
        if (!prefs.getBoolean("on", false)) return
        // Re-apply: on some car/AA routes session 0/global effect needs to be recreated.
        val svc = Intent(context, EffectService::class.java).setAction(EffectService.ACTION_UPDATE)
        svc.putExtra(EffectService.EXTRA_CAR_MODE, carMode)
        context.startForegroundService(svc)
        context.sendBroadcast(Intent(Presets.ACTION_CHANGED).setPackage(context.packageName))
    }

    companion object {
        fun isCarMode(context: Context): Boolean {
            val ui = context.getSystemService(UiModeManager::class.java)
            return ui?.currentModeType == Configuration.UI_MODE_TYPE_CAR
        }
    }
}