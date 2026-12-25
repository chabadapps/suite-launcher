package com.labkowski.launcher

import android.content.Context
import android.content.SharedPreferences

/** A setting picked from a list. Values are stored as strings; the first field of each pair is shown to the user. */
class Opt(val section: String, val key: String, val title: String, val def: String, val choices: List<Pair<String, String>>)

object Cfg {
    lateinit var p: SharedPreferences
    fun init(c: Context) { p = c.applicationContext.getSharedPreferences("cfg", Context.MODE_PRIVATE) }
    private val onOff = listOf("On" to "1", "Off" to "0")
    private fun nums(unit: String, vararg v: Int) = v.map { "$it$unit" to "$it" }
    private val colors = listOf("White" to "#FFFFFF", "Warm white" to "#FFF1DC", "Gold" to "#E8C77B", "Silver" to "#C9D1DB", "Sky blue" to "#9AD0FF", "Mint" to "#A8F0CF", "Rose" to "#FFB3C1", "Black" to "#111111")

    const val COMMONS = "commons:"
    val opts = listOf(
        Opt("Name and welcome", "screen", "Screen size", "75", listOf("Small, fits the most" to "75", "Medium" to "87", "Large" to "100")),
        Opt("Name and welcome", "titleSize", "Name size", "86", nums("", 32, 40, 50, 60, 72, 86, 100)),
        Opt("Name and welcome", "titleWeight", "Name thickness", "700", listOf("Light" to "300", "Regular" to "400", "Medium" to "500", "Bold" to "700", "Extra bold" to "900")),
        Opt("Name and welcome", "titleFont", "Font", "sans-serif", listOf("Modern" to "sans-serif", "Classic serif" to "serif", "Condensed" to "sans-serif-condensed", "Typewriter" to "monospace", "Handwritten" to "cursive")),
        Opt("Name and welcome", "titleColor", "Name colour", "#FFFFFF", colors),
        Opt("Name and welcome", "titlePos", "Name position", "left", listOf("Top left" to "left", "Top centre" to "center", "Lower left, hotel style" to "low")),
        Opt("Name and welcome", "greeting", "Good morning / afternoon / evening", "1", onOff),
        Opt("Name and welcome", "welcomeSize", "Welcome size", "20", nums("", 14, 17, 20, 24, 30)),

        Opt("Clock and date", "clock", "Show clock", "1", onOff),
        Opt("Clock and date", "icons", "Wi-Fi and menu icons", "1", onOff),
        Opt("Clock and date", "timeFmt", "Time", "h:mm a", listOf("3:35 PM" to "h:mm a", "3:35" to "h:mm", "15:35" to "HH:mm")),
        Opt("Clock and date", "clockSize", "Clock size", "40", nums("", 20, 26, 32, 40, 52, 64)),
        Opt("Clock and date", "dateFmt", "Date", "EEEE, MMMM d", listOf("Thursday, December 24" to "EEEE, MMMM d", "Thu, Dec 24" to "EEE, MMM d", "12/24/2026" to "M/d/yyyy", "Hidden" to "")),

        Opt("Background", "bg", "Background", "apple:vibrant", listOf()),
        Opt("Background", "bgMins", "Change photo every", "10", listOf("1 minute" to "1", "5 minutes" to "5", "10 minutes" to "10", "30 minutes" to "30", "1 hour" to "60", "Only when I come home" to "0")),
        Opt("Background", "saver", "Screensaver", "apple:vibrant", listOf("Apple TV videos: bright and colourful" to "apple:vibrant", "Apple TV videos: all" to "apple:all", "Nature photos" to "photos")),
        Opt("Background", "saverCard", "Guest card on the screensaver", "1", onOff),
        Opt("Background", "dim", "Darken", "25", listOf("None" to "0", "A little" to "15", "Medium" to "25", "More" to "40", "A lot" to "60")),
        Opt("Background", "zoom", "Slow movement", "1", onOff),

        Opt("Apps", "appH", "App size", "97", listOf("Small" to "60", "Medium" to "76", "Large" to "97", "Extra large" to "112")),
        Opt("Apps", "radius", "Corner roundness", "14", listOf("Square" to "0", "Slight" to "8", "Apple TV" to "14", "Round" to "24", "Extra round" to "38")),
        Opt("Apps", "gap", "Space between", "18", nums("", 8, 12, 18, 24, 32)),
        Opt("Apps", "focus", "Zoom on selected", "112", listOf("None" to "100", "Slight" to "106", "Apple TV" to "112", "Big" to "120")),
        Opt("Apps", "labels", "App names", "always", listOf("Only the selected one" to "focus", "Always" to "always", "Never" to "never")),
        Opt("Apps", "dock", "Glass dock behind apps", "22", listOf("Off" to "0", "Faint" to "12", "Apple TV" to "22", "Strong" to "40")),

        Opt("Weather and Shabbos", "showWx", "Show weather", "1", onOff),
        Opt("Weather and Shabbos", "showShab", "Show Shabbos times", "1", onOff),
        Opt("Weather and Shabbos", "unit", "Temperature", "fahrenheit", listOf("Fahrenheit" to "fahrenheit", "Celsius" to "celsius")),
        Opt("Weather and Shabbos", "candle", "Candle lighting", "18", listOf("18 minutes before sunset" to "18", "20 minutes" to "20", "30 minutes" to "30", "40 minutes" to "40")),

        Opt("Apps", "rowGames", "Games row", "1", onOff),
        Opt("Apps", "cardH", "Game picture size", "130", listOf("Small" to "105", "Medium" to "130", "Large" to "165", "Extra large" to "200")),
    )
    private val defs = opts.associate { it.key to it.def } + mapOf("title" to "Our Guests", "welcome" to "Welcome to our guest suite", "stay" to "We hope you enjoy your stay.", "saverText" to "", "order" to "org.smarttube.stable\nsettings\ncom.android.tv.settings\ncom.phlox.tvwebbrowser\norg.videolan.vlc")
    /** The guest name; a ; starts a second line. */
    fun title() = s("title").split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
    /** The same name for showing: a second line is a little smaller and a paler gold. */
    fun styledTitle(oneLine: Boolean = false): CharSequence { val t = title(); val i = t.indexOf('\n'); if (i < 0) return t
                return android.text.SpannableString(if (oneLine) t.replace('\n', ' ') else t).apply { setSpan(android.text.style.RelativeSizeSpan(SECOND), i + 1, t.length, 0); setSpan(android.text.style.ForegroundColorSpan(0xFFF6E8C8.toInt()), i + 1, t.length, 0) } }
    const val SECOND = .74f
    fun s(k: String): String = p.getString(k, null) ?: defs[k] ?: ""
    fun i(k: String) = s(k).toIntOrNull() ?: defs[k]?.toIntOrNull() ?: 0
    fun on(k: String) = s(k) == "1"
    fun set(k: String, v: String?) { p.edit().apply { if (v == null) remove(k) else putString(k, v) }.putInt("rev", p.getInt("rev", 0) + 1).apply() }
    /** Saves without telling the home screen to rebuild itself. */
    fun quiet(k: String, v: String?) { p.edit().apply { if (v == null) remove(k) else putString(k, v) }.apply() }
    val rev get() = p.getInt("rev", 0)
    fun list(k: String) = s(k).split('\n').filter { it.isNotBlank() }
    fun setList(k: String, l: List<String>) = set(k, l.joinToString("\n"))
}
