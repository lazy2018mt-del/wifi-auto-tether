package com.example.wifiautotether

import android.content.Context

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("auto_tether_prefs", Context.MODE_PRIVATE)

    var targetSsid: String
        get() = prefs.getString("target_ssid", "") ?: ""
        set(value) = prefs.edit().putString("target_ssid", value).apply()

    var vpnPackage: String
        get() = prefs.getString("vpn_package", "") ?: ""
        set(value) = prefs.edit().putString("vpn_package", value).apply()

    var vpnTileComponent: String
        get() = prefs.getString("vpn_tile", "") ?: ""
        set(value) = prefs.edit().putString("vpn_tile", value).apply()

    var serviceEnabled: Boolean
        get() = prefs.getBoolean("service_enabled", false)
        set(value) = prefs.edit().putBoolean("service_enabled", value).apply()
}
