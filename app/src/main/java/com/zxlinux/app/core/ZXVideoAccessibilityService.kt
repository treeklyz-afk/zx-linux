package com.zxlinux.app.core

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.zxlinux.app.ZXLinuxApp

/**
 * Smart video-app detector for ZX Floating Video Downloader.
 * - Supports YouTube, ReVanced, YouTube Go, Instagram, Instagram Lite, Threads,
 *   Facebook, Facebook Lite, TikTok, TikTok Lite, ShareChat, Moj, X, Reddit,
 *   Pinterest, Snapchat, Telegram & ALL major Android browsers.
 * - For known BROWSER packages only, inspects the address bar view ID to
 *   auto-populate the current video URL when the user taps the floating icon.
 * - Never reads chat messages, passwords, or non-browser text.
 */
class ZXVideoAccessibilityService : AccessibilityService() {

    private val videoApps = setOf(
        // YouTube family
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "app.rvx.android.youtube",
        "com.google.android.apps.youtube.music",
        "com.google.android.apps.youtube.mango",
        "org.schabi.newpipe",
        "free.rm.skytube.oss",
        // Instagram & Lite
        "com.instagram.android",
        "com.instagram.lite",
        "com.instagram.barcelona",
        // Facebook & Lite
        "com.facebook.katana",
        "com.facebook.lite",
        // TikTok & Lite
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.aweme",
        // Other social video apps
        "com.twitter.android",
        "com.x.android",
        "com.reddit.frontpage",
        "com.pinterest",
        "com.snapchat.android",
        "org.telegram.messenger",
        "in.mohalla.sharechat",
        "in.mohalla.video"
    )

    private val browserUrlViewIds = mapOf(
        "com.android.chrome" to listOf("com.android.chrome:id/url_bar"),
        "com.chrome.beta" to listOf("com.chrome.beta:id/url_bar"),
        "com.chrome.dev" to listOf("com.chrome.dev:id/url_bar"),
        "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
        "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
        "com.kiwibrowser.browser" to listOf("com.kiwibrowser.browser:id/url_bar"),
        "com.sec.android.app.sbrowser" to listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text"),
        "org.mozilla.firefox" to listOf("org.mozilla.firefox:id/mozac_browser_toolbar_url_view", "org.mozilla.firefox:id/url_bar_title"),
        "com.opera.browser" to listOf("com.opera.browser:id/url_field"),
        "com.opera.mini.native" to listOf("com.opera.mini.native:id/url_field"),
        "com.duckduckgo.mobile.android" to listOf("com.duckduckgo.mobile.android:id/omnibarTextInput"),
        "com.vivo.browser" to listOf("com.vivo.browser:id/url_bar", "com.vivo.browser:id/search_bar"),
        "com.heytap.browser" to listOf("com.heytap.browser:id/url_bar"),
        "com.mi.globalbrowser" to listOf("com.mi.globalbrowser:id/url"),
        "com.ucmobile.intl" to listOf("com.ucmobile.intl:id/url_bar"),
        "com.UCMobile.intl" to listOf("com.UCMobile.intl:id/url_bar")
    )

    private val supportedPkgKeywords = listOf(
        "youtube", "instagram", "tiktok", "facebook", "reels", "browser", "chrome", "firefox", "brave", "sharechat", "moj"
    )

    private fun isSupportedPackage(pkg: String): Boolean {
        if (pkg in videoApps || pkg in browserUrlViewIds.keys) return true
        val lower = pkg.lowercase()
        return supportedPkgKeywords.any { lower.contains(it) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val pkg = ev.packageName?.toString() ?: return
        if (pkg == "com.android.systemui") return

        val app = applicationContext as? ZXLinuxApp ?: return
        val st = app.videoDownloaderManager.state.value
        if (!st.floatingEnabled) return

        if (pkg == packageName) {
            FloatingVideoService.setVisible(this, false)
            return
        }

        if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastForegroundPkg = pkg
            if (isSupportedPackage(pkg)) {
                FloatingVideoService.setVisible(this, true)
            } else if (st.autoDetectOnly) {
                FloatingVideoService.setVisible(this, false)
            }
        }

        // Only inspect URL bar inside known browser packages
        val urlIds = browserUrlViewIds[pkg] ?: return
        try {
            val root: AccessibilityNodeInfo = rootInActiveWindow ?: return
            for (viewId in urlIds) {
                val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
                if (!nodes.isNullOrEmpty()) {
                    val raw = nodes[0]?.text?.toString()?.trim().orEmpty()
                    if (raw.isNotBlank() && (raw.contains(".") || raw.startsWith("http"))) {
                        val candidate = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
                        lastDetectedUrl = candidate
                        break
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    override fun onInterrupt() {
        // Nothing to interrupt
    }

    companion object {
        @Volatile
        var lastDetectedUrl: String? = null

        @Volatile
        var lastForegroundPkg: String? = null
    }
}
