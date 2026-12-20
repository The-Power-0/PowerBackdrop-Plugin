package com.power.powerbackdrop

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.widget.*

/** Remote-friendly one-time provisioning screen; no external UI runtime. */
class SettingsActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val saved = Config.read(this)
        val density = resources.displayMetrics.density
        fun dp(n: Int) = (n * density).toInt()
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(32), dp(18), dp(32), dp(28))
            setBackgroundColor(Color.rgb(9, 15, 35))
        }
        scroll.addView(panel)
        val logo = ImageView(this).apply {
            setImageResource(com.power.powerbackdrop.R.drawable.powerbackdrop_icon)
            contentDescription = "PowerBackdrop"
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val logoParams = LinearLayout.LayoutParams(dp(140), dp(110)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        panel.addView(logo, logoParams)
        fun label(text: String, size: Float = 16f) = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(Color.rgb(226, 237, 255))
            setPadding(0, dp(6), 0, dp(6))
        }
        panel.addView(label("PowerBackdrop", 25f))
        panel.addView(label("Connect to the Home Assistant integration using the device ID and access token from setup."))
        fun field(caption: String, hintText: String, value: String, secret: Boolean = false): EditText {
            panel.addView(label(caption))
            return EditText(this).apply {
                hint = hintText
                setText(value)
                setSingleLine(true)
                inputType = InputType.TYPE_CLASS_TEXT or
                    if (secret) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                setTextColor(Color.WHITE)
                setHintTextColor(Color.LTGRAY)
                panel.addView(this, LinearLayout.LayoutParams(-1, -2))
            }
        }
        val host = field("Home Assistant server", "http://192.168.1.10:8123", saved?.server ?: "")
        val device = field("Device ID", "living_room", saved?.device ?: "")
        val token = field("Device access token", "32+ characters", saved?.token ?: "", true)
        val status = label("HTTPS recommended; use HTTP only on a trusted LAN.", 15f)
        val save = Button(this).apply { text = "Save and test connection" }
        panel.addView(save)
        panel.addView(status)
        panel.addView(label("Then open Arc Launcher → Wallpaper → Dynamic sources → Wallpaper plugins and select PowerBackdrop.", 14f))
        save.setOnClickListener {
            val config = try {
                Config(host.text.toString(), device.text.toString(), token.text.toString()).validated()
            } catch (_: Exception) {
                status.text = "Invalid server URL, device ID, or token."
                return@setOnClickListener
            }
            Config.save(this, config)
            save.isEnabled = false
            status.text = "Connecting…"
            Thread {
                val result = WallpaperCache.refresh(applicationContext, config)
                runOnUiThread {
                    if (!isDestroyed) {
                        status.text = result.message
                        save.isEnabled = true
                    }
                }
            }.start()
        }
        setContentView(scroll)
        save.requestFocus()
    }
}
