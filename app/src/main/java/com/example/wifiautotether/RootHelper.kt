package com.example.wifiautotether

import android.util.Log
import java.io.DataOutputStream

object RootHelper {
    private const val TAG = "RootHelper"

    fun execRoot(vararg commands: String): String {
        val output = StringBuilder()
        try {
            val process = Runtime.getRuntime().exec("su")
            val os = DataOutputStream(process.outputStream)
            for (cmd in commands) {
                os.writeBytes("$cmd\n")
            }
            os.writeBytes("exit\n")
            os.flush()
            process.waitFor()
            output.append(process.inputStream.bufferedReader().readText())
            val err = process.errorStream.bufferedReader().readText()
            if (output.isNotEmpty()) Log.d(TAG, "Root stdout: $output")
            if (err.isNotEmpty()) Log.w(TAG, "Root stderr: $err")
        } catch (e: Exception) {
            Log.e(TAG, "Root exec failed", e)
        }
        return output.toString().trim()
    }

    fun getCurrentWifiSsid(): String? {
        val status = execRoot("cmd wifi status")
        val regex = Regex("""connected to "([^"]+)"""")
        val match = regex.find(status)
        if (match != null) {
            return match.groupValues[1]
        }
        val dump = execRoot("dumpsys wifi | grep -E 'mWifiInfo SSID:|SSID:'")
        val dumpRegex = Regex("""SSID:\s*"?([^",\n]+)"?""")
        val dumpMatch = dumpRegex.find(dump)
        val ssid = dumpMatch?.groupValues?.get(1)
        return if (ssid.isNullOrBlank() || ssid == "<unknown ssid>") null else ssid
    }

    fun isVpnActive(): Boolean {
        val ifconfig = execRoot("ip addr show")
        return ifconfig.contains("tun0:") || ifconfig.contains("wg0:")
    }

    /**
     * 使用已验证可用的 start-softap / stop-softap 控制热点
     */
    fun setHotspotEnabled(enable: Boolean) {
        if (enable) {
            execRoot("cmd wifi start-softap AIS wpa2 12345678")
        } else {
            execRoot("cmd wifi stop-softap")
        }
    }

    fun setVpnEnabled(enable: Boolean, vpnPackage: String, tileComponent: String) {
        if (vpnPackage.isBlank()) return
        val active = isVpnActive()
        if (enable && active) return
        if (!enable && !active) return

        if (tileComponent.isNotBlank()) {
            execRoot("cmd statusbar click-tile $tileComponent")
        }

        if (enable) {
            Thread.sleep(1200)
            if (!isVpnActive()) {
                execRoot("monkey -p $vpnPackage -c android.intent.category.LAUNCHER 1")
            }
        } else {
            Thread.sleep(1000)
            if (isVpnActive()) {
                execRoot("am force-stop $vpnPackage")
            }
        }
    }

    fun getInstalledVpnTiles(): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val raw = execRoot("pm query-services -a android.service.quicksettings.action.QS_TILE")
        val regex = Regex("""([a-zA-Z0-9_.]+)/([a-zA-Z0-9_.$]+)""")
        regex.findAll(raw).forEach { match ->
            val pkg = match.groupValues[1]
            val cls = match.groupValues[2]
            if (!pkg.startsWith("com.android.") && !pkg.startsWith("android")) {
                result.add(pkg to "$pkg/$cls")
            }
        }
        return result.distinct()
    }
}
