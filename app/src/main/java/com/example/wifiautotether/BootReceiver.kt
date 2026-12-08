package com.example.wifiautotether

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            val prefs = PrefsManager(context)
            if (prefs.serviceEnabled) {
                context.startForegroundService(Intent(context, WifiMonitorService::class.java))
            }
        }
    }
}
