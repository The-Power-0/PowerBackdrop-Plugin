package com.power.powerbackdrop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DecoderSupportTest {
    @Test fun knownFireTvModelsUseDocumentedHevcLimits() {
        assertEquals("hevc4k60", DecoderSupport.knownFireTv("AFTMA08C15"))
        assertEquals("hevc1080p60", DecoderSupport.knownFireTv("aftss"))
        assertNull(DecoderSupport.knownFireTv("AFTCA002"))
        assertNull(DecoderSupport.knownFireTv("unknown"))
    }
}
