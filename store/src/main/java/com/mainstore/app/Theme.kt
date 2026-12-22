package com.mainstore.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import android.app.Activity
import android.content.res.Configuration
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF000000), onPrimary = Color.White,
    background = Color(0xFFF4F4F8), surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000), onSurface = Color(0xFF000000), onSurfaceVariant = Color(0xFF646478),
    secondaryContainer = Color(0xFFE9E9EE), onSecondaryContainer = Color(0xFF000000),
    outlineVariant = Color(0x1F000000), surfaceContainerHigh = Color(0xFFE9E9EE),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFFFFFFF), onPrimary = Color(0xFF000000),
    background = Color(0xFF101012), surface = Color(0xFF1C1C1E),
    onBackground = Color(0xFFFFFFFF), onSurface = Color(0xFFFFFFFF), onSurfaceVariant = Color(0xFFABABB3),
    secondaryContainer = Color(0xFF2C2C2E), onSecondaryContainer = Color(0xFFFFFFFF),
    outlineVariant = Color(0x29FFFFFF), surfaceContainerHigh = Color(0xFF2C2C2E),
)

private fun inter(c: android.content.Context) = FontFamily(listOf(
    "regular" to FontWeight.Normal, "medium" to FontWeight.Medium, "semibold" to FontWeight.SemiBold,
    "bold" to FontWeight.Bold, "extrabold" to FontWeight.ExtraBold,
).map { (name, weight) -> Font(c.resources.getIdentifier("inter_$name", "font", c.packageName), weight) })

private fun Typography.with(f: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = f)
    return Typography(displayLarge.f(), displayMedium.f(), displaySmall.f(), headlineLarge.f(), headlineMedium.f(), headlineSmall.f(),
        titleLarge.f(), titleMedium.f(), titleSmall.f(), bodyLarge.f(), bodyMedium.f(), bodySmall.f(), labelLarge.f(), labelMedium.f(), labelSmall.f())
}

/** 0 follows the phone, 1 light, 2 dark. */
object Appearance { var mode by mutableIntStateOf(0) }

@Composable
fun MainstoreTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    remember { Appearance.mode = context.getSharedPreferences("ui", 0).getInt("theme", 0) }
    val system = isSystemInDarkTheme()
    val dark = when (Appearance.mode) { 1 -> false; 2 -> true; else -> system }
    val device = LocalConfiguration.current
    // Everything that asks whether the screen is dark gets the chosen answer.
    val config = remember(device, dark) {
        Configuration(device).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
    }
    val view = LocalView.current
    val scheme = if (dark) Dark else Light
    SideEffect {
        (view.context as? Activity)?.window?.let {
            val bars = WindowCompat.getInsetsController(it, view)
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
            it.setBackgroundDrawable(ColorDrawable(scheme.background.toArgb()))
        }
    }
    val base = Typography()
    val type = base.copy(
        displaySmall = base.displaySmall.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    )
    val family = remember { inter(context) }
    CompositionLocalProvider(LocalConfiguration provides config) {
        MaterialTheme(colorScheme = scheme, typography = type.with(family)) {
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
