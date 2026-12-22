package com.mainstore.app

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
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

object Session {
    private fun prefs(c: Context) = c.getSharedPreferences("session", 0)
    fun access(c: Context): String? = prefs(c).getString("access", null)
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
        check(result.first in 200..299) { result.second.s("id") }
        return result.second
    }
}

@Composable
fun ProfilePage(open: (String) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf<JSONObject?>(null) }
    var apps by remember { mutableStateOf(emptyList<JSONObject>()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    fun run(work: suspend () -> Unit) = scope.launch {
        busy = true
        message = ""
        try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) { message = "Something went wrong. Try again." }
        busy = false
    }
    suspend fun refresh() {
        if (Session.access(context) == null) { user = null; apps = emptyList(); return }
        user = withContext(Dispatchers.IO) { Session.call(context, "GET", "/me") }
        apps = withContext(Dispatchers.IO) { Session.call(context, "GET", "/me/apps") }.list("apps")
    }
    LaunchedEffect(Unit) { run { refresh() } }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(14.dp)) {
        TextButton(back) { Text("Done") }
        Text("Account", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        val u = user
        if (u == null) {
            Text("Sign in to keep your apps together and write reviews. You can browse and download without it.")
            Button(enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), onClick = {
                run {
                    val request = GetCredentialRequest.Builder().addCredentialOption(GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID).build()).build()
                    val credential = CredentialManager.create(context).getCredential(context, request).credential
                    val body = JSONObject().put("id_token", GoogleIdTokenCredential.createFrom(credential.data).idToken)
                    Session.save(context, withContext(Dispatchers.IO) { Session.call(context, "POST", "/auth/google", body) })
                    refresh()
                }
            }) { Text("Continue with Google") }
        } else {
            Text(u.s("name"), style = MaterialTheme.typography.titleLarge)
            Text(u.s("email"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("My apps", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (apps.isEmpty()) Text("Apps you get while signed in appear here.")
            apps.forEach { a -> Text(a.s("name"), Modifier.fillMaxWidth().clickable { open(a.s("id")) }.padding(vertical = 10.dp)) }
            OutlinedButton(enabled = !busy, onClick = {
                run { withContext(Dispatchers.IO) { runCatching { Session.call(context, "POST", "/auth/logout") } }; Session.clear(context); refresh() }
            }) { Text("Sign out") }
            TextButton({ confirm = true }) { Text("Delete account", color = MaterialTheme.colorScheme.error) }
        }
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Delete account?") },
        text = { Text("Your reviews and app list are removed. This cannot be undone.") },
        confirmButton = { TextButton({ confirm = false; run { withContext(Dispatchers.IO) { Session.call(context, "DELETE", "/me") }; Session.clear(context); refresh() } }) { Text("Delete") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } })
}
