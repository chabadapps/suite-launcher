package com.labkowski.launcher

import android.content.Context
import android.graphics.Bitmap
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.InputStream

/** Apple's own list of Apple TV "Aerial" videos, streamed straight from Apple. */
object Aerials {
    class Clip(val place: String, val url: String)
    const val PREFIX = "apple:"
    private const val LIST = "https://sylvan.apple.com/Aerials/resources-16.tar"

    /** Bright, colourful daytime and underwater scenes, picked by measuring a frame of every video and then by eye. */
    private val VIBRANT = setOf(
        "DL_B002_C011_SDR_20191122_SDR_2K_HEVC.mov",
        "CR_A009_C007_SDR_20191113_SDR_2K_HEVC.mov",
        "PA_A002_C009_SDR_20190730_ALT01_SDR_2K_HEVC.mov",
        "MEX_A006_C008_SDR_20190923_SDR_2K_HEVC.mov",
        "comp_LW_L001_C003__PSNK_DENOISE_v04_SDR_PS_FINAL_20180803_SDR_2K_HEVC.mov",
        "BO_A012_C031_SDR_20190726_SDR_2K_HEVC.mov",
        "FK_U009_C004_SDR_20191220_SDR_2K_HEVC.mov",
        "comp_LW_L001_C006_PSNK_DENOISE_v02_SDR_PS_FINAL_20180709_SDR_2K_HEVC.mov",
        "g201_WH_D004_L014_SDR_20191031_SDR_2K_HEVC.mov",
        "PA_A004_C003_SDR_20190719_SDR_2K_HEVC.mov",
        "comp_CH_C002_C005_PSNK_v05_SDR_PS_FINAL_20180709_SDR_2K_HEVC.mov",
        "g201_CA_A016_C002_SDR_20191114_SDR_2K_HEVC.mov",
        "comp_GL_G004_C010_PSNK_v04_SDR_PS_FINAL_20180709_SDR_2K_HEVC.mov",
        "PA_A010_C007_SDR_20190717_SDR_2K_HEVC.mov",
        "g201_AK_A003_C014_SDR_20191113_SDR_2K_HEVC.mov",
        "I003_C015_SDR_2K_HEVC.mov",
        "P001_C005_UHD_SDR_2K_HEVC.mov",
        "RS_A008_C010_SDR_20191218_SDR_2K_HEVC.mov",
        "comp_DB_D001_C005_COMP_PSNK_v12_SDR_PS_20180912_SDR_2K_HEVC.mov",
        "P005_C002_UHD_SDR_2K_HEVC.mov",
        "BO_A014_C008_SDR_20190719_SDR_2K_HEVC.mov",
        "comp_GL_G010_C006_PSNK_NOSUN_v12_SDR_PS_FINAL_20180709_SDR_2K_HEVC.mov",
        "comp_HK_H004_C008_PSNK_v19_SDR_PS_20180914_SDR_2K_HEVC.mov",
        "BO_A014_C023_SDR_20190717_F240F3709_SDR_2K_HEVC.mov",
        "comp_L012_c002_PS_v01_SDR_PS_20180925_SDR_2K_HEVC.mov",
        "BO_A018_C029_SDR_20190812_SDR_2K_HEVC.mov",
        "S006_C007_SDR_2K_HEVC.mov",
        "G009_C014_UHD_SDR_2K_HEVC.mov",
        "comp_C001_C005_PS_v01_SDR_PS_20180925_SDR_2K_HEVC.mov",
        "comp_CH_C007_C011_PSNK_v02_SDR_PS_FINAL_20180709_SDR_2K_HEVC.mov",
        "I005_C008_CROP_SDR_2K_HEVC.mov",
        "Y011_C008_SDR_2K_HEVC.mov",
        "comp_DB_D002_C003_PSNK_v04_SDR_PS_20180914_SDR_2K_HEVC.mov",
        "comp_LA_A008_C004_ALTB_ED_FROM_FLAME_RETIME_v46_SDR_PS_20180917_SDR_2K_HEVC.mov")
    fun saved(kind: String) = Cfg.list("aerials").mapNotNull { l -> val p = l.split('|'); if (p.size == 3 && (kind == "all" || kind == "vibrant" && p[1].substringAfterLast('/') in VIBRANT || kind in p[2])) Clip(p[0], p[1]) else null }
    fun refresh() {
        val json = Net.http.newCall(Request.Builder().url(LIST).header("User-Agent", "TvLauncher/1.0").build()).execute().use { r -> if (!r.isSuccessful) throw Net.HttpError(r.code); fromTar(r.body!!.byteStream(), "entries.json") }
        val a = JSONObject(json).getJSONArray("assets")
        val lines = (0 until a.length()).map { a.getJSONObject(it) }.filter { it.has("url-1080-SDR") }.map { it.optString("accessibilityLabel").replace('|', ' ') + "|" + it.getString("url-1080-SDR") + "|" + (it.optJSONArray("categories")?.join(",") ?: "") }
        if (lines.isNotEmpty()) Cfg.quiet("aerials", lines.joinToString("\n"))
    }
    /** The list comes inside an uncompressed tar: 512-byte headers, each followed by the file padded to 512. */
    private fun fromTar(s: InputStream, want: String): String {
        fun read(n: Int): ByteArray { val b = ByteArray(n); var i = 0; while (i < n) { val r = s.read(b, i, n - i); if (r < 0) throw java.io.EOFException(); i += r }; return b }
        while (true) {
            val h = read(512); val name = String(h, 0, 100).trimEnd('\u0000'); if (name.isEmpty()) throw NoSuchElementException(want)
            val size = String(h, 124, 12).trim('\u0000', ' ').toInt(8); val body = read(size); read((512 - size % 512) % 512)
            if (name.removePrefix("./") == want) return String(body)
        }
    }
}

/** Plays Aerials one after another. Watched videos are kept on the box (up to 4 GB) so they are not downloaded again. */
@OptIn(UnstableApi::class)
class AerialPlayer(private val ctx: Context, val view: TextureView, private val kind: String, private val onFrame: (Aerials.Clip) -> Unit, private val onFail: () -> Unit, private val onHold: (Bitmap) -> Unit = {}) {
    companion object {
        private var cache: SimpleCache? = null
        private fun cache(c: Context) = cache ?: SimpleCache(File(c.applicationContext.cacheDir, "aerial"), LeastRecentlyUsedCacheEvictor(4L shl 30), StandaloneDatabaseProvider(c.applicationContext)).also { cache = it }
        private var lastUrl = ""; private var lastPos = 0L
    }
    private var player: ExoPlayer? = null
    private var clips: List<Aerials.Clip> = emptyList(); private var at = 0; private var errors = 0; private var live = false

    fun start() {
        if (live) return; live = true
        clips = Aerials.saved(kind).shuffled()
        if (clips.isNotEmpty()) { clips.firstOrNull { it.url == lastUrl }?.let { c -> clips = listOf(c) + (clips - c) }; begin() }
        else Net.bg({ Aerials.refresh() }) { r -> r.onFailure { android.util.Log.w("SuiteLauncher", "aerial list", it) }; if (live) { clips = Aerials.saved(kind).shuffled(); if (clips.isEmpty()) { live = false; onFail() } else begin() } }
    }
    private fun begin() {
        val http = CacheDataSource.Factory().setCache(cache(ctx)).setUpstreamDataSourceFactory(DefaultHttpDataSource.Factory().setUserAgent("TvLauncher/1.0")).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        // Small buffers: this box has little memory to spare.
        val load = DefaultLoadControl.Builder().setBufferDurationsMs(8_000, 15_000, 1_000, 2_000).setTargetBufferBytes(24 shl 20).setPrioritizeTimeOverSizeThresholds(false).build()
        player = ExoPlayer.Builder(ctx).setMediaSourceFactory(DefaultMediaSourceFactory(http)).setLoadControl(load).build().apply {
            trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true).build()
            setVideoTextureView(view)
            addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() { errors = 0; reveal(at, 0) }
                override fun onPlaybackStateChanged(s: Int) { if (s == Player.STATE_ENDED) next() }
                override fun onPlayerError(e: PlaybackException) { android.util.Log.w("SuiteLauncher", "aerial", e); at++; if (++errors >= 3) { stop(); onFail() } else Net.ui.postDelayed({ if (live) play(0) }, 3000) }
            })
        }
        shown = -1; switching = false; play(if (clips[0].url == lastUrl) lastPos else 0); Net.ui.removeCallbacks(watch); Net.ui.postDelayed(watch, 200)
    }
    /** Shortly before a video ends, a still of it covers the screen while the next one loads underneath, so there is no black gap. */
    private var switching = false
    private val watch = object : Runnable { override fun run() { if (!live) return
        player?.let { if (!switching && it.isPlaying && it.duration > 0 && it.duration - it.currentPosition < 1500) next() }; Net.ui.postDelayed(this, 200) } }
    private fun next() { if (!live) return; if (!switching) frame(1920, 1080)?.let(onHold); switching = true; at++; play(0) }
    /** Some videos open on black: wait for a real picture before the still fades away. */
    private fun reveal(n: Int, tries: Int) { if (!live || n != at) return
        val b = frame(16, 9); var sum = 0; if (b != null) for (y in 0 until 9) for (x in 0 until 16) { val c = b.getPixel(x, y); sum += (c shr 16 and 255) + (c shr 8 and 255) + (c and 255) }
        if (b != null && sum < 16 * 9 * 3 * 12 && tries < 40) { Net.ui.postDelayed({ reveal(n, tries + 1) }, 100); return }
        if (shown != n) { shown = n; onFrame(clips[n % clips.size]) }; switching = false }
    private var shown = -1
    private fun play(pos: Long) { val c = clips[at % clips.size]; lastUrl = c.url; player?.apply { setMediaItem(MediaItem.fromUri(c.url), pos); prepare(); playWhenReady = true } }
    fun frame(w: Int, h: Int): Bitmap? = if (player != null && errors == 0 && view.isAvailable) view.getBitmap(w, h) else null
    fun stop() { live = false; Net.ui.removeCallbacks(watch); player?.let { lastPos = it.currentPosition; it.release() }; player = null }
}
