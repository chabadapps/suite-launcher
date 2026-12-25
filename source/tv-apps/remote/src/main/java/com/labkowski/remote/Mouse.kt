package com.labkowski.remote

import android.accessibilityservice.AccessibilityService
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction as A
import android.widget.Toast

/** Mouse mode: the arrows move a pointer, OK clicks, holding OK is a long press, and pushing against the top or bottom edge scrolls. */
class Mouse(private val s: AccessibilityService) {
    private val wm = s.getSystemService(WindowManager::class.java); private val h = Handler(Looper.getMainLooper())
    private val d = s.resources.displayMetrics.density
    private val size = (30 * d).toInt()
    private var w = 0; private var hgt = 0; private var x = 0f; private var y = 0f; private var view: View? = null; private var lp: WindowManager.LayoutParams? = null
    private val down = mutableSetOf<Int>(); private var since = 0L; private var last = 0L; private var scrolling = false
    private var okAt = 0L; private var typing = false
    private val bg = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val NONE = A(0x7f000001, null)
    val on get() = view != null
    /** Switches itself off after three quiet minutes, so nobody is left wondering why the arrows act differently. */
    private val idle = Runnable { stop() }

    /** On because an app that needs a mouse is open. It then stays on until that app is left. */
    var auto = false; private set
    fun auto(want: Boolean) { if (want && !on) { auto = true; x = 0f; start() } else if (!want && on && auto) stop() }
    fun toggle() { if (on) { stop(); toast("Mouse off") } else start() }
    private fun start() {
        val b = wm.maximumWindowMetrics.bounds; w = b.width(); hgt = b.height(); if (x == 0f) { x = w / 2f; y = hgt / 2f }
        val v = object : View(s) {
            private val arrow = Path().apply { moveTo(2f, 1f); lineTo(2f, 21f); lineTo(7f, 16.5f); lineTo(10.4f, 24f); lineTo(14f, 22.4f); lineTo(10.7f, 15.2f); lineTo(17.2f, 14.8f); close() }
            private val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(c: Canvas) { c.scale(d * 1.15f, d * 1.15f); p.style = Paint.Style.FILL; p.color = Color.WHITE; c.drawPath(arrow, p); p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f; p.strokeJoin = Paint.Join.ROUND; p.color = Color.BLACK; c.drawPath(arrow, p) }
        }
        val l = WindowManager.LayoutParams(size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
            .apply { gravity = android.view.Gravity.TOP or android.view.Gravity.START; x = this@Mouse.x.toInt(); y = this@Mouse.y.toInt() }
        wm.addView(v, l); view = v; lp = l; tell(true); awake(); android.util.Log.d("RemoteButtons", "mouse on"); if (!auto) toast("Mouse on. Arrows move, OK clicks.")
    }
    /** Lets the launcher's quick menu show whether the pointer is on. */
    fun tell(on: Boolean) { runCatching { android.provider.Settings.Global.putInt(s.contentResolver, "suite_mouse", if (on) 1 else 0) } }
    fun stop() { auto = false; if (on) tell(false); if (on) android.util.Log.d("RemoteButtons", "mouse off"); h.removeCallbacks(idle); down.clear(); view?.let { runCatching { wm.removeView(it) } }; view = null; lp = null }
    private fun awake() { h.removeCallbacks(idle); if (!auto) h.postDelayed(idle, 180_000) }

    /** Returns true when the pointer used the key. */
    fun key(e: KeyEvent): Boolean {
        // Keys sent by this app or the system, not by a real remote, always go straight to the app on screen.
        if (!on || e.deviceId < 0) return false
        val pressed = e.action == KeyEvent.ACTION_DOWN
        // The on-screen keyboard is made for the arrows, so it gets them while it is open.
        if (pressed && e.repeatCount == 0) typing = runCatching { s.windows.any { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD } }.getOrDefault(false)
        if (typing) { down.clear(); awake(); if (e.keyCode == KeyEvent.KEYCODE_HOME) stop(); return false }
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (pressed) { if (e.repeatCount == 0) { if (down.isEmpty()) { since = System.nanoTime(); last = 0; Choreographer.getInstance().postFrameCallback(::step) }; down += e.keyCode; nudge(e.keyCode) } } else down -= e.keyCode
                awake(); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (pressed) { if (e.repeatCount == 0) okAt = e.eventTime } else { val long = e.eventTime - okAt > 550; click(long) }
                awake(); return true }
            KeyEvent.KEYCODE_HOME -> stop()
        }
        return false
    }
    private fun dx() = (if (KeyEvent.KEYCODE_DPAD_RIGHT in down) 1 else 0) - (if (KeyEvent.KEYCODE_DPAD_LEFT in down) 1 else 0)
    private fun dy() = (if (KeyEvent.KEYCODE_DPAD_DOWN in down) 1 else 0) - (if (KeyEvent.KEYCODE_DPAD_UP in down) 1 else 0)
    /** A single short press moves a little, for aiming at small buttons. */
    private fun nudge(k: Int) { val n = 9 * d; when (k) { KeyEvent.KEYCODE_DPAD_LEFT -> move(-n, 0f); KeyEvent.KEYCODE_DPAD_RIGHT -> move(n, 0f); KeyEvent.KEYCODE_DPAD_UP -> move(0f, -n); else -> move(0f, n) } }
    private fun step(t: Long) {
        if (!on || down.isEmpty()) return
        val held = (t - since) / 1e9f; val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.05f); last = t
        if (held > .18f) { val v = (120 + 620 * ((held - .18f) / 1.1f).coerceIn(0f, 1f)) * d; move(dx() * v * dt, dy() * v * dt) }
        Choreographer.getInstance().postFrameCallback(::step)
    }
    private fun move(mx: Float, my: Float) {
        if (my != 0f && ((my > 0 && y >= hgt - 12 * d) || (my < 0 && y <= 1f))) { scroll(my > 0); return }
        x = (x + mx).coerceIn(0f, w - 8 * d); y = (y + my).coerceIn(0f, hgt - 10 * d)
        lp?.let { it.x = x.toInt(); it.y = y.toInt(); view?.let { v -> wm.updateViewLayout(v, it) } }
    }
    /** Scrolls whatever is under the pointer. Asks the app to scroll first; phone apps get a finger swipe and TV apps a press of Down or Up instead. */
    private fun scroll(forward: Boolean) {
        if (scrolling) return; scrolling = true; val px = x.toInt(); val py = y.toInt().coerceIn((40 * d).toInt(), hgt - (40 * d).toInt())
        bg.execute {
            val how = runCatching { ask(px, py, forward) }.getOrElse { null }
            h.post { if (on && how == null) fallback(forward); h.postDelayed({ scrolling = false }, if (how == true) 330 else 450) }
        }
    }
    /** True when something scrolled, false when it is already at its end, null when nothing here can be asked. */
    private fun ask(px: Int, py: Int, forward: Boolean): Boolean? {
        val go = if (forward) A.ACTION_SCROLL_DOWN else A.ACTION_SCROLL_UP; val back = if (forward) A.ACTION_SCROLL_UP else A.ACTION_SCROLL_DOWN
        val found = ArrayList<Pair<AccessibilityNodeInfo, A?>>(); val r = Rect(); var seen = 0
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || seen++ > 500) return; n.getBoundsInScreen(r); if (!r.contains(px, py)) return
            if (r.height() > hgt * .35f && n.isScrollable) { val a = n.actionList; val c = n.collectionInfo
                val step = when { go in a -> go; back in a -> null; c != null && c.rowCount == 1 -> NONE; else -> (if (forward) A.ACTION_SCROLL_FORWARD else A.ACTION_SCROLL_BACKWARD).takeIf { it in a } }
                val known = step != null || back in a || A.ACTION_SCROLL_FORWARD in a || A.ACTION_SCROLL_BACKWARD in a
                if (step !== NONE && known) found += n to step }
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(s.rootInActiveWindow)
        if (found.isEmpty()) return null
        // The innermost list first; when that one is at its end, the page around it.
        return found.asReversed().any { (n, a) -> a != null && n.performAction(a.id) }
    }
    private fun fallback(forward: Boolean) { s.performGlobalAction(if (forward) AccessibilityService.GLOBAL_ACTION_DPAD_DOWN else AccessibilityService.GLOBAL_ACTION_DPAD_UP) }

    /** This box has no touchscreen and refuses simulated touches, so the button under the pointer is asked to press itself. */
    private fun click(long: Boolean) {
        view?.let { v -> v.pivotX = 0f; v.pivotY = 0f; v.animate().scaleX(.75f).scaleY(.75f).setDuration(70).withEndAction { v.animate().scaleX(1f).scaleY(1f).setDuration(90) } }
        val px = (x + 3 * d).toInt(); val py = (y + 3 * d).toInt()
        bg.execute { runCatching {
            val act = if (long) A.ACTION_LONG_CLICK else A.ACTION_CLICK; val r = Rect(); var seen = 0; var hit: AccessibilityNodeInfo? = null; var focus: AccessibilityNodeInfo? = null; var web = false
            // Later children are drawn on top, so the last match is the one the user sees.
            fun walk(n: AccessibilityNodeInfo?, inWeb: Boolean = false) {
                if (n == null || seen++ > 800 || !n.isVisibleToUser) return; n.getBoundsInScreen(r); val inside = r.contains(px, py)
                if (!inside && n.childCount == 0) return
                if (inside && n.isEnabled) { if (act in n.actionList) { hit = n; web = inWeb }; if (n.isFocusable) focus = n }
                if (inside || n.parent == null) { val w = inWeb || n.className == "android.webkit.WebView"; for (i in 0 until n.childCount) walk(n.getChild(i), w) }
            }
            walk(s.rootInActiveWindow); val h1 = hit; val f = focus
            if (h1 != null && (h1.isEditable || h1.isFocusable)) h1.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            // Web pages can ignore an asked-for press, so there the button is selected and a real OK is sent.
            if (web && !long && h1 != null && h1.isFocusable) { Thread.sleep(120); s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DPAD_CENTER); android.util.Log.d("RemoteButtons", "pointer web ${h1.packageName}"); return@runCatching }
            val ok = h1?.performAction(act.id) ?: false
            android.util.Log.d("RemoteButtons", "pointer ${h1?.packageName} ${h1?.className} pressed=$ok seen=$seen")
            if (!ok && !long && f != null && (f.isFocused || f.performAction(AccessibilityNodeInfo.ACTION_FOCUS))) s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DPAD_CENTER)
        } }
    }
    private fun toast(t: String) = Toast.makeText(s, t, Toast.LENGTH_SHORT).show()
}
