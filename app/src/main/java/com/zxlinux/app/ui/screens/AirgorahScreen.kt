package com.zxlinux.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.ZxPackManager
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.theme.ZXColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

private data class ScannedAp(
    val ssid: String,
    val bssid: String,
    val rssi: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val band: String,
    val security: String,
    val capabilities: String,
    val widthMhz: Int,
    val estimatedMeters: Double
)

private data class ActiveWifiLink(
    val ssid: String = "Disconnected",
    val bssid: String = "—",
    val ipAddress: String = "—",
    val gateway: String = "—",
    val linkSpeedMbps: Int = 0,
    val frequencyMhz: Int = 0,
    val channel: Int = 0,
    val rssi: Int = -100,
    val wifiEnabled: Boolean = false
)

private data class NetIfaceInfo(
    val name: String,
    val ipv4: String,
    val isUp: Boolean,
    val mtu: Int
)

private data class CaptureFileInfo(
    val name: String,
    val path: String,
    val linuxPath: String,
    val sizeBytes: Long
)

private val AirgorahAccent = Color(0xFF06B6D4)
private val AirgorahCrimson = Color(0xFFEF4444)

private fun freqToChannel(freq: Int): Int = when {
    freq == 2484 -> 14
    freq in 2412..2472 -> (freq - 2407) / 5
    freq in 5170..5895 -> (freq - 5000) / 5
    freq in 5955..7115 -> (freq - 5950) / 5
    else -> 0
}

private fun freqToBand(freq: Int): String = when {
    freq in 2400..2500 -> "2.4 GHz"
    freq in 5000..5900 -> "5 GHz"
    freq in 5925..7125 -> "6 GHz"
    else -> "Unknown"
}

private fun parseSecurity(caps: String): String {
    val u = caps.uppercase(Locale.US)
    return when {
        u.contains("SAE") || u.contains("WPA3") -> "WPA3"
        u.contains("WPA2") || u.contains("RSN") -> "WPA2"
        u.contains("WPA") -> "WPA"
        u.contains("WEP") -> "WEP"
        else -> "OPEN"
    }
}

private fun securityColor(sec: String): Color = when (sec) {
    "WPA3" -> Color(0xFF10B981)
    "WPA2" -> AirgorahAccent
    "WPA" -> ZXColors.Amber
    "WEP" -> Color(0xFFF97316)
    else -> AirgorahCrimson
}

private fun estimateDistanceMeters(rssi: Int, freqMhz: Int): Double {
    if (freqMhz <= 0 || rssi >= 0) return 0.0
    val exp = (27.55 - (20.0 * kotlin.math.log10(freqMhz.toDouble())) + kotlin.math.abs(rssi)) / 20.0
    return (10.0.pow(exp) * 10.0).roundToInt() / 10.0
}

private fun rssiPercent(rssi: Int): Float = ((rssi + 100).coerceIn(0, 70) / 70f)

private fun intToIp(ip: Int): String {
    if (ip == 0) return "—"
    return "${ip and 0xff}.${ip shr 8 and 0xff}.${ip shr 16 and 0xff}.${ip shr 24 and 0xff}"
}

private fun channelWidthMhz(sr: ScanResult): Int = when (sr.channelWidth) {
    ScanResult.CHANNEL_WIDTH_40MHZ -> 40
    ScanResult.CHANNEL_WIDTH_80MHZ -> 80
    ScanResult.CHANNEL_WIDTH_160MHZ -> 160
    ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
    else -> 20
}

private fun isDeviceRooted(): Boolean {
    val paths = listOf(
        "/system/bin/su", "/system/xbin/su", "/sbin/su",
        "/system/sd/xbin/su", "/data/local/su", "/data/local/bin/su", "/su/bin/su"
    )
    return paths.any { File(it).exists() }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1_048_576 -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
private fun readActiveWifiLink(context: Context): ActiveWifiLink {
    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        ?: return ActiveWifiLink()
    val enabled = wm.isWifiEnabled
    if (!enabled) return ActiveWifiLink(wifiEnabled = false)
    val info = try { wm.connectionInfo } catch (_: Exception) { null }
    val dhcp = try { wm.dhcpInfo } catch (_: Exception) { null }
    val rawSsid = info?.ssid?.trim('"').orEmpty()
    val ssid = when {
        rawSsid.isBlank() || rawSsid == "<unknown ssid>" -> "Connected (grant Location)"
        else -> rawSsid
    }
    val freq = info?.frequency ?: 0
    return ActiveWifiLink(
        ssid = ssid,
        bssid = info?.bssid?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" } ?: "—",
        ipAddress = intToIp(dhcp?.ipAddress ?: info?.ipAddress ?: 0),
        gateway = intToIp(dhcp?.gateway ?: 0),
        linkSpeedMbps = info?.linkSpeed ?: 0,
        frequencyMhz = freq,
        channel = freqToChannel(freq),
        rssi = info?.rssi ?: -100,
        wifiEnabled = true
    )
}

@SuppressLint("MissingPermission")
private fun readCachedScanResults(context: Context): List<ScannedAp> {
    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        ?: return emptyList()
    return try {
        wm.scanResults.orEmpty()
            .sortedByDescending { it.level }
            .map { sr ->
                val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    sr.wifiSsid?.toString()?.trim('"').orEmpty()
                } else {
                    @Suppress("DEPRECATION")
                    sr.SSID.orEmpty()
                }
                ScannedAp(
                    ssid = ssid.ifBlank { "<Hidden Network>" },
                    bssid = sr.BSSID ?: "00:00:00:00:00:00",
                    rssi = sr.level,
                    frequencyMhz = sr.frequency,
                    channel = freqToChannel(sr.frequency),
                    band = freqToBand(sr.frequency),
                    security = parseSecurity(sr.capabilities.orEmpty()),
                    capabilities = sr.capabilities.orEmpty(),
                    widthMhz = channelWidthMhz(sr),
                    estimatedMeters = estimateDistanceMeters(sr.level, sr.frequency)
                )
            }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun listAndroidInterfaces(): List<NetIfaceInfo> {
    return try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .map { ni ->
                val ip = ni.inetAddresses?.toList().orEmpty()
                    .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }?.hostAddress
                    ?: ni.inetAddresses?.toList().orEmpty().firstOrNull { it is Inet4Address }?.hostAddress
                    ?: "—"
                NetIfaceInfo(
                    name = ni.name,
                    ipv4 = ip,
                    isUp = try { ni.isUp } catch (_: Exception) { false },
                    mtu = try { ni.mtu } catch (_: Exception) { 0 }
                )
            }
            .sortedByDescending { it.isUp }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun findCaptureFiles(engine: UbuntuEngine): List<CaptureFileInfo> {
    val exts = setOf("cap", "pcap", "pcapng", "22000", "hccapx")
    val out = mutableListOf<CaptureFileInfo>()
    val roots = listOf(
        engine.bootstrap.homeDir to "/home/zx",
        File("/sdcard/Download") to "/sdcard/Download"
    )
    for ((dir, linuxPrefix) in roots) {
        if (!dir.exists() || !dir.canRead()) continue
        try {
            dir.walkTopDown().maxDepth(4).filter { it.isFile && it.extension.lowercase(Locale.US) in exts }.take(40).forEach { f ->
                val rel = f.absolutePath.removePrefix(dir.absolutePath).trimStart('/')
                out.add(
                    CaptureFileInfo(
                        name = f.name,
                        path = f.absolutePath,
                        linuxPath = if (rel.isEmpty()) linuxPrefix else "$linuxPrefix/$rel",
                        sizeBytes = f.length()
                    )
                )
            }
        } catch (_: Exception) {
        }
    }
    return out
}

@Composable
fun AirgorahScreen(
    engine: UbuntuEngine,
    zxPackManager: ZxPackManager,
    onBack: () -> Unit,
    onOpenPackHub: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val packStatus by zxPackManager.status.collectAsState()

    var activeTab by remember { mutableIntStateOf(0) } // 0=Scan, 1=Interfaces, 2=Engine/CLI, 3=Report
    var hasLocationPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isScanning by remember { mutableStateOf(false) }
    var activeLink by remember { mutableStateOf(readActiveWifiLink(context)) }
    var networks by remember { mutableStateOf<List<ScannedAp>>(emptyList()) }
    var filterMode by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedAp by remember { mutableStateOf<ScannedAp?>(null) }
    var interfaces by remember { mutableStateOf(listAndroidInterfaces()) }
    var captures by remember { mutableStateOf<List<CaptureFileInfo>>(emptyList()) }
    var consoleOutput by remember { mutableStateOf("Tap any Airgorah engine button above to run real diagnostics inside ZX Linux.") }
    var runningCli by remember { mutableStateOf(false) }
    var agentInstalled by remember { mutableStateOf(false) }
    val rooted = remember { isDeviceRooted() }

    fun refreshScan(triggerActiveScan: Boolean) {
        activeLink = readActiveWifiLink(context)
        interfaces = listAndroidInterfaces()
        if (!hasLocationPerm) {
            return
        }
        isScanning = true
        scope.launch {
            if (triggerActiveScan) {
                withContext(Dispatchers.IO) {
                    try {
                        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                        @Suppress("DEPRECATION")
                        wm?.startScan()
                    } catch (_: Exception) {
                    }
                }
            }
            networks = withContext(Dispatchers.IO) { readCachedScanResults(context) }
            activeLink = readActiveWifiLink(context)
            isScanning = false
        }
    }

    fun runCli(command: String, label: String) {
        if (runningCli) return
        runningCli = true
        consoleOutput = "[$label]\nRunning: $command ..."
        scope.launch {
            val out = engine.runCommandOnce(command, "/home/zx", 45)
            consoleOutput = "[$label]\n${out.trim().ifBlank { "(no output)" }}"
            runningCli = false
        }
    }

    fun exportReport() {
        scope.launch(Dispatchers.IO) {
            val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
            val arr = JSONArray()
            networks.forEach { ap ->
                arr.put(JSONObject().apply {
                    put("ssid", ap.ssid)
                    put("bssid", ap.bssid)
                    put("security", ap.security)
                    put("rssi_dbm", ap.rssi)
                    put("frequency_mhz", ap.frequencyMhz)
                    put("channel", ap.channel)
                    put("band", ap.band)
                    put("width_mhz", ap.widthMhz)
                    put("est_distance_m", ap.estimatedMeters)
                    put("capabilities", ap.capabilities)
                })
            }
            val openCount = networks.count { it.security == "OPEN" || it.security == "WEP" }
            val wpa3Count = networks.count { it.security == "WPA3" }
            val wpa2Count = networks.count { it.security == "WPA2" }
            val reportObj = JSONObject().apply {
                put("tool", "ZX Airgorah Dashboard v6.4.0 (martin-olivier/airgorah v0.9.0)")
                put("timestamp", stamp)
                put("device_rooted", rooted)
                put("airgorah_agent_installed", agentInstalled)
                put("total_networks", networks.size)
                put("wpa3_count", wpa3Count)
                put("wpa2_count", wpa2Count)
                put("open_or_wep_count", openCount)
                put("networks", arr)
            }
            val homeDl = File(engine.bootstrap.homeDir, "Downloads").apply { mkdirs() }
            val outFile = File(homeDl, "airgorah-report-$stamp.json")
            outFile.writeText(reportObj.toString(2))

            var sdNote = ""
            try {
                val sdDir = File("/sdcard/Download/ZXAirgorah").apply { mkdirs() }
                if (sdDir.canWrite()) {
                    File(sdDir, outFile.name).writeText(reportObj.toString(2))
                    sdNote = "\n+ /sdcard/Download/ZXAirgorah/${outFile.name}"
                }
            } catch (_: Exception) {
            }

            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Saved /home/zx/Downloads/${outFile.name}$sdNote", Toast.LENGTH_LONG).show()
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPerm = granted
        if (granted) {
            refreshScan(true)
        } else {
            Toast.makeText(context, "Location permission is required by Android for live WiFi scanning.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        agentInstalled = withContext(Dispatchers.IO) {
            File(engine.bootstrap.rootfsDir, "usr/local/bin/airgorah-agent").exists()
        }
        captures = withContext(Dispatchers.IO) { findCaptureFiles(engine) }
        if (hasLocationPerm) {
            refreshScan(true)
        }
    }

    val filteredNetworks = remember(networks, filterMode, searchQuery) {
        networks.filter { ap ->
            val matchFilter = when (filterMode) {
                "2.4 GHz" -> ap.band == "2.4 GHz"
                "5 GHz" -> ap.band == "5 GHz"
                "WPA3/2" -> ap.security == "WPA3" || ap.security == "WPA2"
                "Open/WEP" -> ap.security == "OPEN" || ap.security == "WEP"
                else -> true
            }
            val q = searchQuery.trim().lowercase(Locale.US)
            val matchSearch = q.isEmpty() || ap.ssid.lowercase(Locale.US).contains(q) || ap.bssid.lowercase(Locale.US).contains(q)
            matchFilter && matchSearch
        }
    }

    val radarAnim = rememberInfiniteTransition(label = "radar")
    val radarAngle by radarAnim.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "angle"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZXColors.Background)
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0C12))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = ZXColors.TextPrimary, modifier = Modifier.size(18.dp))
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(listOf(AirgorahAccent, Color(0xFF0EA5E9), ZXColors.Primary))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Radar,
                    "Airgorah",
                    tint = Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(if (isScanning) radarAngle else 0f)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Airgorah", color = ZXColors.TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text(
                        "v0.9.0",
                        color = AirgorahAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(AirgorahAccent.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                Text(
                    "WiFi Security Audit • Authorized Use Only",
                    color = ZXColors.TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { exportReport() }) {
                Icon(Icons.Rounded.Download, "Export Report", tint = AirgorahAccent, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = {
                if (!hasLocationPerm) {
                    permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                } else {
                    refreshScan(true)
                }
            }) {
                Icon(Icons.Rounded.Refresh, "Scan WiFi", tint = ZXColors.PrimaryLight, modifier = Modifier.size(21.dp))
            }
        }

        // Environment Status Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPill(
                label = if (activeLink.wifiEnabled) "WiFi ON" else "WiFi OFF",
                ok = activeLink.wifiEnabled,
                okColor = Color(0xFF10B981)
            )
            StatusPill(
                label = if (hasLocationPerm) "Scan Ready" else "Grant Location",
                ok = hasLocationPerm,
                okColor = AirgorahAccent
            )
            StatusPill(
                label = if (agentInstalled) "airgorah-agent OK" else "Agent Missing",
                ok = agentInstalled,
                okColor = Color(0xFF10B981)
            )
            StatusPill(
                label = if (rooted) "Root Detected" else "Standard Mode (No Root)",
                ok = rooted,
                okColor = ZXColors.Amber
            )
        }

        // Tab Bar
        val tabs = listOf(
            "Scan (${networks.size})" to Icons.Rounded.Wifi,
            "Interfaces" to Icons.Rounded.Router,
            "Engine / CLI" to Icons.Rounded.Terminal,
            "Report" to Icons.Rounded.Assessment
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ZXColors.Surface)
                .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { idx, (label, icon) ->
                val selected = activeTab == idx
                val bg by animateColorAsState(
                    if (selected) AirgorahAccent.copy(alpha = 0.22f) else Color.Transparent,
                    label = "tabBg"
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(bg)
                        .clickable {
                            activeTab = idx
                            if (idx == 1) interfaces = listAndroidInterfaces()
                            if (idx == 2) {
                                scope.launch {
                                    captures = withContext(Dispatchers.IO) { findCaptureFiles(engine) }
                                }
                            }
                        }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        icon,
                        label,
                        tint = if (selected) AirgorahAccent else ZXColors.TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        label,
                        color = if (selected) Color.White else ZXColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (isScanning || runningCli) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = AirgorahAccent,
                trackColor = ZXColors.Surface
            )
        }

        when (activeTab) {
            // ================= TAB 0: LIVE WIFI SCAN =================
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Legal Authorized Use Notice
                    item {
                        ZXCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = ZXColors.Amber.copy(alpha = 0.45f),
                            backgroundColor = Color(0xFF171206),
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.Shield, null, tint = ZXColors.Amber, modifier = Modifier.size(16.dp))
                                Text(
                                    "Audit only WiFi networks you own or have permission to test. Live Scan works without root via Android WifiManager; monitor-mode packet capture requires root + compatible USB adapter.",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }

                    // Active WiFi Link Card
                    item {
                        ZXCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (activeLink.wifiEnabled) AirgorahAccent.copy(alpha = 0.55f) else ZXColors.CardBorder,
                            backgroundColor = Color(0xFF071419),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(
                                        if (activeLink.wifiEnabled) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                                        null,
                                        tint = if (activeLink.wifiEnabled) AirgorahAccent else ZXColors.TextMuted,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("ACTIVE CONNECTION", color = AirgorahAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        Text(activeLink.ssid, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("BSSID: ${activeLink.bssid}", color = ZXColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("${activeLink.rssi} dBm", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                        Text("${activeLink.linkSpeedMbps} Mbps", color = AirgorahAccent, fontSize = 10.sp)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MiniMetric("IP", activeLink.ipAddress)
                                    MiniMetric("Gateway", activeLink.gateway)
                                    MiniMetric("Band", if (activeLink.frequencyMhz > 0) "${activeLink.frequencyMhz} MHz" else "—")
                                    MiniMetric("Ch", if (activeLink.channel > 0) "${activeLink.channel}" else "—")
                                }
                            }
                        }
                    }

                    // Permission Request Card if needed
                    if (!hasLocationPerm) {
                        item {
                            ZXCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = AirgorahAccent.copy(alpha = 0.7f),
                                backgroundColor = Color(0xFF0A1722),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Enable Live WiFi Scan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        "Android requires Location permission to read nearby WiFi SSIDs, BSSIDs, channels, and signal strength (no root needed).",
                                        color = ZXColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                    Button(
                                        onClick = {
                                            permLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AirgorahAccent, contentColor = Color(0xFF041016)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Grant Location & Start Scan", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        // Search + Filter Row
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search SSID or BSSID...", fontSize = 12.sp, color = ZXColors.TextMuted) },
                                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = ZXColors.TextMuted, modifier = Modifier.size(18.dp)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AirgorahAccent,
                                        unfocusedBorderColor = ZXColors.CardBorder,
                                        focusedContainerColor = ZXColors.Surface,
                                        unfocusedContainerColor = ZXColors.Surface,
                                        focusedTextColor = ZXColors.TextPrimary,
                                        unfocusedTextColor = ZXColors.TextPrimary
                                    )
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("All", "2.4 GHz", "5 GHz", "WPA3/2", "Open/WEP").forEach { chip ->
                                        val sel = filterMode == chip
                                        Text(
                                            chip,
                                            color = if (sel) Color(0xFF041016) else ZXColors.TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (sel) AirgorahAccent else ZXColors.SurfaceVariant)
                                                .clickable { filterMode = chip }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredNetworks.isEmpty()) {
                            item {
                                ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Rounded.WifiOff, null, tint = ZXColors.TextMuted, modifier = Modifier.size(30.dp))
                                        Spacer(Modifier.height(6.dp))
                                        Text("No WiFi networks found yet", color = ZXColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Ensure WiFi & device Location toggle are ON, then tap Refresh.", color = ZXColors.TextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        } else {
                            items(filteredNetworks, key = { it.bssid + it.frequencyMhz }) { ap ->
                                ApCard(ap = ap, onClick = { selectedAp = ap })
                            }
                        }
                    }
                }
            }

            // ================= TAB 1: INTERFACES =================
            1 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ZXCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (agentInstalled) Color(0xFF10B981).copy(alpha = 0.6f) else ZXColors.Amber.copy(alpha = 0.6f),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    if (agentInstalled) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                    null,
                                    tint = if (agentInstalled) Color(0xFF10B981) else ZXColors.Amber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    if (agentInstalled) "airgorah-agent v0.9.0 ARM64 Ready" else "airgorah-agent Not Installed",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Text(
                                if (agentInstalled) {
                                    "Extracted from upstream martin-olivier/airgorah v0.9.0 (MIT) — stripped ARM64 daemon bundled inside zx1.tar. Native mobile UI replaces GTK4."
                                } else {
                                    "Update zx1.tar to v6.4.0 via Pack Hub to install airgorah-agent, iw, iproute2, macchanger, crunch & wireless-tools."
                                },
                                color = ZXColors.TextSecondary,
                                fontSize = 11.sp
                            )
                            if (!agentInstalled && !packStatus.isInstalling) {
                                Button(
                                    onClick = onOpenPackHub,
                                    colors = ButtonDefaults.buttonColors(containerColor = ZXColors.Primary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Open Pack Hub to Update zx1.tar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Text("ANDROID NETWORK INTERFACES", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    interfaces.forEach { ni ->
                        ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (ni.isUp) Color(0xFF10B981) else ZXColors.TextMuted)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ni.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                    Text("IPv4: ${ni.ipv4} • MTU: ${ni.mtu}", color = ZXColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                                Text(
                                    if (ni.isUp) "UP" else "DOWN",
                                    color = if (ni.isUp) Color(0xFF10B981) else ZXColors.TextMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { runCli("zx-airgorah interfaces", "Linux Interfaces") },
                            colors = ButtonDefaults.buttonColors(containerColor = AirgorahAccent, contentColor = Color(0xFF041016)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("iw / ip Check", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        Button(
                            onClick = { runCli("zx-airgorah deps", "Dependencies") },
                            colors = ButtonDefaults.buttonColors(containerColor = ZXColors.SurfaceElevated, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Check Tools", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }

                    ConsoleBox(consoleOutput)
                }
            }

            // ================= TAB 2: ENGINE / CAPTURES CLI =================
            2 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("AIRGORAH ENGINE & DIAGNOSTICS", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionButton("Status", Icons.Rounded.Info, AirgorahAccent, Modifier.weight(1f)) {
                            runCli("zx-airgorah status", "Environment Status")
                        }
                        QuickActionButton("Deps", Icons.Rounded.Security, Color(0xFF10B981), Modifier.weight(1f)) {
                            runCli("zx-airgorah deps", "Dependency Audit")
                        }
                        QuickActionButton("Version", Icons.Rounded.Radar, ZXColors.Primary, Modifier.weight(1f)) {
                            runCli("zx-airgorah version", "Version")
                        }
                    }
                    Button(
                        onClick = { runCli("zx-airgorah agent", "airgorah-agent Check") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (rooted) Color(0xFF10B981) else ZXColors.SurfaceElevated,
                            contentColor = if (rooted) Color(0xFF041016) else Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (rooted) "Launch / Probe airgorah-agent (Root)" else "Probe airgorah-agent (Needs Root + Monitor Adapter)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    ConsoleBox(consoleOutput)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("CAPTURE FILES (.cap / .pcap / .22000)", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = {
                            scope.launch { captures = withContext(Dispatchers.IO) { findCaptureFiles(engine) } }
                        }) {
                            Text("Rescan", color = AirgorahAccent, fontSize = 11.sp)
                        }
                    }
                    if (captures.isEmpty()) {
                        ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.FolderOpen, null, tint = ZXColors.TextMuted, modifier = Modifier.size(22.dp))
                                Text(
                                    "No .cap / .pcap / .pcapng files found in /home/zx or /sdcard/Download yet.",
                                    color = ZXColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    } else {
                        captures.forEach { cap ->
                            ZXCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { runCli("zx-airgorah inspect \"${cap.linuxPath}\"", "Inspect ${cap.name}") },
                                contentPadding = PaddingValues(11.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.Security, null, tint = AirgorahAccent, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cap.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(cap.linuxPath, color = ZXColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(formatFileSize(cap.sizeBytes), color = AirgorahAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // ================= TAB 3: SECURITY REPORT =================
            3 -> {
                val total = networks.size
                val wpa3 = networks.count { it.security == "WPA3" }
                val wpa2 = networks.count { it.security == "WPA2" }
                val wpa = networks.count { it.security == "WPA" }
                val risky = networks.count { it.security == "OPEN" || it.security == "WEP" }
                val chCounts = (1..13).associateWith { ch -> networks.count { it.band == "2.4 GHz" && it.channel == ch } }
                val maxCh = (chCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StatTile("TOTAL APs", "$total", AirgorahAccent, Modifier.weight(1f))
                        StatTile("WPA3", "$wpa3", Color(0xFF10B981), Modifier.weight(1f))
                        StatTile("WPA2", "$wpa2", Color(0xFF38BDF8), Modifier.weight(1f))
                        StatTile("OPEN/WEP", "$risky", AirgorahCrimson, Modifier.weight(1f))
                    }

                    ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("SECURITY POSTURE", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            PostureRow("WPA3 (Strong)", wpa3, total, Color(0xFF10B981))
                            PostureRow("WPA2 (Standard)", wpa2, total, AirgorahAccent)
                            PostureRow("WPA (Legacy)", wpa, total, ZXColors.Amber)
                            PostureRow("Open / WEP (Risk)", risky, total, AirgorahCrimson)
                        }
                    }

                    ZXCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("2.4 GHz CHANNEL CONGESTION (CH 1–13)", color = ZXColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                (1..13).forEach { ch ->
                                    val c = chCounts[ch] ?: 0
                                    val frac = (c.toFloat() / maxCh.toFloat()).coerceIn(0.05f, 1f)
                                    val barColor = when {
                                        c == 0 -> ZXColors.SurfaceElevated
                                        ch in setOf(1, 6, 11) -> AirgorahAccent
                                        else -> ZXColors.Primary
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                        if (c > 0) {
                                            Text("$c", color = ZXColors.TextSecondary, fontSize = 8.sp)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(12.dp)
                                                .height((72 * if (c == 0) 0.08f else frac).dp)
                                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                .background(barColor)
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text("$ch", color = ZXColors.TextMuted, fontSize = 8.sp)
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { exportReport() },
                        colors = ButtonDefaults.buttonColors(containerColor = AirgorahAccent, contentColor = Color(0xFF041016)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON Audit Report", fontWeight = FontWeight.Bold)
                    }

                    Text(
                        "Credits: Based on martin-olivier/airgorah v0.9.0 (MIT License). Native Kotlin dashboard built for ZX Linux.",
                        color = ZXColors.TextMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }

    // Access Point Detail Dialog
    selectedAp?.let { ap ->
        val secColor = securityColor(ap.security)
        AlertDialog(
            onDismissRequest = { selectedAp = null },
            containerColor = Color(0xFF0E1118),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        if (ap.security == "OPEN") Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        null,
                        tint = secColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(ap.ssid, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailLine("BSSID", ap.bssid)
                    DetailLine("Security", ap.security)
                    DetailLine("Signal", "${ap.rssi} dBm (~${ap.estimatedMeters} m)")
                    DetailLine("Band", "${ap.band} (${ap.frequencyMhz} MHz)")
                    DetailLine("Channel", "Ch ${ap.channel} • ${ap.widthMhz} MHz width")
                    DetailLine("Flags", ap.capabilities.ifBlank { "None" })
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when (ap.security) {
                            "OPEN" -> "Risk: Unencrypted traffic! Avoid sensitive logins on this AP."
                            "WEP" -> "Risk: WEP is deprecated and easily broken. Upgrade to WPA2/WPA3."
                            "WPA" -> "Notice: Legacy WPA/TKIP detected. Prefer WPA2-AES or WPA3."
                            "WPA3" -> "Good: Modern SAE/WPA3 protection enabled."
                            else -> "Standard: WPA2 protection enabled."
                        },
                        color = secColor,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    copyToClipboard(context, "BSSID", "${ap.ssid} | ${ap.bssid} | Ch ${ap.channel} | ${ap.security}")
                    selectedAp = null
                }) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = AirgorahAccent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy", color = AirgorahAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedAp = null }) {
                    Icon(Icons.Rounded.Close, null, tint = ZXColors.TextSecondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Close", color = ZXColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ApCard(ap: ScannedAp, onClick: () -> Unit) {
    val secCol = securityColor(ap.security)
    val frac = rssiPercent(ap.rssi)
    ZXCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (ap.security == "OPEN" || ap.security == "WEP") AirgorahCrimson.copy(alpha = 0.45f) else ZXColors.CardBorder,
        onClick = onClick,
        contentPadding = PaddingValues(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color(0xFF232734),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawArc(
                        color = secCol,
                        startAngle = -90f,
                        sweepAngle = 360f * frac,
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    "${ap.rssi}",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        ap.ssid,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        ap.security,
                        color = secCol,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(secCol.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Text(
                    ap.bssid,
                    color = ZXColors.TextMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    "${ap.band} • Ch ${ap.channel} • ${ap.widthMhz} MHz • ~${ap.estimatedMeters}m",
                    color = ZXColors.TextSecondary,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, ok: Boolean, okColor: Color) {
    val c = if (ok) okColor else ZXColors.TextMuted
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(c.copy(alpha = 0.13f))
            .border(1.dp, c.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(c))
        Text(label, color = if (ok) Color.White else ZXColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MiniMetric(label: String, value: String) {
    Column {
        Text(label, color = ZXColors.TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ZXCard(
        modifier = modifier,
        borderColor = color.copy(alpha = 0.5f),
        onClick = onClick,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, label, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(3.dp))
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ConsoleBox(output: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 260.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF04060A))
            .border(1.dp, ZXColors.CardBorder, RoundedCornerShape(12.dp))
            .verticalScroll(rememberScrollState())
            .padding(10.dp)
    ) {
        Text(
            output,
            color = Color(0xFF9BE9A8),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 14.sp
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    ZXCard(modifier = modifier, borderColor = color.copy(alpha = 0.45f), contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(label, color = ZXColors.TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun PostureRow(label: String, count: Int, total: Int, color: Color) {
    val pct = if (total > 0) count.toFloat() / total.toFloat() else 0f
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ZXColors.TextSecondary, fontSize = 11.sp)
            Text("$count (${(pct * 100).roundToInt()}%)", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = ZXColors.SurfaceElevated
        )
    }
}

@Composable
private fun DetailLine(k: String, v: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$k:", color = ZXColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(68.dp))
        Text(v, color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
    }
}
