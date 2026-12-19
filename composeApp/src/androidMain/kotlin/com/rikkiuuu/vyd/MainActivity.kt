package com.rikkiuuu.vyd

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.rikkiuuu.vyd.platform.LocalVydPlatform

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val controller = (application as VydApplication).controller
        if (savedInstanceState == null) handleShare(intent)
        val platform = AndroidPlatform(applicationContext)
        setContent {
            CompositionLocalProvider(LocalVydPlatform provides platform) { VydRoot(controller) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShare(intent)
    }

    /** A link shared from another app starts downloading right away. */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        (application as VydApplication).controller.onSharedText(text)
        // Avoid starting it again if the activity is recreated with the same intent.
        intent.action = null
    }
}
