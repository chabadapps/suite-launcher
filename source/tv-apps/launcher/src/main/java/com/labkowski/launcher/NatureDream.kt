package com.labkowski.launcher

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.service.dreams.DreamService
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import coil.imageLoader
import coil.request.ImageRequest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The box's screensaver. */
class NatureDream : DreamService() {
    override fun onAttachedToWindow() { super.onAttachedToWindow(); Cfg.init(this); isInteractive = false; isFullscreen = true; setContentView(SaverView(this)) }
}

/** The same screensaver, started from Customize for a guest who is about to arrive: any button opens the welcome screen. */
class SaverActivity : android.app.Activity() {
    override fun onCreate(b: android.os.Bundle?) { super.onCreate(b); Cfg.init(this); if (!plain) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    /** Opened from the quick menu: any button just goes back, and the box still goes to sleep at its usual time. */
    private val plain get() = intent.getBooleanExtra("plain", false)
    override fun onStart() { super.onStart(); setContentView(SaverView(this, !plain)) }
    override fun onStop() { setContentView(android.view.View(this)); super.onStop() }
    override fun dispatchKeyEvent(e: android.view.KeyEvent): Boolean {
        if (e.keyCode in listOf(android.view.KeyEvent.KEYCODE_VOLUME_UP, android.view.KeyEvent.KEYCODE_VOLUME_DOWN, android.view.KeyEvent.KEYCODE_VOLUME_MUTE)) return super.dispatchKeyEvent(e)
        // Acts when the button is let go, so the same press cannot also close the welcome screen.
        if (e.action == android.view.KeyEvent.ACTION_UP && !isFinishing) { if (!plain) startActivity(android.content.Intent(this, WelcomeActivity::class.java)); finish(); overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out) }
        return true
    }
}

/** Screensaver: the launcher's own nature pictures, drifting slowly, with the time in a corner that changes to avoid burn-in. */
class SaverView(private val ctx: android.content.Context, private val waiting: Boolean = false) : FrameLayout(ctx) {
    /** Waiting for guests can take hours: after a minute it fades to very dim black and white, and nothing bright ever stays in one place. */
    private val veil = android.view.View(ctx).apply { setBackgroundColor(Color.BLACK); alpha = 0f }
    private var night: android.animation.ValueAnimator? = null
    private val dim = Runnable { if (!live) return@Runnable
        val paint = android.graphics.Paint(); val m = android.graphics.ColorMatrix(); setLayerType(LAYER_TYPE_HARDWARE, paint)
        night = android.animation.ValueAnimator.ofFloat(0f, 1f).apply { duration = 8000; addUpdateListener { a -> val t = a.animatedValue as Float; val k = 1 - (1 - TEXT) * t
            m.setSaturation(1 - t); m.postConcat(android.graphics.ColorMatrix().apply { setScale(k, k, k, 1f) }); paint.colorFilter = android.graphics.ColorMatrixColorFilter(m); setLayerPaint(paint); veil.alpha = t * VEIL }; start() } }
    private companion object { const val TEXT = .27f; const val VEIL = .5f; const val WAIT = 60_000L }
    private val root get() = this
    private lateinit var time: TextView
    private var card: android.view.View? = null
    /** Long videos would leave the text in one place, so it also moves by itself. */
    private val shift = object : Runnable { override fun run() { if (!live) return; at++; moveTime(); Net.ui.postDelayed(this, if (waiting) 60_000 else 120_000) } }
    private var shown: ImageView? = null
    private var pics: List<String> = emptyList(); private var at = 0; private var live = false
    private val next = Runnable { show() }
    private val clock = object : Runnable { override fun run() { if (!live) return; Net.ui.removeCallbacks(this); val t = SimpleDateFormat(Cfg.s("timeFmt"), Locale.getDefault()).format(Date())
        time.text = android.text.SpannableString(if (place.isEmpty()) t else "$t\n$place").apply { if (place.isNotEmpty()) setSpan(android.text.style.RelativeSizeSpan(.4f), t.length, length, 0) }; Net.ui.postDelayed(this, 10_000) } }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow(); live = true; setBackgroundColor(Color.BLACK)
        time = TextView(ctx).apply { textSize = 44f; setTextColor(Color.WHITE); typeface = Typeface.create(Typeface.SANS_SERIF, 500, false); setShadowLayer(16f, 0f, 2f, 0xB3000000.toInt()) }
        root.addView(veil, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)); if (waiting) Net.ui.postDelayed(dim, WAIT)
        root.addView(time, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)); card = Stay.card(ctx)?.also { root.addView(it, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.START)) }; clock.run(); Net.ui.postDelayed(shift, if (waiting) 60_000 else 120_000)
        if (Cfg.s("saver").startsWith(Aerials.PREFIX)) { val tv = android.view.TextureView(ctx); root.addView(tv, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            // A still of the ending video covers the gap until the next one has a picture.
            val hold = android.widget.ImageView(ctx).apply { scaleType = android.widget.ImageView.ScaleType.CENTER_CROP; alpha = 0f }; root.addView(hold, 1, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            aerial = AerialPlayer(ctx, tv, Cfg.s("saver").removePrefix(Aerials.PREFIX), { at++; moveTime(); clock.run(); hold.animate().cancel(); hold.animate().alpha(0f).setDuration(1200).withEndAction { hold.setImageDrawable(null) }.start() }, { aerial = null; root.removeView(hold); photos() }, { b -> hold.animate().cancel(); hold.setImageBitmap(b); hold.alpha = 1f }).also { it.start() } } else photos()
    }
    private var aerial: AerialPlayer? = null; private val place get() = Cfg.s("saverText")
    private fun photos() {
        val saved = Cfg.list("photos")
        if (saved.isNotEmpty()) { val last = Cfg.s("lastPhoto"); pics = saved.shuffled().let { if (last in it) listOf(last) + (it - last) else it }; show() }
        else Net.bg({ Photos.load(Cfg.COMMONS + "Featured pictures of mountains") }) { r -> if (live) { pics = r.getOrDefault(emptyList()).shuffled(); show() } }
    }
    override fun onDetachedFromWindow() { live = false; aerial?.stop(); aerial = null; Net.ui.removeCallbacks(next); Net.ui.removeCallbacks(clock); Net.ui.removeCallbacks(shift); Net.ui.removeCallbacks(dim); night?.cancel(); shown?.animate()?.cancel(); super.onDetachedFromWindow() }

    private fun show() {
        Net.ui.removeCallbacks(next); if (!live || pics.isEmpty()) return
        val url = pics[at++ % pics.size]
        ctx.imageLoader.enqueue(ImageRequest.Builder(ctx).data(url).size(1920, 1080).setHeader("User-Agent", "TvLauncher/1.0").memoryCachePolicy(coil.request.CachePolicy.DISABLED)
            .target(onSuccess = { if (live) swap(it) }, onError = { if (live) Net.ui.postDelayed(next, 8000) }).build())
    }
    private fun swap(d: Drawable) {
        val old = shown; val v = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageDrawable(d); alpha = 0f }; shown = v
        root.addView(v, root.indexOfChild(veil), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        v.animate().alpha(1f).setDuration(2000).withEndAction { old?.let { it.animate().cancel(); it.setImageDrawable(null); root.removeView(it) }
            v.animate().scaleX(1.1f).scaleY(1.1f).setInterpolator(LinearInterpolator()).setDuration(32_000).start() }.start()
        moveTime()
        Net.ui.postDelayed(next, 30_000)
    }
    private fun moveTime() {
        val d = resources.displayMetrics.density; fun gap() = ((48 + if (waiting) (0..40).random() - 16 else 0) * d).toInt()
        time.layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, listOf(Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.END, Gravity.TOP or Gravity.END, Gravity.TOP or Gravity.START)[at % 4]).apply { setMargins(gap(), gap(), gap(), gap()) }
        card?.layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, listOf(Gravity.TOP or Gravity.END, Gravity.TOP or Gravity.START, Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.END)[at % 4]).apply { setMargins(gap(), gap(), gap(), gap()) }
    }
}
