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

    /**
     * 获取历史用过的 VPN 包名（默认包含 FlClash 与 WEB3 加速器，最新使用的排在最前）
     */
    fun getSavedPackages(): List<String> {
        val raw = prefs.getString("saved_packages", "") ?: ""
        val customList = if (raw.isBlank()) emptyList() else raw.split("||").map { it.trim() }.filter { it.isNotEmpty() }
        val defaults = listOf("com.follow.clash", "com.web3jsq.web3jsq")
        return (customList + defaults).distinct()
    }

    fun addSavedPackage(pkg: String) {
        val clean = pkg.trim()
        if (clean.isEmpty()) return
        val current = getSavedPackages().toMutableList()
        current.remove(clean)
        current.add(0, clean)
        prefs.edit().putString("saved_packages", current.take(15).joinToString("||")).apply()
    }

    /**
     * 获取历史用过的 VPN 快捷磁贴组件（默认包含 FlClash 与 WEB3 加速器）
     */
    fun getSavedTiles(): List<String> {
        val raw = prefs.getString("saved_tiles", "") ?: ""
        val customList = if (raw.isBlank()) emptyList() else raw.split("||").map { it.trim() }.filter { it.isNotEmpty() }
        val defaults = listOf(
            "com.follow.clash/com.follow.clash.TileService",
            "com.web3jsq.web3jsq/com.web3jsq.web3jsq.VpnTileService"
        )
        return (customList + defaults).distinct()
    }

    fun addSavedTile(tile: String) {
        val clean = tile.trim()
        if (clean.isEmpty()) return
        val current = getSavedTiles().toMutableList()
        current.remove(clean)
        current.add(0, clean)
        prefs.edit().putString("saved_tiles", current.take(15).joinToString("||")).apply()
    }
}
