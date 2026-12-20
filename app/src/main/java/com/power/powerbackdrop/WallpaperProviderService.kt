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

    private val binder = object : IWallpaperProviderService.Stub() {
        override fun getWallpapers(event: Event?): List<Wallpaper> {
            if (!allowedCaller(this@WallpaperProviderService)) return emptyList()
            if (event !is Event.TimeElapsed) return emptyList()
            val config = Config.read(this@WallpaperProviderService) ?: return emptyList()
            val result = WallpaperCache.refresh(this@WallpaperProviderService, config)
            val uri = result.uri ?: return emptyList()
            return listOf(Wallpaper(uri.toString(), WallpaperType.IMAGE, source = "PowerBackdrop"))
        }

        // Do not expose or accept credentials via the cross-app binder.
        override fun getPreferences(): String = "{}"
        override fun setPreferences(params: String?) = Unit
    }
}
