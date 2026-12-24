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
            runCatching {
                val trace = android.util.Log.getStackTraceString(error)
                val info = "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})\n" +
                    "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
                    "Thread: ${thread.name}\n\n$trace"
                crashFile.writeText(info.take(12_000))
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
