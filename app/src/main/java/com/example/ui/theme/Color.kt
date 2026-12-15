package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core 100% Pure Black AMOLED Canvas (True OLED Pixels-Off Black)
val ObsidianDeep = Color(0xFF000000)
val ObsidianSurface = Color(0xFF000000)
val ObsidianElevated = Color(0xFF060606)

// Core Crystal Water Light Canvas (Luminous Glacial Ice Mist so white liquid glass gleams clearly)
val CrystalLightBg = Color(0xFFF1F7FE)
val CrystalLightSurface = Color(0xFFF7FBFF)
val CrystalLightElevated = Color(0xFFFFFFFF)

// Luminous Aurora Accents (AMOLED Dark)
val AuroraCyan = Color(0xFF42F5EC)
val AuroraEmerald = Color(0xFF30EBA9)
val SolsticeCoral = Color(0xFFFF6E91)
val SolsticeAmber = Color(0xFFFFBE73)
val VelvetIndigo = Color(0xFF6684FF)
val HorizonAqua = Color(0xFF5AD2F7)

// Vibrant Crystal Water Accents (Light - crisp contrast over glacial crystal mist)
val CrystalCyan = Color(0xFF007EA3)
val CrystalEmerald = Color(0xFF058A62)
val CrystalCoral = Color(0xFFDC3660)
val CrystalAmber = Color(0xFFD47206)
val CrystalIndigo = Color(0xFF3958D6)

// Frosted Pure Water Liquid Glass Tokens (Pure Dark Defaults - Zero White Glare)
val GlassFillSubtle = Color(0xFF000000)
val GlassFillMedium = Color(0xFF04070A)
val GlassFillStrong = Color(0xFF070C10)
val GlassBorderTop = Color(0x45266885)
val GlassBorderBottom = Color(0x26113040)
val GlassHighlight = Color(0x221C5873)

// Typography Tokens (Pure Dark Defaults - High-Contrast Crisp Readability)
val TextPrimary = Color(0xFFEAF4FA)
val TextSecondary = Color(0xFFB5C9D8)
val TextMuted = Color(0xFF7F99AD)

data class AuraGlassColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val elevated: Color,
    val accentPrimary: Color,
    val accentEmerald: Color,
    val accentCoral: Color,
    val accentAmber: Color,
    val onAccent: Color,
    val glassSubtle: Color,
    val glassMedium: Color,
    val glassStrong: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val glassMeniscus: Color,
    val glassBottomDepth: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val trackInactive: Color
)

val DarkAuraGlassColors = AuraGlassColors(
    isDark = true,
    background = ObsidianDeep,
    surface = ObsidianSurface,
    elevated = ObsidianElevated,
    accentPrimary = AuroraCyan,
    accentEmerald = AuroraEmerald,
    accentCoral = SolsticeCoral,
    accentAmber = SolsticeAmber,
    onAccent = ObsidianDeep,
    glassSubtle = Color(0xFF000000),
    glassMedium = Color(0xFF04070A),
    glassStrong = Color(0xFF070C10),
    glassBorderTop = Color(0x45266885),
    glassBorderBottom = Color(0x24113040),
    glassMeniscus = Color(0x1E1B5670),
    glassBottomDepth = Color(0xFF000000),
    textPrimary = Color(0xFFEAF4FA),
    textSecondary = Color(0xFFB5C9D8),
    textMuted = Color(0xFF7F99AD),
    trackInactive = Color(0x3B1A3C50)
)

val LightAuraGlassColors = AuraGlassColors(
    isDark = false,
    background = CrystalLightBg,
    surface = CrystalLightSurface,
    elevated = CrystalLightElevated,
    accentPrimary = CrystalCyan,
    accentEmerald = CrystalEmerald,
    accentCoral = CrystalCoral,
    accentAmber = CrystalAmber,
    onAccent = Color.White,
    glassSubtle = Color(0x8CFFFFFF),
    glassMedium = Color(0xB5FFFFFF),
    glassStrong = Color(0xDBFFFFFF),
    glassBorderTop = Color(0xFFFFFFFF),
    glassBorderBottom = Color(0x360C2D57),
    glassMeniscus = Color(0xF2FFFFFF),
    glassBottomDepth = Color(0x220A305C),
    textPrimary = Color(0xFF08172B),
    textSecondary = Color(0xFF3E5573),
    textMuted = Color(0xFF6B809E),
    trackInactive = Color(0x1C0A1E3D)
)

data class AuraPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val tertiaryGlow: Color
)

fun auraPaletteForKey(key: String, isDark: Boolean = true): AuraPalette = when (key) {
    "solstice" -> if (isDark) {
        AuraPalette(SolsticeCoral, SolsticeAmber, Color(0xFF000000))
    } else {
        AuraPalette(Color(0xFFFFA8C0), Color(0xFFFFD8A3), Color(0xFFE7F0FD))
    }
    "velvet" -> if (isDark) {
        AuraPalette(Color(0xFF28DDF7), SolsticeAmber, Color(0xFF000000))
    } else {
        AuraPalette(Color(0xFF8BEAF5), Color(0xFFFFD6A1), Color(0xFFE5F1FC))
    }
    "horizon" -> if (isDark) {
        AuraPalette(HorizonAqua, VelvetIndigo, Color(0xFF000000))
    } else {
        AuraPalette(Color(0xFF9ADDFC), Color(0xFFB8C6FF), Color(0xFFE6F0FC))
    }
    else -> if (isDark) {
        AuraPalette(AuroraCyan, AuroraEmerald, Color(0xFF000000))
    } else {
        AuraPalette(Color(0xFF8FF0E2), Color(0xFFA0DCFF), Color(0xFFE4F2FC))
    }
}
