package com.mainstore.app

import androidx.compose.ui.unit.sp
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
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
    override fun attachBaseContext(base: android.content.Context) = super.attachBaseContext(AppLanguage.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MainstoreTheme { Consent { Store() } } }
    }

    override fun onStart() { super.onStart(); Screen.visible = true }
    override fun onStop() { Screen.visible = false; super.onStop() }
}

enum class Tab(private val key: String) { Today("today"), Games("games"), Apps("apps"), Search("search"); val label get() = tr(key) }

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
    val tabs = listOfNotNull(Tab.Today, Tab.Games.takeIf { games }, Tab.Apps, Tab.Search)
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
                // Fade only: nothing moves sideways or changes size.
                (fadeIn(tween(200, delayMillis = 60)) togetherWith fadeOut(tween(60))) using null
            }) { (depth, key) ->
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                    LocalAccount provides { open("profile") }) {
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
        val height by animateDpAsState(if (compact) 46.dp else 52.dp, spring(.75f, 380f), label = "bar")
        TabCapsule(tabs, tab, compact, height, source, haze,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 6.dp).fillMaxWidth()) {
            chosen = it
            stack = arrayListOf()
        }
        if (page != null) {
            GlassCircle(source, haze, tr("back"), 46.dp, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 16.dp, top = 8.dp),
                { pop() }) { Icon(Glyph.back, tr("back")) }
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

/** The bar is positioned by finger coordinates, so it stays left to right in every language. */
@Composable
private fun TabCapsule(tabs: List<Tab>, selected: Tab, compact: Boolean, height: Dp, source: GlassSource, haze: HazeState,
                       modifier: Modifier, choose: (Tab) -> Unit) =
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
    ) { TabCapsuleLtr(tabs, selected, compact, height, source, haze, modifier, choose) }

/** Floating capsule; the highlight can be tapped or dragged between tabs. */
@Composable
private fun TabCapsuleLtr(tabs: List<Tab>, selected: Tab, compact: Boolean, height: Dp, source: GlassSource, haze: HazeState,
                       modifier: Modifier, choose: (Tab) -> Unit) {
    val latest by rememberUpdatedState(choose)
    var drag by remember { mutableStateOf<Float?>(null) }
    val dark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(modifier.height(height).liquidGlass(source, haze, height / 2).padding(horizontal = 4.dp, vertical = 2.dp)) {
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
            Box(Modifier.offset(x = x).width(width).fillMaxHeight().padding(horizontal = 4.dp).graphicsLayer { scaleX = swell; scaleY = swell }
                .softShadow(40.dp, Color(0x1F000000), 10.dp, 3.dp).clip(CircleShape)
                .background(if (dark) Color.White.copy(.14f) else Color.White.copy(.92f)))
        }
        val line = MaterialTheme.colorScheme.outlineVariant
        Row(Modifier.drawBehind {
            for (i in 1 until tabs.size) drawRect(line, Offset(widthPx * i, size.height / 2 - 10.dp.toPx()), Size(1.dp.toPx(), 20.dp.toPx()))
        }.pointerInput(tabs, widthPx) {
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
                    if (!compact) Text(it.label, color = color, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
