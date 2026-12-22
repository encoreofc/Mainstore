package com.mainstore.app

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.*
import org.json.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class Portal : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        setContent { MainstoreTheme { Surface(color = MaterialTheme.colorScheme.background) { Consent { Home() } } } }
    }
}

private fun json(vararg p: Pair<String, Any>) = JSONObject().apply { p.forEach { put(it.first, it.second) } }
private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

private fun raw(c: Context, method: String, path: String, data: ByteArray): JSONObject {
    val h = URL(BASE + path).openConnection() as HttpURLConnection
    h.requestMethod = method
    h.setRequestProperty("Authorization", "Bearer ${Session.access(c)}")
    h.setRequestProperty("Content-Type", "application/octet-stream")
    h.doOutput = true
    h.setFixedLengthStreamingMode(data.size)
    h.outputStream.use { it.write(data) }
    val ok = h.responseCode in 200..299
    val j = JSONObject((if (ok) h.inputStream else h.errorStream).bufferedReader().use { it.readText() })
    if (!ok) throw ApiError(j.s("error"), j.s("id"))
    return j
}

/** Copies a stream to a private file and returns its SHA-256. */
private fun save(from: java.io.InputStream, to: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    from.use { i -> to.outputStream().use { o ->
        val b = ByteArray(65536)
        while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n); o.write(b, 0, n) }
    } }
    return hex(md.digest())
}

@Suppress("DEPRECATION")
private fun inspect(c: Context, f: File) = c.packageManager.getPackageArchiveInfo(f.path,
    PackageManager.GET_PERMISSIONS or if (android.os.Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES)
    ?: error("bad_apk")

private fun upload(c: Context, app: JSONObject, uri: Uri, notes: String) {
    val f = File(c.cacheDir, "up.apk")
    val sha = save(c.contentResolver.openInputStream(uri)!!, f)
    val p = inspect(c, f)
    if (p.packageName != app.s("package")) throw ApiError("package_mismatch", "local")
    val v = Session.call(c, "POST", "/dev/uploads", json("app_id" to app.s("id"), "version_code" to PackageInfoCompat.getLongVersionCode(p),
        "version_name" to (p.versionName ?: "1"), "size" to f.length(), "sha256" to sha, "notes" to notes,
        "min_sdk" to (p.applicationInfo?.minSdkVersion ?: 26)))
    val parts = JSONArray()
    f.inputStream().use { input ->
        for (n in 1..v.getInt("parts")) {
            val buf = ByteArray(minOf(v.getLong("part_size"), f.length() - (n - 1) * v.getLong("part_size")).toInt())
            java.io.DataInputStream(input).readFully(buf)
            if (n % 20 == 0) Session.call(c, "GET", "/me")
            parts.put(raw(c, "PUT", "/dev/uploads/${v.s("version_id")}/parts/$n", buf))
        }
    }
    Session.call(c, "POST", "/dev/uploads/${v.s("version_id")}/complete", json("parts" to parts))
}

/** Downloads a waiting APK, reads it on this phone and reports what is inside. */
@Suppress("DEPRECATION")
private fun scan(c: Context, id: String): String {
    Session.call(c, "GET", "/me")
    val h = URL("$BASE/admin/versions/$id/apk").openConnection() as HttpURLConnection
    h.setRequestProperty("Authorization", "Bearer ${Session.access(c)}")
    val f = File(c.cacheDir, "check.apk")
    val sha = save(h.inputStream, f)
    val p = inspect(c, f)
    val cert = if (android.os.Build.VERSION.SDK_INT >= 28) p.signingInfo!!.apkContentsSigners[0] else p.signatures!![0]
    val perms = p.requestedPermissions?.toList().orEmpty()
    Session.call(c, "POST", "/admin/checks", json("version_id" to id, "package" to p.packageName,
        "version_code" to PackageInfoCompat.getLongVersionCode(p), "sha256" to sha,
        "signer" to hex(MessageDigest.getInstance("SHA-256").digest(cert.toByteArray())), "permissions" to JSONArray(perms)))
    val risky = listOf("SMS", "CONTACTS", "LOCATION", "RECORD_AUDIO", "CAMERA", "ACCESSIBILITY", "INSTALL_PACKAGES", "ALERT_WINDOW", "CALL_LOG")
    return "${p.packageName}\nSHA-256 $sha\nRisky: " + perms.filter { x -> risky.any { it in x } }.joinToString { it.substringAfterLast('.') }.ifEmpty { "none found" }
}

/** Refused on the phone, before anything is uploaded. */
private fun checkScreenshot(c: Context, uri: Uri) {
    val size = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    c.contentResolver.openInputStream(uri)!!.use { android.graphics.BitmapFactory.decodeStream(it, null, size) }
    val short = minOf(size.outWidth, size.outHeight)
    val long = maxOf(size.outWidth, size.outHeight)
    if (size.outMimeType !in listOf("image/png", "image/jpeg")) throw ApiError("screenshot_must_be_PNG_or_JPEG", "local")
    if (short < 320 || long > 3840 || long > short * 2.3) throw ApiError("screenshot_size_not_allowed", "local")
    val bytes = c.contentResolver.openInputStream(uri)!!.use { it.readBytes().size }
    if (bytes > 8 * 1024 * 1024) throw ApiError("screenshot_over_8_MB", "local")
}

private class Act(val busy: Boolean, val go: (suspend () -> Unit) -> Unit)

@Composable
private fun Field(label: String, value: String, set: (String) -> Unit) =
    OutlinedTextField(value, set, Modifier.fillMaxWidth(), label = { Text(label) })

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().panel().padding(20.dp), Arrangement.spacedBy(10.dp), content = content)

@Composable
private fun Home() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("Apps") }
    var me by remember { mutableStateOf<JSONObject?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    val act = Act(busy) { work ->
        scope.launch {
            busy = true
            message = ""
            try { withContext(Dispatchers.IO) { work() }; round++ }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                message = if (e is ApiError) "Couldn’t do that: ${e.code.replace('_', ' ')} (${e.message})" else "Something went wrong. Try again."
            }
            busy = false
        }
    }
    LaunchedEffect(tab, round) {
        me = if (Session.access(c) == null) null
        else withContext(Dispatchers.IO) { runCatching { Session.call(c, "GET", "/me") }.getOrNull() }
    }
    val reviewer = me?.s("role") == "admin"
    val haze = remember { HazeState() }
    val source = rememberGlassSource()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hazeSource(haze).glassSource(source).ambient()) {
            if (tab == "Account") Box(Modifier.padding(bottom = 90.dp)) { ProfilePage {} }
            else Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 140.dp), Arrangement.spacedBy(16.dp)) {
                Text(tab, style = MaterialTheme.typography.displaySmall)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
                val u = me
                if (u == null) Panel { Text("Sign in from the Account tab.") }
                else if (tab == "Review" && reviewer) Queue(u, round, act)
                else Apps(u, round, act)
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)
            .liquidGlass(source, haze, 32.dp).padding(6.dp)) {
            (listOf("Apps") + (if (reviewer) listOf("Review") else emptyList()) + "Account").forEach {
                Box(Modifier.tap(CircleShape) { tab = it }
                    .background(if (tab == it) MaterialTheme.colorScheme.onBackground.copy(.1f) else Color.Transparent)
                    .padding(horizontal = 24.dp, vertical = 14.dp)) { Text(it, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun Apps(me: JSONObject, round: Int, act: Act) {
    val c = LocalContext.current
    val dev = me.optJSONObject("developer")
    if (me.s("role") == "user") {
        var name by remember { mutableStateOf("") }
        var mail by remember { mutableStateOf(me.s("email")) }
        Panel {
            if (dev?.s("status") == "pending") Text("Your application is waiting for review.")
            else {
                Text("Apply to publish apps", style = MaterialTheme.typography.titleLarge)
                if (dev != null) Text("Not approved: ${dev.s("reason")}")
                Field("Developer name", name) { name = it }
                Field("Contact email", mail) { mail = it }
                Capsule("Apply", filled = true, enabled = !act.busy) { act.go { Session.call(c, "POST", "/dev/apply", json("name" to name, "email" to mail)) } }
            }
        }
        return
    }
    var apps by remember { mutableStateOf(emptyList<JSONObject>()) }
    var cats by remember { mutableStateOf(emptyList<JSONObject>()) }
    var open by remember { mutableStateOf("") }
    LaunchedEffect(round) {
        withContext(Dispatchers.IO) {
            runCatching {
                apps = Session.call(c, "GET", "/dev/apps").list("apps")
                cats = Session.call(c, "GET", "/categories").list("categories")
            }
        }
    }
    apps.forEach { a ->
        val id = a.s("id")
        val d = a.optJSONObject("draft") ?: JSONObject()
        val v = a.list("versions").firstOrNull()
        Panel {
            Text(d.s("name"), style = MaterialTheme.typography.titleLarge)
            Text(a.s("package"))
            Text(if (a.optBoolean("removed")) "Removed: ${a.s("reason")}" else v?.let { "${it.s("version_name")}: ${it.s("status")} ${it.s("reason")}" } ?: "Draft")
            Capsule(if (open == id) "Close" else "Edit") { open = if (open == id) "" else id }
            if (open == id) Editor(a, d, cats.filter { it.s("type") == a.s("type") }, act)
        }
    }
    var name by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("") }
    var game by remember { mutableStateOf(false) }
    Panel {
        Text("New app", style = MaterialTheme.typography.titleLarge)
        Field("Name", name) { name = it }
        Field("Package name", pkg) { pkg = it.trim() }
        Row { Switch(game, { game = it }); Text("  This is a game") }
        Capsule("Create", filled = true, enabled = !act.busy) {
            act.go { Session.call(c, "POST", "/dev/apps", json("name" to name, "package" to pkg, "type" to if (game) "game" else "app")); apps = Session.call(c, "GET", "/dev/apps").list("apps") }
        }
    }
}

@Composable
private fun Editor(a: JSONObject, d: JSONObject, cats: List<JSONObject>, act: Act) {
    val c = LocalContext.current
    val id = a.s("id")
    var summary by remember { mutableStateOf(d.s("summary")) }
    var about by remember { mutableStateOf(d.s("description")) }
    var cat by remember { mutableStateOf(d.s("category_id")) }
    var notes by remember { mutableStateOf("") }
    var done by remember { mutableStateOf("") }
    fun image(uri: Uri?, method: String, path: String, label: String) {
        if (uri != null) act.go {
            Session.call(c, "GET", "/me")
            raw(c, method, "/dev/apps/$id/$path", c.contentResolver.openInputStream(uri)!!.use { it.readBytes() })
            done = label
        }
    }
    val icon = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { image(it, "PUT", "icon", "Icon added") }
    // The server answers every change with the new list, so the row is never out of date.
    val saved = d.strings("screenshots").map { "$BASE/$it" }
    var shots by remember(saved) { mutableStateOf(saved) }
    var slot by remember { mutableIntStateOf(-1) }
    var sure by remember { mutableIntStateOf(-1) }
    fun picture(uri: Uri, method: String, path: String, label: String) = act.go {
        checkScreenshot(c, uri)
        Session.call(c, "GET", "/me")
        shots = raw(c, method, path, c.contentResolver.openInputStream(uri)!!.use { it.readBytes() }).strings("screenshots")
        sure = -1
        done = label
    }
    val shot = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) picture(uri, "POST", "/dev/apps/$id/screenshots", "Screenshot added")
    }
    val swap = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && slot >= 0) picture(uri, "PUT", "/dev/apps/$id/screenshots/$slot", "Screenshot replaced")
    }
    val apk = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) act.go { upload(c, a, uri, notes); done = "APK uploaded" }
    }
    Field("Short description", summary) { summary = it.take(80) }
    Field("Full description", about) { about = it.take(4000) }
    cats.forEach { k -> Row { RadioButton(cat == k.s("id"), { cat = k.s("id") }); Text(k.s("name"), Modifier.padding(top = 12.dp)) } }
    Capsule(if (d.s("icon_key").isEmpty()) "Choose icon" else "Change icon ✓", enabled = !act.busy) { icon.launch("image/*") }
    Text("Screenshots: 2 to 8, PNG or JPEG, up to 8 MB each. Each side 320 to 3840 px; long side at most 2.3 times the short side. Recommended 1080 × 1920.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    if (shots.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        shots.forEachIndexed { n, url ->
            Column(Modifier.width(132.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                coil.compose.AsyncImage(url, "Screenshot ${n + 1}",
                    Modifier.size(132.dp, 234.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
                    contentScale = ContentScale.Fit)
                Capsule("Replace", Modifier.fillMaxWidth(), enabled = !act.busy) { slot = n; sure = -1; swap.launch("image/*") }
                // Two taps, so that nothing is removed by accident.
                Capsule(if (sure == n) "Tap again" else "Remove", Modifier.fillMaxWidth(), enabled = !act.busy) {
                    if (sure != n) { sure = n } else act.go {
                        shots = Session.call(c, "DELETE", "/dev/apps/$id/screenshots/$n").strings("screenshots")
                        sure = -1
                        done = "Screenshot removed"
                    }
                    Unit
                }
            }
        }
    }
    Capsule(if (shots.isEmpty()) "Add screenshot" else "Add screenshot (${shots.size} of 8)", enabled = !act.busy && shots.size < 8) { shot.launch("image/*") }
    if (a.optBoolean("published")) Text("Changes reach the store after you submit them for review.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    if (cat.isEmpty()) Text("Choose a category above.")
    Field("What’s new (write before uploading the APK)", notes) { notes = it.take(2000) }
    Capsule(if (a.list("versions").any { it.s("status") == "draft" && it.optInt("uploaded") == 1 }) "Replace APK ✓" else "Upload APK", enabled = !act.busy) { apk.launch("*/*") }
    if (done.isNotEmpty()) Text(done)
    val ready = listOf("Short description" to summary.isNotBlank(), "Full description" to about.isNotBlank(),
        "Category" to cat.isNotEmpty(), "Icon" to d.s("icon_key").isNotEmpty(), "2 screenshots or more" to (shots.size >= 2),
        "APK" to (a.optBoolean("published") || a.list("versions").any { it.s("status") == "draft" && it.optInt("uploaded") == 1 }))
    Text("${ready.count { it.second }} of ${ready.size} ready", fontWeight = FontWeight.SemiBold)
    ready.forEach { Text((if (it.second) "✓  " else "○  ") + it.first) }
    Capsule("Submit for review", filled = true, enabled = !act.busy && ready.all { it.second }) {
        act.go {
            val body = json("summary" to summary, "description" to about)
            if (cat.isNotEmpty()) body.put("category_id", cat)
            Session.call(c, "PATCH", "/dev/apps/$id", body)
            Session.call(c, "POST", "/dev/submit", json("app_id" to id))
            done = "Sent for review"
        }
    }
}

@Composable
private fun Queue(me: JSONObject, round: Int, act: Act) {
    val c = LocalContext.current
    if (me.optJSONObject("two_factor")?.optBoolean("verified") != true) {
        var code by remember { mutableStateOf("") }
        var secret by remember { mutableStateOf("") }
        Panel {
            Text("Two-step verification", style = MaterialTheme.typography.titleLarge)
            if (me.optJSONObject("two_factor")?.optBoolean("enabled") != true) {
                Capsule("Get setup key") { act.go { secret = Session.call(c, "POST", "/auth/2fa/setup").s("secret") } }
                if (secret.isNotEmpty()) androidx.compose.foundation.text.selection.SelectionContainer { Text("Add this key to your authenticator app: $secret") }
            }
            Field("6-digit code", code) { code = it.filter(Char::isDigit).take(6) }
            Capsule("Verify", filled = true, enabled = code.length == 6) { act.go { Session.call(c, "POST", "/auth/2fa", json("code" to code)) } }
        }
        return
    }
    var people by remember { mutableStateOf(emptyList<JSONObject>()) }
    var queue by remember { mutableStateOf(emptyList<JSONObject>()) }
    var reason by remember { mutableStateOf("") }
    var report by remember { mutableStateOf(mapOf<String, String>()) }
    suspend fun fetch() {
        people = Session.call(c, "GET", "/admin/developers").list("developers")
        queue = Session.call(c, "GET", "/admin/queue").let { it.list("versions") + it.list("listings") }
    }
    LaunchedEffect(Unit) { act.go { fetch() } }
    Field("Reason (needed to reject)", reason) { reason = it.take(500) }
    if (people.isEmpty() && queue.isEmpty()) Panel { Text("No submissions are waiting.") }
    Reports(reason, act.busy, act.go)
    people.forEach { p ->
        fun decide(a: String) = act.go { Session.call(c, "POST", "/admin/developers/${p.s("user_id")}", json("action" to a, "reason" to reason)); fetch() }
        Panel {
            Text(p.s("name"), style = MaterialTheme.typography.titleLarge)
            Text(p.s("account_email"))
            Capsule("Approve", filled = true, enabled = !act.busy) { decide("approve") }
            Capsule("Reject", enabled = reason.isNotBlank()) { decide("reject") }
        }
    }
    queue.forEach { q ->
        val v = q.s("version_id")
        val key = if (v.isEmpty()) "app_id" else "version_id"
        val l = q.optJSONObject("listing") ?: JSONObject()
        Panel {
            Text(l.s("name"), style = MaterialTheme.typography.titleLarge)
            Text("${q.s("package")} ${q.s("version_name")}")
            Text(l.s("description"))
            if (v.isNotEmpty()) Text("What’s new: " + q.s("notes").ifEmpty { "nothing written" })
            (listOf(l.s("icon")) + l.strings("screenshots")).forEach { coil.compose.AsyncImage(it, null, Modifier.heightIn(max = 280.dp)) }
            if (v.isNotEmpty()) Capsule("Check APK", enabled = !act.busy) { act.go { report = report + (v to scan(c, v)) } }
            report[v]?.let { Text(it) }
            Capsule("Approve", filled = true, enabled = !act.busy && (v.isEmpty() || v in report)) { act.go { Session.call(c, "POST", "/admin/approve", json(key to q.s(key))); fetch() } }
            Capsule("Reject", enabled = reason.isNotBlank()) { act.go { Session.call(c, "POST", "/admin/reject", json(key to q.s(key), "reason" to reason)); fetch() } }
        }
    }
}
