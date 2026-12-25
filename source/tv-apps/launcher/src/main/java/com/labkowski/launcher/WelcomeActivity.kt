package com.labkowski.launcher

import android.content.Intent
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*

/** A one-time welcome for a new guest. Once armed it opens at the next start of the box and stays until OK is pressed. */
object Welcome {
    private fun boots(c: Context) = Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT, 0)
    val armed get() = Cfg.s("welcomeAt").isNotEmpty()
    fun arm(c: Context, on: Boolean) = Cfg.quiet("welcomeAt", if (on) "${boots(c)}" else null)
    /** Shows the welcome screen from now on, not only after a restart. */
    fun armNow(c: Context) { Cfg.quiet("welcomeAt", "0"); Cfg.quiet("saverBoot", "${boots(c)}") }
    /** The power went out while the TV was waiting for its guests: the screensaver starts by itself again, once. */
    fun resume(c: Context): Boolean { if (Cfg.s("welcomeAt") != "0" || Cfg.s("saverBoot").toIntOrNull() == boots(c)) return false; armNow(c); return true }
    fun due(c: Context) = (Cfg.s("welcomeAt").toIntOrNull() ?: Int.MAX_VALUE) < boots(c)
}

class WelcomeActivity : Activity() {
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(s: String, size: Float, w: Int = 400, a: Float = 1f) = TextView(this).apply { text = s; textSize = size; setTextColor(Color.WHITE); alpha = a; typeface = Typeface.create(Typeface.SANS_SERIF, w, false); includeFontPadding = false; setLineSpacing(dp(4).toFloat(), 1f) }
    private val GOLD = 0xFFF5CF72.toInt()
    private fun panel() = GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(0x2EFFFFFF); setStroke(dp(1), 0x33FFFFFF) }
    private fun box() = LinearLayout(this).apply { background = panel(); setPadding(dp(20), dp(18), dp(20), dp(18)) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Cfg.init(this)
        val root = FrameLayout(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF1F5F8B.toInt(), 0xFF7A4B8A.toInt())) }
        root.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageResource(R.drawable.welcome) }, MATCH_PARENT, MATCH_PARENT)
        root.addView(View(this).apply { setBackgroundColor(0x4D000000) }, MATCH_PARENT, MATCH_PARENT)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(48), dp(24), dp(48), dp(18)); clipChildren = false; clipToPadding = false }; root.addView(col, MATCH_PARENT, MATCH_PARENT)
        col.addView(text(Cfg.s("welcome").uppercase(), 13f, 600).apply { letterSpacing = .12f })
        val status = Cfg.s("status")
        col.addView(text("", if (Cfg.title().length > 28) 32f else 36f, 700).apply { text = Cfg.styledTitle(true); setTextColor(0xFFFFD978.toInt()); setPadding(0, dp(6), 0, dp(if (status.isEmpty()) 16 else 5)) })
        if (status.isNotEmpty()) col.addView(text(status, 17f, 600).apply { setTextColor(GOLD); setPadding(0, 0, 0, dp(14)) })

        val body = LinearLayout(this); col.addView(body, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)); val name = Cfg.s("wifiName"); val pass = Cfg.s("wifiPass")
        // Left: everything about the stay. Right: what the TV can do.
        if (Stay.ready) body.addView(box().apply { orientation = LinearLayout.VERTICAL
            addView(text("Your stay", 20f, 700).apply { setPadding(0, 0, 0, dp(14)) })
            if (name.isNotEmpty() && pass.isNotEmpty()) addView(LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, dp(16))
                addView(ImageView(context).apply { setImageDrawable(BitmapDrawable(resources, Stay.wifiCode(name, pass, 480)).apply { isFilterBitmap = false }); contentDescription = "Code to join the Wi-Fi"; clipToOutline = true
                    outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(v: View, o: android.graphics.Outline) = o.setRoundRect(0, 0, v.width, v.height, dp(12).toFloat()) } }, LinearLayout.LayoutParams(dp(112), dp(112)).apply { marginEnd = dp(16) })
                addView(LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; addView(text("Scan with your phone to join the Wi-Fi", 12.5f, 400, .9f).apply { setPadding(0, 0, 0, dp(10)) })
                    addView(text("Wi-Fi name", 11f, 500, .75f)); addView(text(name, 15f, 600).apply { setPadding(0, dp(3), 0, dp(8)) }); addView(text("Wi-Fi password", 11f, 500, .75f)); addView(text(pass, 15f, 600).apply { setPadding(0, dp(3), 0, 0) }) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) })
            fun item(k: String, v: String) = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; addView(text(k, 11f, 500, .75f)); addView(text(v, 14f, 600).apply { setPadding(0, dp(3), 0, dp(9)) }) }
            val pair = listOf("Checkout" to Cfg.s("checkout")).filter { it.second.isNotEmpty() }
            if (pair.isNotEmpty()) addView(LinearLayout(context).apply { pair.forEachIndexed { i, (k, v) -> addView(item(k, v), if (i == 0) LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT) else LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(16) }) } })
            listOf("Call or text us" to Cfg.s("phone"), "House info" to Cfg.s("house").split(';').map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")).filter { it.second.isNotEmpty() }.forEach { (k, v) ->
                addView(item(k, v)) }
        }, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { marginEnd = dp(16) })

        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(right, LinearLayout.LayoutParams(0, MATCH_PARENT, 1.2f))
        right.addView(LinearLayout(this).apply {
            addView(guide(R.drawable.q_home, "Your remote", "Home" to "back to the start", "Up" to "quick menu  @", "Person" to "this page"), LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { marginEnd = dp(14) })
            addView(steps(R.drawable.q_bt, "Use earphones", "On Home, go up to  @", "Press OK, pick Bluetooth", "Set your earphones to pair", "Choose them on the TV"), LinearLayout.LayoutParams(0, MATCH_PARENT, 1f)) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val apps = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listOf(arrayOf("org.smarttube.stable", "YouTube", "With no ads"), arrayOf("com.phlox.tvwebbrowser", "Web Browser", "Any website on the TV"),
            arrayOf("org.videolan.vlc", "VLC", "Plays your own videos"), arrayOf("games", "Games", "Under the apps on Home"))
            .filter { it[0] == "games" && Cfg.on("rowGames") || runCatching { packageManager.getApplicationInfo(it[0], 0) }.isSuccess }.chunked(2).forEachIndexed { r, two -> apps.addView(LinearLayout(this).apply { two.forEachIndexed { n, (pkg, title, line) ->
                addView(box().apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(11), dp(8), dp(11))
                    addView(ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; clipToOutline = true
                        when { pkg == "games" -> setImageDrawable(Games.art(this@WelcomeActivity, "snake", 200, 200)); pkg.contains("smarttube") -> setImageResource(R.drawable.ic_youtube); pkg == "com.phlox.tvwebbrowser" -> setImageResource(R.drawable.ic_browser); else -> setImageDrawable(packageManager.getApplicationIcon(pkg)) }
                        outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(v: View, o: android.graphics.Outline) = o.setRoundRect(0, 0, v.width, v.height, dp(9).toFloat()) } }, dp(38), dp(38))
                    addView(LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0); addView(text(title, 15f, 600)); addView(text(line, 12f, 400, .85f).apply { setPadding(0, dp(3), 0, 0); maxLines = 2 }) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                }, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { if (n > 0) marginStart = dp(14) }) } }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { if (r > 0) topMargin = dp(12) }) }
        right.addView(apps, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(14) })
        col.addView(LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, 0)
            addView(text(if (Stay.ready) "Press the person button on the remote to see this again." else Cfg.s("stay"), 13.5f, 400, .9f), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(text(if (Welcome.due(this@WelcomeActivity)) "Press OK to start" else "Press OK to close", 16f, 600).apply { setTextColor(Color.BLACK); gravity = Gravity.CENTER; setPadding(dp(28), dp(13), dp(28), dp(13)); background = GradientDrawable().apply { cornerRadius = dp(26).toFloat(); setColor(Color.WHITE) }
                isFocusable = true; isClickable = true; defaultFocusHighlightEnabled = false; setOnClickListener { done() }; post { requestFocus() } }) }, MATCH_PARENT, WRAP_CONTENT)
        root.addView(text("\u05D1\u05F4\u05D4", 20f, 600), FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.RIGHT).apply { topMargin = dp(26); rightMargin = dp(48) })
        setContentView(root); col.alpha = 0f; col.translationY = dp(14).toFloat(); col.animate().alpha(1f).translationY(0f).setDuration(450).start()
    }
    /** Shows the picture of the quick menu button where the text has an @. */
    private fun menuPic(t: TextView) { val i = t.text.indexOf('@'); if (i < 0) return
        val s = dp(17); val b = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b)
        c.drawCircle(s / 2f, s / 2f, s / 2f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0x59FFFFFF })
        getDrawable(R.drawable.q_menu)!!.mutate().apply { setTint(Color.WHITE); val p = s / 5; setBounds(p, p, s - p, s - p); draw(c) }
        t.text = android.text.SpannableString(t.text).apply { setSpan(android.text.style.ImageSpan(this@WelcomeActivity, b, android.text.style.ImageSpan.ALIGN_CENTER), i, i + 1, 0) } }
    private fun guide(icon: Int, title: String, vararg lines: Pair<String, String>) = steps(icon, title).apply {
        lines.forEachIndexed { i, (k, v) -> addView(LinearLayout(context).apply { setPadding(0, dp(if (i == 0) 14 else 9), 0, 0); addView(text(k, 13.5f, 700).apply { setTextColor(GOLD) }, dp(72), WRAP_CONTENT); addView(text(v, 13.5f, 500).apply { menuPic(this) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) }) } }
    private fun steps(icon: Int, title: String, vararg lines: String) = box().apply {
        orientation = LinearLayout.VERTICAL
        addView(LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(context).apply { setImageResource(icon); setColorFilter(0xFF1C1C1E.toInt()); setPadding(dp(8), dp(8), dp(8), dp(8)); background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) } }, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(11) })
            addView(text(title, 17f, 700)) })
        lines.forEachIndexed { i, l -> addView(LinearLayout(context).apply { setPadding(0, dp(if (i == 0) 14 else 9), 0, 0); addView(text("${i + 1}", 13.5f, 700, .7f), dp(17), WRAP_CONTENT); addView(text(l, 13.5f, 500).apply { menuPic(this) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) }) }
    }
    private fun done() { if (Welcome.due(this)) Welcome.arm(this, false); finish(); overridePendingTransition(0, android.R.anim.fade_out) }
    // Pressing the person button again closes it, unless a new guest has not seen it yet.
    override fun onNewIntent(i: android.content.Intent?) { super.onNewIntent(i); if (!Welcome.due(this)) done() }
    override fun onKeyDown(k: Int, e: KeyEvent?) = if (k == KeyEvent.KEYCODE_BACK) { done(); true } else super.onKeyDown(k, e)
}
