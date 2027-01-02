package com.example.hostapp

import android.app.Activity
import android.os.Bundle
import com.zxlinux.sdk.ZxTerminalSdk

/**
 * Drop-in Termux Terminal integration in ANY Android app (3 lines!).
 */
class MainActivitySample : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ZxTerminalSdk.init(this)
        val terminalView = ZxTerminalSdk.createView(this)
        terminalView.onBackPressed = { finish() }
        setContentView(terminalView)
    }
}
