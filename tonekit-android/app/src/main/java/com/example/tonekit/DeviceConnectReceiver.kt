package com.example.tonekit

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager

/** Manifest receiver: works even while the effect service is not running. */
class DeviceConnectReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) =
        DevicePresetController.onEvent(context, intent)

    companion object {
        val ACTIONS = arrayOf(
            BluetoothDevice.ACTION_ACL_CONNECTED,
            BluetoothDevice.ACTION_ACL_DISCONNECTED,
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
            AudioManager.ACTION_HEADSET_PLUG,
        )
    }
}
