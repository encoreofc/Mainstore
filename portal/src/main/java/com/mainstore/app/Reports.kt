package com.mainstore.app

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun Reports(reason: String, busy: Boolean, go: (suspend () -> Unit) -> Unit) {
    val c = LocalContext.current
    var list by remember { mutableStateOf(emptyList<JSONObject>()) }
    var sure by remember { mutableStateOf("") }
    suspend fun fetch() { list = Session.call(c, "GET", "/admin/reports").list("reports") }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { fetch() } } }
    if (list.isNotEmpty()) Text("Reports", style = MaterialTheme.typography.titleLarge)
    list.forEach { r ->
        val id = r.s("id")
        val app = r.s("target_type") == "app"
        fun close() = go { Session.call(c, "POST", "/admin/reports/$id"); fetch() }
        Panel {
            Text(if (app) "App report" else "Review report", style = MaterialTheme.typography.titleMedium)
            Text(r.s("reason"))
            Text("ID ${r.s("target_id")}", style = MaterialTheme.typography.bodySmall)
            Capsule("Dismiss", enabled = !busy) { close() }
            // Two taps, so that nothing is removed by accident.
            Capsule(if (sure == id) "Tap again to remove" else if (app) "Remove app" else "Delete review",
                enabled = !busy && (!app || reason.isNotBlank())) {
                if (sure != id) { sure = id } else go {
                    if (app) Session.call(c, "POST", "/admin/remove", JSONObject().put("app_id", r.s("target_id")).put("reason", reason))
                    else Session.call(c, "DELETE", "/admin/reviews/${r.s("target_id")}")
                    Session.call(c, "POST", "/admin/reports/$id")
                    fetch()
                }
                Unit
            }
        }
    }
}
