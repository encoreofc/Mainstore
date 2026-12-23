package com.mainstore.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

private const val KEEP_MS = 7 * 24 * 60 * 60_000L
private const val MAX_TRIES = 10

/** Whether the store is on screen. Android only lets a visible app open the install prompt. */
object Screen { @Volatile var visible = false }

/** Everything a download needs, so that it can go on after the app is closed. */
class DownloadTarget(val id: String, val name: String, val pkg: String, val sha256: String, val signer: String, val size: Long) {
    fun data() = workDataOf("id" to id, "name" to name, "package" to pkg, "sha256" to sha256, "signer" to signer, "size" to size)

    companion object {
        fun of(a: JSONObject) = DownloadTarget(a.s("id"), a.s("name"), a.s("package"), a.s("sha256"), a.s("signer"), a.getLong("size"))
        fun of(d: Data) = DownloadTarget(d.getString("id").orEmpty(), d.getString("name").orEmpty(), d.getString("package").orEmpty(),
            d.getString("sha256").orEmpty(), d.getString("signer").orEmpty(), d.getLong("size", 0))
    }
}

object Downloads {
    const val TAG = "download"

    /** Not the cache: a half finished download must not disappear when the phone tidies up. */
    fun folder(c: Context) = File(c.noBackupFilesDir, "downloads").apply { mkdirs() }
    fun file(c: Context, sha256: String) = File(folder(c), "$sha256.apk")
    private fun work(id: String) = "get:$id"

    fun start(c: Context, a: JSONObject) {
        val target = DownloadTarget.of(a)
        folder(c).listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > KEEP_MS }?.forEach { it.delete() }
        Notices.clear(c, target.id)
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(target.data())
            .addTag(TAG)
            .addTag("app:${target.id}")
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.SECONDS)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork(work(target.id), ExistingWorkPolicy.KEEP, request)
    }

    /** The part already received stays, so the next start carries on from there. */
    fun pause(c: Context, id: String) { WorkManager.getInstance(c).cancelUniqueWork(work(id)) }
}

object Notices {
    private const val PROGRESS = "downloads"
    private const val RESULT = "installs"

    fun progressId(app: String) = "progress:$app".hashCode()
    private fun resultId(app: String) = "result:$app".hashCode()

    private fun builder(c: Context, channel: String): NotificationCompat.Builder {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = c.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(PROGRESS, tr("downloads"), NotificationManager.IMPORTANCE_LOW))
            manager.createNotificationChannel(NotificationChannel(RESULT, tr("installs"), NotificationManager.IMPORTANCE_HIGH))
        }
        // Looked up by name, because the developer app shares this code.
        return NotificationCompat.Builder(c, channel).setSmallIcon(c.resources.getIdentifier("ic_stat", "drawable", c.packageName))
    }

    private fun openStore(c: Context): PendingIntent? = c.packageManager.getLaunchIntentForPackage(c.packageName)
        ?.let { PendingIntent.getActivity(c, 0, it, PendingIntent.FLAG_IMMUTABLE) }

    fun progress(c: Context, target: DownloadTarget, percent: Int, pause: PendingIntent): Notification = builder(c, PROGRESS)
        .setContentTitle(target.name)
        .setContentText(tr("downloading", percent))
        .setProgress(100, percent, false)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(openStore(c))
        .addAction(0, tr("pause"), pause)
        .build()

    private fun show(c: Context, app: String, note: Notification) {
        // Without the notification permission this does nothing, and the app page still offers Install.
        runCatching { NotificationManagerCompat.from(c).notify(resultId(app), note) }
    }

    fun ready(c: Context, app: String, name: String, confirm: Intent) = show(c, app, builder(c, RESULT)
        .setContentTitle(name)
        .setContentText(tr("tap_to_install"))
        .setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(c, resultId(app), confirm,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        .build())

    fun failed(c: Context, app: String, name: String, reason: String) = show(c, app, builder(c, RESULT)
        .setContentTitle(name)
        .setContentText(reason)
        .setAutoCancel(true)
        .setContentIntent(openStore(c))
        .build())

    fun clear(c: Context, app: String) = NotificationManagerCompat.from(c).cancel(resultId(app))
}

/**
 * Downloads, verifies and hands the file to the installer. It runs as a long-running task, so it
 * goes on with the app closed, waits for a lost network and resumes after a restart.
 */
class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val target = DownloadTarget.of(inputData)

    override suspend fun getForegroundInfo() = foreground(0)

    private fun foreground(percent: Int): ForegroundInfo {
        val pause = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val note = Notices.progress(applicationContext, target, percent, pause)
        val noteId = Notices.progressId(target.id)
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(noteId, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(noteId, note)
    }

    /** Android may refuse this for a retry in the background. The download still runs, and resumes if stopped. */
    private suspend fun keepAlive(percent: Int) {
        try { setForeground(foreground(percent)) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        keepAlive(0)
        try {
            var shownAt = 0L
            val file = download(applicationContext, target) { percent ->
                setProgress(workDataOf("percent" to percent))
                val time = SystemClock.elapsedRealtime()
                if (time - shownAt > 800 || percent == 100) { shownAt = time; keepAlive(percent) }
            }
            install(applicationContext, target, file)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Refused) {
            giveUp(e.message ?: tr("something_went_wrong"))
        } catch (e: Exception) {
            if (runAttemptCount < MAX_TRIES) Result.retry() else giveUp(tr("something_went_wrong"))
        }
    }

    private suspend fun giveUp(reason: String): Result {
        if (Screen.visible) withContext(Dispatchers.Main) { Toast.makeText(applicationContext, reason, Toast.LENGTH_LONG).show() }
        else Notices.failed(applicationContext, target.id, target.name, reason)
        return Result.failure()
    }
}
