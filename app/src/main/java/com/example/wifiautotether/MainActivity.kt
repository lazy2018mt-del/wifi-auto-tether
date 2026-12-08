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

@OptIn(ExperimentalMaterial3Api::class)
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

    var savedPackages by remember { mutableStateOf(prefs.getSavedPackages()) }
    var savedTiles by remember { mutableStateOf(prefs.getSavedTiles()) }
    var pkgMenuExpanded by remember { mutableStateOf(false) }
    var tileMenuExpanded by remember { mutableStateOf(false) }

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
        verticalArrangement = Arrangement.spacedBy(12.dp)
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

        // 2. VPN 应用包名（支持手动输入 + 历史下拉菜单）
        ExposedDropdownMenuBox(
            expanded = pkgMenuExpanded,
            onExpandedChange = { pkgMenuExpanded = !pkgMenuExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = vpnPkgInput,
                onValueChange = { vpnPkgInput = it },
                label = { Text("VPN 应用包名（点右侧下拉切换历史）") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = pkgMenuExpanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                singleLine = true
            )
            ExposedDropdownMenu(
                expanded = pkgMenuExpanded,
                onDismissRequest = { pkgMenuExpanded = false }
            ) {
                savedPackages.forEach { pkg ->
                    DropdownMenuItem(
                        text = { Text(pkg) },
                        onClick = {
                            vpnPkgInput = pkg
                            // 切换到已知默认项时自动匹配对应磁贴，方便一键切换
                            if (pkg == "com.follow.clash") {
                                vpnTileInput = "com.follow.clash/com.follow.clash.TileService"
                            } else if (pkg == "com.web3jsq.web3jsq") {
                                vpnTileInput = "com.web3jsq.web3jsq/com.web3jsq.web3jsq.VpnTileService"
                            }
                            pkgMenuExpanded = false
                        }
                    )
                }
            }
        }

        // 3. VPN 快捷磁贴组件（支持手动输入 + 历史下拉菜单）
        ExposedDropdownMenuBox(
            expanded = tileMenuExpanded,
            onExpandedChange = { tileMenuExpanded = !tileMenuExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = vpnTileInput,
                onValueChange = { vpnTileInput = it },
                label = { Text("VPN 快捷磁贴组件（点右侧下拉切换历史）") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tileMenuExpanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                singleLine = true
            )
            ExposedDropdownMenu(
                expanded = tileMenuExpanded,
                onDismissRequest = { tileMenuExpanded = false }
            ) {
                savedTiles.forEach { tile ->
                    DropdownMenuItem(
                        text = { Text(tile) },
                        onClick = {
                            vpnTileInput = tile
                            val pkgPart = tile.substringBefore("/", "")
                            if (pkgPart.isNotEmpty()) {
                                vpnPkgInput = pkgPart
                            }
                            tileMenuExpanded = false
                        }
                    )
                }
            }
        }

        if (detectedTiles.isNotEmpty()) {
            Text("系统已识别的快捷设置磁贴（点选可填入）：", style = MaterialTheme.typography.labelMedium)
            LazyColumn(modifier = Modifier.heightIn(max = 120.dp)) {
                items(detectedTiles) { (pkg, component) ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clickable {
                                vpnPkgInput = pkg
                                vpnTileInput = component
                            }
                    ) {
                        Text(
                            text = component,
                            modifier = Modifier.padding(8.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // 4. 保存并启停监控
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    prefs.targetSsid = ssidInput.trim()
                    prefs.vpnPackage = vpnPkgInput.trim()
                    prefs.vpnTileComponent = vpnTileInput.trim()
                    prefs.addSavedPackage(vpnPkgInput)
                    prefs.addSavedTile(vpnTileInput)
                    savedPackages = prefs.getSavedPackages()
                    savedTiles = prefs.getSavedTiles()

                    prefs.serviceEnabled = true
                    isRunning = true
                    context.startForegroundService(Intent(context, WifiMonitorService::class.java))
                    Toast.makeText(context, "配置与历史已保存，监控已启动", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isRunning) "保存并重启监控" else "保存并启动监控")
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
