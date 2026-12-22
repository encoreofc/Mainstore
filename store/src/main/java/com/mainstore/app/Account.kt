package com.mainstore.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val WEB_CLIENT_ID = "28898256361-psbg48j1serpi6ns4tnq9dtc7u1e2klh.apps.googleusercontent.com"

class ApiError(val code: String, id: String) : IllegalStateException(id)

object Session {
    private fun prefs(c: Context) = c.getSharedPreferences("session", 0)
    fun access(c: Context): String? = prefs(c).getString("access", null)
    /** Last known account data, so the screen does not start empty. */
    fun cached(c: Context, key: String): JSONObject? = prefs(c).getString(key, null)?.let { runCatching { JSONObject(it) }.getOrNull() }
    fun keep(c: Context, key: String, j: JSONObject) = prefs(c).edit().putString(key, j.toString()).apply()
    fun clear(c: Context) = prefs(c).edit().clear().apply()
    fun save(c: Context, j: JSONObject) = prefs(c).edit().putString("access", j.getString("access_token")).putString("refresh", j.getString("refresh_token")).apply()

    private fun send(method: String, path: String, token: String?, body: JSONObject?): Pair<Int, JSONObject> {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15000
            c.readTimeout = 15000
            token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
            body?.let { c.doOutput = true; c.outputStream.use { out -> out.write(it.toString().toByteArray()) } }
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to JSONObject(text.ifEmpty { "{}" })
        } finally { c.disconnect() }
    }

    /** Blocking. Renews an expired token once. */
    @Synchronized
    fun call(c: Context, method: String, path: String, body: JSONObject? = null): JSONObject {
        var result = send(method, path, access(c), body)
        val refresh = prefs(c).getString("refresh", null)
        if (result.first == 401 && refresh != null) {
            val renewed = send("POST", "/auth/refresh", null, JSONObject().put("refresh_token", refresh))
            if (renewed.first == 200) { save(c, renewed.second); result = send(method, path, access(c), body) }
            else if (renewed.first == 401) clear(c)
        }
        if (result.first !in 200..299) throw ApiError(result.second.s("error"), result.second.s("id"))
        return result.second
    }
}

/** Only the server's random reference is shown; the cause stays in the server log. */
private fun reference(e: Exception) = (e as? ApiError)?.message?.takeIf { it.isNotBlank() }?.let { "\nError ID: $it" }.orEmpty()

@Composable
private fun Line(icon: ImageVector?, text: String, color: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().tap(RoundedCornerShape(16.dp), onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 14.dp).size(22.dp), tint = color)
        Text(text, Modifier.weight(1f), color = color, style = MaterialTheme.typography.titleMedium)
        Icon(Glyph.next, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }

@Composable
fun ProfilePage(open: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(Session.cached(context, "me")) }
    var apps by remember { mutableStateOf(Session.cached(context, "apps")?.list("apps").orEmpty()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    fun run(work: suspend () -> Unit) = scope.launch {
        busy = true
        message = ""
        try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            message = "Something went wrong. Try again." + reference(e)
        }
        busy = false
    }
    suspend fun refresh() {
        if (Session.access(context) == null) { user = null; apps = emptyList(); return }
        val me = withContext(Dispatchers.IO) { Session.call(context, "GET", "/me") }
        Session.keep(context, "me", me)
        user = me
        val mine = withContext(Dispatchers.IO) { Session.call(context, "GET", "/me/apps") }
        Session.keep(context, "apps", mine)
        apps = mine.list("apps")
    }
    // Quiet update on entry: saved data stays on screen, and nothing is disabled meanwhile.
    LaunchedEffect(Unit) {
        try { refresh() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            if (Session.access(context) == null) { user = null; apps = emptyList() }
            else if (user == null) message = "Something went wrong. Try again." + reference(e)
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 40.dp), Arrangement.spacedBy(18.dp)) {
        Text("Account", style = MaterialTheme.typography.displaySmall)
        val u = user
        if (u == null && Session.access(context) != null && message.isEmpty()) {
            SkeletonRows(2)
        } else if (u == null) {
            Column(Modifier.fillMaxWidth().panel().padding(24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
                Text("Sign in to Mainstore", style = MaterialTheme.typography.titleLarge)
                Text("Keep your apps together and write reviews. You can browse and download without it.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Box(Modifier.fillMaxWidth().tap(CircleShape, !busy) {
                    run {
                        val request = GetCredentialRequest.Builder().addCredentialOption(GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID).build()).build()
                        val credential = CredentialManager.create(context).getCredential(context, request).credential
                        val body = JSONObject().put("id_token", GoogleIdTokenCredential.createFrom(credential.data).idToken)
                        Session.save(context, withContext(Dispatchers.IO) { Session.call(context, "POST", "/auth/google", body) })
                        refresh()
                    }
                }.background(MaterialTheme.colorScheme.onBackground).height(54.dp), Alignment.Center) {
                    Text(if (busy) "Please wait…" else "Continue with Google", color = MaterialTheme.colorScheme.background,
                        style = MaterialTheme.typography.titleMedium)
                }
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
        } else {
            Row(Modifier.fillMaxWidth().panel().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(u.s("picture").ifEmpty { null }, null,
                    Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer))
                Column(Modifier.padding(start = 16.dp)) {
                    Text(u.s("name"), style = MaterialTheme.typography.titleLarge)
                    Text(u.s("email"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("My apps", style = MaterialTheme.typography.titleLarge)
            Column(Modifier.fillMaxWidth().panel().padding(vertical = 4.dp)) {
                if (apps.isEmpty()) Text("Apps you get while signed in appear here.", Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                apps.forEach { a -> Line(null, a.s("name")) { open(a.s("id")) } }
            }
            Column(Modifier.fillMaxWidth().panel().padding(vertical = 4.dp)) {
                Line(Glyph.signOut, "Sign out") {
                    if (!busy) run { withContext(Dispatchers.IO) { runCatching { Session.call(context, "POST", "/auth/logout") } }; Session.clear(context); refresh() }
                }
                Line(Glyph.trash, "Delete account", MaterialTheme.colorScheme.error) { confirm = true }
            }
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
        }
        Text("Appearance", style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth().panel().padding(12.dp), Arrangement.spacedBy(8.dp)) {
            listOf("System", "Light", "Dark").forEachIndexed { i, name ->
                Capsule(name, Modifier.weight(1f), filled = Appearance.mode == i) {
                    Appearance.mode = i
                    context.getSharedPreferences("ui", 0).edit().putInt("theme", i).apply()
                }
            }
        }
        LegalLinks()
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Delete account?") },
        text = { Text("Your reviews and download history are removed. Apps you publish are taken out of the store. This cannot be undone.") },
        confirmButton = { TextButton({ confirm = false; run { withContext(Dispatchers.IO) { Session.call(context, "DELETE", "/me") }; Session.clear(context); refresh() } }) { Text("Delete") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } })
}
