package com.labkowski.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*

class SettingsActivity : Activity() {
    private lateinit var list: LinearLayout
    private lateinit var scroller: ScrollView
    private var section: String? = null
    private var dialog: AlertDialog? = null
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val pictures = listOf("Apple TV videos: bright and colourful" to "apple:vibrant", "Apple TV videos: all" to "apple:all", "Apple TV: landscapes" to "apple:A33A55D9-EDEA-4596-A850-6C10B54FBBB5", "Apple TV: cities" to "apple:5EF41171-4862-4F93-800C-AD86CE5E6891", "Apple TV: underwater" to "apple:8BE8B524-6EAE-43F5-A3E8-01DCFA1BCD4B", "Apple TV: space" to "apple:55B7C95D-CEAF-4FD8-ADEF-F5BC657D8F6D",
        "Nature photos" to Cfg.COMMONS + "Featured pictures of mountains|Featured pictures of lakes|Featured pictures of waterfalls", "Landscapes" to Cfg.COMMONS + "Featured pictures of landscapes", "City skylines" to Cfg.COMMONS + "Featured pictures of cityscapes", "Mountains" to Cfg.COMMONS + "Featured pictures of mountains",
        "Israel" to Cfg.COMMONS + "Featured pictures of Israel", "Jerusalem" to Cfg.COMMONS + "Quality images of Jerusalem", "Waterfalls" to Cfg.COMMONS + "Featured pictures of waterfalls", "Lakes" to Cfg.COMMONS + "Featured pictures of lakes",
        "Bing picture of the day" to "bing", "My own picture links" to "custom", "Midnight blue" to "color:#1B2A52,#070A14", "Charcoal" to "color:#3A3D46,#0E0F12", "Sunset" to "color:#7A3B69,#F08A5D", "Forest" to "color:#1F4D3A,#07130E")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Cfg.init(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(140), dp(44), dp(140), dp(44)); clipChildren = false; clipToPadding = false }
        scroller = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipChildren = false; addView(list) }
        setContentView(scroller); render(0)
    }
    override fun onDestroy() { dialog?.dismiss(); super.onDestroy() }
    @Deprecated("Steps out of a section first") override fun onBackPressed() { if (section != null) { val s = section; section = null; render(sections().indexOf(s).coerceAtLeast(0)) } else finish() }
    private fun sections() = listOf("New guest", "Guest welcome screen", "Your stay card", "PIN") + Cfg.opts.map { it.section }.distinct() + "System"

    private fun render(focus: Int) {
        list.removeAllViews(); val s = section
        list.addView(TextView(this).apply { text = s ?: "Customize"; textSize = 34f; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); setPadding(0, 0, 0, dp(18)) })
        if (s == null) sections().forEach { n -> row(n, when (n) { "Name and welcome" -> Cfg.title().replace("\n", ", "); "Guest welcome screen" -> if (Welcome.due(this)) "Ready for the guest" else if (Welcome.armed) "Shows at the next start" else "Off"; "PIN" -> if (Lock.on) "On" else "Off"; "Weather and Shabbos" -> Local.place.ifEmpty { "No city yet" }; else -> "" }) { when (n) { "New guest" -> newGuest(); "PIN" -> pin(); else -> { section = n; render(0) } } } }
        else {
            when (s) {
                "Name and welcome" -> { text("Name (put ; between lines)", "title"); text("Welcome message", "welcome"); text("Message under the name", "stay") }
                "Guest welcome screen" -> { row("Show it at the next start", if (Welcome.armed) "On" else "Off") { Welcome.arm(this, !Welcome.armed); again() }; row("Start the screensaver now", "The first button pressed opens the welcome screen") { Welcome.armNow(this); startActivity(Intent(this, SaverActivity::class.java)); finish() }; row("See it now", "") { startActivity(Intent(this, WelcomeActivity::class.java)) } }
                "Your stay card" -> { text("Wi-Fi name", "wifiName"); text("Wi-Fi password", "wifiPass", true); text("Guest status", "status"); text("Checkout", "checkout"); text("Phone number", "phone"); text("House info (put ; between lines)", "house"); if (Stay.ready) row("See the card", "") { startActivity(Intent(this, WelcomeActivity::class.java)) } }
                "Weather and Shabbos" -> { text("City or ZIP code", "city"); if (Local.place.isNotEmpty()) row("Using", Local.place) {} }
                "Apps" -> { row("Show or hide apps", "${Cfg.list("hidden").size} hidden") { pickApps() }; toggle("Include built-in phone apps", "allApps") }
                "Background" -> { text("My own picture links, separated by spaces", "customBg"); text("Line under the screensaver clock", "saverText") }
                "System" -> {
                    row("Android settings", "Wi-Fi, sound, display") { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    row("Choose the Home app", "Make this launcher the default") { runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }.onFailure { Toast.makeText(this, "Not available on this box", Toast.LENGTH_LONG).show() } }
                    row("Reset the look", "Keeps your stay card, city and PIN") { ask("Reset every setting to the original look?") { Cfg.opts.forEach { Cfg.quiet(it.key, null) }; listOf("order", "hidden", "title", "stay").forEach { Cfg.quiet(it, null) }; Cfg.set("welcome", null); again() } }
                }
            }
            Cfg.opts.filter { it.section == s }.forEach { o ->
                val ch = if (o.key == "bg") pictures else o.choices; val cur = ch.indexOfFirst { it.second == Cfg.s(o.key) }
                row(o.title, ch.getOrNull(cur)?.first ?: "") {
                    if (ch.size == 2) { Cfg.set(o.key, ch[1 - cur.coerceIn(0, 1)].second); again() }
                    else show(AlertDialog.Builder(this).setTitle(o.title).setSingleChoiceItems(ch.map { it.first }.toTypedArray(), cur) { d, i -> Cfg.set(o.key, ch[i].second); d.dismiss(); again() })
                }
            }
        }
        list.getChildAt((focus + 1).coerceAtMost(list.childCount - 1))?.requestFocus(); if (focus == 0) scroller.scrollTo(0, 0)
    }
    private fun again() { val i = (0 until list.childCount).firstOrNull { list.getChildAt(it).hasFocus() } ?: 1; render(i - 1) }

    private fun row(title: String, value: String, click: () -> Unit) {
        fun bg(f: Boolean) = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(if (f) Color.WHITE else 0x1FFFFFFF) }
        val t = TextView(this).apply { text = title; textSize = 18f; setTextColor(Color.WHITE) }
        val v = TextView(this).apply { text = value; textSize = 16f; setTextColor(0xB3FFFFFF.toInt()); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; gravity = android.view.Gravity.END }
        list.addView(LinearLayout(this).apply {
            gravity = android.view.Gravity.CENTER_VERTICAL; setPadding(dp(22), dp(14), dp(22), dp(14)); isFocusable = true; isClickable = true; background = bg(false)
            addView(t, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)); addView(v, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(24) }); setOnClickListener { click() }
            setOnFocusChangeListener { x, f -> x.background = bg(f); t.setTextColor(if (f) Color.BLACK else Color.WHITE); v.setTextColor(if (f) 0x99000000.toInt() else 0xB3FFFFFF.toInt()); x.animate().scaleX(if (f) 1.03f else 1f).scaleY(if (f) 1.03f else 1f).setDuration(130).start() }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(9) })
    }
    private fun show(b: AlertDialog.Builder) { dialog?.dismiss(); dialog = b.show() }
    private fun ask(q: String, yes: () -> Unit) = show(AlertDialog.Builder(this).setMessage(q).setPositiveButton("Yes") { _, _ -> yes() }.setNegativeButton("Cancel", null))
    private fun toggle(title: String, key: String) = row(title, if (Cfg.on(key)) "On" else "Off") { Cfg.set(key, if (Cfg.on(key)) "0" else "1"); again() }
    private fun text(title: String, key: String, hide: Boolean = false) = row(title, if (hide) "\u2022".repeat(Cfg.s(key).length.coerceAtMost(8)) else Cfg.s(key).replace('\n', ' ')) {
        val e = EditText(this).apply { setText(Cfg.s(key).replace('\n', ' ')); setSelection(text.length); isSingleLine = true }
        show(AlertDialog.Builder(this).setTitle(title).setView(e).setPositiveButton("Save") { _, _ ->
            val v = e.text.toString().trim()
            if (key == "customBg") Cfg.setList(key, v.split(Regex("\\s+"))) 
            else Cfg.set(key, v)
            if (key == "city" && v.isNotEmpty()) Net.bg({ Local.refresh() }) { r -> if (!isFinishing) { Toast.makeText(this, r.exceptionOrNull()?.let { "Could not find that city" } ?: "Using ${Local.place}", Toast.LENGTH_LONG).show(); Cfg.set("city", v); again() } }
            again() }.setNegativeButton("Cancel", null))
    }
    private fun pin() { if (!Lock.on) Lock.choose(this) { Toast.makeText(this, "PIN is on", Toast.LENGTH_LONG).show(); again() }
        else show(AlertDialog.Builder(this).setTitle("PIN").setItems(arrayOf("Change PIN", "Turn PIN off")) { _, i -> if (i == 0) Lock.choose(this) { Toast.makeText(this, "PIN changed", Toast.LENGTH_LONG).show() } else { Lock.save(null); again() } }) }

    /** Changes the family name, then offers to erase the last guest's sign-ins. Nothing is erased without a second yes. */
    private fun newGuest() {
        val e = EditText(this).apply { hint = "Family name"; isSingleLine = true; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS }
        show(AlertDialog.Builder(this).setTitle("Who is staying?").setView(e).setPositiveButton("Next") { _, _ -> e.text.toString().trim().let { if (it.isNotEmpty()) Cfg.set("title", it) }; getSharedPreferences("games", 0).edit().clear().apply(); again(); eraseList() }.setNegativeButton("Cancel", null))
    }
    private fun eraseList() {
        val keep = setOf(packageName, "com.labkowski.remote", "com.android.tv.settings", "com.android.vending", "io.github.sds100.keymapper")
        val names = mapOf("org.smarttube.stable" to "YouTube (and its channels)", "com.phlox.tvwebbrowser" to "Web Browser (and its links)")
        // These hold your own setup and no guest sign-ins, so they are only erased when picked.
        val mine = setOf("org.smarttube.stable", "com.phlox.tvwebbrowser", "org.chabad.siddur.annotated.mod", "org.videolan.vlc")
        val a = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0).distinctBy { it.activityInfo.packageName }.filter { it.activityInfo.packageName !in keep }
            .map { it.activityInfo.packageName to (names[it.activityInfo.packageName] ?: it.loadLabel(packageManager).toString()) }
        val on = a.map { it.first }.filter { it !in mine }.toMutableSet()
        show(AlertDialog.Builder(this).setTitle("Erase the last guest from").setMultiChoiceItems(a.map { it.second }.toTypedArray(), a.map { it.first in on }.toBooleanArray()) { _, i, c -> if (c) on += a[i].first else on -= a[i].first }
            .setPositiveButton("Next") { _, _ -> if (on.isNotEmpty()) ask("Erase sign-ins, history and settings in " + a.filter { it.first in on }.joinToString { it.second } + "? This cannot be undone.\n\nThe TV will do it by itself. Please don't press anything until the home screen is back.") {
                sendBroadcast(Intent("com.labkowski.remote.RUN").setPackage("com.labkowski.remote").putExtra("action", "clear").putExtra("arg", on.joinToString("\n"))) } }.setNegativeButton("Skip", null))
    }
    private fun pickApps() {
        val pm = packageManager; val cats = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER); val sys = android.content.pm.ApplicationInfo.FLAG_SYSTEM; val tv = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(cats[0]), 0).map { it.activityInfo.packageName }
        val a = cats.flatMap { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }.filter { Cfg.on("allApps") || it.activityInfo.packageName in tv || it.activityInfo.applicationInfo.flags and sys == 0 }.map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.distinctBy { it.first }.filter { it.first != packageName }.sortedBy { it.second.lowercase() }
        val hidden = Cfg.list("hidden").toMutableSet()
        show(AlertDialog.Builder(this).setTitle("Apps on the home screen").setMultiChoiceItems(a.map { it.second }.toTypedArray(), a.map { it.first !in hidden }.toBooleanArray()) { _, i, on -> if (on) hidden -= a[i].first else hidden += a[i].first }
            .setPositiveButton("Save") { _, _ -> Cfg.setList("hidden", hidden.toList()); again() })
    }
}
