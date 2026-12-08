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
            if (err.isNotEmpty()) Log.w(TAG, "Root stderr: $err")
        } catch (e: Exception) {
            Log.e(TAG, "Root exec failed", e)
        }
        return output.toString().trim()
    }

    /**
     * 通过 su 获取当前已连接的 WiFi SSID（绕过 Android 后台位置限制）
     */
    fun getCurrentWifiSsid(): String? {
        val status = execRoot("cmd wifi status")
        // 匹配类似: Wifi is connected to "MyHomeWiFi"
        val regex = Regex("""connected to "([^"]+)"""")
        val match = regex.find(status)
        if (match != null) {
            return match.groupValues[1]
        }
        // 备用方案：从 dumpsys wifi 提取
        val dump = execRoot("dumpsys wifi | grep 'mWifiInfo SSID:'")
        val dumpRegex = Regex("""SSID:\s*"?([^",\n]+)"?""")
        val dumpMatch = dumpRegex.find(dump)
        val ssid = dumpMatch?.groupValues?.get(1)
        return if (ssid.isNullOrBlank() || ssid == "<unknown ssid>") null else ssid
    }

    /**
     * 检查当前是否已有活跃的 VPN 接口 (tun0 / wg0 / ppp0)
     */
    fun isVpnActive(): Boolean {
        val ifconfig = execRoot("ip addr show")
        return ifconfig.contains("tun0:") || ifconfig.contains("wg0:")
    }

    /**
     * 开启或关闭系统热点（使用系统已保存的热点名称与密码）
     */
    fun setHotspotEnabled(enable: Boolean) {
        if (enable) {
            // LineageOS / AOSP 通用原生指令，自动读取系统设置里的热点配置
            execRoot("cmd connectivity start-tethering wifi")
        } else {
            execRoot("cmd connectivity stop-tethering wifi")
        }
    }

    /**
     * 控制 VPN 开关
     * 支持三种模式：
     * 1. Tile 模式（推荐）：传入 "包名/TileService完整类名"，模拟点击状态栏磁贴
     * 2. Intent 广播模式：部分 VPN 支持 ACTION 启动/停止
     * 3. 强停模式：关闭时直接 am force-stop 对应包名
     */
    fun setVpnEnabled(enable: Boolean, vpnPackage: String, tileComponent: String) {
        if (vpnPackage.isBlank()) return
        val active = isVpnActive()
        if (enable && active) return
        if (!enable && !active) return

        if (tileComponent.isNotBlank()) {
            // 触发快捷设置磁贴（需要先在系统下拉栏把该 VPN 的磁贴添加进面板）
            execRoot("cmd statusbar click-tile $tileComponent")
        } else {
            if (enable) {
                // 兜底：拉起 VPN 主界面（部分客户端可配置启动即连接）
                execRoot("monkey -p $vpnPackage -c android.intent.category.LAUNCHER 1")
            } else {
                execRoot("am force-stop $vpnPackage")
            }
        }
    }

    /**
     * 获取设备上已安装且声明了 TileService 的应用，方便在 UI 中下拉选择
     */
    fun getInstalledVpnTiles(): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val raw = execRoot("pm query-services -a android.service.quicksettings.action.QS_TILE")
        // 解析 ComponentName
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
