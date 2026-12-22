package com.power.powerbackdrop

import java.io.File

/** Only plugin-owned wallpaper files are eligible; never recurse or touch app data. */
internal object CacheFiles {
    private val mediaName = Regex("[a-f0-9]{64}(?:-poster)?\\.(?:jpg|mp4)")
    private val temporary = setOf("download.tmp", "poster.tmp")
    fun modernFiles(root: File): List<File> =
        File(root, "media-v2").listFiles().orEmpty().filter {
            it.isFile && (mediaName.matches(it.name) || it.name in temporary)
        }

    fun legacyFiles(root: File): List<File> =
        listOf(File(root, "wallpaper.jpg"), File(root, "wallpaper.tmp")).filter { it.isFile }

    fun keepModern(root: File, revision: String, video: Boolean) {
        if (!revision.matches(Regex("[a-f0-9]{64}"))) return
        val keep = if (video) setOf("$revision.mp4", "$revision-poster.jpg") else setOf("$revision.jpg")
        val files = modernFiles(root)
        // If the replacement is incomplete, keep the previous cached files.
        if (keep.any { name -> files.none { it.name == name && it.length() > 0 } }) return
        files.filter { it.name !in keep }.forEach { it.delete() }
        legacyFiles(root).forEach { it.delete() }
    }

    fun clearModern(root: File) = modernFiles(root).forEach { it.delete() }

    data class Usage(val bytes: Long, val files: Int)
    fun usage(root: File): Usage {
        val files = modernFiles(root) + legacyFiles(root)
        return Usage(files.sumOf { it.length() }, files.size)
    }
}
