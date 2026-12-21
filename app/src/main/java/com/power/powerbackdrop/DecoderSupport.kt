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
    // Amazon's published decoder limits for the exact Fire OS build models.
    // Some vendor MediaCodec implementations under-report 60fps support.
    internal fun knownFireTv(model: String): String? = when (model.uppercase(java.util.Locale.ROOT)) {
        "AFTMA08C15" -> "hevc4k60" // Fire TV Stick 4K Plus (2025)
        "AFTSS" -> "hevc1080p60" // Fire TV Stick Lite (2020)
        else -> null
    }
    private val known by lazy { knownFireTv(Build.MODEL.orEmpty()) }
    val source: String get() = if (known != null) "fire_tv_model" else "android"
    val capability: String by lazy {
        known ?: detect()
    }
    private fun detect(): String {
        return try {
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
