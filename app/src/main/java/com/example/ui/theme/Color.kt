package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// --- Obsidian Sentinel (Starter Dark Theme) ---
val ObsidianBackground = Color(0xFF0B1120)
val ObsidianSurface = Color(0xFF121B2E)
val ObsidianSurfaceHigh = Color(0xFF1B2740)
val ObsidianPrimary = Color(0xFF22D3EE)
val ObsidianOnPrimary = Color(0xFF042029)
val ObsidianPrimaryContainer = Color(0xFF0C3B4D)
val ObsidianSecondary = Color(0xFF10B981)
val ObsidianOnSecondary = Color(0xFF032318)
val ObsidianSecondaryContainer = Color(0xFF0A3D2C)
val ObsidianTertiary = Color(0xFFF59E0B)
val ObsidianOnTertiary = Color(0xFF2B1902)
val ObsidianTertiaryContainer = Color(0xFF472C05)
val ObsidianText = Color(0xFFF1F5F9)
val ObsidianTextMuted = Color(0xFF94A3B8)
val ObsidianOutline = Color(0xFF2B3B58)

// --- Solaris Amber (150 pts) ---
val SolarisBackground = Color(0xFF120F0C)
val SolarisSurface = Color(0xFF1E1813)
val SolarisSurfaceHigh = Color(0xFF2B221B)
val SolarisPrimary = Color(0xFFF59E0B)
val SolarisOnPrimary = Color(0xFF261600)
val SolarisPrimaryContainer = Color(0xFF4A2E04)
val SolarisSecondary = Color(0xFFFB923C)
val SolarisOnSecondary = Color(0xFF2B1200)
val SolarisSecondaryContainer = Color(0xFF4E2307)
val SolarisTertiary = Color(0xFF38BDF8)
val SolarisOnTertiary = Color(0xFF032030)
val SolarisTertiaryContainer = Color(0xFF0A3B54)
val SolarisText = Color(0xFFFAF5EF)
val SolarisTextMuted = Color(0xFFB5A798)
val SolarisOutline = Color(0xFF45372A)

// --- Emerald Matrix (300 pts) ---
val MatrixBackground = Color(0xFF06130D)
val MatrixSurface = Color(0xFF0D2017)
val MatrixSurfaceHigh = Color(0xFF153123)
val MatrixPrimary = Color(0xFF34D399)
val MatrixOnPrimary = Color(0xFF022618)
val MatrixPrimaryContainer = Color(0xFF09472F)
val MatrixSecondary = Color(0xFFA3E635)
val MatrixOnSecondary = Color(0xFF1A2902)
val MatrixSecondaryContainer = Color(0xFF2D4806)
val MatrixTertiary = Color(0xFF2DD4BF)
val MatrixOnTertiary = Color(0xFF032622)
val MatrixTertiaryContainer = Color(0xFF0A433C)
val MatrixText = Color(0xFFECFDF5)
val MatrixTextMuted = Color(0xFF8AB5A0)
val MatrixOutline = Color(0xFF1F4533)

// --- Nordic Glacier (500 pts, Daylight Light Theme) ---
val GlacierBackground = Color(0xFFF3F6FB)
val GlacierSurface = Color(0xFFFFFFFF)
val GlacierSurfaceHigh = Color(0xFFE5ECF6)
val GlacierPrimary = Color(0xFF0284C7)
val GlacierOnPrimary = Color(0xFFFFFFFF)
val GlacierPrimaryContainer = Color(0xFFD8EFFC)
val GlacierSecondary = Color(0xFF059669)
val GlacierOnSecondary = Color(0xFFFFFFFF)
val GlacierSecondaryContainer = Color(0xFFD1FAE5)
val GlacierTertiary = Color(0xFFD97706)
val GlacierOnTertiary = Color(0xFFFFFFFF)
val GlacierTertiaryContainer = Color(0xFFFEF3C7)
val GlacierText = Color(0xFF0F172A)
val GlacierTextMuted = Color(0xFF475569)
val GlacierOutline = Color(0xFFCBD5E1)

// --- Crimson Velvet (750 pts) ---
val CrimsonBackground = Color(0xFF160A11)
val CrimsonSurface = Color(0xFF23101B)
val CrimsonSurfaceHigh = Color(0xFF331828)
val CrimsonPrimary = Color(0xFFFB7185)
val CrimsonOnPrimary = Color(0xFF2E050E)
val CrimsonPrimaryContainer = Color(0xFF561224)
val CrimsonSecondary = Color(0xFFFBBF24)
val CrimsonOnSecondary = Color(0xFF2A1C00)
val CrimsonSecondaryContainer = Color(0xFF4C3404)
val CrimsonTertiary = Color(0xFFC084FC)
val CrimsonOnTertiary = Color(0xFF22093B)
val CrimsonTertiaryContainer = Color(0xFF3D1466)
val CrimsonText = Color(0xFFFFF1F5)
val CrimsonTextMuted = Color(0xFFBFA0AF)
val CrimsonOutline = Color(0xFF4D273B)

val SemanticErrorDark = Color(0xFFF87171)
val SemanticOnErrorDark = Color(0xFF3B0909)
val SemanticErrorContainerDark = Color(0xFF5C1515)
val SemanticErrorLight = Color(0xFFDC2626)
val SemanticOnErrorLight = Color(0xFFFFFFFF)
val SemanticErrorContainerLight = Color(0xFFFEE2E2)

enum class AppThemeSpec(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val costPoints: Int,
    val isDark: Boolean,
    val colorScheme: ColorScheme
) {
    OBSIDIAN_SENTINEL(
        id = "obsidian_sentinel",
        displayName = "Obsidian Sentinel",
        subtitle = "Midnight navy & electric cyan defense",
        costPoints = 0,
        isDark = true,
        colorScheme = darkColorScheme(
            primary = ObsidianPrimary,
            onPrimary = ObsidianOnPrimary,
            primaryContainer = ObsidianPrimaryContainer,
            onPrimaryContainer = ObsidianText,
            secondary = ObsidianSecondary,
            onSecondary = ObsidianOnSecondary,
            secondaryContainer = ObsidianSecondaryContainer,
            onSecondaryContainer = ObsidianText,
            tertiary = ObsidianTertiary,
            onTertiary = ObsidianOnTertiary,
            tertiaryContainer = ObsidianTertiaryContainer,
            onTertiaryContainer = ObsidianText,
            background = ObsidianBackground,
            onBackground = ObsidianText,
            surface = ObsidianSurface,
            onSurface = ObsidianText,
            surfaceVariant = ObsidianSurfaceHigh,
            onSurfaceVariant = ObsidianTextMuted,
            outline = ObsidianOutline,
            error = SemanticErrorDark,
            onError = SemanticOnErrorDark,
            errorContainer = SemanticErrorContainerDark,
            onErrorContainer = ObsidianText
        )
    ),
    SOLARIS_AMBER(
        id = "solaris_amber",
        displayName = "Solaris Amber",
        subtitle = "Warm obsidian forged with solar gold",
        costPoints = 150,
        isDark = true,
        colorScheme = darkColorScheme(
            primary = SolarisPrimary,
            onPrimary = SolarisOnPrimary,
            primaryContainer = SolarisPrimaryContainer,
            onPrimaryContainer = SolarisText,
            secondary = SolarisSecondary,
            onSecondary = SolarisOnSecondary,
            secondaryContainer = SolarisSecondaryContainer,
            onSecondaryContainer = SolarisText,
            tertiary = SolarisTertiary,
            onTertiary = SolarisOnTertiary,
            tertiaryContainer = SolarisTertiaryContainer,
            onTertiaryContainer = SolarisText,
            background = SolarisBackground,
            onBackground = SolarisText,
            surface = SolarisSurface,
            onSurface = SolarisText,
            surfaceVariant = SolarisSurfaceHigh,
            onSurfaceVariant = SolarisTextMuted,
            outline = SolarisOutline,
            error = SemanticErrorDark,
            onError = SemanticOnErrorDark,
            errorContainer = SemanticErrorContainerDark,
            onErrorContainer = SolarisText
        )
    ),
    EMERALD_MATRIX(
        id = "emerald_matrix",
        displayName = "Emerald Matrix",
        subtitle = "Encrypted forest & neon mint telemetry",
        costPoints = 300,
        isDark = true,
        colorScheme = darkColorScheme(
            primary = MatrixPrimary,
            onPrimary = MatrixOnPrimary,
            primaryContainer = MatrixPrimaryContainer,
            onPrimaryContainer = MatrixText,
            secondary = MatrixSecondary,
            onSecondary = MatrixOnSecondary,
            secondaryContainer = MatrixSecondaryContainer,
            onSecondaryContainer = MatrixText,
            tertiary = MatrixTertiary,
            onTertiary = MatrixOnTertiary,
            tertiaryContainer = MatrixTertiaryContainer,
            onTertiaryContainer = MatrixText,
            background = MatrixBackground,
            onBackground = MatrixText,
            surface = MatrixSurface,
            onSurface = MatrixText,
            surfaceVariant = MatrixSurfaceHigh,
            onSurfaceVariant = MatrixTextMuted,
            outline = MatrixOutline,
            error = SemanticErrorDark,
            onError = SemanticOnErrorDark,
            errorContainer = SemanticErrorContainerDark,
            onErrorContainer = MatrixText
        )
    ),
    NORDIC_GLACIER(
        id = "nordic_glacier",
        displayName = "Nordic Glacier",
        subtitle = "Crisp daylight frost & cobalt clarity",
        costPoints = 500,
        isDark = false,
        colorScheme = lightColorScheme(
            primary = GlacierPrimary,
            onPrimary = GlacierOnPrimary,
            primaryContainer = GlacierPrimaryContainer,
            onPrimaryContainer = GlacierText,
            secondary = GlacierSecondary,
            onSecondary = GlacierOnSecondary,
            secondaryContainer = GlacierSecondaryContainer,
            onSecondaryContainer = GlacierText,
            tertiary = GlacierTertiary,
            onTertiary = GlacierOnTertiary,
            tertiaryContainer = GlacierTertiaryContainer,
            onTertiaryContainer = GlacierText,
            background = GlacierBackground,
            onBackground = GlacierText,
            surface = GlacierSurface,
            onSurface = GlacierText,
            surfaceVariant = GlacierSurfaceHigh,
            onSurfaceVariant = GlacierTextMuted,
            outline = GlacierOutline,
            error = SemanticErrorLight,
            onError = SemanticOnErrorLight,
            errorContainer = SemanticErrorContainerLight,
            onErrorContainer = GlacierText
        )
    ),
    CRIMSON_VELVET(
        id = "crimson_velvet",
        displayName = "Crimson Velvet",
        subtitle = "Velvet burgundy & rose coral prestige",
        costPoints = 750,
        isDark = true,
        colorScheme = darkColorScheme(
            primary = CrimsonPrimary,
            onPrimary = CrimsonOnPrimary,
            primaryContainer = CrimsonPrimaryContainer,
            onPrimaryContainer = CrimsonText,
            secondary = CrimsonSecondary,
            onSecondary = CrimsonOnSecondary,
            secondaryContainer = CrimsonSecondaryContainer,
            onSecondaryContainer = CrimsonText,
            tertiary = CrimsonTertiary,
            onTertiary = CrimsonOnTertiary,
            tertiaryContainer = CrimsonTertiaryContainer,
            onTertiaryContainer = CrimsonText,
            background = CrimsonBackground,
            onBackground = CrimsonText,
            surface = CrimsonSurface,
            onSurface = CrimsonText,
            surfaceVariant = CrimsonSurfaceHigh,
            onSurfaceVariant = CrimsonTextMuted,
            outline = CrimsonOutline,
            error = SemanticErrorDark,
            onError = SemanticOnErrorDark,
            errorContainer = SemanticErrorContainerDark,
            onErrorContainer = CrimsonText
        )
    );

    companion object {
        fun fromId(id: String): AppThemeSpec =
            entries.firstOrNull { it.id == id } ?: OBSIDIAN_SENTINEL
    }
}
