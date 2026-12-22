package com.power.powerbackdrop

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.system.Os
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** One assigned optimized file + poster. All network and disk work is on the Binder
 * caller's background worker (or the Settings test thread), never the UI thread.
 * Only a completely checked file becomes the active cache. */
object MediaCache {
    private const val MAX_VIDEO = 80L * 1024 * 1024
    private const val MAX_IMAGE = 16L * 1024 * 1024
    internal val hashPattern = Regex("[a-f0-9]{64}")
    private fun prefs(c: Context) = c.getSharedPreferences("powerbackdrop_media_v2", Context.MODE_PRIVATE)
    private fun directory(c: Context) = File(c.filesDir, "media-v2").apply { mkdirs() }
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
    private fun identity(cfg: Config) = hex(MessageDigest.getInstance("SHA-256")
        .digest("${cfg.server}\n${cfg.device}\n${cfg.token}".toByteArray()))
    private fun endpoint(cfg: Config, path: String) = "${cfg.server}/api/powerbackdrop/v2/${cfg.device}/$path"
    private fun connect(cfg: Config, path: String): HttpURLConnection =
        (URL(endpoint(cfg, path)).openConnection() as HttpURLConnection).apply {
            connectTimeout = 2500
            readTimeout = 10000
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("X-PowerBackdrop-Token", cfg.token)
        }

    data class Result(val media: Uri?, val poster: Uri?, val video: Boolean, val pending: Boolean,
                      val message: String, val legacy: Boolean = false, val fallback: Int = 0)
    private fun uri(revision: String, type: String): Uri = Uri.Builder().scheme("content")
        .authority("com.power.powerbackdrop.wallpapers").appendPath(type).appendPath(revision).build()

    /** Validate current revision and never turn URI segments into arbitrary paths. */
    fun openCached(c: Context, segment: String, revision: String): File? {
        if (!hashPattern.matches(revision)) return null
        val p = prefs(c)
        if (p.getString("revision", "") != revision) return null
        val video = p.getBoolean("video", false)
        val name = when (segment) {
            "media" -> revision + if (video) ".mp4" else ".jpg"
            "poster" -> if (video) "$revision-poster.jpg" else "$revision.jpg"
            else -> return null
        }
        return File(directory(c), name).takeIf { it.isFile && it.length() > 0 }
    }

    private fun cached(c: Context, pending: Boolean, message: String): Result {
        val p = prefs(c)
        val revision = p.getString("revision", "") ?: ""
        val video = p.getBoolean("video", false)
        val file = openCached(c, "media", revision)
        val poster = openCached(c, "poster", revision)
        if (video && poster == null) return Result(null, null, false, pending, message)
        return Result(file?.let { uri(revision, "media") }, poster?.let { uri(revision, "poster") },
            video && file != null, pending, message, fallback = p.getInt("fallback", 0))
    }

    private fun download(connection: HttpURLConnection, temp: File, max: Long): String {
        val length = connection.contentLengthLong
        require(length in 1..max || length == -1L)
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        val start = android.os.SystemClock.elapsedRealtime()
        connection.inputStream.use { input ->
            FileOutputStream(temp).use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    require(total <= max && android.os.SystemClock.elapsedRealtime() - start < 120_000L)
                    digest.update(buffer, 0, n)
                    out.write(buffer, 0, n)
                }
                require(total > 0 && (length < 0 || length == total))
                out.fd.sync()
            }
        }
        return hex(digest.digest())
    }

    private fun validateJpeg(file: File) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outMimeType == "image/jpeg" && bounds.outWidth > 0 && bounds.outHeight > 0 &&
                bounds.outWidth.toLong() * bounds.outHeight <= 16_777_216)
    }

    private fun validateMp4(file: File) {
        // Server performs full codec/duration validation. Check the container
        // signature without opening a second decoder on the Fire TV.
        val head = ByteArray(12)
        file.inputStream().use { require(it.read(head) == head.size) }
        require(String(head, 4, 4, Charsets.US_ASCII) == "ftyp")
    }

    @Synchronized
    fun refresh(c: Context, cfg: Config, optimized: Boolean = false, fallback: Int = 0): Result {
        val p = prefs(c)
        val id = identity(cfg)
        val dir = directory(c)
        if (p.getString("identity", "") != id) {
            p.edit().clear().commit()
            CacheFiles.clearModern(c.filesDir)
        }
        val old = cached(c, false, "Using cached wallpaper.")
        val temp = File(dir, "download.tmp")
        val posterTemp = File(dir, "poster.tmp")
        var net: HttpURLConnection? = null
        var posterNet: HttpURLConnection? = null
        return try {
            val response = connect(cfg, "wallpaper")
            net = response
            val decoder = if (optimized) DecoderSupport.capability else "avc"
            val assignment = p.getString("assignment", "").orEmpty()
            fun negotiate(conn: HttpURLConnection) {
                if (!optimized) return
                conn.setRequestProperty("X-PowerBackdrop-Decoder", decoder)
                conn.setRequestProperty("X-PowerBackdrop-Decoder-Source", DecoderSupport.source)
                val model = android.os.Build.MODEL.orEmpty()
                if (model.matches(Regex("[A-Za-z0-9_. -]{1,64}")))
                    conn.setRequestProperty("X-PowerBackdrop-Model", model)
                if (hashPattern.matches(assignment)) {
                    conn.setRequestProperty("X-PowerBackdrop-Assignment", assignment)
                    conn.setRequestProperty("X-PowerBackdrop-Fallback", fallback.coerceIn(0, 2).toString())
                }
            }
            negotiate(response)
            fun saveNegotiation(edit: android.content.SharedPreferences.Editor): android.content.SharedPreferences.Editor {
                val next = response.getHeaderField("X-PowerBackdrop-Assignment").orEmpty()
                val actual = response.getHeaderField("X-PowerBackdrop-Fallback")?.toIntOrNull()?.coerceIn(0, 2) ?: 0
                return edit.putString("assignment", next.takeIf { hashPattern.matches(it) }.orEmpty())
                    .putInt("fallback", actual)
            }
            val previous = p.getString("revision", "")
            if (old.media != null && (!old.video || old.poster != null))
                response.setRequestProperty("If-None-Match", "\"$previous\"")
            val status = response.responseCode
            when (status) {
                202 -> old.copy(pending = true, message = "Server is optimizing video.")
                304 -> {
                    saveNegotiation(p.edit()).apply()
                    val result = cached(c, false, "Wallpaper unchanged.")
                    if (result.media != null) CacheFiles.keepModern(c.filesDir, previous.orEmpty(), result.video)
                    result
                }
                404 -> Result(null, null, false, false, "Using image protocol.", legacy = true)
                401, 403 -> Result(null, null, false, false, "Access denied.")
                200 -> {
                    val type = response.contentType?.substringBefore(';')
                    require(type == "video/mp4" || type == "image/jpeg")
                    val video = type == "video/mp4"
                    val revision = (response.getHeaderField("X-PowerBackdrop-SHA256") ?: response.getHeaderField("ETag")?.trim('"')).orEmpty()
                    require(hashPattern.matches(revision))
                    val max = if (video) MAX_VIDEO else MAX_IMAGE
                    require(dir.usableSpace > (if (response.contentLengthLong > 0) response.contentLengthLong else max) + MAX_IMAGE)
                    require(download(response, temp, max) == revision)
                    if (video) {
                        validateMp4(temp)
                        val posterResponse = connect(cfg, "poster?revision=$revision")
                        posterNet = posterResponse
                        negotiate(posterResponse)
                        require(posterResponse.responseCode == 200 && posterResponse.contentType?.substringBefore(';') == "image/jpeg")
                        download(posterResponse, posterTemp, MAX_IMAGE)
                        validateJpeg(posterTemp)
                    } else validateJpeg(temp)
                    val name = revision + if (video) ".mp4" else ".jpg"
                    if (video) Os.rename(posterTemp.absolutePath, File(dir, "$revision-poster.jpg").absolutePath)
                    Os.rename(temp.absolutePath, File(dir, name).absolutePath)
                    require(saveNegotiation(p.edit().putString("identity", id).putString("revision", revision).putBoolean("video", video)).commit())
                    CacheFiles.keepModern(c.filesDir, revision, video)
                    cached(c, false, "Wallpaper downloaded.")
                }
                else -> old.copy(pending = true, message = "Server unavailable; retaining cache.")
            }
        } catch (error: Exception) {
            Log.w("PowerBackdrop", "Wallpaper transfer failed: ${error.javaClass.simpleName}")
            // A failed or interrupted transfer does not replace the active file.
            old.copy(pending = true, message = "Wallpaper not ready; retaining cache.")
        } finally {
            net?.disconnect()
            posterNet?.disconnect()
            temp.delete()
            posterTemp.delete()
        }
    }

    /** A legacy wallpaper was successfully supplied instead of modern media. */
    fun clearAfterLegacy(c: Context) {
        if (prefs(c).edit().clear().commit()) CacheFiles.clearModern(c.filesDir)
    }

    /** Called by the launcher on its background worker, at most once per sample/stop. */
    fun report(c: Context, payload: String): Boolean {
        if (payload.length > 2048) return false
        val cfg = Config.read(c) ?: return false
        val revision = try { org.json.JSONObject(payload).getString("revision") } catch (_: Exception) { return false }
        val p = prefs(c)
        if (!hashPattern.matches(revision) || p.getString("identity", "") != identity(cfg) ||
            p.getString("revision", "") != revision) return false
        val bytes = payload.toByteArray(Charsets.UTF_8)
        if (bytes.size > 2048) return false
        val conn = connect(cfg, "playback")
        return try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(bytes) }
            conn.responseCode == 204
        } catch (_: Exception) { false } finally { conn.disconnect() }
    }

    fun setQuality(cfg: Config, quality: String): Boolean {
        if (quality !in QUALITIES.keys) return false
        val conn = connect(cfg, "quality?quality=$quality")
        return try {
            conn.requestMethod = "POST"
            conn.responseCode == 200
        } catch (_: Exception) { false } finally { conn.disconnect() }
    }

    val QUALITIES = linkedMapOf("auto" to "Automatic", "static" to "Static only",
        "ultra_low" to "480p / 15 FPS", "performance" to "720p / 15 FPS",
        "balanced" to "720p / 24 FPS", "720p_30" to "720p / 30 FPS",
        "720p_45" to "720p / 45 FPS", "720p_60" to "720p / 60 FPS",
        "1080p_24" to "1080p / 24 FPS", "high" to "1080p / 30 FPS",
        "1080p_45" to "1080p / 45 FPS", "ultra" to "1080p / 60 FPS",
        "4k_24" to "4K / 24 FPS (experimental)", "maximum" to "4K / 30 FPS (experimental)",
        "4k_45" to "4K / 45 FPS (experimental)", "4k_60" to "4K / 60 FPS (experimental)")
}
