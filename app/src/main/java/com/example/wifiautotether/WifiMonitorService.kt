package com.example.wifiautotether

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.IBinder
import kotlinx.coroutines.*

class WifiMonitorService : Service() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var connectivityManager: ConnectivityManager
    private lateinit var prefs: PrefsManager
    private var isTriggeredByTargetWifi = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            checkWifiState()
        }

        override fun onLost(network: Network) {
            checkWifiState()
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsManager(this)
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        startForegroundNotification("正在监听 Wi-Fi 状态...")

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        connectivityManager.registerNetworkCallback(request, networkCallback)

        // 启动时立即检查一次当前状态
        checkWifiState()
    }

    private fun checkWifiState() {
        scope.launch {
            // 稍微延迟等待 DHCP 和系统状态就绪
            delay(1500)
            val targetSsid = prefs.targetSsid.trim()
            if (targetSsid.isEmpty()) return@launch

            val currentSsid = RootHelper.getCurrentWifiSsid()
            if (currentSsid == targetSsid) {
                if (!isTriggeredByTargetWifi) {
                    isTriggeredByTargetWifi = true
                    updateNotification("已连接 $targetSsid：正在开启热点和 VPN")
                    RootHelper.setHotspotEnabled(true)
                    delay(1000)
                    RootHelper.setVpnEnabled(true, prefs.vpnPackage, prefs.vpnTileComponent)
                }
            } else {
                // 仅当之前是由目标 WiFi 触发开启过，或者当前处于非目标 WiFi 时执行关闭
                if (isTriggeredByTargetWifi) {
                    isTriggeredByTargetWifi = false
                    updateNotification("已离开 $targetSsid：正在关闭热点和 VPN")
                    RootHelper.setVpnEnabled(false, prefs.vpnPackage, prefs.vpnTileComponent)
                    delay(500)
                    RootHelper.setHotspotEnabled(false)
                }
            }
        }
    }

    private fun startForegroundNotification(text: String) {
        val channelId = "wifi_monitor_channel"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(channelId, "Wi-Fi 自动热点监控", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Wi-Fi 自动触发服务运行中")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        startForeground(1001, notification)
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        val notification = Notification.Builder(this, "wifi_monitor_channel")
            .setContentTitle("Wi-Fi 自动触发服务运行中")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        nm.notify(1001, notification)
    }

    override fun onDestroy() {
        connectivityManager.unregisterNetworkCallback(networkCallback)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
