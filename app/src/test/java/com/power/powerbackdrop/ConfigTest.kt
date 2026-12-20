package com.power.powerbackdrop

import org.junit.Assert.*
import org.junit.Test

class ConfigTest {
    private val token = "a".repeat(43)
    @Test fun normalizeAndBuildEndpoint() {
        val c = Config("http://192.168.1.5:8123/", "Living_Room", token).validated()
        assertEquals("http://192.168.1.5:8123/api/powerbackdrop/v1/living_room/wallpaper", c.endpoint())
    }
    @Test fun rejectCredentialsAndPaths() {
        for (host in listOf("ftp://host", "http://user:password@host", "http://host/path", "http://host?test=1")) {
            assertTrue(runCatching { Config(host, "tv", token).validated() }.isFailure)
        }
    }
    @Test fun rejectBadDeviceOrToken() {
        assertTrue(runCatching { Config("https://host", "../tv", token).validated() }.isFailure)
        assertTrue(runCatching { Config("https://host", "tv", "short").validated() }.isFailure)
    }
}
