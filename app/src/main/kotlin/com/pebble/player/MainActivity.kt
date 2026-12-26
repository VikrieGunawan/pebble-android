package com.pebble.player

import android.os.Build
import android.content.res.Configuration
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.pebble.player.ui.PipHook
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.annotation.RequiresApi
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.pebble.player.ui.CrashScreen
import com.pebble.player.ui.PebbleRoot

@RequiresApi(Build.VERSION_CODES.S)
private object Api31Config {
    fun wrap(base: Context): Context {
        val w = base.resources.configuration.fontWeightAdjustment
        return if (w != Configuration.FONT_WEIGHT_ADJUSTMENT_UNDEFINED && w > 100) {
            val o = Configuration()
            o.fontWeightAdjustment = 100
            base.createConfigurationContext(o)
        } else base
    }
}

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CRASH_REPORT = "pebble_crash_report"
    }

    private var openUri by mutableStateOf<Uri?>(null)

    // System "Bold text" (Android 12+) would add +300 to every weight; cap it without affecting older Android versions.
    override fun attachBaseContext(newBase: Context) {
        val wrapped = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Api31Config.wrap(newBase) else newBase
        super.attachBaseContext(wrapped)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as PebbleApp
        val fromIntent = intent?.getStringExtra(EXTRA_CRASH_REPORT)?.takeIf { it.isNotBlank() }
        val savedCrash = fromIntent ?: runCatching {
            app.crashFile.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
        }.getOrNull()
        app.showingCrashScreen = savedCrash != null
        openUri = if (savedCrash == null) extractVideoUri(intent) else null
        setContent {
            val report = savedCrash
            if (report != null) {
                CrashScreen(report) {
                    runCatching { app.crashFile.delete() }
                    app.showingCrashScreen = false
                    finishAndRemoveTask()
                }
            } else {
                PebbleRoot(app, openUri) { openUri = null }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun rememberCrashState(initial: String?) =
        androidx.compose.runtime.remember { mutableStateOf(initial) }

    // leaving the app while a video plays: float it (Android 12+ does this itself via auto-enter)
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        PipHook.enter?.invoke()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractVideoUri(intent)?.let { openUri = it }
    }

    private fun extractVideoUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            else -> null
        }
    }
}
