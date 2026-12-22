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
    @Volatile private var actualFallback = 0
    private val requestedFallback = java.util.concurrent.atomic.AtomicInteger()

    private val binder = object : IWallpaperProviderService.Stub() {
        override fun getWallpapers(event: Event?): List<Wallpaper> {
            if (!allowedCaller(this@WallpaperProviderService)) return emptyList()
            if (event !is Event.TimeElapsed) return emptyList()
            val config = Config.read(this@WallpaperProviderService) ?: return emptyList()
            // Settings and the launcher must never prune each other's in-flight files.
            synchronized(CacheFiles) {
                try {
                    return retrieve(config)
                } finally {
                    StorageReporter.report(this@WallpaperProviderService, config)
                }
            }
        }

        private fun retrieve(config: Config): List<Wallpaper> {
            pending = false
            actualFallback = 0
            if (nativeVideoCaller(this@WallpaperProviderService)) {
                val optimized = nativeVideoCaller(this@WallpaperProviderService, 907)
                val result = MediaCache.refresh(this@WallpaperProviderService, config, optimized,
                    if (optimized) requestedFallback.getAndSet(0) else 0)
                actualFallback = result.fallback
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
            // During video preparation the legacy poster is only a temporary fallback.
            // Do not discard an existing modern cache on a failed request or pending encode.
            if (result.online && !pending) MediaCache.clearAfterLegacy(this@WallpaperProviderService)
            return listOf(Wallpaper(uri.toString(), WallpaperType.IMAGE, source = "PowerBackdrop"))
        }

        // Do not expose or accept credentials via the cross-app binder.
        override fun getPreferences(): String = if (allowedCaller(this@WallpaperProviderService) && nativeVideoCaller(this@WallpaperProviderService)) "{\"pending\":$pending,\"fallback\":$actualFallback,\"optimized\":true}" else "{}"
        override fun setPreferences(params: String?) {
            if (!allowedCaller(this@WallpaperProviderService) || !nativeVideoCaller(this@WallpaperProviderService, 907)) return
            if (params == null || params.length > 128) return
            val value = try { org.json.JSONObject(params).optInt("fallback", 0) } catch (_: Exception) { 0 }
            requestedFallback.set(value.coerceIn(0, 2))
        }
    }
}

