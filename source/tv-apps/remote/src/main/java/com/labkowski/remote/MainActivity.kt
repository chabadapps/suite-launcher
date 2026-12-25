package com.labkowski.remote

import android.accessibilityservice.AccessibilityService as AS
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*

class MainActivity : Activity() {
    private lateinit var list: LinearLayout
    private var dialog: AlertDialog? = null
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(120), dp(48), dp(120), dp(48)); clipChildren = false; clipToPadding = false }
        setContentView(ScrollView(this).apply { clipChildren = false; isVerticalScrollBarEnabled = false; addView(list) })
    }
    override fun onResume() { super.onResume(); render() }
    override fun onPause() { ButtonService.learner = null; dialog?.dismiss(); super.onPause() }

    private fun serviceOn() = (Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains("$packageName/")

    private fun render() {
        list.removeAllViews()
        list.addView(TextView(this).apply { text = "Remote Buttons"; textSize = 34f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); setTextColor(Color.WHITE) })
        list.addView(TextView(this).apply { text = if (serviceOn()) "Choose what each button on your remote does." else "Remote Buttons is switched off. Turn it on to use your buttons."; textSize = 16f; setTextColor(0xB3FFFFFF.toInt()); setPadding(0, dp(4), 0, dp(20)) })
        if (!serviceOn()) row("Turn on Remote Buttons", "Opens Accessibility settings") { runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
        row("+  Change a button", "Press any button on the remote, then pick what it does") { learn() }
        Store.all(this).values.sortedBy { Store.keyName(it.key) + it.press }.forEach { m ->
            row(Store.keyName(m.key), "${Store.pressName(m.press)}  →  ${m.label}") {
                show(AlertDialog.Builder(this).setTitle(Store.keyName(m.key)).setItems(arrayOf("Change what it does", "Remove, back to normal")) { _, i ->
                    if (i == 0) pickAction(m.key, m.press) else { Store.remove(this, m); render() } })
            }
        }
        row("Keep wireless debugging on after a restart", if (Debugging.wanted(this)) "On. Turn this off when you are finished setting up the box." else "Off. Android switches it off at every restart.") {
            if (Debugging.wanted(this)) { Debugging.setWanted(this, false); render() }
            else if (!Debugging.allowed(this)) show(AlertDialog.Builder(this).setMessage("This needs a one-time permission that is given from a computer.").setPositiveButton("OK", null))
            else show(AlertDialog.Builder(this).setTitle("Keep wireless debugging on?").setMessage("Computers you already paired with this box will be able to control it over your Wi-Fi, even after a restart.").setPositiveButton("Turn on") { _, _ -> Debugging.setWanted(this, true); Debugging.apply(this); render() }.setNegativeButton("Cancel", null))
        }
        list.getChildAt(2)?.requestFocus()
    }

    private fun row(title: String, sub: String, click: () -> Unit) {
        fun bg(f: Boolean) = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(if (f) Color.WHITE else 0x1FFFFFFF) }
        val t = TextView(this).apply { text = title; textSize = 19f; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        val s = TextView(this).apply { text = sub; textSize = 14f; setTextColor(0xB3FFFFFF.toInt()) }
        list.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(13), dp(22), dp(13)); isFocusable = true; isClickable = true; background = bg(false)
            addView(t); addView(s); setOnClickListener { click() }
            setOnFocusChangeListener { v, f -> v.background = bg(f); t.setTextColor(if (f) Color.BLACK else Color.WHITE); s.setTextColor(if (f) 0x99000000.toInt() else 0xB3FFFFFF.toInt()); v.animate().scaleX(if (f) 1.03f else 1f).scaleY(if (f) 1.03f else 1f).setDuration(140).start() }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(10) })
    }

    private fun show(b: AlertDialog.Builder) { dialog?.dismiss(); dialog = b.show() }

    private fun learn() {
        if (!serviceOn()) { Toast.makeText(this, "Turn on Remote Buttons first", Toast.LENGTH_LONG).show(); return }
        ButtonService.learner = { id -> if (!isFinishing) { dialog?.dismiss(); pickPress(id) } }
        show(AlertDialog.Builder(this).setTitle("Press the button you want to change").setMessage("Press it once on the remote. Press Back to cancel.").setOnDismissListener { ButtonService.learner = null })
    }
    private fun pickPress(id: String) {
        val p = arrayOf(Store.SHORT, Store.LONG, Store.DOUBLE)
        show(AlertDialog.Builder(this).setTitle(Store.keyName(id)).setItems(p.map { Store.pressName(it) }.toTypedArray()) { _, i -> pickAction(id, p[i]) })
    }
    private fun save(id: String, press: String, action: String, arg: String, label: String) {
        // Losing these would leave no way to move around or get out.
        if (press == Store.SHORT && id in setOf("k${KeyEvent.KEYCODE_DPAD_UP}", "k${KeyEvent.KEYCODE_DPAD_DOWN}", "k${KeyEvent.KEYCODE_DPAD_LEFT}", "k${KeyEvent.KEYCODE_DPAD_RIGHT}", "k${KeyEvent.KEYCODE_DPAD_CENTER}", "k${KeyEvent.KEYCODE_BACK}")) {
            Toast.makeText(this, "Arrows, OK and Back can only be changed for Hold or Double press", Toast.LENGTH_LONG).show(); return
        }
        Store.put(this, Mapping(id, press, action, arg, label)); render()
    }
    private fun pickAction(id: String, press: String) {
        val a: List<Pair<String, () -> Unit>> = listOf(
            "Open an app…" to { pickApp(id, press) },
            "Open a web link…" to { pickUrl(id, press) },
            "Open the quick menu" to { save(id, press, "quick", "", "Quick menu") },
            "Open the Your stay card" to { save(id, press, "stay", "", "Your stay card") },
            "Mouse on or off" to { save(id, press, "mouse", "", "Mouse on or off") },
            "Go Home" to { save(id, press, "global", "${AS.GLOBAL_ACTION_HOME}", "Home") },
            "Go Back" to { save(id, press, "global", "${AS.GLOBAL_ACTION_BACK}", "Back") },
            "Recent apps" to { save(id, press, "global", "${AS.GLOBAL_ACTION_RECENTS}", "Recent apps") },
            "Android settings" to { save(id, press, "settings", "", "Android settings") },
            "Sleep" to { save(id, press, "global", "${AS.GLOBAL_ACTION_LOCK_SCREEN}", "Sleep") },
            "Power menu" to { save(id, press, "global", "${AS.GLOBAL_ACTION_POWER_DIALOG}", "Power menu") },
            "Play / pause" to { save(id, press, "media", "${KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE}", "Play / pause") },
            "Next" to { save(id, press, "media", "${KeyEvent.KEYCODE_MEDIA_NEXT}", "Next") },
            "Previous" to { save(id, press, "media", "${KeyEvent.KEYCODE_MEDIA_PREVIOUS}", "Previous") },
            "Volume up" to { save(id, press, "volume", "${AudioManager.ADJUST_RAISE}", "Volume up") },
            "Volume down" to { save(id, press, "volume", "${AudioManager.ADJUST_LOWER}", "Volume down") },
            "Mute" to { save(id, press, "volume", "${AudioManager.ADJUST_TOGGLE_MUTE}", "Mute") },
            "Do nothing" to { save(id, press, "none", "", "Nothing") })
        show(AlertDialog.Builder(this).setTitle("${Store.keyName(id)}: ${Store.pressName(press)}").setItems(a.map { it.first }.toTypedArray()) { _, i -> a[i].second() })
    }
    private fun pickApp(id: String, press: String) {
        val pm = packageManager
        val apps = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER).flatMap { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
        show(AlertDialog.Builder(this).setTitle("Open which app?").setItems(apps.map { it.second }.toTypedArray()) { _, i -> save(id, press, "app", apps[i].first, "Open ${apps[i].second}") })
    }
    private fun pickUrl(id: String, press: String) {
        val e = EditText(this).apply { setText("https://"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI; setSelection(text.length) }
        show(AlertDialog.Builder(this).setTitle("Web link").setView(e).setPositiveButton("Save") { _, _ -> val u = e.text.toString().trim(); save(id, press, "url", u, "Open $u") }.setNegativeButton("Cancel", null))
    }
}
