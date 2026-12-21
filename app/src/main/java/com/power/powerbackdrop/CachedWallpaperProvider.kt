package com.power.powerbackdrop

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Bundle
import java.io.FileNotFoundException

/** Read-only access to exactly one validated file, and only from Arc. */
class CachedWallpaperProvider : ContentProvider() {
    override fun onCreate(): Boolean = true
    override fun getType(uri: Uri): String {
        val ctx = context ?: throw FileNotFoundException()
        if (!allowedCaller(ctx)) throw SecurityException("Unauthorized wallpaper caller")
        val parts = uri.pathSegments
        if (parts.size == 2 && parts[0] != "current") {
            val file = MediaCache.openCached(ctx, parts[0], parts[1]) ?: throw FileNotFoundException()
            return if (file.extension == "mp4") "video/mp4" else "image/jpeg"
        }
        return "image/jpeg"
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException()
        if (!allowedCaller(ctx)) throw SecurityException("Unauthorized wallpaper caller")
        if (mode != "r" || uri.pathSegments.size != 2) {
            throw FileNotFoundException("Unknown wallpaper URI")
        }
        val parts = uri.pathSegments
        val file = if (parts[0] == "current") WallpaperCache.file(ctx) else MediaCache.openCached(ctx, parts[0], parts[1]) ?: throw FileNotFoundException("No cached wallpaper")
        if (!file.isFile) throw FileNotFoundException("No cached wallpaper")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        if (!allowedCaller(ctx) || !nativeVideoCaller(ctx, 907)) throw SecurityException("Unauthorized wallpaper caller")
        if (method != "reportPlayback") return null
        val payload = extras?.getString("snapshot") ?: return null
        return Bundle().apply { putBoolean("accepted", MediaCache.report(ctx, payload)) }
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
}

