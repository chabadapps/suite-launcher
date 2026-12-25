package com.labkowski.remote

import android.content.Context
import android.view.KeyEvent
import org.json.JSONObject

/** One remapped button. Press types are independent, so a long press can do something else. */
data class Mapping(val key: String, val press: String, val action: String, val arg: String, val label: String)

object Store {
    const val SHORT = "short"; const val LONG = "long"; const val DOUBLE = "double"
    @Volatile private var cache: Map<String, Mapping>? = null
    private fun prefs(c: Context) = c.getSharedPreferences("maps", Context.MODE_PRIVATE)

    fun all(c: Context): Map<String, Mapping> = cache ?: prefs(c).all.mapNotNull { (k, v) ->
        runCatching { val o = JSONObject(v as String)
            k to Mapping(o.getString("key"), o.getString("press"), o.getString("action"), o.getString("arg"), o.getString("label")) }.getOrNull()
    }.toMap().also { cache = it }

    fun get(c: Context, key: String, press: String) = all(c)["$key/$press"]
    fun put(c: Context, m: Mapping) {
        prefs(c).edit().putString("${m.key}/${m.press}", JSONObject().put("key", m.key).put("press", m.press)
            .put("action", m.action).put("arg", m.arg).put("label", m.label).toString()).commit(); cache = null
    }
    fun remove(c: Context, m: Mapping) { prefs(c).edit().remove("${m.key}/${m.press}").commit(); cache = null }

    /** Buttons Android has no name for are told apart by their scan code. */
    fun keyId(e: KeyEvent) = if (e.keyCode != KeyEvent.KEYCODE_UNKNOWN) "k${e.keyCode}" else "s${e.scanCode}"
    fun keyName(id: String): String {
        val n = id.drop(1).toInt()
        if (id[0] == 's') return "Button #$n"
        return when (n) {
            KeyEvent.KEYCODE_BUTTON_3 -> "YouTube button"
            KeyEvent.KEYCODE_FEATURED_APP_1 -> "Free TV button"
            288 -> "Person button"
            KeyEvent.KEYCODE_GUIDE -> "Guide / Live button"
            else -> KeyEvent.keyCodeToString(n).removePrefix("KEYCODE_").replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
        }
    }
    fun pressName(p: String) = when (p) { LONG -> "Hold"; DOUBLE -> "Double press"; else -> "Press" }
}
