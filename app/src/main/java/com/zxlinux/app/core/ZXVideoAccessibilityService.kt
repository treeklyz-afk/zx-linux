package com.zxlinux.app.core

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.zxlinux.app.ZXLinuxApp

/**
 * Lightweight, privacy-minimal AccessibilityService that checks ONLY foreground
 * package name changes (never reads screen content or passwords).
 * When the user opens YouTube, Instagram, TikTok, Facebook, or a browser while
 * Floating Download Service is enabled, it automatically pops up the floating icon.
 */
class ZXVideoAccessibilityService : AccessibilityService() {

    private val videoApps = setOf(
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "com.instagram.android",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.facebook.katana",
        "com.twitter.android",
        "com.x.android",
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.brave.browser",
        "com.microsoft.emmx"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val app = applicationContext as? ZXLinuxApp ?: return
        val st = app.videoDownloaderManager.state.value
        if (!st.floatingEnabled) return

        if (pkg in videoApps) {
            FloatingVideoService.setVisible(this, true)
        } else if (st.autoDetectOnly) {
            FloatingVideoService.setVisible(this, false)
        }
    }

    override fun onInterrupt() {
        // Nothing to interrupt
    }
}
