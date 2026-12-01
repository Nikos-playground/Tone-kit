package com.example.tonekit

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build

/** Applies/reverts a stored preset when an audio device connects or disconnects. */
object DevicePresetController {
    fun onEvent(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("fx", Context.MODE_PRIVATE)
        if (!prefs.getBoolean(Presets.AUTO_KEY, false)) return

        val connected: Boolean = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED ->
                when (intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)) {
                    BluetoothProfile.STATE_CONNECTED -> true
                    BluetoothProfile.STATE_DISCONNECTED -> false
                    else -> return
                }
            AudioManager.ACTION_HEADSET_PLUG -> intent.getIntExtra("state", 0) == 1
            else -> return
        }

        if (!connected) {
            val snapshot = prefs.getString(Presets.SNAPSHOT_KEY, null) ?: return
            Presets.restore(prefs, snapshot)
            prefs.edit().remove(Presets.SNAPSHOT_KEY).remove(Presets.LAST_KEY).apply()
            notifyUi(context)
            return
        }

        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        else @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        val address = device?.address ?: return
        val label = safeName(device) ?: address
        val preset = Presets.decodeMap(prefs.getString(Presets.MAP_KEY, "").orEmpty())[address]
            ?: prefs.getString(Presets.DEFAULT_KEY, null)?.takeIf { it.isNotBlank() }
            ?: return

        if (prefs.getString(Presets.SNAPSHOT_KEY, null) == null)
            prefs.edit().putString(Presets.SNAPSHOT_KEY, Presets.snapshot(prefs)).apply()
        Presets.write(prefs, preset)
        prefs.edit().putString(Presets.LAST_KEY, "$label ($address) -> $preset").apply()
        notifyUi(context)
    }

    private fun safeName(device: BluetoothDevice?): String? = try {
        device?.name
    } catch (e: SecurityException) { null }

    private fun notifyUi(context: Context) =
        context.sendBroadcast(Intent(Presets.ACTION_CHANGED).setPackage(context.packageName))
}
