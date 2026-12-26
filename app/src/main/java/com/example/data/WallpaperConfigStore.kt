package com.example.data

import android.content.Context
import android.content.Intent
import com.example.model.DualWallpaperConfig
import com.example.model.WallpaperHubState
import com.example.model.WallpaperSlotSpec
import com.squareup.moshi.Moshi

/**
 * Lightweight SharedPreferences mirror of [DualWallpaperConfig] so [VeilWallpaperService]
 * can synchronously read the latest Home & Lock screen wallpaper configuration on surface
 * creation or screen-lock transitions without waiting for DataStore disk reads.
 */
object WallpaperConfigStore {
    const val ACTION_WALLPAPER_CONFIG_UPDATED = "com.example.ACTION_VEIL_WALLPAPER_CONFIG_UPDATED"
    const val EXTRA_FORCE_RELOAD = "com.example.EXTRA_FORCE_RELOAD"
    private const val PREFS_NAME = "veil_wallpaper_runtime_config"
    private const val KEY_DUAL_CONFIG_JSON = "dual_config_json"

    private val moshi: Moshi = Moshi.Builder().build()
    private val dualAdapter = moshi.adapter(DualWallpaperConfig::class.java)

    fun read(context: Context): DualWallpaperConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_DUAL_CONFIG_JSON, null) ?: return DualWallpaperConfig()
        val parsed = runCatching { dualAdapter.fromJson(raw) }.getOrNull() ?: return DualWallpaperConfig()
        val sanitizedHome = parsed.home.sanitizedForBundledRemoval()
        val sanitizedLock = parsed.lock.sanitizedForBundledRemoval()
        val sanitizedHub = parsed.hubState.sanitized()
        return if (sanitizedHome === parsed.home &&
            sanitizedLock === parsed.lock &&
            sanitizedHub === parsed.hubState
        ) {
            parsed
        } else {
            parsed.copy(home = sanitizedHome, lock = sanitizedLock, hubState = sanitizedHub)
        }
    }

    fun write(
        context: Context,
        home: WallpaperSlotSpec,
        lock: WallpaperSlotSpec,
        hubState: WallpaperHubState = read(context).hubState,
        notifyService: Boolean = true,
    ) {
        val config = DualWallpaperConfig(home = home, lock = lock, hubState = hubState)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DUAL_CONFIG_JSON, dualAdapter.toJson(config)).commit()
        if (notifyService) {
            broadcastReload(context, forceReload = true)
        }
    }

    fun broadcastReload(
        context: Context,
        forceReload: Boolean = true,
    ) {
        runCatching {
            context.sendBroadcast(
                Intent(ACTION_WALLPAPER_CONFIG_UPDATED)
                    .setPackage(context.packageName)
                    .putExtra(EXTRA_FORCE_RELOAD, forceReload),
            )
        }
    }
}

