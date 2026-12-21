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
import androidx.compose.ui.graphics.Color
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
    primary = SoftLavender,
    onPrimary = Color.White,
    primaryContainer = SoftLavenderBg,
    onPrimaryContainer = SoftLavender,
    secondary = SoftGreen,
    onSecondary = Color.White,
    secondaryContainer = SoftGreenBg,
    onSecondaryContainer = SoftGreen,
    tertiary = SoftRosePink,
    onTertiary = Color.White,
    background = IcyBlueCanvasMid,
    onBackground = DarkNavyTitle,
    surface = Color(0xFFF3F7FE),
    onSurface = DarkNavyTitle,
    surfaceVariant = Color(0xFFE9F0FC),
    onSurfaceVariant = Color(0xFF475A7B),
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
