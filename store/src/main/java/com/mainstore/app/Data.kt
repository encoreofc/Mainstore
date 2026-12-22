package com.mainstore.app

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

const val BASE = "https://mainstore.jahidhasanofficial397.workers.dev"

fun JSONObject.s(key: String) = if (isNull(key)) "" else optString(key)
fun JSONObject.list(key: String) = optJSONArray(key)?.let { a -> List(a.length()) { a.getJSONObject(it) } }.orEmpty()
fun JSONObject.strings(key: String) = optJSONArray(key)?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()

sealed interface Load {
    data object Busy : Load
    data class Done(val json: JSONObject) : Load
    data class Failed(val id: String) : Load
}

class StoreViewModel : ViewModel() {
    val pages = mutableStateMapOf<String, Load>()

    fun load(path: String, force: Boolean = false) {
        if (!force && pages[path].let { it is Load.Done || it is Load.Busy }) return
        pages[path] = Load.Busy
        viewModelScope.launch { pages[path] = withContext(Dispatchers.IO) { fetch(path) } }
    }

    private fun fetch(path: String): Load = try {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 15000
        try {
            val ok = c.responseCode in 200..299
            val text = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (ok) Load.Done(JSONObject(text)) else Load.Failed(JSONObject(text).s("id"))
        } finally { c.disconnect() }
    } catch (e: Exception) { Load.Failed("offline") }
}
