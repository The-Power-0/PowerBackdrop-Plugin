package com.power.powerbackdrop

import android.content.Context
import android.os.SystemClock
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/** Snapshot on refresh; one short-lived sender, no timer or persistent service. */
internal object StorageReporter {
    private data class Snapshot(val config: Config, val usage: CacheFiles.Usage,
                                val total: Long, val free: Long)
    private var lastConfig: Config? = null
    private var lastUsage: CacheFiles.Usage? = null
    private var lastAttempt = -60_000L
    private var queued: Snapshot? = null
    private var sending = false

    @Synchronized
    fun report(context: Context, cfg: Config) {
        try {
            val root = context.filesDir
            val usage = CacheFiles.usage(root)
            val now = SystemClock.elapsedRealtime()
            // Report immediately after cache changes; otherwise at most once a minute.
            if (lastConfig == cfg && lastUsage == usage && now - lastAttempt < 60_000L) return
            val total = root.totalSpace
            val free = root.usableSpace
            if (total <= 0L || free !in 0L..total || usage.bytes > total) return
            lastConfig = cfg
            lastUsage = usage
            lastAttempt = now
            queued = Snapshot(cfg, usage, total, free)
            if (!sending) {
                sending = true
                // Never delay the wallpaper response on optional telemetry.
                try {
                    Thread(::drain, "PowerBackdrop-storage").start()
                } catch (_: Exception) {
                    sending = false
                }
            }
        } catch (_: Exception) {
            // Failure to inspect storage must not delay wallpaper delivery.
        }
    }

    private fun drain() {
        while (true) {
            val next = synchronized(this) {
                val value = queued
                queued = null
                if (value == null) sending = false
                value
            } ?: return
            send(next)
        }
    }

    private fun send(snapshot: Snapshot) {
        var conn: HttpURLConnection? = null
        try {
            val cfg = snapshot.config
            val payload = JSONObject().put("cache_bytes", snapshot.usage.bytes)
                .put("cache_files", snapshot.usage.files).put("total_bytes", snapshot.total)
                .put("free_bytes", snapshot.free).toString().toByteArray(Charsets.UTF_8)
            val request = (URL("${cfg.server}/api/powerbackdrop/v2/${cfg.device}/storage").openConnection() as HttpURLConnection).apply {
                connectTimeout = 1000
                readTimeout = 1500
                instanceFollowRedirects = false
                useCaches = false
                requestMethod = "POST"
                setRequestProperty("X-PowerBackdrop-Token", cfg.token)
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
                setFixedLengthStreamingMode(payload.size)
            }
            conn = request
            request.outputStream.use { it.write(payload) }
            request.responseCode // Older integrations may return 404; optional diagnostics.
        } catch (_: Exception) {
            // Never fail a wallpaper change because diagnostics could not be sent.
        } finally {
            conn?.disconnect()
        }
    }
}
