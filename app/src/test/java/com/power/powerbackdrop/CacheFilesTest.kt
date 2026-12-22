package com.power.powerbackdrop

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CacheFilesTest {
    @get:Rule val temp = TemporaryFolder()
    private val old = "a".repeat(64)
    private val current = "b".repeat(64)

    @Test fun successfulVideoChangeRetainsOnlyVideoAndPoster() {
        val root = temp.newFolder()
        val media = File(root, "media-v2").apply { mkdir() }
        val oldVideo = File(media, "$old.mp4").apply { writeText("old") }
        val oldPoster = File(media, "$old-poster.jpg").apply { writeText("old") }
        val newVideo = File(media, "$current.mp4").apply { writeText("new video") }
        val newPoster = File(media, "$current-poster.jpg").apply { writeText("poster") }
        val legacy = File(root, "wallpaper.jpg").apply { writeText("legacy") }
        val scratch = File(media, "download.tmp").apply { writeText("scratch") }
        val unrelated = File(media, "settings.json").apply { writeText("keep") }
        CacheFiles.keepModern(root, current, true)
        assertTrue(newVideo.exists())
        assertTrue(newPoster.exists())
        assertFalse(oldVideo.exists())
        assertFalse(oldPoster.exists())
        assertFalse(legacy.exists())
        assertFalse(scratch.exists())
        assertTrue(unrelated.exists())
        assertEquals(CacheFiles.Usage(15L, 2), CacheFiles.usage(root))
    }

    @Test fun switchingToStaticAndLegacyDoesNotAccumulateOldFiles() {
        val root = temp.newFolder()
        val media = File(root, "media-v2").apply { mkdir() }
        File(media, "$old.mp4").writeText("old")
        File(media, "$old-poster.jpg").writeText("poster")
        val image = File(media, "$current.jpg").apply { writeText("image") }
        CacheFiles.keepModern(root, current, false)
        assertEquals(CacheFiles.Usage(5L, 1), CacheFiles.usage(root))
        assertTrue(image.exists())
        val legacy = File(root, "wallpaper.jpg").apply { writeText("legacy") }
        CacheFiles.clearModern(root)
        assertFalse(image.exists())
        assertTrue(legacy.exists())
        assertEquals(CacheFiles.Usage(6L, 1), CacheFiles.usage(root))
    }

    @Test fun incompleteReplacementNeverDeletesPreviousCache() {
        val root = temp.newFolder()
        val media = File(root, "media-v2").apply { mkdir() }
        val oldVideo = File(media, "$old.mp4").apply { writeText("old video") }
        val oldPoster = File(media, "$old-poster.jpg").apply { writeText("poster") }
        File(media, "$current.mp4").writeText("new video")
        CacheFiles.keepModern(root, current, true)
        assertTrue(oldVideo.exists())
        assertTrue(oldPoster.exists())
    }

    @Test fun invalidRevisionNeverDeletesCache() {
        val root = temp.newFolder()
        val media = File(root, "media-v2").apply { mkdir() }
        val video = File(media, "$old.mp4").apply { writeText("active") }
        CacheFiles.keepModern(root, "../bad", false)
        assertTrue(video.exists())
    }
}
