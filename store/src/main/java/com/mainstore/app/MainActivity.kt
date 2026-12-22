package com.mainstore.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.*

private val Light = lightColorScheme(primary = Color(0xFF08766A), onPrimary = Color.White, background = Color(0xFFF2F4F8),
    surface = Color.White, onBackground = Color(0xFF0E1726), onSurface = Color(0xFF0E1726), onSurfaceVariant = Color(0xFF5B6575),
    secondaryContainer = Color(0xFFDCEFEA), onSecondaryContainer = Color(0xFF06443D))
private val Dark = darkColorScheme(primary = Color(0xFF45D6C0), onPrimary = Color(0xFF00201C), background = Color(0xFF0A0F16),
    surface = Color(0xFF151D28), onBackground = Color(0xFFEDF1F7), onSurface = Color(0xFFEDF1F7), onSurfaceVariant = Color(0xFF9AA5B5),
    secondaryContainer = Color(0xFF17332F), onSecondaryContainer = Color(0xFFB8F2E8))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light) { Store() } }
    }
}

enum class Tab(val label: String) { Today("Today"), Games("Games"), Apps("Apps"), Search("Search") }

@Composable
fun Store(vm: StoreViewModel = viewModel()) {
    var chosen by rememberSaveable { mutableStateOf<Tab?>(null) }
    var appId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.load("/config"); vm.load("/today") }
    val games = (vm.pages["/config"] as? Load.Done)?.json?.optBoolean("has_games") == true
    val today = (vm.pages["/today"] as? Load.Done)?.json
    val todayEmpty = today != null && today.list("featured").isEmpty() && today.list("new").isEmpty()
    val tab = chosen ?: if (todayEmpty) Tab.Apps else Tab.Today
    val haze = remember { HazeState() }
    val source = rememberGlassSource()
    val bg = MaterialTheme.colorScheme.background
    val glass = HazeStyle(backgroundColor = bg, tint = HazeTint(MaterialTheme.colorScheme.surface.copy(alpha = .65f)), blurRadius = 24.dp)
    BackHandler(appId != null) { appId = null }

    val holder = rememberSaveableStateHolder()
    val tabs = Tab.entries.filter { it != Tab.Games || games }

    Box(Modifier.fillMaxSize().background(bg)) {
        Box(Modifier.fillMaxSize().hazeSource(haze).glassSource(source).background(bg)
            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary.copy(.14f), Color.Transparent), endY = 900f))) {
            AnimatedContent(appId ?: tab.name, label = "page",
                transitionSpec = { (fadeIn(tween(220)) + scaleIn(initialScale = .96f)) togetherWith fadeOut(tween(120)) }) { key ->
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                    holder.SaveableStateProvider(key) {
                        when (key) {
                            "Today" -> TodayPage(vm) { appId = it }
                            "Games" -> ShelfPage(vm, "game") { appId = it }
                            "Apps" -> ShelfPage(vm, "app") { appId = it }
                            "Search" -> SearchPage(vm) { appId = it }
                            "profile" -> ProfilePage({ appId = it }) { appId = null }
                            else -> AppPage(vm, key) { appId = null }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().hazeEffect(haze, glass).statusBarsPadding())
        if (appId == null) {
            Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp).liquidGlass(source, haze, glass, 24.dp)
                .size(48.dp).clickable(onClickLabel = "Account") { appId = "profile" }, Alignment.Center) {
                Icon(Icons.Default.Person, "Account")
            }
            BoxWithConstraints(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp)
                .liquidGlass(source, haze, glass, 34.dp).padding(5.dp).height(58.dp)) {
                val width = maxWidth / tabs.size
                val x by animateDpAsState(width * tabs.indexOf(tab).coerceAtLeast(0), spring(.7f, Spring.StiffnessMediumLow), label = "pill")
                Box(Modifier.offset(x = x).width(width).fillMaxHeight().clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(.16f)))
                Row {
                    tabs.forEach {
                        val color = if (tab == it) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        Column(Modifier.width(width).fillMaxHeight().clip(CircleShape).selectable(tab == it, role = Role.Tab) { chosen = it },
                            Arrangement.Center, Alignment.CenterHorizontally) {
                            Icon(tabIcon(it), null, tint = color)
                            Text(it.label, color = color, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

/** A blurred pane with a light edge that is brightest at the top. */
fun Modifier.glass(haze: HazeState, style: HazeStyle, shape: Shape) = clip(shape).hazeEffect(haze, style)
    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(.5f), Color.White.copy(.08f))), shape)

private fun tabIcon(tab: Tab) = ImageVector.Builder(tab.name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(when (tab) {
    Tab.Today -> "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M6 14h12v4H6z"
    Tab.Games -> "M12 2l4 4-4 4-4-4z M12 14l4 4-4 4-4-4z M6 8l4 4-4 4-4-4z M18 8l4 4-4 4-4-4z"
    Tab.Apps -> "M3 3h8v8H3z M13 3h8v8h-8z M3 13h8v8H3z M17 13a4 4 0 1 1 0 8a4 4 0 0 1 0-8z"
    Tab.Search -> "M10 3a7 7 0 1 0 4.2 12.6l5 5 1.9-1.9-5-5A7 7 0 0 0 10 3z M10 6a4 4 0 1 1 0 8a4 4 0 0 1 0-8z"
}), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black)).build()
