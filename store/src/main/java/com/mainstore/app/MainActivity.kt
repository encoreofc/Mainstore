package com.mainstore.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import dev.chrisbanes.haze.*
import kotlin.math.sign

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MainstoreTheme { Consent { Store() } } }
    }
}

enum class Tab(val label: String) { Today("Today"), Games("Games"), Apps("Apps"), Search("Search") }

@Composable
fun Store(vm: StoreViewModel = viewModel()) {
    val context = LocalContext.current
    val saved = (vm.pages["/today"] as? Load.Done)?.json
    // Decided once from the saved copy, so the screen never jumps to another tab while loading.
    val start = rememberSaveable {
        if (saved != null && saved.list("featured").isEmpty() && saved.list("new").isEmpty()) Tab.Apps else Tab.Today
    }
    var chosen by rememberSaveable { mutableStateOf<Tab?>(null) }
    var stack by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var appCategory by rememberSaveable { mutableStateOf("") }
    var gameCategory by rememberSaveable { mutableStateOf("") }
    val tab = chosen ?: start
    val page = stack.lastOrNull()
    val games = (vm.pages["/config"] as? Load.Done)?.json?.optBoolean("has_games") == true
    val tabs = listOfNotNull(Tab.Today, Tab.Games.takeIf { games }, Tab.Apps)
    fun open(id: String) { stack = ArrayList(stack + id) }
    fun pop() { stack = ArrayList(stack.dropLast(1)) }

    LifecycleResumeEffect(Unit) { vm.load("/config"); vm.load("/today"); onPauseOrDispose {} }
    BackHandler(page == null && chosen != null && chosen != start) { chosen = null }
    BackHandler(page != null) { pop() }

    val haze = remember { HazeState() }
    val source = rememberGlassSource()
    val background = MaterialTheme.colorScheme.background
    var compact by remember { mutableStateOf(false) }
    val scroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -6f) compact = true else if (available.y > 6f) compact = false
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(tab, page) { compact = false }
    val holder = rememberSaveableStateHolder()

    Box(Modifier.fillMaxSize().background(background)) {
        Box(Modifier.fillMaxSize().nestedScroll(scroll).hazeSource(haze).glassSource(source).ambient()) {
            AnimatedContent(stack.size to (page ?: tab.name), label = "page", transitionSpec = {
                val depth = (targetState.first - initialState.first).sign
                if (depth == 0) fadeIn(tween(140)) togetherWith fadeOut(tween(90))
                else (slideInHorizontally(spring(.9f, 380f)) { it / 4 * depth } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(180)) { -it / 8 * depth } + fadeOut(tween(120)))
            }) { (depth, key) ->
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                    holder.SaveableStateProvider("$depth:$key") {
                        when (key) {
                            "Today" -> TodayPage(vm, ::open)
                            "Games" -> ShelfPage(vm, "game", gameCategory, { gameCategory = it }, ::open)
                            "Apps" -> ShelfPage(vm, "app", appCategory, { appCategory = it }, ::open)
                            "Search" -> SearchPage(vm, { appCategory = it; chosen = Tab.Apps }, ::open)
                            "profile" -> ProfilePage(::open)
                            else -> AppPage(vm, key)
                        }
                    }
                }
            }
        }
        // Fades content out under the status bar.
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(background, background.copy(.85f), Color.Transparent)))
            .statusBarsPadding().height(14.dp))
        if (page == null) {
            val picture = remember(stack.size) { Session.cached(context, "me")?.s("picture").orEmpty() }
            GlassCircle(source, haze, "Account", 46.dp, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(18.dp),
                { open("profile") }) {
                if (picture.isEmpty()) Icon(Glyph.person, "Account")
                else AsyncImage(picture, "Account", Modifier.size(38.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            }
            Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                val height by animateDpAsState(if (compact) 52.dp else 66.dp, spring(.75f, 380f), label = "bar")
                TabCapsule(tabs, tab, compact, height, source, haze, Modifier.weight(1f)) { chosen = it }
                GlassCircle(source, haze, "Search", height, Modifier, { chosen = Tab.Search }) {
                    Icon(Glyph.search, "Search", tint = if (tab == Tab.Search) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                }
            }
        } else {
            GlassCircle(source, haze, "Back", 46.dp, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(18.dp),
                { pop() }) { Icon(Glyph.back, "Back") }
        }
    }
}

@Composable
private fun GlassCircle(source: GlassSource, haze: HazeState, label: String, size: Dp, modifier: Modifier,
                        onClick: () -> Unit, content: @Composable () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    Box(modifier.pressScale(touch, .88f).liquidGlass(source, haze, size / 2).size(size)
        .clickable(touch, ripple(), onClickLabel = label, role = Role.Button, onClick = onClick), Alignment.Center) { content() }
}

private fun tabIcon(tab: Tab) = when (tab) {
    Tab.Today -> Glyph.today
    Tab.Games -> Glyph.games
    Tab.Apps -> Glyph.apps
    Tab.Search -> Glyph.search
}

/** Floating capsule; the highlight can be tapped or dragged between tabs. */
@Composable
private fun TabCapsule(tabs: List<Tab>, selected: Tab, compact: Boolean, height: Dp, source: GlassSource, haze: HazeState,
                       modifier: Modifier, choose: (Tab) -> Unit) {
    val latest by rememberUpdatedState(choose)
    var drag by remember { mutableStateOf<Float?>(null) }
    val dark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(modifier.height(height).liquidGlass(source, haze, height / 2).padding(4.dp)) {
        val width = maxWidth / tabs.size
        val density = LocalDensity.current
        val widthPx = with(density) { width.toPx() }
        val index = tabs.indexOf(selected)
        val finger = drag
        val target = if (finger != null) (with(density) { finger.toDp() } - width / 2).coerceIn(0.dp, width * (tabs.size - 1))
            else width * index.coerceAtLeast(0)
        val x by animateDpAsState(target, spring(.68f, 420f), label = "pill")
        val swell by animateFloatAsState(if (finger != null) 1.12f else 1f, spring(.5f, 500f), label = "swell")
        if (index >= 0 || finger != null) {
            Box(Modifier.offset(x = x).width(width).fillMaxHeight().graphicsLayer { scaleX = swell; scaleY = swell }
                .softShadow(40.dp, Color(0x1F000000), 10.dp, 3.dp).clip(CircleShape)
                .background(if (dark) Color.White.copy(.14f) else Color.White.copy(.92f)))
        }
        Row(Modifier.pointerInput(tabs, widthPx) {
            detectHorizontalDragGestures(
                onDragStart = { drag = it.x },
                onDragEnd = {
                    drag?.let { latest(tabs[(it / widthPx).toInt().coerceIn(0, tabs.lastIndex)]) }
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    drag = null
                },
                onDragCancel = { drag = null },
            ) { change, amount -> change.consume(); drag = (drag ?: change.position.x) + amount }
        }) {
            tabs.forEach {
                val color = if (selected == it) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                Column(Modifier.width(width).fillMaxHeight().clip(CircleShape).selectable(selected == it, role = Role.Tab) { latest(it) },
                    Arrangement.Center, Alignment.CenterHorizontally) {
                    Icon(tabIcon(it), it.label, tint = color)
                    if (!compact) Text(it.label, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
