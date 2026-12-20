package com.power.powerbackdrop

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.system.Os
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Fetch only when the launcher asks. No timer, worker, wake lock, or service loop. */
object WallpaperCache {
    private const val MAX_BYTES = 16L * 1024 * 1024
    private const val TOKEN_HEADER = "X-PowerBackdrop-Token"

    fun file(context: Context) = File(context.filesDir, "wallpaper.jpg")
    private fun prefs(context: Context) = context.getSharedPreferences("powerbackdrop_cache", Context.MODE_PRIVATE)

    private fun fingerprint(config: Config): String = MessageDigest.getInstance("SHA-256")
        .digest("${config.server}\n${config.device}\n${config.token}".toByteArray())
        .joinToString("") { "%02x".format(it) }

    data class Result(val uri: Uri?, val message: String, val online: Boolean)

    private fun cachedUri(context: Context): Uri? {
        val file = file(context)
        if (!file.isFile || file.length() == 0L) return null
        val revision = prefs(context).getString("etag", null)?.trim('"') ?: file.lastModified().toString()
        return Uri.Builder().scheme("content").authority("com.power.powerbackdrop.wallpapers")
            .appendPath("current").appendPath(revision).build()
    }

    @Synchronized
    fun refresh(context: Context, config: Config): Result {
        val metadata = prefs(context)
        val identity = fingerprint(config)
        val same = metadata.getString("identity", "") == identity
        if (!same) {
            file(context).delete()
            metadata.edit().clear().apply()
        }

        val temp = File(context.filesDir, "wallpaper.tmp")
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(config.endpoint()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 5000
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty(TOKEN_HEADER, config.token)
                setRequestProperty("Accept", "image/jpeg")
                if (same && file(context).isFile) {
                    metadata.getString("etag", null)?.let { setRequestProperty("If-None-Match", it) }
                }
            }
            val http = connection.responseCode
            if (http == 304 && same && file(context).isFile) {
                Result(cachedUri(context), "Connected; wallpaper unchanged.", true)
            } else if (http == 200) {
                if (connection.contentType?.substringBefore(';') != "image/jpeg") error("Unexpected image type")
                if (connection.contentLengthLong > MAX_BYTES) error("Wallpaper too large")
                connection.inputStream.use { input ->
                    FileOutputStream(temp).use { output ->
                        val buffer = ByteArray(32768)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_BYTES) error("Wallpaper too large")
                            output.write(buffer, 0, count)
                        }
                        output.fd.sync()
                    }
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temp.absolutePath, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0 &&
                    bounds.outWidth.toLong() * bounds.outHeight <= 16_777_216L &&
                    bounds.outMimeType == "image/jpeg")
                // Replace only after successful validation; rename atomically on the same filesystem.
                Os.rename(temp.absolutePath, file(context).absolutePath)
                metadata.edit().putString("identity", identity)
                    .putString("etag", connection.getHeaderField("ETag")).commit()
                Result(cachedUri(context), "Connected; wallpaper downloaded.", true)
            } else {
                Result(if (same) cachedUri(context) else null,
                    when (http) {
                        401, 403 -> "Access denied. Check device ID and token."
                        404 -> "No wallpaper selected or image unavailable."
                        else -> "Server returned HTTP ${http}."
                    }, false)
            }
        } catch (_: Exception) {
            Result(if (same) cachedUri(context) else null, "Connection or image error; using cached wallpaper if available.", false)
        } finally {
            connection?.disconnect()
            temp.delete()
        }
    }
}
