package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.wallpaper.WallpaperMediaManager

/**
 * Application entry point for Veil Launcher to handle process-wide memory pressure callbacks
 * and evict cached or inactive wallpaper bitmaps when hidden or under low memory.
 */
class VeilApplication : Application() {

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        val shouldEvictWallpapers = level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        if (shouldEvictWallpapers) {
            WallpaperMediaManager.onTrimMemory(level)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        WallpaperMediaManager.clearAllWallpaperCaches()
    }
}
