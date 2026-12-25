package com.labkowski.launcher

import android.app.Activity
import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun Activity.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
private fun Activity.label(s: String, size: Float, w: Int = 400) = TextView(this).apply { text = s; textSize = size; setTextColor(Color.WHITE); typeface = Typeface.create(Typeface.SANS_SERIF, w, false); includeFontPadding = false; setShadowLayer(4f, 0f, 0f, 0x66000000) }

/** A glass panel in the middle of the screen. */
fun Activity.glassDialog(width: Int, fill: (LinearLayout, Dialog) -> Unit): Dialog {
    val d = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen)
    val root = FrameLayout(this).apply { setBackgroundColor(0x73000000); setOnClickListener { d.dismiss() } }
    val panel = GlassPanel(this, dp(28).toFloat()).apply { clipChildren = false; isClickable = true; isFocusable = false }
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(28), dp(26), dp(28), dp(24)); clipChildren = false; clipToPadding = false }
    panel.addView(col, MATCH_PARENT, WRAP_CONTENT); root.addView(panel, FrameLayout.LayoutParams(dp(width), WRAP_CONTENT, Gravity.CENTER)); fill(col, d)
    d.setContentView(root); d.show()
    panel.alpha = 0f; panel.scaleX = .94f; panel.scaleY = .94f; panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start()
    return d
}

/** A 4-digit PIN that keeps guests out of settings. Only a salted hash is stored. */
object Lock {
    private var openUntil = 0L
    val on get() = Cfg.s("pinHash").isNotEmpty()
    private fun hash(pin: String, salt: String): String { var b = (salt + pin).toByteArray(); val m = MessageDigest.getInstance("SHA-256"); repeat(5000) { b = m.digest(b) }; return b.joinToString("") { "%02x".format(it) } }
    fun save(pin: String?) { if (pin == null) { Cfg.quiet("pinHash", null); Cfg.quiet("pinSalt", null) } else { val s = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }; Cfg.quiet("pinSalt", s); Cfg.quiet("pinHash", hash(pin, s)) } }

    /** Runs the action, asking for the PIN first when one is set. A right PIN is remembered for two minutes. */
    private var open: java.lang.ref.WeakReference<android.app.Dialog>? = null
    /** Home always puts the PIN box away. */
    fun close() { runCatching { open?.get()?.dismiss() }; open = null }
    fun guard(a: Activity, run: () -> Unit) {
        if (!on || System.currentTimeMillis() < openUntil) { run(); return }
        pad(a, "Enter PIN") { pin, wrong, done ->
            val now = System.currentTimeMillis(); val until = Cfg.s("pinWait").toLongOrNull() ?: 0
            if (now < until && until - now < 120_000) { wrong("Too many tries. Wait a minute."); return@pad }
            if (hash(pin, Cfg.s("pinSalt")) == Cfg.s("pinHash")) { Cfg.quiet("pinBad", null); openUntil = now + 120_000; done(); run() }
            else { val bad = Cfg.i("pinBad") + 1; if (bad >= 5) { Cfg.quiet("pinBad", null); Cfg.quiet("pinWait", "${now + 60_000}"); wrong("Too many tries. Wait a minute.") } else { Cfg.quiet("pinBad", "$bad"); wrong("Wrong PIN") } }
        }
    }
    fun choose(a: Activity, saved: () -> Unit) = pad(a, "Choose a 4-digit PIN") { first, _, done -> done(); pad(a, "Enter it again") { again, wrong, ok -> if (again == first) { save(first); openUntil = System.currentTimeMillis() + 120_000; ok(); saved() } else wrong("Not the same. Try again.") } }

    private fun pad(a: Activity, title: String, entered: (String, (String) -> Unit, () -> Unit) -> Unit) {
        var pin = ""
        a.glassDialog(300) { col, d -> open = java.lang.ref.WeakReference(d)
            col.gravity = Gravity.CENTER_HORIZONTAL
            val head = a.label(title, 20f, 600).apply { gravity = Gravity.CENTER }; col.addView(head, MATCH_PARENT, WRAP_CONTENT)
            val dots = a.label("", 26f, 700).apply { gravity = Gravity.CENTER; letterSpacing = .3f; setPadding(0, a.dp(12), 0, a.dp(14)) }; col.addView(dots, MATCH_PARENT, WRAP_CONTENT)
            fun show() { dots.text = "\u25CF".repeat(pin.length) + "\u25CB".repeat(4 - pin.length) }
            fun digit(n: Int) { if (pin.length >= 4) return; pin += n; show(); if (pin.length == 4) { val p = pin; entered(p, { m -> pin = ""; show(); head.text = m; dots.animate().translationX(a.dp(12).toFloat()).setDuration(60).withEndAction { dots.animate().translationX(0f).setInterpolator(android.view.animation.BounceInterpolator()).setDuration(300).start() }.start() }, { d.dismiss() }) } }
            fun erase() { pin = pin.dropLast(1); show() }
            show()
            fun bg(f: Boolean) = GradientDrawable().apply { cornerRadius = a.dp(18).toFloat(); setColor(if (f) 0xF2FFFFFF.toInt() else 0x2EFFFFFF) }
            var first: View? = null
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "\u232B").chunked(3).forEach { r ->
                val line = LinearLayout(a).apply { clipChildren = false }
                r.forEach { k -> val b = a.label(k, 21f, 600).apply { gravity = Gravity.CENTER
                    if (k.isEmpty()) visibility = View.INVISIBLE else { isFocusable = true; isClickable = true; background = bg(false); contentDescription = if (k == "\u232B") "Delete" else k
                        setOnClickListener { k.toIntOrNull()?.let(::digit) ?: erase() }; setOnFocusChangeListener { v, f -> v.background = bg(f); setTextColor(if (f) Color.BLACK else Color.WHITE); v.animate().scaleX(if (f) 1.08f else 1f).scaleY(if (f) 1.08f else 1f).setDuration(100).start() } } }
                    if (k == "5") first = b
                    line.addView(b, LinearLayout.LayoutParams(0, a.dp(50), 1f).apply { setMargins(a.dp(4), a.dp(4), a.dp(4), a.dp(4)) }) }
                col.addView(line, MATCH_PARENT, WRAP_CONTENT)
            }
            d.setOnKeyListener { _, k, e -> if (k in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) { if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) digit(k - KeyEvent.KEYCODE_0); true } else false }
            d.setOnShowListener { first?.requestFocus() }
        }
    }
}

/** The "Your stay" card: Wi-Fi with a code to scan, checkout time, phone number and house info. */
object Stay {
    val ready get() = listOf("wifiName", "status", "checkout", "phone", "house").any { Cfg.s(it).isNotEmpty() }
    private fun qr(text: String, px: Int): Bitmap {
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, px, px, mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.CHARACTER_SET to "UTF-8"))
        val p = IntArray(m.width * m.height) { if (m[it % m.width, it / m.width]) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(p, m.width, m.height, Bitmap.Config.ARGB_8888)
    }
    /** A small see-through version for the screensaver. */
    fun card(c: android.content.Context): View? {
        if (!ready || !Cfg.on("saverCard")) return null
        fun dp(v: Int) = (v * c.resources.displayMetrics.density).toInt()
        fun t(s: String, size: Float, w: Int) = TextView(c).apply { text = s; textSize = size; setTextColor(Color.WHITE); typeface = Typeface.create(Typeface.SANS_SERIF, w, false); includeFontPadding = false }
        val name = Cfg.s("wifiName"); val pass = Cfg.s("wifiPass")
        return LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18), dp(18), dp(24), dp(18))
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(0x8C101420.toInt()); setStroke(dp(1), 0xB3FFD978.toInt()) }
            if (name.isNotEmpty() && pass.isNotEmpty()) addView(LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                addView(ImageView(c).apply { setImageDrawable(BitmapDrawable(resources, qr("WIFI:T:WPA;S:${esc(name)};P:${esc(pass)};;", 360)).apply { isFilterBitmap = false }); alpha = .9f }, dp(112), dp(112))
                addView(t("Scan for Wi-Fi", 13f, 600).apply { setPadding(0, dp(8), 0, 0) }) }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(18) })
            addView(LinearLayout(c).apply { orientation = LinearLayout.VERTICAL
                val gold = 0xFFFFD978.toInt(); addView(t("WELCOME", 11.5f, 600).apply { letterSpacing = .14f; setTextColor(gold) }); addView(t("", 21f, 700).apply { text = Cfg.styledTitle(true); setTextColor(gold); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                    // One line, whatever the name: a long one gets smaller until it fits.
                    var z = 21f; while (z > 13f && android.text.Layout.getDesiredWidth(text, paint) > dp(270)) { z -= .5f; textSize = z }
                    setPadding(0, dp(5), 0, dp(7)) })
                addView(View(c).apply { background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(gold, 0x00FFD978)) }, LinearLayout.LayoutParams(dp(210), dp(1)).apply { bottomMargin = dp(5) })
                listOf("Status" to Cfg.s("status"), "Wi-Fi" to name, "Checkout" to Cfg.s("checkout"), "Call or text" to Cfg.s("phone")).filter { it.second.isNotEmpty() }.forEach { addView(t("", 14f, 500).apply { text = android.text.SpannableString("${it.first}:  ${it.second}").apply { setSpan(android.text.style.ForegroundColorSpan(gold), 0, it.first.length + 1, 0) }; setPadding(0, dp(4), 0, 0) }) }
                // As wide as its longest line, no more and no less.
                for (i in 0 until childCount) getChildAt(i).let { if (it is TextView) it.layoutParams.width = WRAP_CONTENT } })
        }
    }
    fun wifiCode(name: String, pass: String, px: Int) = qr("WIFI:T:WPA;S:${esc(name)};P:${esc(pass)};;", px)
    private fun esc(s: String) = s.replace(Regex("([\\\\;,:\"])"), "\\\\$1")
}

/** Weather from Open-Meteo and Shabbos times from Hebcal, for the city typed in Customize. */
object Local {
    private fun json(url: String) = JSONObject(Net.call(Request.Builder().url(url).header("User-Agent", "TvLauncher/1.0").build()))
    private fun find() {
        val typed = Cfg.s("city").trim(); val name = typed.substringBefore(',').trim(); val rest = typed.substringAfter(',', "").trim(); val zip = Regex("\\d{5}").matches(name)
        val r = json("https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder().addQueryParameter("name", name).addQueryParameter("count", "10").addQueryParameter("format", "json").build().toString()).optJSONArray("results") ?: throw NoSuchElementException("City not found")
        val all = (0 until r.length()).map { r.getJSONObject(it) }
        val hit = (if (zip) all.firstOrNull { it.optString("country_code") == "US" } else if (rest.isNotEmpty()) all.firstOrNull { it.optString("admin1").startsWith(rest, true) || it.optString("country").equals(rest, true) || it.optString("country_code").equals(rest, true) } ?: (if (rest.length == 2) all.firstOrNull { it.optString("country_code") == "US" } else null) else null) ?: all[0]
        Cfg.quiet("geo", listOf(typed, hit.getDouble("latitude"), hit.getDouble("longitude"), hit.getString("timezone"), listOf(hit.getString("name"), hit.optString("admin1")).filter { it.isNotEmpty() }.joinToString(", ")).joinToString("|"))
    }
    /** What the typed city was understood as, so the owner can check it. */
    val place get() = Cfg.s("geo").split('|').takeIf { it.size == 5 && it[0] == Cfg.s("city").trim() }?.get(4) ?: ""
    fun refresh() {
        if (Cfg.s("city").isBlank()) return
        if (place.isEmpty()) find()
        val (_, lat, lon, tz) = Cfg.s("geo").split('|')
        val w = json("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&temperature_unit=${Cfg.s("unit")}&timezone=$tz").getJSONObject("current")
        Cfg.quiet("wx", "${System.currentTimeMillis()}|${Math.round(w.getDouble("temperature_2m"))}\u00B0  ${sky(w.getInt("weather_code"))}|${w.getInt("weather_code")}|${w.optInt("is_day", 1)}")
        val s = json("https://www.hebcal.com/shabbat?cfg=json&latitude=$lat&longitude=$lon&tzid=$tz&M=on&lg=a&b=${Cfg.s("candle")}").getJSONArray("items")
        Cfg.quiet("shabbos", (0 until s.length()).map { s.getJSONObject(it) }.filter { it.optString("category") in listOf("candles", "havdalah", "parashat") }.joinToString("\n") { it.getString("category") + "|" + it.getString("date") + if (it.getString("category") == "parashat") "|" + it.getString("title") else "" })
    }
    fun weather(): String { val p = Cfg.s("wx").split('|'); return if (place.isNotEmpty() && p.size >= 2 && System.currentTimeMillis() - (p[0].toLongOrNull() ?: 0) < 3 * 3600_000) p[1] else "" }
    /** The picture for the sky right now: sun by day, moon by night. */
    fun icon(): Int { val p = Cfg.s("wx").split('|'); if (p.size < 4) return 0; val day = p[3] != "0"
        return when (p[2].toIntOrNull()) { 0 -> if (day) R.drawable.w_sun else R.drawable.w_moon; 1, 2 -> if (day) R.drawable.w_partly else R.drawable.w_partly_night; 3 -> R.drawable.w_cloud; 45, 48 -> R.drawable.w_fog
            in 51..67, in 80..82 -> R.drawable.w_rain; in 71..77, 85, 86 -> R.drawable.w_snow; in 95..99 -> R.drawable.w_storm; else -> 0 } }
    fun shabbos(): String {
        if (place.isEmpty()) return ""
        val now = OffsetDateTime.now(); val f = DateTimeFormatter.ofPattern("EEE " + Cfg.s("timeFmt"), Locale.getDefault())
        val l = Cfg.list("shabbos").mapNotNull { x -> runCatching { x.substringBefore('|') to OffsetDateTime.parse(x.substringAfter('|')) }.getOrNull() }.filter { it.second.isAfter(now) }.sortedBy { it.second }
        val end = l.firstOrNull { it.first == "havdalah" }
        val parsha = Cfg.list("shabbos").map { it.split('|') }.firstOrNull { it.size == 3 && it[0] == "parashat" && runCatching { !java.time.LocalDate.parse(it[1]).isBefore(now.toLocalDate()) }.getOrDefault(false) }?.get(2)?.takeIf { end != null }
        return listOfNotNull(parsha, l.firstOrNull { it.first == "candles" && (end == null || it.second.isBefore(end.second)) }?.let { "Candle lighting  " + f.format(it.second) }, end?.let { (if (it.second.dayOfWeek == java.time.DayOfWeek.SATURDAY) "Shabbos ends  " else "Yom Tov ends  ") + f.format(it.second) }).joinToString("\n")
    }
    private fun sky(c: Int) = when (c) { 0 -> "Clear"; 1 -> "Mostly clear"; 2 -> "Partly cloudy"; 3 -> "Cloudy"; 45, 48 -> "Fog"; in 51..57 -> "Drizzle"; in 61..67, in 80..82 -> "Rain"; in 71..77, 85, 86 -> "Snow"; in 95..99 -> "Thunderstorm"; else -> "" }
}
