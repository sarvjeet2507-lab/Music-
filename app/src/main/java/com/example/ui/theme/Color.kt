package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian Dark Canvas
val ObsidianDeep = Color(0xFF060913)
val ObsidianSurface = Color(0xFF0C1222)
val ObsidianElevated = Color(0xFF131C33)

// Core Crystal Water Light Canvas (Luminous Glacial Ice Mist so white liquid glass gleams clearly)
val CrystalLightBg = Color(0xFFF1F7FE)
val CrystalLightSurface = Color(0xFFF7FBFF)
val CrystalLightElevated = Color(0xFFFFFFFF)

// Luminous Aurora Accents (Dark)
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

// Frosted Glass Tokens (Dark Defaults)
val GlassFillSubtle = Color(0x16FFFFFF)
val GlassFillMedium = Color(0x24FFFFFF)
val GlassFillStrong = Color(0x33FFFFFF)
val GlassBorderTop = Color(0x66FFFFFF)
val GlassBorderBottom = Color(0x18FFFFFF)
val GlassHighlight = Color(0x40FFFFFF)

// Typography Tokens (Dark Defaults)
val TextPrimary = Color(0xFFF6F9FF)
val TextSecondary = Color(0xFFB8C7E0)
val TextMuted = Color(0xFF8191B0)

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
    glassSubtle = Color(0x17FFFFFF),
    glassMedium = Color(0x26FFFFFF),
    glassStrong = Color(0x36FFFFFF),
    glassBorderTop = Color(0x66FFFFFF),
    glassBorderBottom = Color(0x1AFFFFFF),
    glassMeniscus = Color(0x3BFFFFFF),
    glassBottomDepth = Color(0x33050914),
    textPrimary = Color(0xFFF6F9FF),
    textSecondary = Color(0xFFB8C7E0),
    textMuted = Color(0xFF8191B0),
    trackInactive = Color(0x2EFFFFFF)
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
    glassSubtle = Color(0xA8FFFFFF),
    glassMedium = Color(0xCCFFFFFF),
    glassStrong = Color(0xE8FFFFFF),
    glassBorderTop = Color(0xFFFFFFFF),
    glassBorderBottom = Color(0x2B0C2D57),
    glassMeniscus = Color(0xE6FFFFFF),
    glassBottomDepth = Color(0x140A305C),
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
        AuraPalette(SolsticeCoral, SolsticeAmber, Color(0xFF361C4D))
    } else {
        AuraPalette(Color(0xFFFFA8C0), Color(0xFFFFD8A3), Color(0xFFE7F0FD))
    }
    "velvet" -> if (isDark) {
        AuraPalette(Color(0xFF28DDF7), SolsticeAmber, Color(0xFF132A4F))
    } else {
        AuraPalette(Color(0xFF8BEAF5), Color(0xFFFFD6A1), Color(0xFFE5F1FC))
    }
    "horizon" -> if (isDark) {
        AuraPalette(HorizonAqua, VelvetIndigo, Color(0xFF17204D))
    } else {
        AuraPalette(Color(0xFF9ADDFC), Color(0xFFB8C6FF), Color(0xFFE6F0FC))
    }
    else -> if (isDark) {
        AuraPalette(AuroraCyan, AuroraEmerald, Color(0xFF0C2E4A))
    } else {
        AuraPalette(Color(0xFF8FF0E2), Color(0xFFA0DCFF), Color(0xFFE4F2FC))
    }
}
