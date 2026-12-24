package com.pebble.player

import android.app.Application
import android.content.ComponentCallbacks2
import com.pebble.player.data.MediaRepo
import com.pebble.player.data.Store
import com.pebble.player.ui.ThumbCache
import com.pebble.player.ui.isLowRamDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class PebbleApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val store by lazy { Store(this) }
    val media by lazy { MediaRepo(this) }

    override fun onCreate() {
        super.onCreate()
        val lr = isLowRamDevice(this)
        ThumbCache.configure(lr)
        media.lowRam = lr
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
