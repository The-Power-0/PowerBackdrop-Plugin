package com.power.powerbackdrop

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

/** Query once per process. No decoder instance, benchmark or continuous polling. */
internal object DecoderSupport {
    private fun hardware(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= 29) return info.isHardwareAccelerated
        val name = info.name.lowercase()
        return !name.startsWith("omx.google.") && !name.startsWith("c2.android.") &&
            !name.startsWith("c2.google.") && !name.contains("software") &&
            (name.startsWith("omx.") || name.startsWith("c2."))
    }
    val capability: String by lazy {
        try {
            val caps = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .filter { !it.isEncoder && hardware(it) && it.supportedTypes.any { t -> t.equals("video/hevc", true) } }
                .mapNotNull { try { it.getCapabilitiesForType("video/hevc").videoCapabilities } catch (_: Exception) { null } }
            fun supports(w: Int, h: Int) = caps.any {
                try { it.areSizeAndRateSupported(w, h, 60.0) } catch (_: Exception) { false }
            }
            when {
                supports(3840, 2160) -> "hevc4k60"
                supports(1920, 1080) -> "hevc1080p60"
                else -> "avc"
            }
        } catch (_: Exception) { "avc" }
    }
}
