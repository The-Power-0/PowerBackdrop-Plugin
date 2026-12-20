package com.power.powerbackdrop

import android.content.Context
import java.net.URI

data class Config(val server: String, val device: String, val token: String) {
    fun validated(): Config {
        val url = URI(server.trim().trimEnd('/'))
        require(url.scheme in listOf("http", "https") && !url.host.isNullOrBlank())
        require(url.userInfo == null && url.query == null && url.fragment == null)
        require(url.path.isNullOrEmpty())
        val id = device.trim().lowercase()
        require(id.matches(Regex("[a-z0-9][a-z0-9_-]{0,62}")))
        require(token.trim().matches(Regex("[A-Za-z0-9_-]{32,128}")))
        return Config(url.toString(), id, token.trim())
    }

    fun endpoint() = "${server}/api/powerbackdrop/v1/${device}/wallpaper"

    companion object {
        private const val PREFS = "powerbackdrop_settings"
        fun read(context: Context): Config? {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return try {
                Config(prefs.getString("server", "") ?: "",
                    prefs.getString("device", "") ?: "",
                    prefs.getString("token", "") ?: "").validated()
            } catch (_: Exception) { null }
        }
        fun save(context: Context, config: Config) {
            val checked = config.validated()
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("server", checked.server).putString("device", checked.device)
                .putString("token", checked.token).apply()
        }
    }
}
