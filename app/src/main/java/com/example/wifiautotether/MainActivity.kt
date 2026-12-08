package com.example.wifiautotether

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ConfigScreen()
                }
            }
        }
    }
}

@Composable
fun ConfigScreen() {
    val context = LocalContext.current
    val prefs = remember { PrefsManager(context) }
    val scope = rememberCoroutineScope()

    var ssidInput by remember { mutableStateOf(prefs.targetSsid) }
    var vpnPkgInput by remember { mutableStateOf(prefs.vpnPackage) }
    var vpnTileInput by remember { mutableStateOf(prefs.vpnTileComponent) }
    var isRunning by remember { mutableStateOf(prefs.serviceEnabled) }
    var detectedTiles by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var rootStatus by remember { mutableStateOf("未检测") }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val id = RootHelper.execRoot("id")
            rootStatus = if (id.contains("uid=0")) "已获取 Root 权限" else "未获取 Root 权限！"
            detectedTiles = RootHelper.getInstalledVpnTiles()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Wi-Fi 自动热点 & VPN 监控", style = MaterialTheme.typography.headlineSmall)
        Text("权限状态：$rootStatus", color = MaterialTheme.colorScheme.primary)

        // 1. 目标 Wi-Fi 设置
        OutlinedTextField(
            value = ssidInput,
            onValueChange = { ssidInput = it },
            label = { Text("目标 Wi-Fi 名称 (SSID)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Button(
            onClick = {
                scope.launch(Dispatchers.IO) {
                    val current = RootHelper.getCurrentWifiSsid()
                    withContext(Dispatchers.Main) {
                        if (current != null) {
                            ssidInput = current
                            Toast.makeText(context, "已填入当前 Wi-Fi: $current", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "当前未连接 Wi-Fi", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("一键获取当前连接的 Wi-Fi 名称")
        }

        // 2. VPN 软件与磁贴设置
        OutlinedTextField(
            value = vpnPkgInput,
            onValueChange = { vpnPkgInput = it },
            label = { Text("VPN 应用包名 (如 com.github.kr328.clash)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = vpnTileInput,
            onValueChange = { vpnTileInput = it },
            label = { Text("VPN 快捷磁贴组件 (推荐，点击下方列表自动填入)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (detectedTiles.isNotEmpty()) {
            Text("点击选择已识别的快捷设置磁贴：", style = MaterialTheme.typography.labelMedium)
            LazyColumn(modifier = Modifier.heightIn(max = 140.dp)) {
                items(detectedTiles) { (pkg, component) ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clickable {
                                vpnPkgInput = pkg
                                vpnTileInput = component
                            }
                    ) {
                        Text(
                            text = component,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // 3. 保存并启停监控
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    prefs.targetSsid = ssidInput
                    prefs.vpnPackage = vpnPkgInput
                    prefs.vpnTileComponent = vpnTileInput
                    prefs.serviceEnabled = true
                    isRunning = true
                    context.startForegroundService(Intent(context, WifiMonitorService::class.java))
                    Toast.makeText(context, "配置已保存，监控已启动", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isRunning) "更新配置并重启" else "保存并启动监控")
            }

            OutlinedButton(
                onClick = {
                    prefs.serviceEnabled = false
                    isRunning = false
                    context.stopService(Intent(context, WifiMonitorService::class.java))
                    Toast.makeText(context, "监控已停止", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("停止监控")
            }
        }
    }
}
