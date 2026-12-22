package com.mainstore.app

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun Page(content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize().statusBarsPadding(),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp), content = content)

private fun LazyListScope.title(text: String) = item { Text(text, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold) }
private fun LazyListScope.heading(text: String) = item { Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
private fun LazyListScope.note(head: String, body: String) = item {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(head, style = MaterialTheme.typography.titleMedium)
        Text(body, color = muted)
    }
}

/** Loading and error rows are handled here; content runs only with data. */
private fun LazyListScope.load(vm: StoreViewModel, path: String, content: LazyListScope.(JSONObject) -> Unit) {
    when (val state = vm.pages[path]) {
        is Load.Done -> content(state.json)
        is Load.Failed -> item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Something went wrong")
                Text("Error ID: ${state.id}", color = muted, style = MaterialTheme.typography.bodySmall)
                Button({ vm.load(path, true) }) { Text("Retry") }
            }
        }
        else -> item { Box(Modifier.fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() } }
    }
}

@Composable
private fun AppIcon(url: String, size: Int) = AsyncImage(url.ifEmpty { null }, null, contentScale = ContentScale.Crop,
    modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size * .23f).dp)).background(MaterialTheme.colorScheme.secondaryContainer))

@Composable
private fun AppRow(a: JSONObject, open: (String) -> Unit, modifier: Modifier, rank: Int = 0) =
    Row(modifier.clip(RoundedCornerShape(20.dp)).clickable { open(a.s("id")) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(a.s("icon"), 64)
        if (rank > 0) Text("$rank", Modifier.padding(start = 14.dp), fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(a.s("name"), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(a.s("summary"), color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
        }
        FilledTonalButton({ open(a.s("id")) }) { Text("View") }
    }

private fun LazyListScope.apps(list: List<JSONObject>, open: (String) -> Unit, ranked: Boolean = false) =
    itemsIndexed(list) { i, a -> AppRow(a, open, Modifier.fillMaxWidth(), if (ranked) i + 1 else 0) }

/** Sideways shelf, three apps per column, with the next column peeking in. */
private fun LazyListScope.shelf(list: List<JSONObject>, open: (String) -> Unit) = item {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(list.chunked(3)) { column -> Column { column.forEach { AppRow(it, open, Modifier.width(300.dp)) } } }
    }
}

@Composable
fun TodayPage(vm: StoreViewModel, open: (String) -> Unit) = Page {
    item { Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)), color = muted) }
    title("Today")
    load(vm, "/today") { data ->
        items(data.list("featured")) { f ->
            Box(Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF0B4F48)).clickable { open(f.s("app_id")) }) {
                AsyncImage(f.s("image").ifEmpty { null }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.4f to Color.Transparent, 1f to Color.Black.copy(.8f))))
                Row(Modifier.align(Alignment.BottomStart).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(f.s("icon"), 52)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(f.s("title"), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(f.s("subtitle"), color = Color.White.copy(.85f))
                    }
                }
            }
        }
        val fresh = data.list("new")
        if (fresh.isNotEmpty()) { heading("New apps"); shelf(fresh, open) }
        else if (data.list("featured").isEmpty()) note("The store is just opening", "The first apps will appear here.")
    }
}

@Composable
fun ShelfPage(vm: StoreViewModel, type: String, open: (String) -> Unit) {
    var category by rememberSaveable(type) { mutableStateOf("") }
    val path = "/apps?type=$type&sort=top" + if (category.isEmpty()) "" else "&category=$category"
    LaunchedEffect(path) { vm.load(path); vm.load("/categories") }
    Page {
        title(if (type == "game") "Games" else "Apps")
        val all = (vm.pages["/categories"] as? Load.Done)?.json?.list("categories").orEmpty().filter { it.s("type") == type }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(all) { c -> FilterChip(category == c.s("id"), { category = if (category == c.s("id")) "" else c.s("id") }, { Text(c.s("name")) }) }
            }
        }
        heading("Top charts")
        load(vm, path) { data ->
            val list = data.list("apps")
            if (list.isEmpty()) note("Nothing here yet", if (category.isEmpty()) "Check back soon." else "Try another category.")
            else apps(list, open, ranked = true)
        }
    }
}

@Composable
fun SearchPage(vm: StoreViewModel, open: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val path = "/search?q=" + Uri.encode(query.trim())
    LaunchedEffect(path) { if (query.isNotBlank()) { delay(350); vm.load(path) } }
    Page {
        title("Search")
        item {
            TextField(query, { query = it.take(60) }, Modifier.fillMaxWidth(), placeholder = { Text("Apps and games") }, singleLine = true,
                shape = RoundedCornerShape(18.dp), colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
        }
        if (query.isNotBlank()) load(vm, path) { data ->
            val list = data.list("apps")
            if (list.isEmpty()) note("No results", "Check the spelling or try a shorter word.") else apps(list, open)
        }
    }
}

@Composable
fun AppPage(vm: StoreViewModel, id: String, back: () -> Unit) {
    val context = LocalContext.current
    val path = "/apps/$id"
    LaunchedEffect(path) { vm.load(path) }
    Page {
        item { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
        load(vm, path) { a ->
            item {
                Row {
                    AppIcon(a.s("icon"), 104)
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(a.s("name"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(a.optJSONObject("developer")?.s("name").orEmpty(), color = muted)
                        GetButton(a)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(if (a.isNull("rating")) "No ratings yet" else "★ ${a.s("rating")} (${a.optInt("rating_count")})", color = muted)
                    Text(Formatter.formatShortFileSize(context, a.optLong("size")), color = muted)
                    Text("Version ${a.s("version_name")}", color = muted)
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(a.strings("screenshots")) { AsyncImage(it, "Screenshot", Modifier.height(380.dp).widthIn(min = 180.dp).clip(RoundedCornerShape(22.dp))) }
                }
            }
            item { Text(a.s("description")) }
            if (a.s("whats_new").isNotEmpty()) { heading("What’s new"); item { Text(a.s("whats_new")) } }
            heading("Permissions")
            val permissions = a.strings("permissions")
            item { Text(if (permissions.isEmpty()) "No special permissions" else permissions.joinToString("\n") { it.substringAfterLast('.').replace('_', ' ').lowercase() }, color = muted) }
        }
    }
}

@Composable
private fun GetButton(a: JSONObject, installer: Installer = viewModel()) {
    val context = LocalContext.current
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resumed++; onPauseOrDispose {} }
    val id = a.s("id")
    val name = a.s("package")
    val have = remember(resumed) {
        runCatching { context.packageManager.getPackageInfo(name, 0) }.getOrNull()?.let { PackageInfoCompat.getLongVersionCode(it) }
    }
    val launch = remember(resumed) { context.packageManager.getLaunchIntentForPackage(name) }
    val percent = installer.progress[id]
    val update = have != null && have < a.optLong("version_code")
    Button({
        when {
            percent != null -> installer.pause(id)
            have != null && !update -> launch?.let { context.startActivity(it) }
            else -> installer.get(a)
        }
    }, enabled = have == null || update || launch != null) {
        Text(when { percent != null -> "Pause $percent%"; update -> "Update"; have != null -> "Open"; else -> "Get" })
    }
}
