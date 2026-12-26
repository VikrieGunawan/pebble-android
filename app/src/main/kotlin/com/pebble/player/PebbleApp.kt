package com.pebble.player

import android.app.Application
import android.content.ComponentCallbacks2
import com.pebble.player.data.MediaRepo
import com.pebble.player.data.Store
import com.pebble.player.ui.ThumbCache
import com.pebble.player.ui.isLowRamDevice
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class PebbleApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val store by lazy { Store(this) }
    val media by lazy { MediaRepo(this) }

    @Volatile
    var showingCrashScreen: Boolean = false

    val crashFile: File get() = File(filesDir, "last_crash.txt")

    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
        val lr = isLowRamDevice(this)
        ThumbCache.configure(lr)
        media.lowRam = lr
    }

    private fun installCrashLogger() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            var saved = ""
            runCatching {
                val trace = android.util.Log.getStackTraceString(error)
                saved = ("Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})\n" +
                    "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
                    "Thread: ${thread.name}\n\n$trace").take(12_000)
                crashFile.writeText(saved)
            }
            if (!showingCrashScreen && saved.isNotBlank()) {
                val launched = runCatching {
                    val i = android.content.Intent(this, MainActivity::class.java).apply {
                        addFlags(
                            android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK,
                        )
                        putExtra(MainActivity.EXTRA_CRASH_REPORT, saved)
                    }
                    startActivity(i)
                }.isSuccess
                if (launched) {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    kotlin.system.exitProcess(10)
                }
            }
            prev?.uncaughtException(thread, error)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        ThumbCache.clear()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            ThumbCache.clear()
        }
    }
}
