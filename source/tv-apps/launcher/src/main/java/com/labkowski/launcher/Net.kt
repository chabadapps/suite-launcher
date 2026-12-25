package com.labkowski.launcher

import android.net.Uri
import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object Net {
    val http: OkHttpClient = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    private val pool = Executors.newFixedThreadPool(3)
    val ui = Handler(Looper.getMainLooper())
    fun <T> bg(work: () -> T, done: (Result<T>) -> Unit) { pool.execute { val r = runCatching(work); ui.post { done(r) } } }
    fun call(r: Request): String = http.newCall(r).execute().use { if (!it.isSuccessful) throw HttpError(it.code); it.body!!.string() }
    class HttpError(val code: Int) : IOException("HTTP $code")
}

data class Media(val id: String, val title: String, val sub: String, val ratio: Float, val image: String, val backdrop: String, val progress: Float)

object Photos {
    /** Returns picture addresses for the chosen source. Commons sizes are made by Wikimedia, so 4K originals are never downloaded. */
    fun load(src: String): List<String> = when {
        src.startsWith(Cfg.COMMONS) -> src.removePrefix(Cfg.COMMONS).split('|').let { cs -> var err: Throwable? = null; cs.flatMap { c -> runCatching { commons(c) }.onFailure { err = it }.getOrDefault(emptyList()) }.distinct().also { if (it.isEmpty()) err?.let { e -> throw e } } }
        src == "bing" -> JSONObject(Net.call(Request.Builder().url("https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=en-US").build())).getJSONArray("images").let { a ->
            (0 until a.length()).map { "https://www.bing.com" + a.getJSONObject(it).getString("urlbase") + "_1920x1080.jpg" } }
        src == "custom" -> Cfg.list("customBg")
        else -> emptyList()
    }
    /** Scenery only: leaves out buildings of worship, people, maps and similar pictures that sit in the same collections. */
    private val skip = Regex("church|chapel|kirche|kapelle|cathedral|catedral|\\bdom\\b|abbey|monaster|kloster|eglise|église|iglesia|chiesa|cross\\b|kreuz|crucifix|mosque|temple|shrine|pagoda|buddha|statue|jesus|christ|madonna|cemetery|friedhof|sepulch|people|portrait|woman|women|girl|swim|bikini|nude|map|diagram|panorama of the sun", RegexOption.IGNORE_CASE)
    private fun commons(cat: String): List<String> {
        val out = ArrayList<String>(); var cont = ""
        repeat(4) {
            val u = "https://commons.wikimedia.org/w/api.php?action=query&generator=categorymembers&gcmtitle=" + Uri.encode("Category:$cat") + "&gcmtype=file&gcmlimit=100&prop=imageinfo&iiprop=url%7Csize%7Cmime&iiurlwidth=1920&format=json$cont"
            val o = JSONObject(Net.call(Request.Builder().url(u).header("User-Agent", "TvLauncher/1.0").build()))
            o.optJSONObject("query")?.optJSONObject("pages")?.let { p -> p.keys().forEach { k ->
                val i = p.getJSONObject(k).optJSONArray("imageinfo")?.optJSONObject(0) ?: return@forEach
                val w = i.optInt("width"); val h = i.optInt("height")
                if (i.optString("mime") == "image/jpeg" && w >= 1920 && h > 0 && w.toFloat() / h in 1.3f..2.1f && !skip.containsMatchIn(p.getJSONObject(k).optString("title"))) out += i.getString("thumburl")
            } }
            val c = o.optJSONObject("continue")?.optString("gcmcontinue").orEmpty()
            if (c.isEmpty()) return out
            cont = "&gcmcontinue=" + Uri.encode(c)
        }
        return out
    }
}
