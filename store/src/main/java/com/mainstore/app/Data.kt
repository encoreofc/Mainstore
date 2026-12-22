package com.mainstore.app

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

const val BASE = "https://mainstore.jahidhasanofficial397.workers.dev"
private const val FRESH_MS = 5 * 60_000L

fun JSONObject.s(key: String) = if (isNull(key)) "" else optString(key)
fun JSONObject.list(key: String) = optJSONArray(key)?.let { a -> List(a.length()) { a.getJSONObject(it) } }.orEmpty()
fun JSONObject.strings(key: String) = optJSONArray(key)?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()

sealed interface Load {
    data object Busy : Load
    data class Done(val json: JSONObject) : Load
    data class Failed(val id: String) : Load
}

/**
 * Saved copy first, network second. A page that has been seen once opens at once and
 * updates quietly; it is asked for again only after a few minutes, which also keeps
 * the number of server requests low.
 */
class StoreViewModel(app: Application) : AndroidViewModel(app) {
    val pages = mutableStateMapOf<String, Load>()
    val reviews = mutableStateMapOf<String, List<JSONObject>>()
    var updatesAt = 0L
    private val fetched = HashMap<String, Long>()
    private val running = HashSet<String>()
    private val folder = File(app.cacheDir, "pages").apply { mkdirs() }

    init {
        listOf("/categories", "/apps?type=app&sort=top").forEach(::restore)
        load("/config")
        load("/today")
    }

    /** What a list already told us about an app, to draw its page header immediately. */
    fun card(id: String): JSONObject? = pages.values.asSequence().filterIsInstance<Load.Done>()
        .flatMap { (it.json.list("apps") + it.json.list("new")).asSequence() }.firstOrNull { it.s("id") == id }

    fun load(path: String, force: Boolean = false) {
        restore(path)
        val last = fetched[path]
        if (!force && last != null && SystemClock.elapsedRealtime() - last < FRESH_MS) return
        if (!running.add(path)) return
        if (pages[path] !is Load.Done) pages[path] = Load.Busy
        viewModelScope.launch {
            // With nothing to show yet, try twice more before saying so.
            val blank = pages[path] !is Load.Done
            val (result, code) = withContext(Dispatchers.IO) {
                var got = fetch(path)
                var tries = 0
                while (blank && got.first is Load.Failed && got.second != 404 && tries < 2) { delay(1500L * ++tries); got = fetch(path) }
                got
            }
            running.remove(path)
            when {
                result is Load.Done -> {
                    fetched[path] = SystemClock.elapsedRealtime()
                    pages[path] = result
                    if (keeps(path)) withContext(Dispatchers.IO) { runCatching { file(path).writeText(result.json.toString()) } }
                }
                // Removed from the store: forget the saved copy too.
                code == 404 -> { file(path).delete(); pages[path] = result }
                pages[path] !is Load.Done -> pages[path] = result
            }
        }
    }

    private fun keeps(path: String) = !path.startsWith("/search")
    private fun file(path: String) = File(folder, URLEncoder.encode(path, "UTF-8"))

    private fun restore(path: String) {
        if (pages[path] != null || !keeps(path)) return
        runCatching { JSONObject(file(path).readText()) }.onSuccess { pages[path] = Load.Done(it) }
    }

    private fun fetch(path: String): Pair<Load, Int> = try {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 15000
        try {
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val result = if (code in 200..299) Load.Done(JSONObject(text)) else Load.Failed(JSONObject(text).s("id"))
            result to code
        } finally { c.disconnect() }
    } catch (e: Exception) { Load.Failed("offline") to 0 }
}
