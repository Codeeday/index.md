package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val ShieldPulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalAppThemeSpec = staticCompositionLocalOf { AppThemeSpec.OBSIDIAN_SENTINEL }

@Composable
fun ShieldPulseTheme(
    activeThemeId: String = AppThemeSpec.OBSIDIAN_SENTINEL.id,
    content: @Composable () -> Unit
) {
    val themeSpec = AppThemeSpec.fromId(activeThemeId)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !themeSpec.isDark
            insetsController.isAppearanceLightNavigationBars = !themeSpec.isDark
        }
    }

    CompositionLocalProvider(LocalAppThemeSpec provides themeSpec) {
        MaterialTheme(
            colorScheme = themeSpec.colorScheme,
            typography = ShieldPulseTypography,
            shapes = ShieldPulseShapes,
            content = content
        )
    }
}
