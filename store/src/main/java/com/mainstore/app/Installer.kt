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
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

class Installer(app: Application) : AndroidViewModel(app) {
    val progress = mutableStateMapOf<String, Int>()
    private val jobs = mutableMapOf<String, Job>()

    fun pause(id: String) { jobs[id]?.cancel() }

    fun get(a: JSONObject) {
        val context = getApplication<Application>()
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val id = a.s("id")
        if (jobs[id]?.isActive == true) return
        progress[id] = 0
        jobs[id] = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { install(context, a, download(context, a)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, "Something went wrong", Toast.LENGTH_LONG).show()
            } finally {
                progress.remove(id)
            }
        }
    }

    /** Resumes from the partial file, then verifies the SHA-256. */
    private suspend fun download(context: Context, a: JSONObject): File {
        val file = File(context.cacheDir, "${a.s("sha256")}.apk")
        val size = a.getLong("size")
        if (file.length() < size) {
            val c = URL("$BASE/apps/${a.s("id")}/download").openConnection() as HttpURLConnection
            c.connectTimeout = 15000
            c.readTimeout = 30000
            runCatching { Session.call(context, "GET", "/me") }
            Session.access(context)?.let { c.setRequestProperty("Authorization", "Bearer $it") }
            if (file.length() > 0) c.setRequestProperty("Range", "bytes=${file.length()}-")
            try {
                check(c.responseCode == 200 || c.responseCode == 206)
                var done = if (c.responseCode == 206) file.length() else 0L
                c.inputStream.use { input ->
                    FileOutputStream(file, c.responseCode == 206).use { out ->
                        val buffer = ByteArray(65536)
                        var shown = -1
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            done += n
                            val percent = (done * 100 / size).toInt()
                            if (percent != shown) { shown = percent; progress[a.s("id")] = percent }
                        }
                    }
                }
            } finally { c.disconnect() }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(65536)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        if (hex(digest.digest()) != a.s("sha256")) { if (file.length() >= size) file.delete(); error("hash") }
        return file
    }

    /** The package name and signing key must match what the server approved. */
    @Suppress("DEPRECATION")
    private fun install(context: Context, a: JSONObject, file: File) {
        val info = checkNotNull(context.packageManager.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNATURES))
        check(info.packageName == a.s("package"))
        val signer = hex(MessageDigest.getInstance("SHA-256").digest(info.signatures!![0].toByteArray()))
        check(signer == a.s("signer"))
        val installer = context.packageManager.packageInstaller
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        installer.openSession(id).use { session ->
            session.openWrite("app.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; session.fsync(out) }
            val done = PendingIntent.getBroadcast(context, id, Intent(context, InstallReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            session.commit(done.intentSender)
        }
        file.delete()
    }
}

class InstallReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else if (status != PackageInstaller.STATUS_SUCCESS) {
            Toast.makeText(context, "Install did not finish", Toast.LENGTH_LONG).show()
        }
    }
}
