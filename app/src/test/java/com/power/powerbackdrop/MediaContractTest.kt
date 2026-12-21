package com.power.powerbackdrop

import org.junit.Assert.*
import org.junit.Test

class MediaContractTest {
    @Test fun qualityOptionsMatchServer() {
        assertEquals(listOf("auto","static","ultra_low","performance","balanced","720p_30","720p_45","720p_60","1080p_24","high","1080p_45","ultra","4k_24","maximum","4k_45","4k_60"),
            MediaCache.QUALITIES.keys.toList())
    }
    @Test fun onlySha256RevisionsAreAllowed() {
        assertTrue(MediaCache.hashPattern.matches("a".repeat(64)))
        for (value in listOf("../wallpaper.jpg", "a".repeat(63), "A".repeat(64), "x".repeat(64))) {
            assertFalse(MediaCache.hashPattern.matches(value))
        }
    }
}
