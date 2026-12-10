package com.pacjonek.btbridge

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

import android.os.Build

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val prefs = context.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
        val shouldAutostart = prefs.getBoolean(Prefs.KEY_AUTOSTART_BOOT, false)

        if (!shouldAutostart) return

        val hasBtPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
                    PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        if (hasBtPerm) {
            try {
                // Start the RFCOMM listener service on boot
                context.startForegroundService(Intent(context, BtBridgeService::class.java))
            } catch (e: Exception) {
                // Guard against ForegroundServiceStartNotAllowedException on strict OEMs
                e.printStackTrace()
            }
        }
    }
}