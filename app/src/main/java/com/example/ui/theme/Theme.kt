package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.example.data.local.AppThemeMode

private val AuraDarkColorScheme = darkColorScheme(
    primary = AuroraCyan,
    onPrimary = ObsidianDeep,
    primaryContainer = ObsidianElevated,
    onPrimaryContainer = AuroraCyan,
    secondary = SolsticeCoral,
    onSecondary = ObsidianDeep,
    secondaryContainer = ObsidianElevated,
    onSecondaryContainer = SolsticeCoral,
    tertiary = AuroraEmerald,
    onTertiary = ObsidianDeep,
    background = ObsidianDeep,
    onBackground = DarkAuraGlassColors.textPrimary,
    surface = ObsidianSurface,
    onSurface = DarkAuraGlassColors.textPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = DarkAuraGlassColors.textSecondary,
    surfaceContainerLowest = ObsidianDeep,
    surfaceContainerLow = ObsidianDeep,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianElevated,
    surfaceContainerHighest = GlassFillStrong,
    outline = DarkAuraGlassColors.glassBorderTop,
    outlineVariant = DarkAuraGlassColors.glassBorderBottom
)

private val AuraLightColorScheme = lightColorScheme(
    primary = CrystalCyan,
    onPrimary = CrystalLightElevated,
    primaryContainer = CrystalLightSurface,
    onPrimaryContainer = CrystalCyan,
    secondary = CrystalCoral,
    onSecondary = CrystalLightElevated,
    secondaryContainer = CrystalLightSurface,
    onSecondaryContainer = CrystalCoral,
    tertiary = CrystalEmerald,
    onTertiary = CrystalLightElevated,
    background = CrystalLightBg,
    onBackground = LightAuraGlassColors.textPrimary,
    surface = CrystalLightSurface,
    onSurface = LightAuraGlassColors.textPrimary,
    surfaceVariant = CrystalLightElevated,
    onSurfaceVariant = LightAuraGlassColors.textSecondary,
    outline = LightAuraGlassColors.glassBorderBottom,
    outlineVariant = LightAuraGlassColors.glassBorderTop
)

val LocalAuraGlassColors = staticCompositionLocalOf { LightAuraGlassColors }
val LocalWaterLiquidGlassEnabled = staticCompositionLocalOf { true }

object AuraGlassTheme {
    val colors: AuraGlassColors
        @Composable get() = LocalAuraGlassColors.current

    val liquidGlassEnabled: Boolean
        @Composable get() = LocalWaterLiquidGlassEnabled.current
}

val AuraShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun resolveDarkTheme(themeMode: AppThemeMode): Boolean {
    return when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
}

@Composable
fun AuraPlayTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    liquidGlassEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = resolveDarkTheme(themeMode)
    val glassColors = if (isDark) DarkAuraGlassColors else LightAuraGlassColors
    val m3Scheme = if (isDark) AuraDarkColorScheme else AuraLightColorScheme

    CompositionLocalProvider(
        LocalAuraGlassColors provides glassColors,
        LocalWaterLiquidGlassEnabled provides liquidGlassEnabled
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = AuraTypography,
            shapes = AuraShapes,
            content = content
        )
    }
}
