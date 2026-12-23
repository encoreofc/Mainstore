package com.mainstore.app

import android.app.Application
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Collections

private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

/** A problem that trying again will not solve. */
class Refused(message: String) : Exception(message)

/** Install sessions replaced by a newer one; their "aborted" report is not a failure. */
private val replaced: MutableSet<Int> = Collections.synchronizedSet(HashSet())

/** What the screens see of the downloads. The work itself is in DownloadWorker. */
class Installer(app: Application) : AndroidViewModel(app) {
    val progress = mutableStateMapOf<String, Int>()
    /** True while a download is queued, waiting for a network or about to be retried. */
    val waiting = mutableStateMapOf<String, Boolean>()

    init {
        viewModelScope.launch {
            WorkManager.getInstance(app).getWorkInfosByTagFlow(Downloads.TAG).collect { all ->
                val live = HashMap<String, WorkInfo>()
                all.filter { !it.state.isFinished }.forEach { info ->
                    info.tags.firstOrNull { it.startsWith("app:") }?.let { live[it.removePrefix("app:")] = info }
                }
                progress.keys.toList().filter { it !in live }.forEach { progress.remove(it); waiting.remove(it) }
                live.forEach { (id, info) ->
                    progress[id] = info.progress.getInt("percent", progress[id] ?: 0)
                    waiting[id] = info.state != WorkInfo.State.RUNNING
                }
            }
        }
    }

    fun pause(id: String) { Downloads.pause(getApplication(), id) }

    fun get(a: JSONObject) {
        val context = getApplication<Application>()
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val id = a.s("id")
        if (id !in progress) progress[id] = 0
        Downloads.start(context, a)
    }
}

/** Resumes from the partial file, then verifies the SHA-256. */
internal suspend fun download(context: Context, target: DownloadTarget, onPercent: suspend (Int) -> Unit): File {
    val file = Downloads.file(context, target.sha256)
    val size = target.size
    if (file.length() > size) file.delete()
    if (file.length() < size) {
        // Room for the rest of the file and for the copy the installer makes.
        if (Downloads.folder(context).usableSpace < size - file.length() + size) throw Refused(tr("not_enough_storage_space"))
        if (Session.access(context) != null) runCatching { Session.call(context, "GET", "/me") }
        val c = URL("$BASE/apps/${target.id}/download").openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("Accept-Encoding", "identity")
        Session.access(context)?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        if (file.length() > 0) c.setRequestProperty("Range", "bytes=${file.length()}-")
        try {
            val code = c.responseCode
            if (code == 403 || code == 404) throw Refused(tr("this_app_is_not_available"))
            if (code == 416) file.delete()
            if (code != 200 && code != 206) throw IOException("http $code")
            // A different length means a newer version was published meanwhile.
            val total = if (code == 206) c.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: -1L
                else c.contentLengthLong
            if (total > 0 && total != size) { file.delete(); throw Refused(tr("a_new_version_is_out_open_the_app_page_again")) }
            var done = if (code == 206) file.length() else 0L
            c.inputStream.use { input ->
                FileOutputStream(file, code == 206).use { out ->
                    val buffer = ByteArray(65536)
                    var shown = -1
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        val percent = (done * 100 / size).toInt().coerceAtMost(100)
                        if (percent != shown) { shown = percent; onPercent(percent) }
                    }
                }
            }
        } finally { c.disconnect() }
        // Cut off early: keep what arrived and carry on later.
        if (file.length() < size) throw IOException("incomplete")
    }
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(65536)
        while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
    }
    if (hex(digest.digest()) != target.sha256) { file.delete(); throw Refused(tr("something_went_wrong")) }
    return file
}

/** The package name and signing key must match what the server approved. */
@Suppress("DEPRECATION")
internal fun install(context: Context, target: DownloadTarget, file: File) {
    val info = context.packageManager.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNATURES)
    val signer = info?.signatures?.firstOrNull()?.let { hex(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }
    if (info?.packageName != target.pkg || signer != target.signer) { file.delete(); throw Refused(tr("something_went_wrong")) }
    val installer = context.packageManager.packageInstaller
    installer.mySessions.filter { it.appPackageName == target.pkg }.forEach {
        replaced.add(it.sessionId)
        runCatching { installer.abandonSession(it.sessionId) }
    }
    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
    params.setAppPackageName(target.pkg)
    params.setSize(file.length())
    val id = installer.createSession(params)
    try {
        installer.openSession(id).use { session ->
            session.openWrite("app.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; session.fsync(out) }
            val report = Intent(context, InstallReceiver::class.java)
                .putExtra("app", target.id).putExtra("name", target.name).putExtra("file", file.path)
            val done = PendingIntent.getBroadcast(context, id, report,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            session.commit(done.intentSender)
        }
    } catch (e: Exception) {
        runCatching { installer.abandonSession(id) }
        throw e
    }
}

/** The file is kept until the install succeeds, so a dismissed prompt needs no second download. */
class InstallReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        val app = intent.getStringExtra("app").orEmpty()
        val name = intent.getStringExtra("name").orEmpty()
        val file = intent.getStringExtra("file")?.let(::File)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Screen.visible) context.startActivity(confirm) else Notices.ready(context, app, name, confirm)
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            file?.delete()
            Notices.clear(context, app)
        } else {
            if (replaced.remove(intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1))) return
            if (status == PackageInstaller.STATUS_FAILURE_INVALID) file?.delete()
            if (Screen.visible) Toast.makeText(context, tr("install_did_not_finish"), Toast.LENGTH_LONG).show()
            else if (status != PackageInstaller.STATUS_FAILURE_ABORTED) Notices.failed(context, app, name, tr("install_did_not_finish"))
        }
    }
}
