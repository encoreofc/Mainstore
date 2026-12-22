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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MainstoreTheme { Store() } }
    }
}

enum class Tab(val label: String) { Today("Today"), Games("Games"), Apps("Apps"), Search("Search") }

@Composable
fun Store(vm: StoreViewModel = viewModel()) {
    var chosen by rememberSaveable { mutableStateOf<Tab?>(null) }
    var appId by rememberSaveable { mutableStateOf<String?>(null) }
    var appCategory by rememberSaveable { mutableStateOf("") }
    var gameCategory by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.load("/config"); vm.load("/today") }
    val games = (vm.pages["/config"] as? Load.Done)?.json?.optBoolean("has_games") == true
    val today = (vm.pages["/today"] as? Load.Done)?.json
    val todayEmpty = today != null && today.list("featured").isEmpty() && today.list("new").isEmpty()
    val tab = chosen ?: if (todayEmpty) Tab.Apps else Tab.Today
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
    LaunchedEffect(tab, appId) { compact = false }
    BackHandler(appId != null) { appId = null }

    val holder = rememberSaveableStateHolder()
    val tabs = listOfNotNull(Tab.Today, Tab.Games.takeIf { games }, Tab.Apps)

    Box(Modifier.fillMaxSize().background(background)) {
        Box(Modifier.fillMaxSize().nestedScroll(scroll).hazeSource(haze).glassSource(source).ambient()) {
            AnimatedContent(appId ?: tab.name, label = "page",
                transitionSpec = { (fadeIn(tween(220)) + scaleIn(spring(.8f, 380f), initialScale = .94f)) togetherWith fadeOut(tween(110)) }) { key ->
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                    holder.SaveableStateProvider(key) {
                        when (key) {
                            "Today" -> TodayPage(vm) { appId = it }
                            "Games" -> ShelfPage(vm, "game", gameCategory, { gameCategory = it }) { appId = it }
                            "Apps" -> ShelfPage(vm, "app", appCategory, { appCategory = it }) { appId = it }
                            "Search" -> SearchPage(vm, { appCategory = it; chosen = Tab.Apps }) { appId = it }
                            "profile" -> ProfilePage { appId = it }
                            else -> AppPage(vm, key)
                        }
                    }
                }
            }
        }
        // Fades content out under the status bar.
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(background, background.copy(.85f), Color.Transparent)))
            .statusBarsPadding().height(14.dp))
        if (appId == null) {
            GlassCircle(source, haze, "Account", 46.dp, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(18.dp),
                { appId = "profile" }) { Icon(Icons.Default.Person, "Account") }
            Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                val height by animateDpAsState(if (compact) 52.dp else 66.dp, spring(.75f, 380f), label = "bar")
                TabCapsule(tabs, tab, compact, height, source, haze, Modifier.weight(1f)) { chosen = it }
                GlassCircle(source, haze, "Search", height, Modifier, { chosen = Tab.Search }) {
                    Icon(tabIcon(Tab.Search), "Search", tint = if (tab == Tab.Search) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                }
            }
        } else {
            GlassCircle(source, haze, "Back", 46.dp, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(18.dp),
                { appId = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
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

/** Floating capsule; the highlight can be tapped or dragged between tabs. */
@Composable
private fun TabCapsule(tabs: List<Tab>, selected: Tab, compact: Boolean, height: Dp, source: GlassSource, haze: HazeState,
                       modifier: Modifier, choose: (Tab) -> Unit) {
    val latest by rememberUpdatedState(choose)
    var drag by remember { mutableStateOf<Float?>(null) }
    val dark = isSystemInDarkTheme()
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
                .softShadow(40.dp, Color(0x1F1A1446), 10.dp, 3.dp).clip(CircleShape)
                .background(if (dark) Color.White.copy(.14f) else Color.White.copy(.92f)))
        }
        Row(Modifier.pointerInput(tabs, widthPx) {
            detectHorizontalDragGestures(
                onDragStart = { drag = it.x },
                onDragEnd = { drag?.let { latest(tabs[(it / widthPx).toInt().coerceIn(0, tabs.lastIndex)]) }; drag = null },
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

private fun tabIcon(tab: Tab) = ImageVector.Builder(tab.name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(when (tab) {
    Tab.Today -> "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M6 14h12v4H6z"
    Tab.Games -> "M12 2l4 4-4 4-4-4z M12 14l4 4-4 4-4-4z M6 8l4 4-4 4-4-4z M18 8l4 4-4 4-4-4z"
    Tab.Apps -> "M3 3h8v8H3z M13 3h8v8h-8z M3 13h8v8H3z M17 13a4 4 0 1 1 0 8a4 4 0 0 1 0-8z"
    Tab.Search -> "M10 3a7 7 0 1 0 4.2 12.6l5 5 1.9-1.9-5-5A7 7 0 0 0 10 3z M10 6a4 4 0 1 1 0 8a4 4 0 0 1 0-8z"
}), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black)).build()
