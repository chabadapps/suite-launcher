package com.labkowski.launcher

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Small classic games made for a TV remote: arrows, OK and Back only. No ads, no sign-in, no internet. */
object Games {
    class Info(val key: String, val title: String, val sub: String, val a: Int, val b: Int)
    private fun c(v: Long) = v.toInt()
    val all = listOf(
        Info("snake", "Snake", "Eat and grow", c(0xFF1FAF6B), c(0xFF0B4F38)),
        Info("2048", "2048", "Join the numbers", c(0xFFF2A33A), c(0xFF8A3F12)),
        Info("blocks", "Blocks", "Fill the lines", c(0xFF7A5CF0), c(0xFF2A1C78)),
        Info("bricks", "Brick Breaker", "Break every brick", c(0xFFE84C6A), c(0xFF6A1236)),
        Info("four", "Four in a Row", "Play against the TV", c(0xFF2F7BFF), c(0xFF12306F)),
        Info("memory", "Memory", "Find the pairs", c(0xFF16A5B8), c(0xFF0A4454)))
    val media get() = all.map { Media("game:" + it.key, it.title, it.sub, 1.778f, "", "", 0f) }
    fun make(c: Context, key: String): Game = when (key) { "2048" -> G2048(c); "blocks" -> Blocks(c); "bricks" -> Bricks(c); "four" -> Four(c); "memory" -> Memory(c); else -> Snake(c) }
    fun font(c: Context, w: Int): Typeface = runCatching { Typeface.Builder(c.assets, "outfit.ttf").setFontVariationSettings("'wght' $w").build() }.getOrNull() ?: Typeface.DEFAULT_BOLD

    /** The picture on the home screen card. */
    fun art(ctx: Context, key: String, w: Int, h: Int): Drawable {
        val g = all.first { it.key == key }; val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), g.a, g.b, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null
        val u = h / 10f; c.translate(w / 2f, h / 2f); p.color = Color.WHITE
        fun sq(x: Float, y: Float, s: Float, col: Int) { p.color = col; c.drawRoundRect(x * u, y * u, (x + s) * u, (y + s) * u, u * .3f, u * .3f, p) }
        when (key) {
            "snake" -> { listOf(-4f to 1f, -2.7f to 1f, -1.4f to 1f, -1.4f to -.3f, -1.4f to -1.6f, -.1f to -1.6f, 1.2f to -1.6f).forEach { sq(it.first, it.second, 1.15f, Color.WHITE) }; p.color = c(0xFFFF5A5A); c.drawCircle(4f * u, -1f * u, .75f * u, p) }
            "2048" -> { val t = listOf("2", "0", "4", "8"); p.textAlign = Paint.Align.CENTER; p.typeface = font(ctx, 700); t.forEachIndexed { i, s -> val x = -2.7f + (i % 2) * 2.8f; val y = -2.7f + (i / 2) * 2.8f; sq(x, y, 2.6f, if (i % 3 == 0) Color.WHITE else c(0x99FFFFFF)); p.color = g.b; p.textSize = 1.7f * u; c.drawText(s, (x + 1.3f) * u, (y + 1.9f) * u, p) } }
            "blocks" -> { listOf(-3f to 1.4f, -1.6f to 1.4f, -.2f to 1.4f, -1.6f to 0f).forEach { sq(it.first, it.second, 1.3f, c(0xFFFFC94D)) }; listOf(1.2f to 1.4f, 1.2f to 0f, 1.2f to -1.4f, 1.2f to -2.8f).forEach { sq(it.first, it.second, 1.3f, c(0xFF5CE1E6)) } }
            "bricks" -> { for (r in 0..1) for (i in 0..3) { p.color = if ((r + i) % 2 == 0) Color.WHITE else c(0xFFFFC94D); c.drawRoundRect((-4.4f + i * 2.2f) * u, (-3f + r * 1.2f) * u, (-2.4f + i * 2.2f) * u, (-2f + r * 1.2f) * u, u * .25f, u * .25f, p) }; p.color = Color.WHITE; c.drawCircle(.8f * u, .9f * u, .5f * u, p); c.drawRoundRect(-1.6f * u, 2.4f * u, 1.6f * u, 3f * u, u * .3f, u * .3f, p) }
            "four" -> for (i in 0..3) for (j in 0..2) { p.color = if (i == j + 1 || (i == 0 && j == 2)) c(0xFFFFC94D) else if ((i + j) % 3 == 0) c(0xFFFF5A5A) else c(0x40FFFFFF); c.drawCircle((-3f + i * 2f) * u, (-2f + j * 2f) * u, .8f * u, p) }
            else -> { for (i in 0..2) { p.color = if (i == 1) c(0x59FFFFFF) else Color.WHITE; c.drawRoundRect((-4.2f + i * 2.9f) * u, -1.8f * u, (-1.6f + i * 2.9f) * u, 1.8f * u, u * .4f, u * .4f, p) }; p.textAlign = Paint.Align.CENTER; p.color = Color.BLACK; p.textSize = 1.8f * u; c.drawText("⭐", -2.9f * u, .65f * u, p); c.drawText("⭐", 2.9f * u, .65f * u, p) }
        }
        return BitmapDrawable(ctx.resources, b)
    }
}

class GameActivity : Activity() {
    private var game: Game? = null
    override fun onCreate(b: Bundle?) { super.onCreate(b); Cfg.init(this); game = Games.make(this, intent.getStringExtra("game") ?: "snake"); setContentView(game); game?.keepScreenOn = true }
    override fun onPause() { game?.pause(); super.onPause() }
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val k = when (e.keyCode) { KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> KeyEvent.KEYCODE_DPAD_CENTER; else -> e.keyCode }
        if (k !in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER) return super.dispatchKeyEvent(e)
        if (e.action == KeyEvent.ACTION_DOWN) game?.down(k, e.repeatCount > 0) else game?.release(k); return true
    }
}

abstract class Game(ctx: Context, val key: String) : View(ctx) {
    companion object { const val UP = KeyEvent.KEYCODE_DPAD_UP; const val DOWN = KeyEvent.KEYCODE_DPAD_DOWN; const val LEFT = KeyEvent.KEYCODE_DPAD_LEFT; const val RIGHT = KeyEvent.KEYCODE_DPAD_RIGHT; const val OK = KeyEvent.KEYCODE_DPAD_CENTER }
    private val info = Games.all.first { it.key == key }
    private val store = ctx.getSharedPreferences("games", Context.MODE_PRIVATE)
    protected val p = Paint(Paint.ANTI_ALIAS_FLAG); protected val rnd = Random(System.nanoTime())
    private val bold = Games.font(ctx, 700); private val normal = Games.font(ctx, 400)
    protected var score = 0; protected var best = store.getInt(key, 0); protected var message = ""; protected var paused = false
    protected open val lowWins = false; protected open val scoreName = "Score"; protected open val live = true
    abstract val help: List<String>
    private var last = 0L; private var back: Shader? = null; private var endedAt = 0L; private var held = 0; private var idle = System.currentTimeMillis()
    abstract fun reset(); abstract fun press(k: Int); open fun tick(dt: Float) {}; open fun release(k: Int) {}; abstract fun board(c: Canvas, x: Float, y: Float, w: Float, h: Float)
    open val ratio = 1f
    fun down(k: Int, repeat: Boolean) {
        idle = System.currentTimeMillis(); keepScreenOn = live
        if (message.isNotEmpty()) { if (k == OK && !repeat && System.currentTimeMillis() - endedAt > 700) { message = ""; score = 0; reset() }; invalidate(); return }
        if (paused) { if (!repeat) { paused = false; last = 0 }; invalidate(); return }
        if (!repeat || repeats(k)) press(k); invalidate()
    }
    open fun repeats(k: Int) = true
    fun pause() { if (live && message.isEmpty()) paused = true; invalidate() }
    protected fun end(text: String, count: Boolean = true) { message = text; endedAt = System.currentTimeMillis(); if (count && score > 0 && (best == 0 || if (lowWins) score < best else score > best)) { best = score; store.edit().putInt(key, best).apply(); message = "$text\nNew best!" } }
    protected fun col(v: Long) = v.toInt()
    protected fun box(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int) { p.style = Paint.Style.FILL; p.color = color; c.drawRoundRect(l, t, r, b, rad, rad, p) }
    protected fun write(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int = Color.WHITE, heavy: Boolean = false, align: Paint.Align = Paint.Align.LEFT) { p.style = Paint.Style.FILL; p.typeface = if (heavy) bold else normal; p.textSize = size; p.color = color; p.textAlign = align; c.drawText(s, x, y, p) }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val now = System.nanoTime(); val dt = if (last == 0L) 0f else min((now - last) / 1e9f, .05f); last = now
        // Nobody playing for five minutes: pause and let the screensaver come on.
        if (live && !paused && message.isEmpty() && System.currentTimeMillis() - idle > 300_000) { paused = true }
        if (!paused && message.isEmpty()) tick(dt)
        if (back == null) back = LinearGradient(0f, 0f, w, h, blend(info.b, Color.BLACK, .35f), blend(info.b, Color.BLACK, .82f), Shader.TileMode.CLAMP)
        p.shader = back; p.style = Paint.Style.FILL; c.drawRect(0f, 0f, w, h, p); p.shader = null
        val u = h / 100; val bh = 88 * u; val bw = min(bh * ratio, w * .58f); val hh = bw / ratio; val x = max(w * .38f, w * .69f - bw / 2).coerceAtMost(w - bw - 6 * u); val y = (h - hh) / 2; val side = 9 * u
        write(c, info.title, side, 20 * u, 7.6f * u, Color.WHITE, true)
        write(c, scoreName, side, 34 * u, 3.4f * u, col(0xB3FFFFFF)); write(c, "$score", side, 43 * u, 9 * u, Color.WHITE, true)
        write(c, "Best", side + 26 * u, 34 * u, 3.4f * u, col(0xB3FFFFFF)); write(c, if (best == 0) "–" else "$best", side + 26 * u, 43 * u, 9 * u, col(0xFFFFD75E), true)
        help.forEachIndexed { i, s -> write(c, s, side, (60 + i * 5.6f) * u, 3.7f * u, col(0xD9FFFFFF)) }
        write(c, "Back  to leave", side, 91 * u, 3.4f * u, col(0x99FFFFFF))
        c.save(); board(c, x, y, bw, hh); c.restore()
        val text = if (message.isNotEmpty()) message else if (paused) "Paused" else ""
        if (text.isNotEmpty()) { val lines = text.split('\n'); val cx = x + bw / 2; val mw = min(bw * .94f, 74 * u); val mh = (24 + lines.size * 9) * u; box(c, cx - mw / 2, h / 2 - mh / 2, cx + mw / 2, h / 2 + mh / 2, 4 * u, col(0xE6101422))
            lines.forEachIndexed { i, s -> write(c, s, cx, h / 2 - mh / 2 + (13 + i * 9.5f) * u, if (i == 0) 8 * u else 5.4f * u, if (i == 0) Color.WHITE else col(0xFFFFD75E), true, Paint.Align.CENTER) }
            write(c, if (paused && message.isEmpty()) "Press OK to go on" else "Press OK to play again", cx, h / 2 + mh / 2 - 7 * u, 4 * u, col(0xCCFFFFFF), false, Paint.Align.CENTER) }
        else if (live) postInvalidateOnAnimation()
        if (text.isNotEmpty()) { last = 0; keepScreenOn = false }
    }
    protected fun blend(a: Int, b: Int, t: Float) = Color.rgb((Color.red(a) * (1 - t) + Color.red(b) * t).toInt(), (Color.green(a) * (1 - t) + Color.green(b) * t).toInt(), (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt())
}

class Snake(c: Context) : Game(c, "snake") {
    override val help = listOf("Arrows  steer", "OK  pause"); override val ratio = 1.375f
    private val W = 22; private val H = 16; private val body = ArrayDeque<Int>(); private var dir = RIGHT; private val turns = ArrayDeque<Int>(); private var food = 0; private var t = 0f
    init { reset() }
    override fun reset() { body.clear(); for (i in 0..3) body.addLast(8 * W + 7 - i); dir = RIGHT; turns.clear(); place(); t = 0f }
    private fun place() { do food = rnd.nextInt(W * H) while (food in body) }
    private fun opposite(a: Int, b: Int) = setOf(a, b) == setOf(LEFT, RIGHT) || setOf(a, b) == setOf(UP, DOWN)
    override fun repeats(k: Int) = false
    override fun press(k: Int) { if (k == OK) { pause(); return }; val from = turns.lastOrNull() ?: dir; if (k != from && !opposite(k, from) && turns.size < 3) turns.addLast(k) }
    override fun tick(dt: Float) { t += dt; val step = max(.085f, .19f - score * .0025f); if (t < step) return; t = 0f
        turns.removeFirstOrNull()?.let { dir = it }; val hx = body.first() % W; val hy = body.first() / W
        // The edges wrap around, which is kinder to beginners.
        val nx = (hx + (if (dir == RIGHT) 1 else if (dir == LEFT) -1 else 0) + W) % W; val ny = (hy + (if (dir == DOWN) 1 else if (dir == UP) -1 else 0) + H) % H; val n = ny * W + nx
        val eats = n == food; if (!eats) body.removeLast(); if (n in body) { end("Game over"); return }; body.addFirst(n); if (eats) { score++; place() } }
    override fun board(c: Canvas, x: Float, y: Float, w: Float, h: Float) { val s = w / W; box(c, x - s * .2f, y - s * .2f, x + w + s * .2f, y + h + s * .2f, s * .5f, col(0x40000000))
        for (i in 0 until W * H) if ((i % W + i / W) % 2 == 0) { p.color = col(0x0DFFFFFF); c.drawRect(x + i % W * s, y + i / W * s, x + (i % W + 1) * s, y + (i / W + 1) * s, p) }
        p.color = col(0xFFFF5A5A); c.drawCircle(x + (food % W + .5f) * s, y + (food / W + .5f) * s, s * .4f, p); p.color = col(0xFF6BE08F); c.drawCircle(x + (food % W + .62f) * s, y + (food / W + .14f) * s, s * .12f, p)
        body.forEachIndexed { i, q -> val a = x + q % W * s; val b = y + q / W * s; box(c, a + s * .05f, b + s * .05f, a + s * .95f, b + s * .95f, s * .32f, blend(col(0xFF7CF5A8), col(0xFF1E9E60), i / (body.size + 3f))) }
        val a = x + (body.first() % W + .5f) * s; val b = y + (body.first() / W + .5f) * s; p.color = col(0xFF0B2B1E); val v = dir == LEFT || dir == RIGHT; for (k in listOf(-1, 1)) c.drawCircle(a + if (v) (if (dir == RIGHT) .18f else -.18f) * s else k * .2f * s, b + if (v) k * .2f * s else (if (dir == DOWN) .18f else -.18f) * s, s * .1f, p) }
}

class G2048(c: Context) : Game(c, "2048") {
    override val help = listOf("Arrows  slide all the tiles", "Two of the same join into one", "Reach 2048 to win"); override val live = false
    private var g = IntArray(16); private var won = false; private var pop = IntArray(16); private var popAt = 0L
    init { reset() }
    override fun reset() { g = IntArray(16); won = false; add(); add() }
    private fun add() { val e = g.indices.filter { g[it] == 0 }; if (e.isNotEmpty()) { val i = e.random(rnd); g[i] = if (rnd.nextInt(10) == 0) 4 else 2; pop[i] = 1 } }
    private fun line(k: Int, i: Int) = IntArray(4) { j -> when (k) { LEFT -> i * 4 + j; RIGHT -> i * 4 + 3 - j; UP -> j * 4 + i; else -> (3 - j) * 4 + i } }
    override fun press(k: Int) { if (k == OK) return; val before = g.copyOf(); pop = IntArray(16)
        for (i in 0..3) { val at = line(k, i); val v = at.map { g[it] }.filter { it > 0 }.toMutableList(); val out = ArrayList<Int>(); val joined = ArrayList<Boolean>(); while (v.isNotEmpty()) { val a = v.removeAt(0); if (v.isNotEmpty() && v[0] == a) { v.removeAt(0); out.add(a * 2); joined.add(true); score += a * 2 } else { out.add(a); joined.add(false) } }
            at.forEachIndexed { j, q -> g[q] = out.getOrElse(j) { 0 }; if (joined.getOrElse(j) { false }) pop[q] = 1 } }
        if (before.contentEquals(g)) return; popAt = System.currentTimeMillis(); add()
        if (!won && g.any { it >= 2048 }) { won = true; end("You reached 2048!") } else if (g.none { it == 0 } && (0..15).none { (it % 4 < 3 && g[it] == g[it + 1]) || (it < 12 && g[it] == g[it + 4]) }) end("No more moves") }
    private fun tint(v: Int) = when (v) { 2 -> col(0xFFF3E7D6); 4 -> col(0xFFF0D9B0); 8 -> col(0xFFF6B26B); 16 -> col(0xFFF59152); 32 -> col(0xFFF4734C); 64 -> col(0xFFE9502E); 128 -> col(0xFFF2CF5B); 256 -> col(0xFFF0C53C); 512 -> col(0xFFE9B61C); 1024 -> col(0xFF6CC28C); else -> col(0xFF3FA7E0) }
    override fun board(c: Canvas, x: Float, y: Float, w: Float, h: Float) { val gap = w * .022f; val s = (w - gap * 5) / 4; box(c, x, y, x + w, y + h, gap * 1.6f, col(0x4D000000)); val t = min(1f, (System.currentTimeMillis() - popAt) / 140f); val grow = 1f + .09f * sin(t * Math.PI.toFloat())
        for (i in 0..15) { val a = x + gap + i % 4 * (s + gap); val b = y + gap + i / 4 * (s + gap); box(c, a, b, a + s, b + s, gap, col(0x1FFFFFFF)); val v = g[i]; if (v == 0) continue; val e = if (pop[i] == 1) s * (grow - 1) / 2 else 0f; box(c, a - e, b - e, a + s + e, b + s + e, gap, tint(v))
            val z = s * if (v < 100) .46f else if (v < 1000) .37f else .29f; write(c, "$v", a + s / 2, b + s / 2 + z * .35f, z, if (v <= 4) col(0xFF5B4A3A) else Color.WHITE, true, Paint.Align.CENTER) }
        if (t < 1f) postInvalidateOnAnimation() }
}

class Blocks(c: Context) : Game(c, "blocks") {
    override val help = listOf("Left, Right  move", "Up  turn", "Down  faster", "OK  drop"); override val ratio = .5f
    private val shapes = listOf(listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1), listOf(1 to 0, 2 to 0, 1 to 1, 2 to 1), listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1), listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1), listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1), listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1), listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1))
    private val cols = longArrayOf(0xFF5CE1E6, 0xFFFFD75E, 0xFFB98CFF, 0xFF6E9BFF, 0xFFFFA24D, 0xFF6BE08F, 0xFFFF6B7D).map { it.toInt() }
    private var g = IntArray(200); private var kind = 0; private var next = 0; private var cells = shapes[0]; private var px = 3; private var py = 0; private var t = 0f; private var lines = 0
    init { next = rnd.nextInt(7); reset() }
    override fun reset() { g = IntArray(200); lines = 0; spawn() }
    private fun spawn() { kind = next; next = rnd.nextInt(7); cells = shapes[kind]; px = 3; py = 0; t = 0f; if (!fits(cells, px, py)) end("Game over") }
    private fun fits(s: List<Pair<Int, Int>>, x: Int, y: Int) = s.all { (a, b) -> a + x in 0..9 && b + y in 0..19 && g[(b + y) * 10 + a + x] == 0 }
    private fun lock() { cells.forEach { (a, b) -> g[(b + py) * 10 + a + px] = kind + 1 }; val keep = (0..19).filter { r -> (0..9).any { g[r * 10 + it] == 0 } }; val n = 20 - keep.size
        if (n > 0) { val m = IntArray(200); keep.forEachIndexed { i, r -> System.arraycopy(g, r * 10, m, (n + i) * 10, 10) }; g = m; lines += n; score += listOf(0, 100, 300, 500, 800)[n] }; score += 4; spawn() }
    override fun repeats(k: Int) = k != OK && k != UP
    override fun press(k: Int) { when (k) { LEFT -> if (fits(cells, px - 1, py)) px--; RIGHT -> if (fits(cells, px + 1, py)) px++; DOWN -> if (fits(cells, px, py + 1)) { py++; t = 0f } else lock()
        UP -> if (kind != 1) { val n = if (kind == 0) 3 else 2; val r = cells.map { (a, b) -> n - b to a }; listOf(0, -1, 1, -2, 2).firstOrNull { fits(r, px + it, py) }?.let { cells = r; px += it } }
        OK -> { while (fits(cells, px, py + 1)) py++; lock() } } }
    override fun tick(dt: Float) { t += dt; if (t > max(.12f, .75f - lines / 8 * .07f)) { t = 0f; if (fits(cells, px, py + 1)) py++ else lock() } }
    override fun board(c: Canvas, x: Float, y: Float, w: Float, h: Float) { val s = w / 10; val m = s * .06f; box(c, x - s * .2f, y - s * .2f, x + w + s * .2f, y + h + s * .2f, s * .4f, col(0x59000000))
        fun cell(a: Int, b: Int, color: Int) = box(c, x + a * s + m, y + b * s + m, x + (a + 1) * s - m, y + (b + 1) * s - m, s * .2f, color)
        for (i in 0 until 200) cell(i % 10, i / 10, if (g[i] == 0) col(0x0FFFFFFF) else cols[g[i] - 1])
        if (message.isEmpty()) { var gy = py; while (fits(cells, px, gy + 1)) gy++; cells.forEach { (a, b) -> cell(a + px, b + gy, col(0x40FFFFFF)) }; cells.forEach { (a, b) -> cell(a + px, b + py, cols[kind]) } }
        val nx = x - s * 5.6f; write(c, "Next", nx, y + s * 1.1f, s * .8f, col(0xB3FFFFFF)); shapes[next].forEach { (a, b) -> box(c, nx + a * s + m, y + s * 1.7f + b * s + m, nx + (a + 1) * s - m, y + s * 1.7f + (b + 1) * s - m, s * .2f, cols[next]) } }
}

class Bricks(c: Context) : Game(c, "bricks") {
    override val help = listOf("Left, Right  hold to slide", "OK  start the ball"); override val ratio = 1.25f
    private val C = 10; private var rows = 5; private var alive = BooleanArray(0); private var bx = 50f; private var by = 70f; private var vx = 0f; private var vy = 0f; private var pad = 50f; private var move = 0; private var stuck = true; private var lives = 3; private var level = 1
    private val HH = 80f; private val padW = 17f; private val r = 1.3f
    init { reset() }
    override fun reset() { lives = 3; level = 1; fill() }
    private fun fill() { rows = min(7, 3 + level); alive = BooleanArray(rows * C) { true }; serve() }
    private fun serve() { stuck = true; pad = 50f; move = 0; vx = 0f; vy = 0f }
    override fun press(k: Int) { when (k) { LEFT -> move = -1; RIGHT -> move = 1; OK -> if (stuck) { stuck = false; val v = 46f + min(level, 7) * 5; vx = v * .45f * if (rnd.nextBoolean()) 1 else -1; vy = -v } } }
    override fun release(k: Int) { if ((k == LEFT && move < 0) || (k == RIGHT && move > 0)) { pad = (pad + move * 1.2f).coerceIn(padW / 2, 100 - padW / 2); move = 0 } }
    override fun tick(dt: Float) { pad = (pad + move * 95f * dt).coerceIn(padW / 2, 100 - padW / 2); if (stuck) { bx = pad; by = HH - 6 - r; return }
        repeat(3) { val d = dt / 3; bx += vx * d; by += vy * d; if (bx < r) { bx = r; vx = abs(vx) }; if (bx > 100 - r) { bx = 100 - r; vx = -abs(vx) }; if (by < r) { by = r; vy = abs(vy) }
            if (vy > 0 && by + r > HH - 6 && by < HH - 3 && abs(bx - pad) < padW / 2 + r) { val v = kotlin.math.hypot(vx, vy); val q = ((bx - pad) / (padW / 2)).coerceIn(-1f, 1f) * .85f; vx = v * q; vy = -kotlin.math.sqrt(max(v * v - vx * vx, v * v * .25f)); by = HH - 6 - r }
            val cw = 100f / C; val top = 7f; val ch = 4.4f; val i = (bx / cw).toInt().coerceIn(0, C - 1); val edge = if (vy < 0) by - r else by + r; val j = kotlin.math.floor((edge - top) / ch).toInt()
            if (j in 0 until rows && alive[j * C + i]) { alive[j * C + i] = false; score += 10; vy = -vy; if (alive.none { it }) { level++; fill(); return } }
            if (by > HH + 3) { lives--; if (lives == 0) end("Game over") else serve(); return } } }
    override fun board(c: Canvas, x: Float, y: Float, w: Float, h: Float) { val s = w / 100; box(c, x, y, x + w, y + h, 2 * s, col(0x4D000000)); val cw = 100f / C; val tone = longArrayOf(0xFFFF6B7D, 0xFFFFA24D, 0xFFFFD75E, 0xFF6BE08F, 0xFF5CE1E6, 0xFF6E9BFF, 0xFFB98CFF)
        for (j in 0 until rows) for (i in 0 until C) if (alive[j * C + i]) box(c, x + (i * cw + .5f) * s, y + (7 + j * 4.4f + .4f) * s, x + ((i + 1) * cw - .5f) * s, y + (7 + (j + 1) * 4.4f - .4f) * s, .9f * s, col(tone[j]))
        box(c, x + (pad - padW / 2) * s, y + (HH - 6) * s, x + (pad + padW / 2) * s, y + (HH - 3.6f) * s, 1.2f * s, Color.WHITE); p.color = Color.WHITE; if (by < HH) c.drawCircle(x + bx * s, y + by * s, r * s, p)
        for (i in 0 until lives) { p.color = col(0xFFFF6B7D); c.drawCircle(x + (3 + i * 3.6f) * s, y + 3.4f * s, 1.2f * s, p) }; write(c, "Level $level", x + 97 * s, y + 4.6f * s, 3.2f * s, col(0xCCFFFFFF), true, Paint.Align.RIGHT)
        if (stuck && message.isEmpty()) write(c, "Press OK to start", x + w / 2, y + 52 * s, 4.4f * s, Color.WHITE, true, Paint.Align.CENTER) }
}

class Four(c: Context) : Game(c, "four") {
    override val help = listOf("Left, Right  choose a column", "OK  drop your yellow disc", "Get four in a line to win", "You win a point for each game"); override val live = false; override val ratio = 1.05f; override val scoreName = "Wins"
    private var g = IntArray(42); private var cur = 3; private var busy = false; private var wins = 0; private var line = emptyList<Int>(); private var mine = true
    init { reset() }
    override fun reset() { g = IntArray(42); busy = false; line = emptyList(); cur = 3; score = wins; mine = !mine; if (mine) { busy = true; postDelayed({ reply() }, 500) } }
    private fun row(b: IntArray, c: Int): Int { for (r in 5 downTo 0) if (b[r * 7 + c] == 0) return r; return -1 }
    private fun four(b: IntArray, who: Int): List<Int> { for (r in 0..5) for (q in 0..6) for ((dr, dq) in listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1)) { val e = q + 3 * dq; if (r + 3 * dr > 5 || e !in 0..6) continue; val l = List(4) { (r + it * dr) * 7 + q + it * dq }; if (l.all { b[it] == who }) return l }; return emptyList() }
    private fun rate(b: IntArray): Int { var s = 0; for (r in 0..5) { if (b[r * 7 + 3] == 2) s += 3 else if (b[r * 7 + 3] == 1) s -= 3 }
        for (r in 0..5) for (q in 0..6) for (d in 0..3) { val dr = if (d == 0) 0 else 1; val dq = if (d == 1) 0 else if (d == 3) -1 else 1; if (r + 3 * dr > 5 || q + 3 * dq !in 0..6) continue; var a = 0; var m = 0; for (i in 0..3) { val v = b[(r + i * dr) * 7 + q + i * dq]; if (v == 2) a++ else if (v == 1) m++ }; if (m == 0) s += a * a else if (a == 0) s -= m * m }; return s }
    private val order = intArrayOf(3, 2, 4, 1, 5, 0, 6)
    private fun search(b: IntArray, depth: Int, lo: Int, hi: Int, tv: Boolean): Int { if (four(b, if (tv) 1 else 2).isNotEmpty()) return if (tv) -10000 - depth else 10000 + depth; if (depth == 0) return rate(b); var al = lo; var be = hi; var best = if (tv) -99999 else 99999; var any = false
        for (q in order) { val r = row(b, q); if (r < 0) continue; any = true; b[r * 7 + q] = if (tv) 2 else 1; val v = search(b, depth - 1, al, be, !tv); b[r * 7 + q] = 0; if (tv) { best = max(best, v); al = max(al, v) } else { best = min(best, v); be = min(be, v) }; if (al >= be) break }; return if (any) best else 0 }
    /** Takes a win and blocks one when it sees it, but plays loosely enough that a family can beat it. */
    private fun pick(b: IntArray): Int { val open = order.filter { row(b, it) >= 0 }; val loose = rnd.nextInt(3) == 0
        return open.map { q -> val r = row(b, q); b[r * 7 + q] = 2; val won = four(b, 2).isNotEmpty(); val v = if (won) 99999 else if (loose) rnd.nextInt(60) else search(b, 1, -99999, 99999, false) + rnd.nextInt(30); b[r * 7 + q] = 0; q to v }.maxByOrNull { it.second }?.first ?: 0 }
    private fun reply() { val b = g.copyOf(); Net.bg({ pick(b) }) { r -> r.onSuccess { q -> put(q, 2); busy = false; invalidate() } } }
    private fun put(q: Int, who: Int): Boolean { val r = row(g, q); if (r < 0) return false; g[r * 7 + q] = who; line = four(g, who)
        if (line.isNotEmpty()) { if (who == 1) { wins++; score = wins; end("You win!") } else { score = wins; end("The TV wins", false) }; return false }
        if (g.none { it == 0 }) { end("It's a tie", false); return false }; return true }
    override fun press(k: Int) { when (k) { LEFT -> cur = (cur + 6) % 7; RIGHT -> cur = (cur + 1) % 7; OK, DOWN -> if (!busy && row(g, cur) >= 0 && put(cur, 1)) { busy = true; postDelayed({ reply() }, 450) } } }
    override fun repeats(k: Int) = k == LEFT || k == RIGHT
    override fun board(c: Canvas, x: Float, y: Float, w: Float, h: Float) { val s = min(w / 7, h / 7); val ox = x + (w - s * 7) / 2; val oy = y + s; if (!busy && message.isEmpty()) { p.color = col(0xFFFFD75E); c.drawCircle(ox + (cur + .5f) * s, y + s * .45f, s * .38f, p) }
        box(c, ox - s * .1f, oy, ox + 7 * s + s * .1f, oy + 6 * s, s * .3f, col(0xFF2B62D9)); for (i in 0 until 42) { val a = ox + (i % 7 + .5f) * s; val b = oy + (i / 7 + .5f) * s; p.style = Paint.Style.FILL; p.color = when (g[i]) { 1 -> col(0xFFFFD75E); 2 -> col(0xFFFF5A5A); else -> col(0xFF10244F) }; c.drawCircle(a, b, s * .39f, p); if (i in line) { p.style = Paint.Style.STROKE; p.strokeWidth = s * .08f; p.color = Color.WHITE; c.drawCircle(a, b, s * .36f, p); p.style = Paint.Style.FILL } } }
}

class Memory(c: Context) : Game(c, "memory") {
    override val help = listOf("Arrows  choose a card", "OK  turn it over", "Find all the pairs", "in as few tries as you can"); override val live = false; override val lowWins = true; override val scoreName = "Tries"; override val ratio = 1.32f
    private val faces = listOf("🍎", "🍇", "🍋", "🍓", "🦁", "🐘", "🦋", "🌈", "⭐", "🚗", "🎈", "🎺"); private var deck = faces; private var up = BooleanArray(24); private var done = BooleanArray(24); private var cur = 0; private var first = -1; private var wait = false
    init { reset() }
    override fun reset() { deck = (faces + faces).shuffled(rnd); up = BooleanArray(24); done = BooleanArray(24); cur = 8; first = -1; wait = false }
    override fun repeats(k: Int) = k != OK
    override fun press(k: Int) { when (k) { LEFT -> if (cur % 6 > 0) cur--; RIGHT -> if (cur % 6 < 5) cur++; UP -> if (cur > 5) cur -= 6; DOWN -> if (cur < 18) cur += 6
        OK -> { if (wait || up[cur] || done[cur]) return; up[cur] = true; if (first < 0) { first = cur; return }; score++; val a = first; val b = cur; first = -1
            if (deck[a] == deck[b]) { done[a] = true; done[b] = true; if (done.all { it }) end("Well done!") } else { wait = true; postDelayed({ up[a] = false; up[b] = false; wait = false; invalidate() }, 1000) } } } }
    override fun board(c: Canvas, x: Float, y: Float, w: Float, h: Float) { val gap = w * .02f; val cw = (w - gap * 5) / 6; val ch = (h - gap * 3) / 4
        for (i in 0..23) { val a = x + i % 6 * (cw + gap); val b = y + i / 6 * (ch + gap); val open = up[i] || done[i]; if (i == cur && message.isEmpty()) box(c, a - gap * .45f, b - gap * .45f, a + cw + gap * .45f, b + ch + gap * .45f, gap * 1.5f, col(0xFFFFD75E))
            box(c, a, b, a + cw, b + ch, gap * 1.1f, if (done[i]) col(0xFFBFEBD0) else if (open) Color.WHITE else col(0xFF1C8FA3)); if (open) write(c, deck[i], a + cw / 2, b + ch / 2 + cw * .19f, cw * .52f, Color.BLACK, false, Paint.Align.CENTER) else { p.color = col(0x40FFFFFF); c.drawCircle(a + cw / 2, b + ch / 2, cw * .16f, p) } } }
}
