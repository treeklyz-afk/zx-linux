package com.zxlinux.app.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.zxlinux.app.MainActivity
import com.zxlinux.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.InetSocketAddress
import java.net.Socket

data class ActiveServerPort(
    val port: Int,
    val label: String,
    val url: String
)

/**
 * Android Foreground Service that keeps ZX Linux PRoot shell, XFCE/VNC desktop,
 * and user-deployed localhost servers (Python, Node, Flask, code-server, etc.)
 * alive in the background even when the user switches apps or turns off the screen.
 */
class ZXLinuxService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var startEpochMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundClean()
                return START_NOT_STICKY
            }
            else -> {
                startEpochMs = if (startEpochMs == 0L) System.currentTimeMillis() else startEpochMs
                acquireLocks()
                val notification = buildNotification(uptimeText = "Starting...", activePorts = emptyList())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                _isRunning.value = true
                startMonitoring()
                return START_STICKY
            }
        }
    }

    private fun startMonitoring() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                val elapsedSec = ((System.currentTimeMillis() - startEpochMs) / 1000L).coerceAtLeast(0L)
                val h = elapsedSec / 3600L
                val m = (elapsedSec % 3600L) / 60L
                val s = elapsedSec % 60L
                val uptime = if (h > 0) "${h}h ${m}m" else if (m > 0) "${m}m ${s}s" else "${s}s"
                _uptimeLabel.value = uptime

                val ports = scanLocalhostPorts()
                _activePorts.value = ports

                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(uptime, ports))
                delay(5000L)
            }
        }
    }

    private fun scanLocalhostPorts(): List<ActiveServerPort> {
        val candidates = listOf(
            8080 to "WebApp HTTP",
            8081 to "Game / Dev HTTP",
            3000 to "Node / React",
            5000 to "Flask / API",
            5173 to "Vite Dev Server",
            8000 to "Python HTTP",
            8443 to "code-server",
            6080 to "noVNC Desktop",
            5901 to "TigerVNC",
            2222 to "SSH Server"
        )
        return candidates.mapNotNull { (port, label) ->
            val open = try {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress("127.0.0.1", port), 120)
                    true
                }
            } catch (_: Exception) {
                false
            }
            if (open) {
                ActiveServerPort(
                    port = port,
                    label = label,
                    url = "http://127.0.0.1:$port"
                )
            } else null
        }
    }

    private fun buildNotification(uptimeText: String, activePorts: List<ActiveServerPort>): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, ZXLinuxService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val summary = if (activePorts.isEmpty()) {
            "ZX Linux background engine active • Uptime $uptimeText"
        } else {
            val portList = activePorts.joinToString(", ") { ":${it.port}" }
            "${activePorts.size} live server(s) ($portList) • $uptimeText"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_zx)
            .setContentTitle("ZX Linux Service Active")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, "Open", openPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ZX Linux Background Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps ZX Linux downloads, shell, and deployed servers running in the background."
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun acquireLocks() {
        try {
            if (wakeLock?.isHeld != true) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZXLinux::ServerWakeLock")
                wakeLock?.acquire(12 * 60 * 60 * 1000L) // up to 12 hours continuous
            }
        } catch (_: Exception) {
        }
        try {
            if (wifiLock?.isHeld != true) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "ZXLinux::ServerWifiLock")
                wifiLock?.acquire()
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseLocks() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        try {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
        wifiLock = null
    }

    private fun stopForegroundClean() {
        monitorJob?.cancel()
        releaseLocks()
        _isRunning.value = false
        _activePorts.value = emptyList()
        _uptimeLabel.value = "Stopped"
        startEpochMs = 0L
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        releaseLocks()
        _isRunning.value = false
        _uptimeLabel.value = "Stopped"
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "zx_linux_bg_service"
        const val NOTIFICATION_ID = 2026
        const val DOWNLOAD_NOTIFICATION_ID = 2027
        const val ACTION_START = "com.zxlinux.app.ACTION_START_SERVICE"
        const val ACTION_STOP = "com.zxlinux.app.ACTION_STOP_SERVICE"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _uptimeLabel = MutableStateFlow("Stopped")
        val uptimeLabel: StateFlow<String> = _uptimeLabel.asStateFlow()

        private val _activePorts = MutableStateFlow<List<ActiveServerPort>>(emptyList())
        val activePorts: StateFlow<List<ActiveServerPort>> = _activePorts.asStateFlow()

        fun start(context: Context) {
            try {
                val intent = Intent(context, ZXLinuxService::class.java).apply {
                    action = ACTION_START
                }
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, ZXLinuxService::class.java).apply {
                    action = ACTION_STOP
                }
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun toggle(context: Context) {
            if (_isRunning.value) stop(context) else start(context)
        }

        fun updateDownloadNotification(context: Context, title: String, detail: String, progressPct: Int) {
            try {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        "ZX Linux Background Service",
                        NotificationManager.IMPORTANCE_LOW
                    )
                    nm.createNotificationChannel(ch)
                }
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPending = PendingIntent.getActivity(
                    context,
                    2,
                    openIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_zx)
                    .setContentTitle(title)
                    .setContentText(detail)
                    .setProgress(100, progressPct.coerceIn(0, 100), progressPct <= 0)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setContentIntent(openPending)
                    .build()
                nm.notify(DOWNLOAD_NOTIFICATION_ID, notif)
            } catch (_: Exception) {
            }
        }

        fun clearDownloadNotification(context: Context) {
            try {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(DOWNLOAD_NOTIFICATION_ID)
            } catch (_: Exception) {
            }
        }
    }
}
