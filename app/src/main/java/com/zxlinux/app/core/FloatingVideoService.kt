package com.zxlinux.app.core

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.zxlinux.app.FloatingPickerActivity
import com.zxlinux.app.MainActivity
import com.zxlinux.app.R
import com.zxlinux.app.ZXLinuxApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Floating overlay download bubble service.
 * Shows a sleek draggable Flame Orange/Red download button over YouTube, Instagram,
 * Chrome, TikTok, or any app. Tapping it opens FloatingPickerActivity for real
 * yt-dlp format/resolution selection and downloads straight to /sdcard/Download/ZXVideos.
 */
class FloatingVideoService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleView: View? = null
    private var bubbleAdded = false
    private var badgeView: TextView? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        createChannel()
        startForegroundCompat()

        val app = applicationContext as? ZXLinuxApp
        app?.videoDownloaderManager?.setFloatingEnabled(true)

        if (app != null) {
            serviceScope.launch {
                app.videoDownloaderManager.state.collectLatest { st ->
                    badgeView?.let { tv ->
                        if (st.downloading) {
                            tv.visibility = View.VISIBLE
                            tv.text = "${(st.progressPct * 100).toInt()}%"
                        } else {
                            tv.visibility = View.GONE
                        }
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                (applicationContext as? ZXLinuxApp)?.videoDownloaderManager?.setFloatingEnabled(false)
                removeBubble()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_HIDE -> {
                bubbleView?.visibility = View.GONE
            }
            ACTION_SHOW -> {
                if (Settings.canDrawOverlays(this)) {
                    ensureBubbleAdded()
                    bubbleView?.visibility = View.VISIBLE
                }
            }
            else -> {
                val app = applicationContext as? ZXLinuxApp
                val autoOnly = app?.videoDownloaderManager?.state?.value?.autoDetectOnly ?: false
                if (Settings.canDrawOverlays(this)) {
                    ensureBubbleAdded()
                    bubbleView?.visibility = if (autoOnly) View.GONE else View.VISIBLE
                }
            }
        }
        return START_STICKY
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureBubbleAdded() {
        if (bubbleAdded || windowManager == null || !Settings.canDrawOverlays(this)) return

        val root = FrameLayout(this)
        val size = dp(56)

        val circle = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#EF4444"), Color.parseColor("#F97316"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), Color.parseColor("#FFFFFF"))
            }
            elevation = dp(8).toFloat()
        }

        val icon = ImageView(this).apply {
            setImageResource(android.R.drawable.stat_sys_download)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
        val iconParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
        circle.addView(icon, iconParams)

        val circleParams = FrameLayout.LayoutParams(size, size, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(dp(4), dp(8), dp(4), dp(4))
        }
        root.addView(circle, circleParams)

        val badge = TextView(this).apply {
            text = "0%"
            textSize = 9f
            setTextColor(Color.WHITE)
            setPadding(dp(5), dp(1), dp(5), dp(1))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#10B981"))
                cornerRadius = dp(8).toFloat()
            }
            visibility = View.GONE
        }
        badgeView = badge
        root.addView(badge, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END))

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - dp(72)
            y = resources.displayMetrics.heightPixels / 2 - dp(40)
        }
        layoutParams = params

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) moved = true
                    params.x = startX + dx
                    params.y = startY + dy
                    try { windowManager?.updateViewLayout(root, params) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val pickerIntent = Intent(this, FloatingPickerActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            ZXVideoAccessibilityService.lastDetectedUrl?.let { detected ->
                                putExtra(FloatingPickerActivity.EXTRA_DETECTED_URL, detected)
                            }
                        }
                        startActivity(pickerIntent)
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager?.addView(root, params)
            bubbleView = root
            bubbleAdded = true
        } catch (_: Exception) {
        }
    }

    private fun removeBubble() {
        if (bubbleAdded && bubbleView != null) {
            try { windowManager?.removeView(bubbleView) } catch (_: Exception) {}
        }
        bubbleView = null
        bubbleAdded = false
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "ZX Floating Downloader", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Keeps the floating YouTube/Instagram download icon active"
                }
            )
        }
    }

    private fun startForegroundCompat() {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingVideoService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ZX Floating Video Downloader")
            .setContentText("Tap floating icon over YouTube / Instagram to download")
            .setContentIntent(openApp)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    override fun onDestroy() {
        removeBubble()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "zx_floating_dl_channel"
        const val NOTIF_ID = 4422
        const val ACTION_START = "com.zxlinux.app.floating.START"
        const val ACTION_SHOW = "com.zxlinux.app.floating.SHOW"
        const val ACTION_HIDE = "com.zxlinux.app.floating.HIDE"
        const val ACTION_STOP = "com.zxlinux.app.floating.STOP"

        fun start(context: Context) {
            val intent = Intent(context, FloatingVideoService::class.java).apply { action = ACTION_START }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingVideoService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }

        fun setVisible(context: Context, visible: Boolean) {
            val intent = Intent(context, FloatingVideoService::class.java).apply {
                action = if (visible) ACTION_SHOW else ACTION_HIDE
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
