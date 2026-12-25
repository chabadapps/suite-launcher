package com.labkowski.launcher

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.*
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.DecelerateInterpolator
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A tiny copy of the wallpaper. Stretched back up it looks like heavily frosted glass and costs almost nothing. */
object Glass {
    var blur: Bitmap? = null
    var homeVisible = false
    fun capture(d: Drawable) { val t0 = System.nanoTime(); runCatching {
        val w = 96; val h = 54; val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b); val old = d.copyBounds()
        val src = if (d is android.graphics.drawable.BitmapDrawable) d.bitmap.let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it } else null
        if (src != null) { val s = maxOf(w.toFloat() / src.width, h.toFloat() / src.height); c.translate((w - src.width * s) / 2, (h - src.height * s) / 2); c.scale(s, s)
            val mid = Bitmap.createScaledBitmap(src, 192, (192f * src.height / src.width).toInt().coerceAtLeast(1), true); c.drawBitmap(mid, null, RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG)) }
        else { d.setBounds(0, 0, w, h); d.draw(c); d.bounds = old }
        blur = soften(Bitmap.createScaledBitmap(b, 192, 108, true), 7)
    }; android.util.Log.d("SuiteLauncher", "glass ${(System.nanoTime() - t0) / 1_000_000} ms") }
    /** Three box blurs in a row are close to a true Gaussian blur. Plain loops only: this runs while the user waits. */
    private fun soften(b: Bitmap, r: Int): Bitmap {
        val w = b.width; val h = b.height; val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h); val tmp = IntArray(w * h)
        for (n in 0 until 3) { pass(px, tmp, w, h, 1, w, r); pass(tmp, px, h, w, w, 1, r) }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
    private fun pass(a: IntArray, t: IntArray, len: Int, lines: Int, step: Int, jump: Int, r: Int) {
        val n = 2 * r + 1; val end = len - 1; var l = 0
        while (l < lines) {
            val o = l * jump; var x = 0; var y = 0; var z = 0; var i = -r
            while (i <= r) { val c = a[o + step * (if (i < 0) 0 else if (i > end) end else i)]; x += c shr 16 and 255; y += c shr 8 and 255; z += c and 255; i++ }
            i = 0
            while (i < len) {
                t[o + step * i] = (255 shl 24) or (x / n shl 16) or (y / n shl 8) or (z / n)
                val q = i - r; val e = i + r + 1; val c = a[o + step * (if (q < 0) 0 else q)]; val d = a[o + step * (if (e > end) end else e)]
                x += (d shr 16 and 255) - (c shr 16 and 255); y += (d shr 8 and 255) - (c shr 8 and 255); z += (d and 255) - (c and 255); i++
            }
            l++
        }
    }
}

/** Paints frosted wallpaper, a light sheen and a bright rim behind whatever it holds. */
class GlassPanel(ctx: Context, private val r: Float) : FrameLayout(ctx) {
    private val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG); private val clip = Path(); private val rect = RectF()
    init { setWillNotDraw(false) }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { rect.set(0f, 0f, w.toFloat(), h.toFloat()); clip.reset(); clip.addRoundRect(rect, r, r, Path.Direction.CW) }
    override fun onDraw(c: Canvas) {
        c.save(); c.clipPath(clip); val b = Glass.blur; p.shader = null; p.style = Paint.Style.FILL; p.alpha = 255
        if (b != null && Glass.homeVisible) { val dm = resources.displayMetrics; c.drawBitmap(b, null, RectF(-left.toFloat(), -top.toFloat(), dm.widthPixels - left.toFloat(), dm.heightPixels - top.toFloat()), p); c.drawColor(0x40101420) } else c.drawColor(0xF5262A36.toInt())
        p.shader = LinearGradient(0f, 0f, width * .6f, height.toFloat(), intArrayOf(0x52FFFFFF, 0x14FFFFFF, 0x26FFFFFF), null, Shader.TileMode.CLAMP); c.drawRect(rect, p); c.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = resources.displayMetrics.density * 1.4f; val i = p.strokeWidth / 2
        p.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), intArrayOf(0xCCFFFFFF.toInt(), 0x26FFFFFF, 0x80FFFFFF.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(i, i, width - i, height - i), r, r, p)
    }
}

class QuickActivity : Activity() {
    private lateinit var panel: GlassPanel
    private var dialog: android.app.Dialog? = null
    private val SOFT = 0x38FFFFFF
    private val DARK = 0xFF1C1C1E.toInt()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val audio get() = getSystemService(Context.AUDIO_SERVICE) as AudioManager

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Cfg.init(this)
        window.setLayout(MATCH_PARENT, MATCH_PARENT)
        if (Build.VERSION.SDK_INT >= 31 && windowManager.isCrossWindowBlurEnabled) { window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND); window.attributes = window.attributes.apply { blurBehindRadius = dp(18) } }
        val root = FrameLayout(this).apply { setBackgroundColor(0x26000000) }
        panel = GlassPanel(this, dp(30).toFloat())
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(20), dp(18), dp(14)); clipChildren = false; clipToPadding = false }
        panel.addView(col); panel.clipChildren = false
        col.addView(LinearLayout(this).apply { gravity = Gravity.BOTTOM; setPadding(dp(4), 0, dp(4), dp(16))
            addView(text(SimpleDateFormat(Cfg.s("timeFmt"), Locale.getDefault()).format(Date()), 25f, 600), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(text(SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date()), 13f, 500).apply { alpha = .85f; setPadding(0, 0, 0, dp(3)) }) })
        val cm = getSystemService(android.net.ConnectivityManager::class.java); val net = cm.getNetworkCapabilities(cm.activeNetwork); val wifi = net?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
        val first = wide(if (wifi || net == null) "Wi-Fi" else "Network", if (net != null) "Connected" else "Not connected", R.drawable.q_wifi, net != null) { Lock.guard(this) { go(Settings.ACTION_WIFI_SETTINGS) } }
        col.addView(LinearLayout(this).apply { clipChildren = false
            addView(first, LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginEnd = dp(5) })
            addView(wide("Mouse", if (mouseOn) "On" else "Off", R.drawable.q_mouse, mouseOn) { remote("mouse", ""); finish() }, LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginStart = dp(5) }) }, MATCH_PARENT, WRAP_CONTENT)
        col.addView(Slider(), LinearLayout.LayoutParams(MATCH_PARENT, dp(46)).apply { topMargin = dp(12); bottomMargin = dp(16) })
        val items: List<Triple<String, Int, () -> Unit>> = listOf(
            Triple(left(), R.drawable.q_timer) { timer() },
            Triple("Screensaver", R.drawable.q_saver) { startActivity(Intent(this, SaverActivity::class.java).putExtra("plain", true)); finish() },
            Triple("Bluetooth", R.drawable.q_bt) { if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED) go(PAIR) else requestPermissions(arrayOf(android.Manifest.permission.BLUETOOTH_CONNECT), 1) },
            Triple("Your stay", R.drawable.q_stay) { startActivity(Intent(this, WelcomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish() },
            Triple("Settings", R.drawable.ic_gear) { Lock.guard(this) { go(Settings.ACTION_SETTINGS) } },
            Triple("Customize", R.drawable.ic_brush) { Lock.guard(this) { startActivity(Intent(this, SettingsActivity::class.java)); finish() } },
            Triple("Restart", R.drawable.q_restart) { remote("global", "6"); finish() },
            // Same as the remote's power button: a full shutdown could leave guests unable to turn the box on again.
            Triple("Turn off", R.drawable.q_power) { remote("global", "8"); finish() })
        items.chunked(4).forEach { four -> col.addView(LinearLayout(this).apply { clipChildren = false; four.forEach { addView(round(it.first, it.second, it.third), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) } }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(10) }) }

        root.addView(panel, FrameLayout.LayoutParams(dp(312), WRAP_CONTENT, Gravity.TOP or Gravity.END).apply { topMargin = dp(24); marginEnd = dp(28) })
        setContentView(root); root.setOnClickListener { finish() }
        panel.translationX = dp(380).toFloat(); panel.alpha = 0f; panel.animate().translationX(0f).alpha(1f).setDuration(260).setInterpolator(DecelerateInterpolator(1.8f)).start()
        first.requestFocus()
    }
    // Pressing the same button again closes the menu.
    override fun onNewIntent(i: Intent?) { super.onNewIntent(i); finish() }
    override fun onStop() { dialog?.dismiss(); super.onStop(); if (!isFinishing) finish() }
    override fun finish() { super.finish(); overridePendingTransition(0, android.R.anim.fade_out) }

    private fun text(s: String, size: Float, w: Int) = TextView(this).apply { text = s; textSize = size; setTextColor(Color.WHITE); typeface = Typeface.create(Typeface.SANS_SERIF, w, false); includeFontPadding = false; setShadowLayer(dp(4).toFloat(), 0f, 0f, 0x66000000) }
    /** "Timer", or how long until the TV turns itself off. */
    private fun left(): String { val ms = runCatching { Settings.Global.getLong(contentResolver, "suite_timer", 0) }.getOrDefault(0) - System.currentTimeMillis()
        return if (ms <= 0) "Timer" else "Off in ${(ms + 59_999) / 60_000}m" }
    private val mouseOn by lazy { runCatching { Settings.Global.getInt(contentResolver, "suite_mouse", 0) == 1 }.getOrDefault(false) }
    private fun shape(c: Int, r: Float) = GradientDrawable().apply { cornerRadius = r; setColor(c) }
    private fun grow(v: View, f: Boolean, by: Float) = v.animate().scaleX(if (f) by else 1f).scaleY(if (f) by else 1f).translationZ(if (f) dp(8).toFloat() else 0f).setDuration(140).start()
    /** A wide switch. When it is on its circle lights up white with a dark icon. */
    private fun wide(name: String, state: String, icon: Int, on: Boolean, run: () -> Unit) = LinearLayout(this).apply {
        val r = dp(29).toFloat(); gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), 0, dp(10), 0); isFocusable = true; isClickable = true; background = shape(SOFT, r); contentDescription = "$name, $state"
        val im = ImageView(context).apply { setImageResource(icon); setPadding(dp(9), dp(9), dp(9), dp(9)); background = shape(if (on) Color.WHITE else 0x33FFFFFF, r); setColorFilter(if (on) DARK else Color.WHITE) }
        val a = text(name, 13.5f, 600); val b = text(state, 11.5f, 400).apply { alpha = .85f; setPadding(0, dp(3), 0, 0) }
        addView(im, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(9) }); addView(LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; addView(a); addView(b) })
        setOnClickListener { run() }
        setOnFocusChangeListener { v, f -> v.background = shape(if (f) Color.WHITE else SOFT, r); for (t in listOf(a, b)) { t.setTextColor(if (f) Color.BLACK else Color.WHITE); t.setShadowLayer(if (f) 0f else dp(4).toFloat(), 0f, 0f, 0x66000000) }
            im.background = shape(if (on) (if (f) DARK else Color.WHITE) else (if (f) 0x1F000000 else 0x33FFFFFF), r); im.setColorFilter(if (on != f) DARK else Color.WHITE); grow(v, f, 1.05f) }
    }
    /** A round button with its name underneath. */
    private fun round(name: String, icon: Int, run: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; clipChildren = false; isFocusable = true; isClickable = true; contentDescription = name; defaultFocusHighlightEnabled = false
        val r = dp(26).toFloat(); val im = ImageView(context).apply { setImageResource(icon); setPadding(dp(15), dp(15), dp(15), dp(15)); background = shape(SOFT, r) }
        val t = text(name, 11.5f, 500).apply { setPadding(0, dp(7), 0, 0); alpha = .85f }
        addView(im, dp(52), dp(52)); addView(t, WRAP_CONTENT, WRAP_CONTENT); setOnClickListener { run() }
        setOnFocusChangeListener { _, f -> im.background = shape(if (f) Color.WHITE else SOFT, r); im.setColorFilter(if (f) Color.BLACK else Color.WHITE); t.alpha = if (f) 1f else .85f; grow(im, f, 1.13f) }
    }
    /** The volume as one thick bar that fills up, changed with Left and Right. */
    private inner class Slider : View(this) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val clip = Path(); private val icon = getDrawable(R.drawable.q_sound)!!.mutate(); private var shown = level()
        /** Over the TV cable the television sets the loudness, so there is no level to show: only softer and louder. */
        private val tv = runCatching { audio.getAudioDevicesForAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).build()).any { it.type in listOf(android.media.AudioDeviceInfo.TYPE_HDMI, android.media.AudioDeviceInfo.TYPE_HDMI_ARC, android.media.AudioDeviceInfo.TYPE_HDMI_EARC) } }.getOrDefault(false)
        private var push = 0
        private fun level() = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        init { isFocusable = true; defaultFocusHighlightEnabled = false; contentDescription = "Volume, use left and right"
            setOnFocusChangeListener { v, f -> invalidate(); grow(v, f, 1.04f) }
            setOnKeyListener { _, k, e -> val d = when (k) { KeyEvent.KEYCODE_DPAD_LEFT -> AudioManager.ADJUST_LOWER; KeyEvent.KEYCODE_DPAD_RIGHT -> AudioManager.ADJUST_RAISE; else -> return@setOnKeyListener false }
                push = if (e.action == KeyEvent.ACTION_DOWN) d else 0; invalidate()
                if (e.action == KeyEvent.ACTION_DOWN) { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, d, if (audio.isVolumeFixed) AudioManager.FLAG_SHOW_UI else 0)
                    android.animation.ValueAnimator.ofFloat(shown, level()).apply { duration = 120; addUpdateListener { shown = it.animatedValue as Float; invalidate() }; start() } }; true } }
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (tv) { p.style = Paint.Style.FILL; p.color = if (isFocused) Color.WHITE else SOFT; c.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, p); val ink = if (isFocused) DARK else Color.WHITE
                p.typeface = Typeface.create(Typeface.SANS_SERIF, 600, false); p.color = ink; p.textAlign = Paint.Align.CENTER; p.textSize = 13.5f * resources.displayMetrics.scaledDensity; c.drawText("Volume", w / 2 + dp(12), h / 2 + p.textSize * .35f, p)
                val s = dp(19); icon.setTint(ink); val ix = (w / 2 - dp(38)).toInt(); icon.setBounds(ix, (height - s) / 2, ix + s, (height + s) / 2); icon.draw(c)
                for (side in listOf(-1, 1)) { val x = if (side < 0) h / 2 else w - h / 2; val on = push == side; p.style = Paint.Style.FILL; p.color = if (on) ink else if (isFocused) 0x1F000000 else 0x33FFFFFF; c.drawCircle(x, h / 2, h * .34f, p)
                    p.color = if (on) (if (isFocused) Color.WHITE else DARK) else ink; p.strokeWidth = dp(2).toFloat(); val q = dp(6).toFloat(); c.drawLine(x - q, h / 2, x + q, h / 2, p); if (side > 0) c.drawLine(x, h / 2 - q, x, h / 2 + q, p) }
                return }
            clip.reset(); clip.addRoundRect(0f, 0f, w, h, h / 2, h / 2, Path.Direction.CW); c.save(); c.clipPath(clip)
            p.style = Paint.Style.FILL; p.color = SOFT; c.drawRect(0f, 0f, w, h, p); val end = if (shown <= 0f) 0f else h + (w - h) * shown; p.color = if (isFocused) Color.WHITE else 0xCCFFFFFF.toInt(); c.drawRect(0f, 0f, end, h, p); c.restore()
            if (isFocused) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(2).toFloat(); p.color = Color.WHITE; c.drawRoundRect(dp(1).toFloat(), dp(1).toFloat(), w - dp(1), h - dp(1), h / 2, h / 2, p) }
            val s = dp(20); val y = (height - s) / 2; icon.setTint(if (end > dp(30)) 0xFF3A3A3C.toInt() else Color.WHITE); icon.setBounds(dp(16), y, dp(16) + s, y + s); icon.draw(c)
        }
    }
    private val PAIR = "com.google.android.intent.action.CONNECT_INPUT"
    override fun onRequestPermissionsResult(c: Int, p: Array<String>, r: IntArray) { if (r.firstOrNull() == 0) go(PAIR) }
    private fun go(a: String) { runCatching { startActivity(Intent(a)) }.onFailure { android.util.Log.w("SuiteLauncher", "open $a", it); Toast.makeText(this, "That did not open. Please try again.", Toast.LENGTH_LONG).show() }; finish() }
    /** Sleep and restart need the button service, which lives in the Remote Buttons app. */
    private fun remote(action: String, arg: String) = sendBroadcast(Intent("com.labkowski.remote.RUN").setPackage("com.labkowski.remote").putExtra("action", action).putExtra("arg", arg))
    private fun timer() { val m = listOf(15, 30, 60, 90, 120)
        dialog = glassDialog(300) { col, d ->
            col.addView(text("Turn the TV off in", 19f, 600).apply { setPadding(dp(6), 0, 0, dp(14)) })
            (m + 0).forEach { v -> col.addView(text(when { v == 0 -> "Cancel timer"; v < 60 -> "$v minutes"; v == 60 -> "1 hour"; v % 60 == 0 -> "${v / 60} hours"; else -> "${v / 60}\u00BD hours" }, 16f, 500).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18), 0, dp(18), 0); isFocusable = true; isClickable = true; defaultFocusHighlightEnabled = false; setShadowLayer(0f, 0f, 0f, 0); background = shape(0x1FFFFFFF, dp(14).toFloat())
                setOnFocusChangeListener { _, f -> background = shape(if (f) Color.WHITE else 0x1FFFFFFF, dp(14).toFloat()); setTextColor(if (f) Color.BLACK else Color.WHITE) }
                setOnClickListener { remote("timer", "$v"); Toast.makeText(this@QuickActivity, if (v == 0) "Timer is off" else "The TV will turn off in $text", Toast.LENGTH_LONG).show(); d.dismiss(); finish() }
            }, LinearLayout.LayoutParams(MATCH_PARENT, dp(44)).apply { topMargin = dp(6) }) }
            col.getChildAt(1).post { col.getChildAt(1).requestFocus() } } }
}
