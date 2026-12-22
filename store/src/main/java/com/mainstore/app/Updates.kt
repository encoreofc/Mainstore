package com.mainstore.app

import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Only apps that Mainstore installed (and Mainstore itself) are sent to the server. */
@Suppress("DEPRECATION")
@Composable
fun Updates(vm: StoreViewModel, open: (String) -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resumed++; onPauseOrDispose {} }
    fun version(name: String) = runCatching { PackageInfoCompat.getLongVersionCode(pm.getPackageInfo(name, 0)) }.getOrNull()

    // Asked again when the person comes back to the app, at most once every six hours.
    LaunchedEffect(resumed) {
        val now = SystemClock.elapsedRealtime()
        if (resumed == 0 || (vm.updatesAt != 0L && now - vm.updatesAt < 6 * 60 * 60_000L)) return@LaunchedEffect
        runCatching {
            withContext(Dispatchers.IO) {
                val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val names = (listOf(context.packageName) + pm.queryIntentActivities(launchable, 0).map { it.activityInfo.packageName }
                    .filter { pm.getInstallerPackageName(it) == context.packageName }).distinct().take(200)
                val apps = JSONArray()
                names.forEach { apps.put(JSONObject().put("package", it).put("version_code", version(it) ?: 0L)) }
                Session.call(context, "POST", "/updates/check", JSONObject().put("apps", apps)).list("updates")
            }
        }.onSuccess { vm.reviews["updates"] = it; vm.updatesAt = now }
    }

    val waiting = remember(resumed, vm.reviews["updates"]) {
        vm.reviews["updates"].orEmpty().filter { (version(it.s("package")) ?: Long.MAX_VALUE) < it.optLong("version_code") }
    }
    if (waiting.isNotEmpty()) Column(Modifier.fillMaxWidth().panel().padding(20.dp), Arrangement.spacedBy(12.dp)) {
        Text("Updates available", style = MaterialTheme.typography.titleLarge)
        waiting.forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.s("name"), style = MaterialTheme.typography.titleMedium)
                    Text("Version ${a.s("version_name")}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Capsule("View") { open(a.s("id")) }
            }
        }
    }
}
