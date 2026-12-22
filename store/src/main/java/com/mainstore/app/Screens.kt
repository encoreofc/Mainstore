package com.mainstore.app

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun Page(top: Int = 20, content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize().statusBarsPadding(),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top.dp, bottom = 140.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp), content = content)

private fun LazyListScope.title(text: String, over: String = "") = item {
    Column(Modifier.padding(end = 56.dp)) {
        if (over.isNotEmpty()) Text(over.uppercase(Locale.ENGLISH), color = muted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Text(text, style = MaterialTheme.typography.displaySmall)
    }
}

private fun LazyListScope.heading(text: String) = item { Text(text, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleLarge) }

private fun LazyListScope.note(icon: ImageVector, head: String, body: String) = item {
    Column(Modifier.fillMaxWidth().panel().padding(horizontal = 28.dp, vertical = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF8B7CFF), Color(0xFF4F3FF0), Color(0xFF3A2BD6)))), Alignment.Center) {
            Icon(icon, null, Modifier.size(40.dp), tint = Color.White)
        }
        Spacer(Modifier.height(18.dp))
        Text(head, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, color = muted, textAlign = TextAlign.Center)
    }
}

/** Grey shape that breathes while the very first copy of a page is on its way. */
@Composable
fun Modifier.placeholder(shape: RoundedCornerShape = RoundedCornerShape(8.dp)): Modifier {
    val strength by rememberInfiniteTransition(label = "wait").animateFloat(.04f, .10f,
        infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "wait")
    return clip(shape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = strength))
}

@Composable
fun SkeletonRows(count: Int = 4) = Column(Modifier.fillMaxWidth().panel().padding(vertical = 6.dp)) {
    repeat(count) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(60.dp).placeholder(RoundedCornerShape(14.dp)))
            Column(Modifier.padding(start = 12.dp), Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(140.dp, 14.dp).placeholder())
                Box(Modifier.size(200.dp, 11.dp).placeholder())
            }
        }
    }
}

/** Saved data shows straight away; a placeholder appears only when there is none yet. */
private fun LazyListScope.load(vm: StoreViewModel, path: String, content: LazyListScope.(JSONObject) -> Unit) {
    when (val state = vm.pages[path]) {
        is Load.Done -> content(state.json)
        is Load.Failed -> item {
            Column(Modifier.fillMaxWidth().panel().padding(28.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                Icon(Glyph.offline, null, Modifier.size(40.dp), tint = muted)
                Text("Something went wrong", style = MaterialTheme.typography.titleMedium)
                Text("Error ID: ${state.id}", color = muted, style = MaterialTheme.typography.bodySmall)
                Capsule("Retry", filled = true) { vm.load(path, true) }
            }
        }
        else -> item { SkeletonRows() }
    }
}

@Composable
fun Capsule(text: String, modifier: Modifier = Modifier, filled: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.tap(CircleShape, enabled, onClick).background(if (filled) colors.primary else colors.secondaryContainer)
        .heightIn(min = 36.dp).widthIn(min = 76.dp).padding(horizontal = 18.dp, vertical = 8.dp), Alignment.Center) {
        Text(text, color = if (filled) colors.onPrimary else colors.onSecondaryContainer, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun AppIcon(url: String, size: Int) = AsyncImage(url.ifEmpty { null }, null, contentScale = ContentScale.Crop,
    modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size * .24f).dp)).background(MaterialTheme.colorScheme.secondaryContainer))

@Composable
private fun AppRow(a: JSONObject, open: (String) -> Unit, rank: Int = 0) =
    Row(Modifier.fillMaxWidth().tap(RoundedCornerShape(20.dp)) { open(a.s("id")) }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        AppIcon(a.s("icon"), 60)
        if (rank > 0) Text("$rank", Modifier.padding(start = 12.dp), fontWeight = FontWeight.ExtraBold)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(a.s("name"), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(a.s("summary"), color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
        }
        Capsule("View") { open(a.s("id")) }
    }

/** Rows inside one white panel, separated by hairlines. */
@Composable
private fun AppList(list: List<JSONObject>, open: (String) -> Unit, modifier: Modifier, ranked: Boolean = false) =
    Column(modifier.panel().padding(vertical = 6.dp)) {
        list.forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 86.dp, end = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
            AppRow(a, open, if (ranked) i + 1 else 0)
        }
    }

/** Sideways shelf, three apps per panel, with the next one peeking in. */
private fun LazyListScope.shelf(list: List<JSONObject>, open: (String) -> Unit) = item {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
        items(list.chunked(3)) { AppList(it, open, Modifier.width(310.dp)) }
    }
}

@Composable
fun TodayPage(vm: StoreViewModel, open: (String) -> Unit) = Page {
    title("Today", LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)))
    load(vm, "/today") { data ->
        items(data.list("featured")) { f ->
            Box(Modifier.fillMaxWidth().height(420.dp).softShadow(32.dp, Color(0x3D1A1446), 28.dp, 14.dp)
                .tap(RoundedCornerShape(32.dp)) { open(f.s("app_id")) }
                .background(Brush.linearGradient(listOf(Color(0xFF6B5BFF), Color(0xFF231A7A))))) {
                AsyncImage(f.s("image").ifEmpty { null }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.45f to Color.Transparent, 1f to Color.Black.copy(.82f))))
                Row(Modifier.align(Alignment.BottomStart).padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(f.s("icon"), 54)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(f.s("title"), color = Color.White, style = MaterialTheme.typography.titleLarge)
                        Text(f.s("subtitle"), color = Color.White.copy(.85f))
                    }
                }
            }
        }
        val fresh = data.list("new")
        if (fresh.isNotEmpty()) { heading("New apps"); shelf(fresh, open) }
        else if (data.list("featured").isEmpty()) note(Glyph.spark, "The store is just opening", "The first apps will appear here.")
    }
}

@Composable
fun ShelfPage(vm: StoreViewModel, type: String, category: String, pick: (String) -> Unit, open: (String) -> Unit) {
    val path = "/apps?type=$type&sort=top" + if (category.isEmpty()) "" else "&category=$category"
    LaunchedEffect(path) { vm.load(path); vm.load("/categories") }
    Page {
        title(if (type == "game") "Games" else "Apps")
        val all = (vm.pages["/categories"] as? Load.Done)?.json?.list("categories").orEmpty().filter { it.s("type") == type }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                items(listOf("" to "All") + all.map { it.s("id") to it.s("name") }) { (id, name) ->
                    val on = category == id
                    Box(Modifier.softShadow(40.dp, Color(0x141A1446), 10.dp, 3.dp).tap(CircleShape) { pick(id) }
                        .background(if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 18.dp, vertical = 10.dp)) {
                        Text(name, color = if (on) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        heading("Top charts")
        load(vm, path) { data ->
            val list = data.list("apps")
            if (list.isEmpty()) note(Glyph.box, "Nothing here yet", if (category.isEmpty()) "Check back soon." else "Try another category.")
            else item { AppList(list, open, Modifier.fillMaxWidth(), ranked = true) }
        }
    }
}

private val tiles = listOf(
    0xFF4F3FF0 to 0xFF8B7CFF, 0xFF0077E6 to 0xFF4CC9FF, 0xFFE0457B to 0xFFFF9EC4,
    0xFFE06A1B to 0xFFFFB45C, 0xFF07875F to 0xFF4ED8A5, 0xFF8A2BC9 to 0xFFD184FF,
)

@Composable
fun SearchPage(vm: StoreViewModel, browse: (String) -> Unit, open: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val path = "/search?q=" + Uri.encode(query.trim())
    LaunchedEffect(Unit) { vm.load("/categories") }
    LaunchedEffect(path) { if (query.isNotBlank()) { delay(350); vm.load(path) } }
    val state = vm.pages[path]
    var last by remember { mutableStateOf<List<JSONObject>?>(null) }
    LaunchedEffect(state) { if (state is Load.Done) last = state.json.list("apps") }
    val found = (state as? Load.Done)?.json?.list("apps") ?: last.takeIf { state !is Load.Failed }
    Page {
        title("Search")
        item {
            Row(Modifier.fillMaxWidth().panel(30.dp).padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyph.search, null, tint = muted)
                Box(Modifier.weight(1f).padding(start = 12.dp)) {
                    if (query.isEmpty()) Text("Apps and games", color = muted)
                    BasicTextField(query, { query = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary))
                }
            }
        }
        if (query.isNotBlank()) {
            if (found == null) load(vm, path) {}
            else if (found.isEmpty()) note(Glyph.search, "No results", "Check the spelling or try a shorter word.")
            else item { AppList(found, open, Modifier.fillMaxWidth()) }
        } else {
            val categories = (vm.pages["/categories"] as? Load.Done)?.json?.list("categories").orEmpty().filter { it.s("type") == "app" }
            if (categories.isNotEmpty()) heading("Browse")
            itemsIndexed(categories.chunked(2)) { row, pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEachIndexed { i, c ->
                        val (from, to) = tiles[(row * 2 + i) % tiles.size]
                        Box(Modifier.weight(1f).height(96.dp).tap(RoundedCornerShape(24.dp)) { browse(c.s("id")) }
                            .background(Brush.linearGradient(listOf(Color(from), Color(to)))).padding(16.dp), Alignment.BottomStart) {
                            Text(c.s("name"), color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RowScope.Stat(label: String, value: String) = Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label.uppercase(Locale.ENGLISH), color = muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private fun LazyListScope.block(head: String, body: String, icon: ImageVector? = null) = item {
    Column(Modifier.fillMaxWidth().panel().padding(20.dp), Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, Modifier.padding(end = 8.dp).size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(head, style = MaterialTheme.typography.titleMedium)
        }
        Text(body, color = muted)
    }
}

@Composable
fun AppPage(vm: StoreViewModel, id: String) {
    val context = LocalContext.current
    val path = "/apps/$id"
    LaunchedEffect(path) { vm.load(path) }
    Page(top = 84) {
        val full = (vm.pages[path] as? Load.Done)?.json
        val head = full ?: vm.card(id)
        if (head != null) item {
            Row {
                AppIcon(head.s("icon"), 116)
                Column(Modifier.padding(start = 16.dp), Arrangement.spacedBy(6.dp)) {
                    Text(head.s("name"), style = MaterialTheme.typography.headlineSmall)
                    if (full != null) {
                        Text(full.optJSONObject("developer")?.s("name").orEmpty(), color = muted)
                        GetButton(full)
                    } else {
                        Box(Modifier.size(120.dp, 14.dp).placeholder())
                        Box(Modifier.size(92.dp, 36.dp).placeholder(RoundedCornerShape(18.dp)))
                    }
                }
            }
        }
        load(vm, path) { a ->
            item {
                Row(Modifier.fillMaxWidth().panel().padding(vertical = 16.dp)) {
                    Stat("Rating", if (a.isNull("rating")) "New" else "★ ${a.s("rating")}")
                    Stat("Size", Formatter.formatShortFileSize(context, a.optLong("size")))
                    Stat("Version", a.s("version_name"))
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(a.strings("screenshots")) { AsyncImage(it, "Screenshot", Modifier.height(400.dp).widthIn(min = 190.dp).clip(RoundedCornerShape(26.dp))) }
                }
            }
            block("About", a.s("description"))
            if (a.s("whats_new").isNotEmpty()) block("What’s new", a.s("whats_new"))
            val permissions = a.strings("permissions")
            block("Permissions", if (permissions.isEmpty()) "No special permissions" else permissions.joinToString("\n") { it.substringAfterLast('.').replace('_', ' ').lowercase() }, Glyph.shield)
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
    if (percent != null) {
        Row(Modifier.tap(CircleShape) { installer.pause(id) }.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(progress = { percent / 100f }, modifier = Modifier.size(36.dp), strokeWidth = 3.dp,
                trackColor = MaterialTheme.colorScheme.secondaryContainer)
            Text("$percent%  Pause", Modifier.padding(start = 10.dp), fontWeight = FontWeight.SemiBold)
        }
    } else {
        Capsule(if (update) "Update" else if (have != null) "Open" else "Get", filled = true, enabled = have == null || update || launch != null) {
            if (have != null && !update) launch?.let { context.startActivity(it) } else installer.get(a)
        }
    }
}
