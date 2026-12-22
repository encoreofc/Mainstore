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
    val bg = MaterialTheme.colorScheme.background
    val glass = HazeStyle(backgroundColor = bg, tint = HazeTint(MaterialTheme.colorScheme.surface.copy(alpha = .65f)), blurRadius = 24.dp)
    BackHandler(appId != null) { appId = null }

    Surface(color = bg, modifier = Modifier.fillMaxSize()) {
        Box {
            Box(Modifier.fillMaxSize().hazeSource(haze)) {
                val id = appId
                if (id != null) AppPage(vm, id) { appId = null }
                else when (tab) {
                    Tab.Today -> TodayPage(vm) { appId = it }
                    Tab.Games -> ShelfPage(vm, "game") { appId = it }
                    Tab.Apps -> ShelfPage(vm, "app") { appId = it }
                    Tab.Search -> SearchPage(vm) { appId = it }
                }
            }
            Box(Modifier.fillMaxWidth().hazeEffect(haze, glass).statusBarsPadding())
            if (appId == null) {
                val shape = RoundedCornerShape(32.dp)
                Surface(color = Color.Transparent, shape = shape, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .08f)),
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp)) {
                    NavigationBar(Modifier.clip(shape).hazeEffect(haze, glass).height(68.dp), containerColor = Color.Transparent, windowInsets = WindowInsets(0)) {
                        Tab.entries.filter { it != Tab.Games || games }.forEach {
                            val icon = when (it) { Tab.Today -> Icons.Default.Home; Tab.Games -> Icons.Default.PlayArrow; Tab.Apps -> Icons.Default.Menu; Tab.Search -> Icons.Default.Search }
                            NavigationBarItem(selected = tab == it, onClick = { chosen = it }, icon = { Icon(icon, null) }, label = { Text(it.label) })
                        }
                    }
                }
            }
        }
    }
}
