package com.mainstore.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF000000), onPrimary = Color.White,
    background = Color(0xFFF2F2F7), surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000), onSurface = Color(0xFF000000), onSurfaceVariant = Color(0xFF5F6368),
    secondaryContainer = Color(0xFFE9E9EE), onSecondaryContainer = Color(0xFF000000),
    outlineVariant = Color(0x1F000000), surfaceContainerHigh = Color(0xFFE9E9EE),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFFFFFFF), onPrimary = Color(0xFF000000),
    background = Color(0xFF000000), surface = Color(0xFF1C1C1E),
    onBackground = Color(0xFFFFFFFF), onSurface = Color(0xFFFFFFFF), onSurfaceVariant = Color(0xFFA0A0A0),
    secondaryContainer = Color(0xFF2C2C2E), onSecondaryContainer = Color(0xFFFFFFFF),
    outlineVariant = Color(0x29FFFFFF), surfaceContainerHigh = Color(0xFF2C2C2E),
)

@Composable
fun MainstoreTheme(content: @Composable () -> Unit) {
    val base = Typography()
    val type = base.copy(
        displaySmall = base.displaySmall.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    )
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = type, content = content)
}
