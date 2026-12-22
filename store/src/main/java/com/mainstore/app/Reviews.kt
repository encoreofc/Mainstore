package com.mainstore.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
private fun starTint(on: Boolean) = MaterialTheme.colorScheme.onSurface.copy(alpha = if (on) 1f else .2f)

@Composable
private fun Stars(n: Int) = Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
    repeat(5) { Icon(Glyph.star, if (it == 0) "$n of 5 stars" else null, Modifier.size(14.dp), tint = starTint(it < n)) }
}

@Composable
fun Reviews(vm: StoreViewModel, app: JSONObject) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val id = app.s("id")
    val signedIn = Session.access(context) != null
    var sort by remember { mutableStateOf("new") }
    val key = "$id/$sort/$signedIn"
    val list = vm.reviews[key]
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf<Pair<String, String>?>(null) }
    var voted by remember { mutableStateOf(setOf<String>()) }
    var more by remember(key) { mutableStateOf((list?.size ?: 0) % 20 == 0) }

    fun run(work: suspend () -> Unit) = scope.launch {
        busy = true
        error = ""
        try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            error = when ((e as? ApiError)?.code) {
                "install_first" -> "Download this app from Mainstore while signed in to rate it."
                "own_app" -> "You can’t rate your own app."
                else -> "Something went wrong" + (e as? ApiError)?.message?.takeIf { it.isNotBlank() }?.let { ". Error ID: $it" }.orEmpty()
            }
        }
        busy = false
    }
    suspend fun send(method: String, path: String, body: JSONObject? = null) =
        withContext(Dispatchers.IO) { Session.call(context, method, path, body) }
    suspend fun fetch(page: Int) {
        val got = send("GET", "/apps/$id/reviews?sort=$sort&page=$page").list("reviews")
        vm.reviews[key] = if (page == 1) got else vm.reviews[key].orEmpty() + got
        more = got.size == 20
    }
    fun changed() {
        vm.reviews.keys.filter { it.startsWith("$id/") }.forEach { vm.reviews.remove(it) }
        vm.load("/apps/$id", true)
    }
    LaunchedEffect(key, list == null) { if (list == null) run { fetch(1) } }

    val mine = list?.firstOrNull { it.optBoolean("mine") }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        SectionHead("Ratings and reviews")
        val total = app.optInt("rating_count")
        if (total > 0) Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(app.s("rating"), fontSize = 52.sp, fontWeight = FontWeight.Bold)
                Text("$total ratings", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Column(Modifier.weight(1f).padding(start = 20.dp)) {
                (5 downTo 1).forEach { n ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$n", Modifier.width(16.dp), style = MaterialTheme.typography.labelSmall)
                        LinearProgressIndicator(
                            progress = { (app.optJSONObject("stars")?.optInt("$n") ?: 0).toFloat() / total },
                            modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape),
                            trackColor = colors.secondaryContainer)
                    }
                }
            }
        } else Text("No ratings yet", color = colors.onSurfaceVariant)

        if (!signedIn) Text("Sign in from Account to write a review.", color = colors.onSurfaceVariant)
        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Capsule(if (mine == null) "Write a review" else "Edit your review", enabled = !busy) { writing = true }
            if (mine != null) Capsule("Delete", enabled = !busy) { deleting = true }
        }
        if (error.isNotEmpty()) Text(error, color = colors.error)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Capsule("Newest", filled = sort == "new") { sort = "new" }
            Capsule("Most helpful", filled = sort == "helpful") { sort = "helpful" }
        }
        list.orEmpty().forEach { r ->
            val rid = r.s("id")
            HorizontalDivider(color = colors.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(r.s("picture").ifEmpty { null }, null,
                    Modifier.size(32.dp).clip(CircleShape).background(colors.secondaryContainer))
                Text(r.s("name"), Modifier.padding(start = 10.dp), fontWeight = FontWeight.SemiBold)
            }
            Stars(r.optInt("stars"))
            if (r.s("body").isNotEmpty()) Text(r.s("body"))
            if (r.s("reply").isNotEmpty()) Column(Modifier.padding(start = 16.dp)) {
                Text("Developer reply", fontWeight = FontWeight.SemiBold)
                Text(r.s("reply"), color = colors.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${r.optInt("helpful")} found this helpful", Modifier.weight(1f),
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                if (signedIn && !r.optBoolean("mine")) {
                    TextButton({ run { send("POST", "/reviews/$rid/helpful"); voted = voted + rid; fetch(1) } },
                        enabled = !busy && rid !in voted) { Text("Helpful") }
                    TextButton({ reporting = "review" to rid }) { Text("Report") }
                }
            }
        }
        if (more && !list.isNullOrEmpty()) Capsule("More reviews", enabled = !busy) { run { fetch(list.size / 20 + 1) } }
        if (signedIn) TextButton({ reporting = "app" to id }) { Text("Report this app") }
    }

    if (writing) {
        var rating by remember { mutableIntStateOf(mine?.optInt("stars") ?: 0) }
        var text by remember { mutableStateOf(mine?.s("body").orEmpty()) }
        AlertDialog(onDismissRequest = { writing = false }, title = { Text("Your review") },
            text = {
                Column {
                    Row {
                        (1..5).forEach { n ->
                            Icon(Glyph.star, "$n stars", Modifier.tap(CircleShape) { rating = n }.padding(8.dp).size(30.dp), tint = starTint(n <= rating))
                        }
                    }
                    OutlinedTextField(text, { text = it.take(1000) }, label = { Text("Comment (optional)") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton({
                    writing = false
                    run { send("PUT", "/apps/$id/review", JSONObject().put("stars", rating).put("body", text.trim())); changed() }
                }, enabled = rating > 0) { Text("Post") }
            },
            dismissButton = { TextButton({ writing = false }) { Text("Cancel") } })
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, title = { Text("Delete your review?") },
        confirmButton = { TextButton({ deleting = false; run { send("DELETE", "/apps/$id/review"); changed() } }) { Text("Delete") } },
        dismissButton = { TextButton({ deleting = false }) { Text("Cancel") } })
    reporting?.let { (type, target) ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { reporting = null }, title = { Text("Report $type") },
            text = { OutlinedTextField(reason, { reason = it.take(1000) }, label = { Text("What is wrong?") }, minLines = 3) },
            confirmButton = {
                TextButton({
                    reporting = null
                    run {
                        send("POST", "/reports", JSONObject().put("target_type", type).put("target_id", target).put("reason", reason.trim()))
                        Toast.makeText(context, "Report sent", Toast.LENGTH_SHORT).show()
                    }
                }, enabled = reason.isNotBlank()) { Text("Send") }
            },
            dismissButton = { TextButton({ reporting = null }) { Text("Cancel") } })
    }
}
