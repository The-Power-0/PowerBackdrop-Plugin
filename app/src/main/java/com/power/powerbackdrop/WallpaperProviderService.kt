package com.power.powerbackdrop

import android.app.Service
import android.content.Intent
import android.os.IBinder
import tv.projectivy.plugin.wallpaperprovider.api.Event
import tv.projectivy.plugin.wallpaperprovider.api.IWallpaperProviderService
import tv.projectivy.plugin.wallpaperprovider.api.Wallpaper
import tv.projectivy.plugin.wallpaperprovider.api.WallpaperType

class WallpaperProviderService : Service() {
    override fun onBind(intent: Intent): IBinder = binder

    @Volatile private var pending = false

    private val binder = object : IWallpaperProviderService.Stub() {
        override fun getWallpapers(event: Event?): List<Wallpaper> {
            if (!allowedCaller(this@WallpaperProviderService)) return emptyList()
            if (event !is Event.TimeElapsed) return emptyList()
            val config = Config.read(this@WallpaperProviderService) ?: return emptyList()
            pending = false
            if (nativeVideoCaller(this@WallpaperProviderService)) {
                val result = MediaCache.refresh(this@WallpaperProviderService, config)
                pending = result.pending
                if (result.video && result.media != null && result.poster != null) {
                    return listOf(Wallpaper(result.media.toString(), WallpaperType.VIDEO, source = "PowerBackdrop"),
                        Wallpaper(result.poster.toString(), WallpaperType.IMAGE, source = "PowerBackdrop"))
                }
                if (result.media != null && !result.video)
                    return listOf(Wallpaper(result.media.toString(), WallpaperType.IMAGE, source = "PowerBackdrop"))
                if (!result.legacy && !result.pending) return emptyList()
                // On a fresh cache, use the v1 JPEG poster during processing,
                // while retaining the pending flag for bounded launcher retries.
            }
            val result = WallpaperCache.refresh(this@WallpaperProviderService, config)
            val uri = result.uri ?: return emptyList()
            return listOf(Wallpaper(uri.toString(), WallpaperType.IMAGE, source = "PowerBackdrop"))
        }

        // Do not expose or accept credentials via the cross-app binder.
        override fun getPreferences(): String = if (allowedCaller(this@WallpaperProviderService) && nativeVideoCaller(this@WallpaperProviderService)) "{\"pending\":$pending}" else "{}"
        override fun setPreferences(params: String?) = Unit
    }
}

