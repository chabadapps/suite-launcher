package com.labkowski.remote

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class ButtonService : AccessibilityService() {
    companion object {
        @Volatile var running = false
        /** Set while the app is waiting for the user to press the button they want to change. */
        @Volatile var learner: ((String) -> Unit)? = null
        private const val HOLD_MS = 500L
        private const val DOUBLE_MS = 300L
    }
    private val mouse by lazy { Mouse(this) }
    private val h = Handler(Looper.getMainLooper())
    private var held: String? = null
    private var heldFired = false
    private var pendingTap: String? = null
    private var swallowUp: String? = null
    private val holdTask = Runnable { held?.let { heldFired = true; Store.get(this, it, Store.LONG)?.let(::run) } }
    private val tapTask = Runnable { pendingTap?.let { pendingTap = null; tap(Store.get(this, it, Store.SHORT), it.drop(1).toIntOrNull() ?: 0) } }

    private val fromLauncher = object : android.content.BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) {
        val a = i.getStringExtra("action") ?: return; val arg = i.getStringExtra("arg") ?: ""
        if (a == "clear") { if (!clearing) { clearing = true; clearNext(arg.split("\n").filter { it.isNotBlank() }, 0, emptyList()) } } else if (a == "timer") { timer(arg.toLongOrNull() ?: 0) } else run(Mapping("", "", a, arg, a))
    } }
    // ---- "New guest": presses Clear data in Android's own app page, one app after another ----

    private var clearing = false
    private fun nodes(n: android.view.accessibility.AccessibilityNodeInfo?): List<android.view.accessibility.AccessibilityNodeInfo> = if (n == null) emptyList() else listOf(n) + (0 until n.childCount).flatMap { nodes(n.getChild(it)) }
    /** Only ever looks at, and presses, Android's settings app. */
    private fun page() = rootInActiveWindow?.takeIf { it.packageName == "com.android.tv.settings" }?.let(::nodes) ?: emptyList()
    private fun press(l: List<android.view.accessibility.AccessibilityNodeInfo>, vararg t: String): Boolean {
        var n = l.firstOrNull { x -> t.any { it.equals(x.text?.toString()?.trim(), true) } }
        while (n != null) { if (n.isClickable && n.isEnabled) return n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK); n = n.parent }
        return false
    }
    private fun wait(tries: Int, test: () -> Boolean, then: (Boolean) -> Unit) { if (test()) then(true) else if (tries <= 0) then(false) else h.postDelayed({ wait(tries - 1, test, then) }, 300) }
    private fun clearNext(all: List<String>, i: Int, failed: List<String>) {
        if (i >= all.size) { clearing = false; performGlobalAction(GLOBAL_ACTION_HOME)
            Toast.makeText(this, if (failed.isEmpty()) "Ready for your new guests" else "Could not clear: " + failed.joinToString(), Toast.LENGTH_LONG).show(); return }
        val pkg = all[i]; val name = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
        fun next(ok: Boolean) { Log.i("RemoteButtons", "clear $pkg $ok"); h.postDelayed({ clearNext(all, i + 1, if (ok) failed else failed + (name ?: pkg)) }, 700) }
        if (name == null) { next(false); return }
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        wait(20, { val p = page(); p.any { it.text?.toString() == name } && press(p, "Clear data", "Clear storage") }) { a -> if (!a) next(false) else wait(15, { press(page(), "OK", "Yes", "Clear data") }, ::next) }
    }

    private val sleepTask = Runnable { timer(0); performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }
    /** Also written down, so the quick menu can show how long is left. */
    private fun timer(min: Long) { h.removeCallbacks(sleepTask); if (min > 0) h.postDelayed(sleepTask, min * 60_000)
        runCatching { Settings.Global.putLong(contentResolver, "suite_timer", if (min > 0) System.currentTimeMillis() + min * 60_000 else 0) } }
    /** Turned off by hand: what is left of a sleep timer must not turn the TV off the next day. */
    private val screenOff = object : android.content.BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { timer(0) } }

    override fun onServiceConnected() { running = true; mouse.tell(false); timer(0); registerReceiver(fromLauncher, android.content.IntentFilter("com.labkowski.remote.RUN"), "com.labkowski.remote.RUN", null, Context.RECEIVER_EXPORTED); registerReceiver(screenOff, android.content.IntentFilter(Intent.ACTION_SCREEN_OFF)); if (android.os.SystemClock.elapsedRealtime() < 180_000) Debugging.afterBoot(applicationContext) }
    override fun onDestroy() { running = false; mouse.stop(); runCatching { unregisterReceiver(fromLauncher) }; runCatching { unregisterReceiver(screenOff) }; timer(0); super.onDestroy() }
    /** Only the buttons matter here; nothing on the screen is watched. */
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(e: KeyEvent): Boolean {
        val id = Store.keyId(e); val down = e.action == KeyEvent.ACTION_DOWN
        if (down && e.repeatCount == 0) Log.d("RemoteButtons", "key $id scan=${e.scanCode}")
        if (swallowUp == id && (!down || e.repeatCount > 0)) { if (!down) swallowUp = null; return true }
        learner?.let { l ->
            // Back always cancels, so the user can never get stuck on this screen.
            if (e.keyCode == KeyEvent.KEYCODE_BACK) return false
            if (down && e.repeatCount == 0) { learner = null; swallowUp = id; h.post { l(id) } }
            return true
        }
        // In an app made for a mouse, a quick press still opens the menu; only a long one turns the pointer off.
        // While the pointer is on, any press of its button turns it off, quick or long.
        if (mouse.on && !mouse.auto && down && e.repeatCount == 0 && listOf(Store.SHORT, Store.LONG, Store.DOUBLE).any { Store.get(this, id, it)?.action == "mouse" }) { swallowUp = id; mouse.toggle(); return true }
        if (mouse.key(e)) return true
        val s = Store.get(this, id, Store.SHORT); val l = Store.get(this, id, Store.LONG); val d = Store.get(this, id, Store.DOUBLE)
        if (s == null && l == null && d == null) return false
        if (down) {
            if (e.repeatCount == 0) { held = id; heldFired = false; h.removeCallbacks(holdTask); if (l != null) h.postDelayed(holdTask, HOLD_MS) }
        } else {
            h.removeCallbacks(holdTask)
            if (held == id && !heldFired) when {
                d == null -> tap(s, e.keyCode)
                pendingTap == id -> { h.removeCallbacks(tapTask); pendingTap = null; run(d) }
                else -> { pendingTap = id; h.removeCallbacks(tapTask); h.postDelayed(tapTask, DOUBLE_MS) }
            }
            held = null
        }
        return true
    }

    /** Changing only Hold or Double press must leave a normal press of Home or Back working as usual. */
    private fun tap(m: Mapping?, code: Int) { if (m != null) run(m) else when (code) { KeyEvent.KEYCODE_HOME -> performGlobalAction(GLOBAL_ACTION_HOME); KeyEvent.KEYCODE_BACK -> performGlobalAction(GLOBAL_ACTION_BACK) } }

    private fun run(m: Mapping) {
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        fun media(k: Int) { audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, k)); audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, k)) }
        fun vol(dir: Int) = audio.adjustSuggestedStreamVolume(dir, AudioManager.STREAM_MUSIC, AudioManager.FLAG_SHOW_UI)
        try {
            when (m.action) {
                "app" -> (packageManager.getLeanbackLaunchIntentForPackage(m.arg) ?: packageManager.getLaunchIntentForPackage(m.arg))
                    ?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } ?: toast("${m.label} is not installed")
                "url" -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.arg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "quick" -> startActivity(Intent().setClassName("com.labkowski.launcher", "com.labkowski.launcher.QuickActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "stay" -> startActivity(Intent().setClassName("com.labkowski.launcher", "com.labkowski.launcher.StayActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "mouse" -> mouse.toggle()
                "settings" -> startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "global" -> { performGlobalAction(m.arg.toInt())
                    // The power menu opens on "Power off"; move to "Restart" so a quick OK cannot shut the box down.
                    if (m.arg == "6") android.os.Handler(mainLooper).postDelayed({ performGlobalAction(GLOBAL_ACTION_DPAD_RIGHT) }, 800) }
                "media" -> media(m.arg.toInt())
                "volume" -> vol(m.arg.toInt())
                "none" -> {}
            }
        } catch (t: Throwable) { Log.w("RemoteButtons", "action failed", t); toast("Could not run: ${m.label}") }
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
