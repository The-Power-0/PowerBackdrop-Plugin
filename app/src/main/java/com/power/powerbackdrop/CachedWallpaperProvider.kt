package com.power.powerbackdrop

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.FileNotFoundException

/** Read-only access to exactly one validated file, and only from Arc. */
class CachedWallpaperProvider : ContentProvider() {
    override fun onCreate(): Boolean = true
    override fun getType(uri: Uri): String = "image/jpeg"
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException()
        if (!allowedCaller(ctx)) throw SecurityException("Unauthorized wallpaper caller")
        if (mode != "r" || uri.pathSegments.size != 2 || uri.pathSegments[0] != "current") {
            throw FileNotFoundException("Unknown wallpaper URI")
        }
        val file = WallpaperCache.file(ctx)
        if (!file.isFile) throw FileNotFoundException("No cached wallpaper")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
}
