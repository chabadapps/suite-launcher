package com.labkowski.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.leanback.widget.BaseGridView
import androidx.leanback.widget.HorizontalGridView
import androidx.recyclerview.widget.RecyclerView
import coil.imageLoader
import coil.dispose
import coil.load
import coil.request.ImageRequest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private class App(val pkg: String, val label: String, val art: Drawable, val isBanner: Boolean, val tint: Int, val picture: String = "", val open: () -> Unit)

    private lateinit var back: Array<ImageView>
    private lateinit var scroll: ScrollView
    private lateinit var column: LinearLayout
    private var front = 0
    private var clock: TextView? = null; private var date: TextView? = null; private var greeting: TextView? = null
    private var dock: HorizontalGridView? = null
    private var builtRev = -1
    private var aerial: AerialPlayer? = null
    private var photos: List<String> = emptyList(); private var photoAt = 0
    private var apps: List<App> = emptyList()
    private var visible = false
    private val PAD = 74
    private var bounce: android.animation.ObjectAnimator? = null

    private fun dp(v: Number) = (v.toFloat() * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Cfg.init(this)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
    override fun onResume() {
        super.onResume(); visible = true; if (drawn != Cfg.i("screen").coerceIn(60, 120)) { recreate(); return }; if (Welcome.due(this)) startActivity(Intent(this, if (Welcome.resume(this)) SaverActivity::class.java else WelcomeActivity::class.java))
        if (builtRev != Cfg.rev) { build(); aerial?.start() } else refreshApps()
        registerReceiver(tick, IntentFilter(Intent.ACTION_TIME_TICK).apply { addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED) })
        updateClock(); Glass.homeVisible = true; bounce?.start()
        getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(online)
        if (aerial != null) {} else if (Cfg.i("bgMins") == 0) nextPhoto() else schedulePhoto()
    }
    override fun onStart() { super.onStart(); aerial?.start(); fromStart() }
    override fun onStop() {
        Glass.homeVisible = false
        // Keep the last video frame on screen (and on disk) so coming home never shows an empty background.
        aerial?.let { a -> seen?.let { b -> seen = null; still(b); Net.bg({ whole(frameFile()) { o -> b.compress(Bitmap.CompressFormat.JPEG, 85, o) } }) {} }; a.stop() }
        drop(); fromStart(); Net.ui.removeCallbacks(calm); super.onStop()
    }
    private var seen: Bitmap? = null
    /** False for the black picture a video gives before its first frame has arrived. */
    private fun lit(b: Bitmap): Boolean { val s = Bitmap.createScaledBitmap(b, 16, 9, true); var n = 0; for (y in 0 until 9) for (x in 0 until 16) { val c = s.getPixel(x, y); n += (c shr 16 and 255) + (c shr 8 and 255) + (c and 255) }; return n > 16 * 9 * 3 * 12 }
    /** Written beside the old file and swapped in when complete, so losing power never leaves half a picture. */
    private fun whole(f: java.io.File, write: (java.io.OutputStream) -> Unit) { val t = java.io.File(f.path + ".new"); t.outputStream().use { write(it); it.fd.sync() }; t.renameTo(f) }
    private fun frameFile() = java.io.File(filesDir, "last.jpg")
    private fun savedFrame(): Bitmap? = android.graphics.BitmapFactory.decodeFile(frameFile().path)?.takeIf(::lit)
    private fun still(b: Bitmap?) { if (b == null) return; back[front].apply { animate().cancel(); setImageBitmap(b); alpha = 1f; scaleX = 1f; scaleY = 1f }; back[1 - front].apply { animate().cancel(); alpha = 0f; setImageDrawable(null) }; Glass.capture(back[front].drawable) }
    override fun onPause() { visible = false; runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(online) }; Net.ui.removeCallbacks(retry); runCatching { unregisterReceiver(tick) }; Net.ui.removeCallbacks(photoTask); if (aerial == null) back.forEach { it.animate().cancel() }
        // Leaving in the middle of a fade must not leave the picture invisible.
        aerial?.frame(192, 108)?.let { Glass.capture(android.graphics.drawable.BitmapDrawable(resources, it)) }
        if (aerial == null && back[front].drawable != null) { back[front].alpha = 1f; back[1 - front].apply { alpha = 0f; setImageDrawable(null) } }
        // Taken now: by the time the page has stopped, its picture is already black.
        seen = aerial?.frame(960, 540)?.takeIf(::lit)
        drop(); menu?.dismiss(); menu = null; super.onPause(); bounce?.cancel() }
    /** Draws the whole home screen smaller, so more of it fits on the TV. */
    override fun attachBaseContext(base: Context) {
        Cfg.init(base); val z = Cfg.i("screen").coerceIn(60, 120); drawn = z
        super.attachBaseContext(if (z == 100) base else base.createConfigurationContext(android.content.res.Configuration(base.resources.configuration).apply { densityDpi = densityDpi * z / 100; screenWidthDp = screenWidthDp * 100 / z; screenHeightDp = screenHeightDp * 100 / z; smallestScreenWidthDp = smallestScreenWidthDp * 100 / z }))
    }
    private var drawn = 100
    override fun onNewIntent(i: Intent?) { super.onNewIntent(i); Lock.close(); menu?.dismiss(); menu = null; goTop(); dock?.let { if (it.isInTouchMode) it.requestFocusFromTouch() } }
    @Deprecated("Home screens have nowhere to go back to") override fun onBackPressed() = goTop()
    /** Home always shows from the start of the apps, whatever was last looked at. */
    private var touched = false
    private fun fromStart() { if (moving != null) return; touched = false; dock?.let { it.scrollToPosition(0); it.requestFocus() }; if (::scroll.isInitialized) scroll.scrollTo(0, 0) }
    private val calm = Runnable { if (visible && menu == null) goTop() }
    override fun onUserInteraction() { super.onUserInteraction(); Net.ui.removeCallbacks(calm); if (visible) Net.ui.postDelayed(calm, 60_000) }
    /** A click with the pointer takes the highlight away; put it back on the apps, or the next button press would be lost. */
    override fun onWindowFocusChanged(has: Boolean) { super.onWindowFocusChanged(has); if (has && moving == null && menu == null) dock?.let { if (it.isInTouchMode) it.requestFocusFromTouch() } }
    private fun goTop() { drop(); dock?.let { it.scrollToPosition(0); it.requestFocus() }; if (::scroll.isInitialized) scroll.smoothScrollTo(0, 0) }
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val down = e.action == KeyEvent.ACTION_DOWN; val k = e.keyCode
        // Something is always highlighted, even if a button is pressed while the page is still being drawn.
        if (down) { if ((currentFocus == null || !touched) && menu == null && dock?.hasFocus() != true) dock?.requestFocus(); touched = true }
        if (moving != null) {
            if (k in listOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)) { if (down) slide(if (k == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1); return true }
            if (k in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)) return true
            if (k in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BACK)) { if (e.action == KeyEvent.ACTION_UP) { if (armed) drop() } else if (e.repeatCount == 0) armed = true; return true }
        }
        if (down && k == KeyEvent.KEYCODE_DPAD_UP && dock?.hasFocus() == true) (stayPill ?: menuIcon)?.let { return it.requestFocus() }
        if (down && k == KeyEvent.KEYCODE_DPAD_UP && stayPill?.isFocused == true) menuIcon?.let { return it.requestFocus() }
        if (down && k == KeyEvent.KEYCODE_DPAD_DOWN && (menuIcon?.isFocused == true || wifi?.isFocused == true)) stayPill?.let { return it.requestFocus() }
        if (down && k == KeyEvent.KEYCODE_DPAD_DOWN && (stayPill?.isFocused == true || menuIcon?.isFocused == true || wifi?.isFocused == true)) return dock?.requestFocus() ?: false
        return super.dispatchKeyEvent(e)
    }
    override fun onKeyDown(code: Int, e: KeyEvent?): Boolean {
        if (code == KeyEvent.KEYCODE_MENU) { startActivity(Intent(this, QuickActivity::class.java)); return true }
        return super.onKeyDown(code, e)
    }
    private fun openSettings() = Lock.guard(this) { startActivity(Intent(this, SettingsActivity::class.java)) }
    private val private_ = setOf("com.android.tv.settings", "settings", "com.labkowski.remote")

    private val tick = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) { updateClock() } }

    /** At start-up the launcher is ready before Wi-Fi is, so anything that failed is loaded again once there is a connection. */
    private var failed = false
    private val retry = Runnable { if (visible && failed) { failed = false; if (aerial != null) aerial?.start() else if (photos.isEmpty()) loadPhotos() } }
    private fun failedLoad() { failed = true; Net.ui.removeCallbacks(retry); Net.ui.postDelayed(retry, 10_000) }
    private val online = object : ConnectivityManager.NetworkCallback() { override fun onAvailable(n: Network) { Net.ui.removeCallbacks(retry); Net.ui.postDelayed(retry, 1500); Net.ui.post { showWifi() } }
        override fun onLost(n: Network) { Net.ui.postDelayed({ showWifi() }, 500) } }

    // ---- layout ----

    private fun font(size: Float, weight: Int = 400, family: String = "sans-serif", color: Int = Color.WHITE) = TextView(this).apply {
        textSize = size; setTextColor(color); typeface = Typeface.create(Typeface.create(family, Typeface.NORMAL), weight, false); setShadowLayer(dp(2).toFloat(), 0f, dp(1).toFloat(), 0x73000000); includeFontPadding = false; forceHasOverlappingRendering(false) // see-through text would otherwise cut its shadow into a box
    }

    private fun outfit(weight: Int): Typeface = runCatching { Typeface.Builder(assets, "outfit.ttf").setFontVariationSettings("'wght' $weight").build() }.getOrNull() ?: Typeface.DEFAULT
    private fun build() {
        builtRev = Cfg.rev
        val screenH = resources.displayMetrics.heightPixels
        val root = FrameLayout(this)
        aerial?.stop(); aerial = null
        val bg = Cfg.s("bg")
        if (bg.startsWith(Aerials.PREFIX)) { val tv = android.view.TextureView(this); root.addView(tv, MATCH_PARENT, MATCH_PARENT)
            aerial = AerialPlayer(this, tv, bg.removePrefix(Aerials.PREFIX), { back.forEach { v -> v.animate().cancel(); v.animate().alpha(0f).setDuration(1200).withEndAction { v.setImageDrawable(null) }.start() } }, { aerial = null; loadPhotos() }, { still(it) }) }
        back = Array(2) { ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; alpha = 0f; root.addView(this, MATCH_PARENT, MATCH_PARENT) } }
        val dim = Cfg.i("dim") * 255 / 100
        root.addView(View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.argb(dim, 0, 0, 0), Color.argb(dim / 2, 0, 0, 0), Color.argb((dim * 1.7f).toInt().coerceAtMost(235), 0, 0, 0))) }, MATCH_PARENT, MATCH_PARENT)

        // The picture dims as the rows come up over it, so their small text stays easy to read.
        val shade = View(this).apply { setBackgroundColor(0xFF05070D.toInt()); alpha = 0f }; root.addView(shade, MATCH_PARENT, MATCH_PARENT)
        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false; setPadding(0, 0, 0, dp(48)) }
        scroll = object : ScrollView(this) {
            // The rows decide where to scroll; the default behaviour jumps when a tile zooms.
            override fun requestChildRectangleOnScreen(c: View, r: android.graphics.Rect, now: Boolean) = false
            override fun computeScrollDeltaToGetChildRectOnScreen(r: android.graphics.Rect) = 0
        }.apply { isVerticalScrollBarEnabled = false; clipChildren = false; isFocusable = false; addView(column) }
        root.addView(scroll, MATCH_PARENT, MATCH_PARENT)

        val appH = dp(Cfg.i("appH")); val dockH = appH + dockExtra + dp(20)
        // The first screen holds only the name, the clock and the apps, so the picture has room. An arrow under the apps says there is more below.
        val more = rowOrder().isNotEmpty(); val low = if (more) dp(58) else dp(28)
        column.addView(header(), LinearLayout.LayoutParams(MATCH_PARENT, screenH - dockH - low))
        column.addView(dockRow(appH), LinearLayout.LayoutParams(MATCH_PARENT, dockH).apply { bottomMargin = low + dp(8) })
        rowOrder().forEach { column.addView(FrameLayout(this).apply { tag = it; clipChildren = false; visibility = View.GONE }, MATCH_PARENT, WRAP_CONTENT) }
        bounce?.cancel(); bounce = null
        if (more) {
            val down = ImageView(this).apply { setImageResource(R.drawable.m_down); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
            root.addView(down, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(14) })
            scroll.setOnScrollChangeListener { _, _, y, _, _ -> val to = if (y > dp(8)) 0f else 1f; if (down.tag != to) { down.tag = to; down.animate().alpha(to).setDuration(180).start() }
                shade.alpha = .58f * (y / dp(260).toFloat()).coerceIn(0f, 1f) }
            bounce = android.animation.ObjectAnimator.ofFloat(down, "translationY", -dp(6).toFloat(), dp(6).toFloat()).apply { duration = 620; repeatMode = android.animation.ValueAnimator.REVERSE; repeatCount = -1; interpolator = android.view.animation.AccelerateDecelerateInterpolator(); if (visible) start() }
        }
        setContentView(root)
        refreshApps(); updateClock()
        if ("games" in rowOrder()) showRow("games", "Games", Games.media)
        photos = emptyList(); if (aerial == null) loadPhotos() else still(savedFrame())
        dock?.requestFocus()
    }

    private fun header(): View {
        val f = FrameLayout(this).apply { setPadding(dp(PAD), dp(52), dp(PAD), dp(14)) }
        val pos = Cfg.s("titlePos"); val g = if (pos == "center") Gravity.CENTER_HORIZONTAL else Gravity.START
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = g }
        val fam = Cfg.s("titleFont"); val col = Color.parseColor(Cfg.s("titleColor"))
        if (Cfg.s("welcome").isNotEmpty()) box.addView(font(Cfg.i("welcomeSize") * 1f, 600, fam, col).apply { text = Cfg.s("welcome").uppercase(); letterSpacing = .14f; alpha = .92f; setPadding(0, 0, 0, dp(9)) })
        if (Cfg.s("title").isNotEmpty()) box.addView(font(Cfg.i("titleSize").toFloat(), Cfg.i("titleWeight"), fam, col).apply { val name = Cfg.title(); text = Cfg.styledTitle(); setTextColor(0xFFFFD978.toInt()); maxLines = 2; if ('\n' in name) { textSize = Cfg.i("titleSize") * .8f; setLineSpacing(0f, .95f) }; if (pos == "center") gravity = Gravity.CENTER
            // A long family name gets smaller, and ends well before the "Your stay" button.
            val room = resources.displayMetrics.widthPixels * (if (pos == "center") .7f else .52f); while (textSize > dp(26) && name.lines().withIndex().maxOf { (i, l) -> paint.measureText(l) * if (i > 0) Cfg.SECOND else 1f } > room) setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSize - dp(2)) })
        greeting = if (Cfg.on("greeting") || Cfg.s("stay").isNotEmpty()) font(Cfg.i("welcomeSize") * 1.25f, 400, fam, col).also { it.alpha = .92f; it.setPadding(0, dp(10), 0, 0); box.addView(it) } else null
        f.addView(box, FrameLayout.LayoutParams(if (pos == "center") MATCH_PARENT else dp(700), WRAP_CONTENT, if (pos == "low") Gravity.BOTTOM or Gravity.START else Gravity.TOP or Gravity.START).apply { if (pos == "center") topMargin = dp(54) })
        clock = null; date = null; wifi = null; menuIcon = null
        val corner = LinearLayout(this).apply { gravity = Gravity.TOP; clipChildren = false; clipToPadding = false }
        f.clipChildren = false; f.clipToPadding = false
        f.addView(corner, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.END))
        stayPill = null
        if (Stay.ready) stayPill = font(14f, 600).apply { text = "Your stay"; gravity = Gravity.CENTER; setPadding(0, 0, 0, 0); minWidth = dp(86); isFocusable = true; isClickable = true
            fun glass(f: Boolean) = GradientDrawable().apply { cornerRadius = dp(19).toFloat(); setColor(if (f) 0xF2FFFFFF.toInt() else 0x38FFFFFF); setStroke(dp(1), if (f) Color.WHITE else 0x59FFFFFF) }
            background = glass(false); setOnClickListener { startActivity(Intent(this@MainActivity, WelcomeActivity::class.java)) }
            setOnFocusChangeListener { v, f -> v.background = glass(f); setTextColor(if (f) Color.BLACK else Color.WHITE); setShadowLayer(if (f) 0f else 4f, 0f, 0f, 0x66000000); v.animate().scaleX(if (f) 1.08f else 1f).scaleY(if (f) 1.08f else 1f).setDuration(130).start(); if (f) scroll.smoothScrollTo(0, 0) }
        }
        // Wi-Fi and quick menu side by side, "Your stay" under them just as wide, with the same gap all around.
        val keys = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false }; val pair = LinearLayout(this).apply { clipChildren = false }
        if (Cfg.on("icons")) {
            wifi = cornerIcon(R.drawable.q_wifi, "Wi-Fi") { Lock.guard(this) { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) } }.also { pair.addView(it, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }) }
            menuIcon = cornerIcon(R.drawable.q_menu, "Quick menu") { startActivity(Intent(this, QuickActivity::class.java)) }
            pair.addView(menuIcon, LinearLayout.LayoutParams(dp(38), dp(38)))
            showWifi(); keys.addView(pair, WRAP_CONTENT, WRAP_CONTENT)
        }
        stayPill?.let { keys.addView(it, LinearLayout.LayoutParams(dp(86), dp(38)).apply { if (keys.childCount > 0) topMargin = dp(10) }) }
        if (keys.childCount > 0) corner.addView(keys, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(if (Cfg.on("clock")) 20 else 0) })
        if (Cfg.on("clock")) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
            clock = font(Cfg.i("clockSize") * 1.1f, 500).also { it.typeface = outfit(500); it.gravity = Gravity.END; r.addView(it, MATCH_PARENT, WRAP_CONTENT) }
            date = font((Cfg.i("clockSize") * 0.5f).coerceAtLeast(13f), 400).also { it.typeface = outfit(400); it.setPadding(0, dp(5), 0, 0); it.alpha = .9f; it.gravity = Gravity.END; r.addView(it) }
            local = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END; setPadding(0, dp(4), 0, 0); r.addView(this, MATCH_PARENT, WRAP_CONTENT) }
            corner.addView(r, WRAP_CONTENT, WRAP_CONTENT)
        }
        return f
    }

    private var wifi: ImageView? = null
    private var menuIcon: View? = null
    private var stayPill: View? = null
    private var local: LinearLayout? = null
    private fun cornerIcon(icon: Int, name: String, run: () -> Unit) = ImageView(this).apply {
        fun glass(f: Boolean) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (f) 0xF2FFFFFF.toInt() else 0x38FFFFFF); setStroke(dp(1), if (f) Color.WHITE else 0x59FFFFFF) }
        setImageResource(icon); setPadding(dp(9), dp(9), dp(9), dp(9)); isFocusable = true; isClickable = true; contentDescription = name; background = glass(false)
        setOnClickListener { runCatching(run) }
        setOnFocusChangeListener { v, f -> v.background = glass(f); setColorFilter(if (f) Color.BLACK else Color.WHITE); v.animate().scaleX(if (f) 1.15f else 1f).scaleY(if (f) 1.15f else 1f).setDuration(130).start(); if (f) scroll.smoothScrollTo(0, 0) }
    }
    /** The Wi-Fi icon fades when there is no internet connection. */
    private fun showWifi() { val cm = getSystemService(ConnectivityManager::class.java); val ok = cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        wifi?.imageAlpha = if (ok) 255 else 90; wifi?.contentDescription = if (ok) "Wi-Fi, connected" else "Wi-Fi, not connected" }

    private var lastLocal = 0L
    private fun updateClock() {
        local?.apply {
            val lines = listOf(if (Cfg.on("showWx")) Local.weather() else "", if (Cfg.on("showShab")) Local.shabbos() else "").filter { it.isNotEmpty() }.joinToString("\n").split('\n').filter { it.isNotEmpty() }
            val key = lines.joinToString("\n") + Local.icon(); visibility = if (lines.isEmpty()) View.GONE else View.VISIBLE
            if (tag != key) { tag = key; removeAllViews(); val sky = Local.weather()
                lines.forEach { l -> val wx = l == sky; val parsha = l.startsWith("Parsh"); val pic = if (wx) Local.icon() else if (l.startsWith("Candle")) R.drawable.s_candles else if (parsha) 0 else R.drawable.s_stars
                    addView(LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.END; setPadding(0, dp(if (wx) 3 else 5), 0, 0)
                        if (pic != 0) addView(ImageView(context).apply { setImageResource(pic) }, LinearLayout.LayoutParams(dp(if (wx) 30 else 23), dp(if (wx) 30 else 23)).apply { marginEnd = dp(8) })
                        addView(font(if (wx) 22f else if (parsha) 19f else 17f).apply { text = l; typeface = outfit(if (parsha) 600 else 500); if (parsha) { setTextColor(0xFFFFD75E.toInt()); setShadowLayer(dp(4).toFloat(), 0f, dp(1).toFloat(), 0xB3000000.toInt()) } }) }, MATCH_PARENT, WRAP_CONTENT) } }
        }
        if (Cfg.s("city").isNotBlank() && System.currentTimeMillis() - lastLocal > 30 * 60_000) { lastLocal = System.currentTimeMillis(); Net.bg({ Local.refresh() }) { r -> if (r.isFailure) lastLocal -= 28 * 60_000; if (!isDestroyed) updateClock() } }
        val now = Date(); val l = Locale.getDefault()
        val time = SimpleDateFormat(Cfg.s("timeFmt"), l).format(now); val gap = time.indexOf(' ')
        clock?.text = android.text.SpannableString(time).apply { if (gap > 0) setSpan(android.text.style.RelativeSizeSpan(.5f), gap, length, 0) }
        date?.apply { val f = Cfg.s("dateFmt"); visibility = if (f.isEmpty()) View.GONE else View.VISIBLE; if (f.isNotEmpty()) text = SimpleDateFormat(f, l).format(now) }
        val hello = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) { in 0..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }
        greeting?.text = listOf(if (Cfg.on("greeting")) hello else "", Cfg.s("stay")).filter { it.isNotEmpty() }.joinToString(". ")
    }

    private fun grid(h: Int) = HorizontalGridView(this).apply {
        setRowHeight(h); setItemSpacing(dp(Cfg.i("gap"))); clipChildren = false; clipToPadding = false; itemAnimator = null
        setGravity(Gravity.CENTER_VERTICAL)
        windowAlignment = BaseGridView.WINDOW_ALIGN_BOTH_EDGE; windowAlignmentOffsetPercent = 50f; windowAlignmentOffset = 0; itemAlignmentOffsetPercent = 50f
    }
    /** Room inside the dock for the zoomed tile and its name. */
    private val dockExtra get() = dp(if (Cfg.s("labels") == "never") 36 else 58)
    private fun rounded(v: View, r: Int) { v.clipToOutline = true; v.outlineProvider = object : ViewOutlineProvider() { override fun getOutline(x: View, o: Outline) = o.setRoundRect(0, 0, x.width, x.height, dp(r).toFloat()) } }

    private var tileW = 0
    private fun dockRow(appH: Int): View {
        val f = FrameLayout(this)
        val glass = Cfg.i("dock"); val h = appH + dockExtra
        val bar = FrameLayout(this).apply { if (glass > 0) { background = GradientDrawable().apply { setColor(Color.argb(glass * 255 / 100, 255, 255, 255)); cornerRadius = dp(Cfg.i("radius") + 14).toFloat(); setStroke(dp(1), 0x40FFFFFF) }; rounded(this, Cfg.i("radius") + 14) } }
        // Whole apps only: the width is nudged so they fill the row exactly, and scrolling moves by whole apps, so both ends always match.
        // The space at the ends stays a little smaller than the gaps, so the next app never shows as a sliver.
        val gap = dp(Cfg.i("gap") + 12); val side = (gap - dp(3)).coerceIn(dp(9), dp(34)); val inner = resources.displayMetrics.widthPixels - 2 * dp(PAD)
        val n = if (Cfg.i("appH") >= 92) 6 else Math.round((inner + gap) / (appH * 1.7f + gap)).coerceAtLeast(1); tileW = (inner - (n - 1) * gap) / n
        val spare = inner - (n - 1) * gap - n * tileW // Pixels lost to rounding; without them a sliver of the next app would show.
        dock = grid(h).apply { setItemSpacing(gap); setPadding(side, dp(18), side, 0); setGravity(Gravity.TOP)
            windowAlignmentOffsetPercent = BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED; windowAlignmentOffset = side + (n / 2) * (tileW + gap) + tileW / 2 }
        bar.addView(dock, FrameLayout.LayoutParams(MATCH_PARENT, h))
        f.addView(bar, FrameLayout.LayoutParams(MATCH_PARENT, h, Gravity.CENTER).apply { marginStart = dp(PAD) - side; marginEnd = dp(PAD) - side + spare })
        dock!!.addOnChildFocus { scroll.smoothScrollTo(0, 0) }
        // Small arrows beside the row show when there are more apps that way.
        fun arrow(icon: Int, g: Int) = ImageView(this).apply { setImageResource(icon); alpha = 0f; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            f.addView(this, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER_VERTICAL or g).apply { marginStart = (dp(PAD) - side - dp(24)) / 2; marginEnd = marginStart }) }
        val left = arrow(R.drawable.m_prev, Gravity.START); val right = arrow(R.drawable.m_next, Gravity.END); val d = dock!!
        fun more() { for ((v, dir) in listOf(left to -1, right to 1)) { val edge = if (dir < 0) 0 else apps.size - 1; val e = d.findViewHolderForAdapterPosition(edge)?.itemView; val to = if (e == null || e.left < -dp(8) || e.right > d.width + dp(8)) .95f else 0f; if (v.tag != to) { v.tag = to; v.animate().alpha(to).setDuration(180).start() } } }
        d.addOnScrollListener(object : RecyclerView.OnScrollListener() { override fun onScrolled(r: RecyclerView, x: Int, y: Int) = more() })
        d.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> d.post { more() } }
        return f
    }
    private fun View.addOnChildFocus(run: () -> Unit) = viewTreeObserver.addOnGlobalFocusChangeListener { old, new ->
        val vg = this as ViewGroup
        if (new != null && vg.isMine(new) && (old == null || !vg.isMine(old))) run()
    }
    private fun ViewGroup.isMine(v: View): Boolean { var p = v.parent; while (p != null) { if (p === this) return true; p = p.parent }; return false }

    private inner class Tile(ctx: Context, val h: Int, radius: Int) : LinearLayout(ctx) {
        val img = ImageView(ctx); val label = font(12.5f, 500); val sub = font(11f); val frame = FrameLayout(ctx)
        val bar = View(ctx)
        init {
            orientation = VERTICAL; isFocusable = true; isClickable = true; clipChildren = false; clipToPadding = false
            rounded(frame, radius); frame.addView(img, MATCH_PARENT, MATCH_PARENT)
            bar.setBackgroundColor(Color.WHITE); frame.addView(bar, FrameLayout.LayoutParams(0, dp(4), Gravity.BOTTOM or Gravity.START))
            addView(frame, LayoutParams(h, h))
            for (t in listOf(label, sub)) { t.maxLines = 1; t.ellipsize = TextUtils.TruncateAt.END; addView(t, LayoutParams(MATCH_PARENT, WRAP_CONTENT)) }
            sub.alpha = .75f
        }
        fun width(w: Int) { frame.layoutParams = LayoutParams(w, h); label.layoutParams = LayoutParams(w, WRAP_CONTENT); sub.layoutParams = LayoutParams(w, WRAP_CONTENT) }
        fun zoom(f: Boolean) {
            val z = if (f) Cfg.i("focus") / 100f else 1f
            frame.animate().scaleX(z).scaleY(z).setDuration(150).start(); frame.elevation = if (f) dp(14).toFloat() else 0f
            // The name sits above the card's shadow and steps down a little, clear of the bigger card.
            for (t in listOf(label, sub)) { t.translationZ = if (f) dp(16).toFloat() else 0f; t.animate().translationY(if (f) dp(4).toFloat() else 0f).setDuration(150).start() }
            frame.foreground = if (f) GradientDrawable().apply { cornerRadius = dp(Cfg.i("radius")).toFloat(); setStroke(dp(2), 0xE6FFFFFF.toInt()) } else null
        }
    }
    private class VH(val t: View) : RecyclerView.ViewHolder(t)

    // ---- apps ----

    /** Friendlier names and pictures, on this home screen only. */
    private val OWN = mapOf("org.smarttube.stable" to ("YouTube" to R.drawable.ic_youtube), "com.phlox.tvwebbrowser" to ("Web Browser" to R.drawable.ic_browser))

    /** The browser opens on our own start page. Coming back soon after returns to the page that was open, so tabs don't pile up. */
    private val BROWSER = "com.phlox.tvwebbrowser"
    private fun freshBrowser(): Boolean { val now = System.currentTimeMillis(); val last = Cfg.s("browserAt").toLongOrNull() ?: 0; Cfg.quiet("browserAt", now.toString()); return now - last !in 0..1_800_000 }
    private fun refreshApps() {
        val pm = packageManager; val hidden = Cfg.list("hidden").toSet(); val order = Cfg.list("order")
        fun q(c: String): List<ResolveInfo> = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(c), 0)
        val tv = q(Intent.CATEGORY_LEANBACK_LAUNCHER); val names = tv.map { it.activityInfo.packageName }.toSet()
        val found = (tv + q(Intent.CATEGORY_LAUNCHER).filter { it.activityInfo.packageName !in names && (Cfg.on("allApps") || it.activityInfo.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0) })
            .distinctBy { it.activityInfo.packageName }.filter { it.activityInfo.packageName != packageName && it.activityInfo.packageName !in hidden }
        val list = found.mapNotNull { r -> runCatching {
            val a = r.activityInfo; val banner = a.loadBanner(pm) ?: a.applicationInfo.loadBanner(pm); val icon = banner ?: r.loadIcon(pm)
            val own = OWN[a.packageName]; val picture = Cfg.s("pic:${a.packageName}")
            val art = if (own != null && picture.isEmpty()) getDrawable(own.second)!! else icon
            val name = Cfg.s("name:${a.packageName}").ifEmpty { own?.first ?: r.loadLabel(pm).toString() }
            App(a.packageName, name, art, banner != null || own != null, tint(art), picture) {
                if (a.packageName == BROWSER && freshBrowser()) startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("data:text/html;base64," + android.util.Base64.encodeToString(assets.open("start.html").readBytes(), android.util.Base64.NO_WRAP))).setComponent(ComponentName(a.packageName, a.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) else startActivity(Intent(Intent.ACTION_MAIN).addCategory(if (a.packageName in names) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER).setComponent(ComponentName(a.packageName, a.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
            } }.getOrNull() }.sortedWith(compareBy({ order.indexOf(it.pkg).let { i -> if (i < 0) 999 else i } }, { it.label.lowercase() })).toMutableList()
        if ("settings" !in hidden && list.none { it.pkg == "com.android.tv.settings" }) list += App("settings", "Settings", getDrawable(R.drawable.ic_gear)!!, false, 0xFF5B616E.toInt()) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        list += App("customize", "Customize", getDrawable(R.drawable.ic_brush)!!, false, 0xFF3F51B5.toInt()) { openSettings() }
        if (list.map { it.pkg + it.label + it.picture } == apps.map { it.pkg + it.label + it.picture } && dock?.adapter != null) return
        val at = dock?.selectedPosition ?: 0; val had = dock?.hasFocus() ?: true
        apps = list
        dock?.adapter = object : RecyclerView.Adapter<VH>() {
            override fun getItemCount() = apps.size
            override fun onCreateViewHolder(p: ViewGroup, t: Int) = VH(Tile(this@MainActivity, dp(Cfg.i("appH")), Cfg.i("radius")).apply {
                width(tileW); label.gravity = Gravity.CENTER; label.setPadding(0, dp(10), 0, 0); sub.visibility = View.GONE; bar.visibility = View.GONE })
            override fun onBindViewHolder(v: VH, i: Int) {
                val a = apps[i]; val t = v.t as Tile; val mode = Cfg.s("labels")
                t.img.dispose() // a card is reused: a picture still on its way must not land on its next app
                if (a.picture.startsWith("http")) t.img.load(a.picture) { error(a.art); crossfade(200) } else t.img.setImageDrawable(a.art); t.img.scaleType = if (a.isBanner || a.picture.startsWith("http")) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
                val p = if (a.isBanner || a.picture.startsWith("http")) 0 else t.h / 5; t.img.setPadding(p, p, p, p); t.frame.setBackgroundColor(a.tint)
                t.label.text = a.label; t.label.visibility = if (mode == "never") View.GONE else View.VISIBLE; t.label.alpha = if (mode == "always") 1f else 0f
                t.zoom(false); t.contentDescription = a.label
                t.setOnFocusChangeListener { _, f -> t.zoom(f); if (mode == "focus") t.label.animate().alpha(if (f) 1f else 0f).setDuration(120).start() }
                t.setOnClickListener { val go = { runCatching(a.open).onFailure { toast("Could not open ${a.label}") }; Unit }; if (a.pkg in private_) Lock.guard(this@MainActivity) { go() } else go() }
                t.setOnLongClickListener { if (a.pkg == "customize") openSettings() else Lock.guard(this@MainActivity) { appMenu(a) }; true }
            }
        }
        dock?.scrollToPosition(at.coerceIn(0, apps.size - 1)); if (had || !touched) { dock?.requestFocus(); dock?.post { if (!touched) dock?.requestFocus() } }
    }
    private fun tint(d: Drawable): Int = runCatching {
        val b = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, 8, 8); d.draw(Canvas(b)); var r = 0; var g = 0; var bl = 0; var n = 0
        for (x in 0..7) for (y in 0..7) { val c = b.getPixel(x, y); if (Color.alpha(c) > 200) { r += Color.red(c); g += Color.green(c); bl += Color.blue(c); n++ } }
        if (n == 0) 0xFF2A2D36.toInt() else Color.rgb((r / n * .45f).toInt() + 14, (g / n * .45f).toInt() + 14, (bl / n * .45f).toInt() + 16)
    }.getOrDefault(0xFF2A2D36.toInt())

    private fun appMenu(a: App) {
        if (a.pkg == "customize") { openSettings(); return }
        fun move(to: (Int, Int) -> Int) { val o = apps.map { it.pkg }.filter { it != "customize" }.toMutableList(); val i = o.indexOf(a.pkg); o.removeAt(i); val n = to(i, o.size).coerceIn(0, o.size); o.add(n, a.pkg); Cfg.quiet("order", o.joinToString("\n")); refreshApps(); dock?.scrollToPosition(n); dock?.requestFocus() }
        val items = mutableListOf<Triple<String, Int, () -> Unit>>(Triple("Move", R.drawable.m_move) { pickUp(a) }, Triple("Move to front", R.drawable.m_first) { move { _, _ -> 0 } })
        val hide = Triple("Hide", R.drawable.m_hide) { Cfg.quiet("hidden", (Cfg.list("hidden") + a.pkg).joinToString("\n")); refreshApps() }
        if (a.pkg != "settings") {
            items += Triple("Rename", R.drawable.m_edit) { ask("Name", a.label) { Cfg.quiet("name:${a.pkg}", it.ifEmpty { null }); refreshApps() } }
            items += Triple("Change picture", R.drawable.m_pic) { ask("Picture link (leave empty for the original)", a.picture.takeIf { it.startsWith("http") } ?: "") { Cfg.quiet("pic:${a.pkg}", it.takeIf { u -> u.startsWith("http") }); refreshApps() } }
            items += hide
            items += Triple("App info", R.drawable.m_info) { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}"))) }
            items += Triple("Uninstall", R.drawable.m_trash) { startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${a.pkg}"))) }
        } else items += hide
        aerial?.frame(192, 108)?.let { Glass.capture(android.graphics.drawable.BitmapDrawable(resources, it)) }
        val d = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen)
        val root = FrameLayout(this).apply { setBackgroundColor(0x59000000); setOnClickListener { d.dismiss() } }
        val panel = GlassPanel(this, dp(28).toFloat()).apply { clipChildren = false }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(14)); clipChildren = false; clipToPadding = false }
        panel.addView(col, MATCH_PARENT, WRAP_CONTENT)
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, dp(16)) }
        head.addView(ImageView(this).apply { rounded(this, 10); setBackgroundColor(a.tint); val full = a.isBanner || a.picture.startsWith("http")
            scaleType = if (full) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER; if (!full) setPadding(dp(9), dp(9), dp(9), dp(9))
            val art = a.art.constantState?.newDrawable(resources) ?: a.art; if (a.picture.startsWith("http")) load(a.picture) { error(art) } else setImageDrawable(art) }, LinearLayout.LayoutParams(dp(88), dp(52)).apply { marginEnd = dp(14) })
        head.addView(font(21f, 600).apply { text = a.label; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        col.addView(head)
        fun pill(f: Boolean) = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(if (f) 0xF2FFFFFF.toInt() else 0x24FFFFFF) }
        items.forEach { (name, icon, run) ->
            val im = ImageView(this).apply { setImageResource(icon) }; val t = font(15f, 500).apply { text = name }
            col.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), 0, dp(16), 0); isFocusable = true; isClickable = true; background = pill(false); contentDescription = name
                addView(im, LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(14) }); addView(t)
                setOnClickListener { d.dismiss(); run() }
                setOnFocusChangeListener { v, f -> val c = if (f) (if (name == "Uninstall") 0xFFD32F2F.toInt() else Color.BLACK) else Color.WHITE
                    v.background = pill(f); im.setColorFilter(c); t.setTextColor(c); t.setShadowLayer(if (f) 0f else 4f, 0f, 0f, 0x66000000); v.animate().scaleX(if (f) 1.04f else 1f).scaleY(if (f) 1.04f else 1f).setDuration(120).start() }
            }, LinearLayout.LayoutParams(MATCH_PARENT, dp(42)).apply { bottomMargin = dp(7) })
        }
        root.addView(panel, FrameLayout.LayoutParams(dp(320), WRAP_CONTENT, Gravity.CENTER))
        d.setContentView(root); d.show(); menu = d
        panel.alpha = 0f; panel.scaleX = .92f; panel.scaleY = .92f; panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start()
        col.getChildAt(1).requestFocus()
    }
    private var menu: android.app.Dialog? = null

    // ---- pick an app up and slide it, like on Apple TV ----

    private var moving: String? = null; private var armed = false; private var wiggle: android.animation.ObjectAnimator? = null
    private fun pickUp(a: App) {
        val i = apps.indexOfFirst { it.pkg == a.pkg }; val t = dock?.findViewHolderForAdapterPosition(i)?.itemView as? Tile ?: return
        moving = a.pkg; armed = false; t.requestFocus()
        dock?.itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator().apply { moveDuration = 180 }
        t.frame.animate().scaleX(1.2f).scaleY(1.2f).setDuration(160).start(); t.frame.elevation = dp(24).toFloat()
        t.label.text = "\u25C0  Move  \u25B6"; t.label.alpha = 1f
        wiggle = android.animation.ObjectAnimator.ofFloat(t.frame, "rotation", -1.6f, 1.6f).apply { duration = 130; repeatMode = android.animation.ValueAnimator.REVERSE; repeatCount = -1; start() }
        toast("Slide it with left and right, then press OK")
    }
    private fun slide(by: Int) {
        val i = apps.indexOfFirst { it.pkg == moving }; val n = i + by
        if (i < 0 || n < 0 || n >= apps.size || apps[n].pkg == "customize") return
        apps = apps.toMutableList().apply { add(n, removeAt(i)) }; dock?.adapter?.notifyItemMoved(i, n)
    }
    private fun drop() {
        val pkg = moving ?: return; moving = null; wiggle?.cancel(); wiggle = null
        Cfg.quiet("order", apps.map { it.pkg }.filter { it != "customize" }.joinToString("\n"))
        val i = apps.indexOfFirst { it.pkg == pkg }
        (dock?.findViewHolderForAdapterPosition(i)?.itemView as? Tile)?.apply { frame.animate().rotation(0f).setDuration(120).start(); zoom(isFocused); label.text = apps[i].label; if (Cfg.s("labels") == "focus" && !isFocused) label.alpha = 0f }
        dock?.itemAnimator = null
    }

    private fun ask(title: String, now: String, save: (String) -> Unit) {
        val e = android.widget.EditText(this).apply { setText(now); setSelection(text.length); isSingleLine = true }
        AlertDialog.Builder(this).setTitle(title).setView(e).setPositiveButton("Save") { _, _ -> save(e.text.toString().trim()) }.setNegativeButton("Cancel", null).show()
    }

    // ---- games row ----

    private fun rowOrder(): List<String> = if (Cfg.on("rowGames")) listOf("games") else emptyList()
    private fun row(k: String) = column.findViewWithTag<FrameLayout>(k)

    /** A titled row of cards under the apps. To add a row of your own: put its key in rowOrder, call showRow with its items, and open them in play. */
    private fun showRow(k: String, title: String, items: List<Media>) {
        val slot = row(k) ?: return; if (items.isEmpty()) { slot.visibility = View.GONE; return }
        val focused = slot.hasFocus(); val h = dp(Cfg.i("cardH")); slot.removeAllViews(); slot.visibility = View.VISIBLE
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false }
        box.addView(font(19f, 600).apply { text = title; setPadding(dp(PAD), dp(6), 0, 0) }, MATCH_PARENT, WRAP_CONTENT)
        val g = grid(h + dp(62)).apply { setPadding(dp(PAD), 0, dp(PAD), 0) }
        box.addView(g, LinearLayout.LayoutParams(MATCH_PARENT, h + dp(74))); slot.addView(box, MATCH_PARENT, WRAP_CONTENT)
        g.adapter = object : RecyclerView.Adapter<VH>() {
            override fun getItemCount() = items.size
            override fun onCreateViewHolder(p: ViewGroup, t: Int) = VH(Tile(this@MainActivity, h, Cfg.i("radius")).apply { label.setPadding(0, dp(12), 0, dp(2)); bar.visibility = View.GONE })
            override fun onBindViewHolder(v: VH, i: Int) {
                val m = items[i]; val t = v.t as Tile; val w = (h * m.ratio).toInt(); t.width(w)
                t.frame.setBackgroundColor(0xFF23262F.toInt()); t.img.scaleType = ImageView.ScaleType.CENTER_CROP
                t.img.setImageDrawable(Games.art(this@MainActivity, m.id.removePrefix("game:"), w, h))
                t.label.text = m.title; t.sub.text = m.sub; t.zoom(false); t.contentDescription = m.title
                t.setOnFocusChangeListener { _, f -> t.zoom(f) }
                t.setOnClickListener { play(m) }
            }
        }
        g.addOnChildFocus { scroll.smoothScrollTo(0, if (slot.bottom <= scroll.height) 0 else (slot.top - (scroll.height - slot.height) / 2).coerceAtLeast(0)) }
        if (focused) g.requestFocus()
    }
    private fun play(m: Media) = startActivity(Intent(this, GameActivity::class.java).putExtra("game", m.id.removePrefix("game:")))

    // ---- background ----

    private val photoTask = Runnable { nextPhoto() }
    private fun schedulePhoto() { Net.ui.removeCallbacks(photoTask); val m = Cfg.i("bgMins"); if (m > 0 && visible) Net.ui.postDelayed(photoTask, m * 60_000L) }
    private fun loadPhotos() {
        val src = Cfg.s("bg").let { if (it.startsWith(Aerials.PREFIX)) Cfg.COMMONS + "Featured pictures of mountains|Featured pictures of lakes|Featured pictures of waterfalls" else it }
        if (src.startsWith("color:")) { val c = src.removePrefix("color:").split(',').map { Color.parseColor(it) }.toIntArray(); swap(GradientDrawable(GradientDrawable.Orientation.TL_BR, c)); return }
        val saved = if (Cfg.s("photosFor") == src) Cfg.list("photos") else emptyList()
        if (saved.isNotEmpty()) {
            // Start with the last picture: it is already stored on the box, so it shows at once, even before Wi-Fi is up.
            val last = Cfg.s("lastPhoto"); photos = saved.shuffled().let { if (last in it) it - last + last else it }; photoAt = photos.size - 2; nextPhoto()
        }
        Net.bg({ Photos.load(src) }) { r -> r.onSuccess { if (it.isNotEmpty() && aerial == null) { Cfg.quiet("photosFor", src); Cfg.quiet("photos", it.joinToString("\n")); if (saved.isEmpty()) { photos = it.shuffled(); nextPhoto() } } }
            .onFailure { android.util.Log.w("SuiteLauncher", "photos", it); if (photos.isEmpty()) failedLoad() } }
    }
    private fun nextPhoto() { schedulePhoto(); if (photos.isEmpty()) return; photoAt = (photoAt + 1) % photos.size; loadBack(photos[photoAt]) }
    private var pending: coil.request.Disposable? = null
    private fun loadBack(url: String) {
        pending?.dispose()
        pending = imageLoader.enqueue(ImageRequest.Builder(this).data(url).size(1920, 1080).setHeader("User-Agent", "TvLauncher/1.0").memoryCachePolicy(coil.request.CachePolicy.DISABLED)
            .target(onSuccess = { swap(it); if (url in photos) Cfg.quiet("lastPhoto", url) }).listener(onError = { _, e -> android.util.Log.w("SuiteLauncher", "picture", e.throwable); if (back[front].drawable == null) Net.ui.postDelayed({ if (visible && back[front].drawable == null) nextPhoto() }, 6000) }).build())
    }
    private fun swap(d: Drawable) {
        Glass.capture(d); val old = back[front]; front = 1 - front; val new = back[front]
        new.animate().cancel(); new.setImageDrawable(d); new.scaleX = 1f; new.scaleY = 1f; new.bringBehind()
        new.alpha = 0f; new.animate().alpha(1f).setDuration(1200).withEndAction {
            old.alpha = 0f; old.setImageDrawable(null)
            if (Cfg.on("zoom") && visible) new.animate().scaleX(1.08f).scaleY(1.08f).setInterpolator(android.view.animation.LinearInterpolator()).setDuration(60_000).start()
        }.start()
    }
    /** Keeps the incoming picture above the outgoing one but below the text. */
    private fun View.bringBehind() { val p = parent as ViewGroup; val i = maxOf(p.indexOfChild(back[0]), p.indexOfChild(back[1])); p.removeView(this); p.addView(this, i) }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
