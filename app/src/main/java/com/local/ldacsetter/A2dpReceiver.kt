package com.local.ldacsetter

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

class A2dpReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED) return

        val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
        if (state != BluetoothProfile.STATE_CONNECTED) return

        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            ?: return

        val profile = LdacManager.findActiveProfile(context, device.address) ?: return

        val pendingResult = goAsync()
        Handler(Looper.getMainLooper()).postDelayed({
            LdacManager.applyConfigForDevice(context, profile.mac, profile.mode) {
                pendingResult.finish()
            }
        }, 2500)
    }
}
