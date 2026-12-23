package com.mainstore.app

import androidx.compose.ui.layout.layout
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.text.format.Formatter
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.compositionLocalOf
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

val LocalAccount = compositionLocalOf<(() -> Unit)?> { null }

@Composable
private fun Page(top: Int = 16, content: LazyListScope.() -> Unit) {
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top.dp, bottom = 96.dp + inset),
        verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

@Composable
private fun AccountButton() {
    val open = LocalAccount.current ?: return
    val context = LocalContext.current
    val picture = Session.cached(context, "me")?.s("picture").orEmpty()
    Box(Modifier.size(40.dp).tap(CircleShape, onClick = open).background(MaterialTheme.colorScheme.surface), Alignment.Center) {
        if (picture.isEmpty()) Icon(Glyph.person, tr("account"), Modifier.size(22.dp))
        else AsyncImage(picture, tr("account"), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

private fun LazyListScope.title(text: String, over: String = "") = item {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            if (over.isNotEmpty()) Text(over, color = muted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(text, style = MaterialTheme.typography.displaySmall)
        }
        AccountButton()
    }
}

private fun LazyListScope.heading(text: String) = item { Text(text, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleLarge) }

private fun LazyListScope.note(icon: ImageVector, head: String, body: String) = item {
    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(40.dp), tint = muted)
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
fun SkeletonRows(count: Int = 4) = Column(Modifier.fillMaxWidth()) {
    repeat(count) {
        Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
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
            Column(Modifier.fillMaxWidth().padding(28.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                Icon(Glyph.offline, null, Modifier.size(40.dp), tint = muted)
                Text(if (state.id == "offline") tr("no_connection") else tr("can_t_load_this_right_now"), style = MaterialTheme.typography.titleMedium)
                Capsule(tr("retry"), filled = true) { vm.load(path, true) }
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
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open(a.s("id")) }.padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (rank > 0) Text("$rank", Modifier.width(32.dp), style = MaterialTheme.typography.titleLarge)
        AppIcon(a.s("icon"), 60)
        Column(Modifier.weight(1f).padding(start = 14.dp), Arrangement.spacedBy(2.dp)) {
            Text(a.s("name"), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(a.s("summary"), color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            if (!a.isNull("rating")) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(a.s("rating"), color = muted, style = MaterialTheme.typography.labelMedium)
                Icon(Glyph.star, null, Modifier.padding(start = 3.dp).size(12.dp), tint = muted)
            }
        }
    }

/** Rows sit directly on the page, without a card around them. */
@Composable
private fun AppList(list: List<JSONObject>, open: (String) -> Unit, modifier: Modifier, ranked: Boolean = false) =
    Column(modifier) { list.forEachIndexed { i, a -> AppRow(a, open, if (ranked) i + 1 else 0) } }

/** Sideways shelf, three apps per panel, with the next one peeking in. */
private fun LazyListScope.shelf(list: List<JSONObject>, open: (String) -> Unit) = item {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
        items(list.chunked(3)) { AppList(it, open, Modifier.width(300.dp)) }
    }
}

@Composable
fun TodayPage(vm: StoreViewModel, open: (String) -> Unit) {
    val top = "/apps?type=app&sort=top"
    LaunchedEffect(Unit) { vm.load(top) }
    Page {
    title(tr("today"), LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag(tr("lang")))))
    item { Updates(vm, open) }
    load(vm, "/today") { data ->
        items(data.list("featured")) { f ->
            Box(Modifier.fillMaxWidth().height(320.dp)
                .softShadow(24.dp, Color(0x33000000), 28.dp, 14.dp)
                .tap(RoundedCornerShape(24.dp)) { open(f.s("app_id")) }
                .background(Color(0xFF1C1C1C))) {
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
        if (fresh.isNotEmpty()) { heading(tr("new_apps")); shelf(fresh, open) }
        else if (data.list("featured").isEmpty()) {
            val popular = (vm.pages[top] as? Load.Done)?.json?.list("apps").orEmpty()
            if (popular.isNotEmpty()) { heading(tr("top_apps")); item { AppList(popular, open, Modifier.fillMaxWidth(), ranked = true) } }
        }
    }
    }
}

@Composable
fun ShelfPage(vm: StoreViewModel, type: String, category: String, pick: (String) -> Unit, open: (String) -> Unit) {
    val path = "/apps?type=$type&sort=top" + if (category.isEmpty()) "" else "&category=$category"
    LaunchedEffect(path) { vm.load(path); vm.load("/categories") }
    Page {
        title(if (type == "game") tr("games") else tr("apps"))
        val all = (vm.pages["/categories"] as? Load.Done)?.json?.list("categories").orEmpty().filter { it.s("type") == type }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                items(listOf("" to tr("all")) + all.map { it.s("id") to it.s("name") }) { (id, name) ->
                    val on = category == id
                    Box(Modifier.tap(CircleShape) { pick(id) }
                        .background(if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 18.dp, vertical = 10.dp)) {
                        Text(name, color = if (on) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        load(vm, path) { data ->
            val list = data.list("apps")
            if (list.isNotEmpty()) heading(tr("top_charts"))
            if (list.isEmpty()) note(Glyph.box, tr("nothing_here_yet"), if (category.isEmpty()) tr("check_back_soon") else tr("try_another_category"))
            else item { AppList(list, open, Modifier.fillMaxWidth(), ranked = true) }
        }
    }
}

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
        title(tr("search"))
        item {
            Row(Modifier.fillMaxWidth().panel().padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyph.search, null, tint = muted)
                Box(Modifier.weight(1f).padding(start = 12.dp)) {
                    if (query.isEmpty()) Text(tr("apps_and_games"), color = muted)
                    BasicTextField(query, { query = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary))
                }
            }
        }
        if (query.isNotBlank()) {
            if (found == null) load(vm, path) {}
            else if (found.isEmpty()) note(Glyph.search, tr("no_results"), tr("check_the_spelling_or_try_a_shorter_word"))
            else item { AppList(found, open, Modifier.fillMaxWidth()) }
        } else {
            val categories = (vm.pages["/categories"] as? Load.Done)?.json?.list("categories").orEmpty().filter { it.s("type") == "app" }
            if (categories.isNotEmpty()) heading(tr("browse"))
            items(categories) { c ->
                Row(Modifier.fillMaxWidth().tap(RoundedCornerShape(8.dp)) { browse(c.s("id")) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(c.s("name"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Icon(Glyph.next, null, Modifier.size(18.dp), tint = muted)
                }
            }
        }
    }
}

@Composable
private fun RowScope.Stat(label: String, value: String, star: Boolean = false) = Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, color = muted, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), fontWeight = FontWeight.SemiBold)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (star) Icon(Glyph.star, null, Modifier.padding(start = 3.dp).size(14.dp))
    }
}

private fun LazyListScope.block(head: String, body: String) = item { Fold(head, body) }

/** Four lines first; the rest on request. */
@Composable
private fun Fold(head: String, body: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    var cut by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable(enabled = cut) { open = !open }, Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(Modifier.padding(bottom = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        SectionHead(head)
        Text(body, color = muted, style = MaterialTheme.typography.bodyMedium, maxLines = if (open) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis, onTextLayout = { if (!open) cut = it.hasVisualOverflow })
        if (cut) Text(if (open) tr("less") else tr("more"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}

/** Only what the store really does: approval before listing, hash and signature before install. */
@Composable
private fun Checked() = Row(Modifier.fillMaxWidth().frost(22.dp).padding(horizontal = 21.dp, vertical = 12.dp)) {
    Icon(Glyph.shield, null, Modifier.size(26.dp))
    Column(Modifier.padding(start = 10.dp), Arrangement.spacedBy(2.dp)) {
        Text(tr("checked_by_mainstore"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp))
        Text(tr("reviewed_before_it_was_listed_file_and_signature_are_verified_before_it_installs"),
            color = muted, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.25.sp, lineHeight = 15.sp))
    }
}

@Composable
fun AppPage(vm: StoreViewModel, id: String) {
    val context = LocalContext.current
    val path = "/apps/$id"
    LaunchedEffect(path) { vm.load(path) }
    var settled by remember { mutableStateOf(false) }
    // The heavy part is built after the page has faded in.
    LaunchedEffect(Unit) { delay(280); settled = true }
    Page(top = 62) {
        val full = (vm.pages[path] as? Load.Done)?.json
        val head = full ?: vm.card(id)
        if (head != null) item {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    InstallIcon(head, id)
                    Column(Modifier.padding(start = 12.dp), Arrangement.spacedBy(5.dp)) {
                        Text(head.s("name"), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.5.sp, lineHeight = 26.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (full != null) Text(full.optJSONObject("developer")?.s("name").orEmpty(), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp, lineHeight = 16.sp))
                        else Text(" ", Modifier.width(120.dp).placeholder(), style = MaterialTheme.typography.bodyMedium)
                        if (head.s("summary").isNotEmpty()) Text(head.s("summary"), color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.75.sp, lineHeight = 15.5.sp))
                    }
                }
                if (full != null) GetButton(full)
                else Box(Modifier.fillMaxWidth().height(48.dp).placeholder(RoundedCornerShape(24.dp)))
            }
        }
        if (settled) load(vm, path) { a ->
            item {
                val line = MaterialTheme.colorScheme.outlineVariant
                val columns = if (a.isNull("rating")) 2 else 3
                Row(Modifier.layout { m, c ->
                    val extra = 11.dp.roundToPx()
                    val p = m.measure(c.copy(minWidth = c.maxWidth + extra, maxWidth = c.maxWidth + extra))
                    layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
                }.padding(top = 2.dp, bottom = 6.dp).drawBehind {
                    for (i in 1 until columns) drawRect(line, Offset(size.width * i / columns, 0f), Size(1.dp.toPx(), size.height))
                }) {
                    if (!a.isNull("rating")) Stat(tr("rating"), a.s("rating"), true)
                    Stat(tr("size"), Formatter.formatShortFileSize(context, a.optLong("size")))
                    Stat(tr("version"), a.s("version_name"))
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    items(a.strings("screenshots")) { Shot(it) }
                }
            }
            item { Checked() }
            block(tr("about"), a.s("description"))
            if (a.s("whats_new").isNotEmpty()) block(tr("what_s_new"), a.s("whats_new"))
            item { Permissions(a.strings("permissions")) }
            item { Reviews(vm, a) }
        }
    }
}

/** Two to a screen; each keeps the shape of its picture. */
@Composable
private fun Shot(url: String) {
    var ratio by remember(url) { mutableFloatStateOf(9f / 16f) }
    val width = (LocalConfiguration.current.screenWidthDp.dp - 43.dp) / 2
    AsyncImage(url, tr("screenshot"), Modifier.size(width, width / ratio).clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.secondaryContainer), contentScale = ContentScale.Crop,
        onSuccess = { val s = it.painter.intrinsicSize; if (s.height > 0f) ratio = (s.width / s.height).coerceIn(1 / 2.3f, 2.3f) })
}

/** Mainstore's mark: a glass pane leaves the icon as it downloads, then rests behind it once installed. */
@Composable
private fun InstallIcon(a: JSONObject, id: String, installer: Installer = viewModel()) {
    val context = LocalContext.current
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resumed++; onPauseOrDispose {} }
    val name = a.s("package")
    val installed = remember(resumed, name) {
        name.isNotEmpty() && runCatching {
            PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(name, 0)) >= a.optLong("version_code")
        }.getOrDefault(false)
    }
    val percent = installer.progress[id]
    val done by animateFloatAsState((percent ?: 0) / 100f, tween(220), label = "done")
    val behind by animateFloatAsState(if (installed && percent == null) 1f else 0f, tween(500), label = "behind")
    val ink = MaterialTheme.colorScheme.onSurface
    val glass = MaterialTheme.colorScheme.surface.copy(alpha = .72f)
    val pane = if (MaterialTheme.colorScheme.background.red < .5f) Color(0xFF2E2E32) else Color(0xFFC9C9D1)
    val shape = RoundedCornerShape(19.dp)
    Box(Modifier.padding(top = 9.dp, end = 10.dp).size(80.dp)) {
        Box(Modifier.align(Alignment.Center).size(74.dp).graphicsLayer {
            translationX = 14.dp.toPx() * behind; translationY = -6.5.dp.toPx() * behind; alpha = behind
        }.background(pane, shape))
        AppIcon(a.s("icon"), 80)
        if (percent != null) Box(Modifier.matchParentSize().clip(shape).drawBehind {
            val y = size.height * done
            drawRect(glass, Offset(0f, y), Size(size.width, size.height - y))
            drawRect(ink, Offset(0f, y), Size(size.width, 2.dp.toPx()))
        })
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
    // Already downloaded, for example when the install prompt was dismissed.
    val ready = remember(resumed, percent) { Downloads.file(context, a.s("sha256")).length() == a.optLong("size") }
    // Asked once, at the first download; the download starts whatever the answer is.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { installer.get(a) }
    fun start() {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        else installer.get(a)
    }
    if (percent != null) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                Text(when {
                    installer.waiting[id] == true -> tr("waiting", percent)
                    percent >= 100 -> tr("preparing_to_install")
                    else -> tr("downloading", percent)
                }, style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth(),
                    trackColor = MaterialTheme.colorScheme.secondaryContainer)
            }
            Capsule(tr("pause")) { installer.pause(id) }
        }
    } else {
        val fresh = have == null || update
        val label = if (fresh && ready) tr("install") else if (update) tr("update") else if (have != null) tr("open") else tr("get")
        val enabled = have == null || update || launch != null
        // Flat and solid: black on light, pure white on dark. No glass, shadow or bounce.
        val colors = MaterialTheme.colorScheme
        Box(Modifier.fillMaxWidth().height(48.dp).clip(CircleShape)
            .background(if (enabled) colors.primary else colors.secondaryContainer)
            .clickable(enabled = enabled) { if (have != null && !update) launch?.let { context.startActivity(it) } else start() }, Alignment.Center) {
            Text(label, color = if (enabled) colors.onPrimary else colors.onSurfaceVariant, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp))
        }
    }
}
