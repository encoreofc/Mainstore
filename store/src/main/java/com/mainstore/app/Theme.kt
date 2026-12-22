package com.mainstore.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF4F3FF0), onPrimary = Color.White,
    background = Color(0xFFF7F7FA), surface = Color.White,
    onBackground = Color(0xFF0B0B10), onSurface = Color(0xFF0B0B10), onSurfaceVariant = Color(0xFF71717C),
    secondaryContainer = Color(0xFFEFEEFE), onSecondaryContainer = Color(0xFF3D2FD6),
    outlineVariant = Color(0x12000000), surfaceContainerHigh = Color.White,
)
private val Dark = darkColorScheme(
    primary = Color(0xFF9A90FF), onPrimary = Color(0xFF12084F),
    background = Color(0xFF07070A), surface = Color(0xFF17171C),
    onBackground = Color(0xFFF4F4F7), onSurface = Color(0xFFF4F4F7), onSurfaceVariant = Color(0xFF9D9DA8),
    secondaryContainer = Color(0xFF26233F), onSecondaryContainer = Color(0xFFCFCAFF),
    outlineVariant = Color(0x1AFFFFFF), surfaceContainerHigh = Color(0xFF1F1F26),
)

@Composable
fun MainstoreTheme(content: @Composable () -> Unit) {
    val base = Typography()
    val type = base.copy(
        displaySmall = base.displaySmall.copy(fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    )
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = type, content = content)
}
