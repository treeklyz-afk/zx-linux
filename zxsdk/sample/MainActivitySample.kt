package com.example.hostapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.zxlinux.sdk.ZxCosocConfig
import com.zxlinux.sdk.ZxSdk
import kotlinx.coroutines.launch

/**
 * Minimal sample showing how to embed ZX Linux SDK inside any Android app.
 */
class MainActivitySample : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ZxSdk.init(this)
        val env = ZxSdk.info()
        println("ZX SDK ${env.sdkVersion} | packs=${env.writablePacksDir}")

        lifecycleScope.launch {
            val session = ZxSdk.createSession("Demo")
            val result = session.run("echo Hello from ZX Linux SDK!")
            println(result.combinedOutput)

            val cosocRoute = ZxSdk.cosoc().register(
                ZxCosocConfig(
                    name = "demo-app",
                    backendUrl = "https://httpbin.org"
                )
            )
            println("Cosoc URL: ${cosocRoute.getOrNull()?.publicUrl}")
        }
    }
}
