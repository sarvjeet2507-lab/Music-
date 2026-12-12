package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian Dark Canvas
val ObsidianDeep = Color(0xFF060913)
val ObsidianSurface = Color(0xFF0C1222)
val ObsidianElevated = Color(0xFF131C33)

// Core Crystal White Canvas (Default Wallpaper)
val CrystalLightBg = Color(0xFFFFFFFF)
val CrystalLightSurface = Color(0xFFF8FBFF)
val CrystalLightElevated = Color(0xFFFFFFFF)

// Luminous Aurora Accents (Dark)
val AuroraCyan = Color(0xFF38F2E6)
val AuroraEmerald = Color(0xFF2CE6A8)
val SolsticeCoral = Color(0xFFFF6B8B)
val SolsticeAmber = Color(0xFFFFB86C)
val VelvetIndigo = Color(0xFF5D7BFF)
val HorizonAqua = Color(0xFF56CCF2)

// Vibrant Crystal Water Accents (Light - crisp contrast over pure white wallpaper)
val CrystalCyan = Color(0xFF0088A8)
val CrystalEmerald = Color(0xFF048A63)
val CrystalCoral = Color(0xFFE03A64)
val CrystalAmber = Color(0xFFD97706)
val CrystalIndigo = Color(0xFF3B5BDB)

// Frosted Glass Tokens (Dark Defaults)
val GlassFillSubtle = Color(0x14FFFFFF)
val GlassFillMedium = Color(0x1FFFFFFF)
val GlassFillStrong = Color(0x2BFFFFFF)
val GlassBorderTop = Color(0x47FFFFFF)
val GlassBorderBottom = Color(0x12FFFFFF)
val GlassHighlight = Color(0x33FFFFFF)

// Typography Tokens (Dark Defaults)
val TextPrimary = Color(0xFFF5F8FF)
val TextSecondary = Color(0xFFB3C0D9)
val TextMuted = Color(0xFF7B8AA8)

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
    glassSubtle = Color(0x14FFFFFF),
    glassMedium = Color(0x22FFFFFF),
    glassStrong = Color(0x30FFFFFF),
    glassBorderTop = Color(0x4DFFFFFF),
    glassBorderBottom = Color(0x14FFFFFF),
    glassMeniscus = Color(0x29FFFFFF),
    glassBottomDepth = Color(0x28060913),
    textPrimary = Color(0xFFF5F8FF),
    textSecondary = Color(0xFFB3C0D9),
    textMuted = Color(0xFF7B8AA8),
    trackInactive = Color(0x29FFFFFF)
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
    glassSubtle = Color(0xB8F5F9FF),
    glassMedium = Color(0xD9F8FBFF),
    glassStrong = Color(0xEBFFFFFF),
    glassBorderTop = Color(0xFFFFFFFF),
    glassBorderBottom = Color(0x240A1E3D),
    glassMeniscus = Color(0xCCFFFFFF),
    glassBottomDepth = Color(0x0F0B2545),
    textPrimary = Color(0xFF0A172B),
    textSecondary = Color(0xFF425673),
    textMuted = Color(0xFF70839E),
    trackInactive = Color(0x1F0A172B)
)

data class AuraPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val tertiaryGlow: Color
)

fun auraPaletteForKey(key: String, isDark: Boolean = true): AuraPalette = when (key) {
    "solstice" -> if (isDark) {
        AuraPalette(SolsticeCoral, SolsticeAmber, Color(0xFF3A1D4D))
    } else {
        AuraPalette(Color(0xFFFFB5C8), Color(0xFFFFDFB0), Color(0xFFF2F6FC))
    }
    "velvet" -> if (isDark) {
        AuraPalette(Color(0xFF22D3EE), SolsticeAmber, Color(0xFF14284B))
    } else {
        AuraPalette(Color(0xFFA6F0F5), Color(0xFFFFDFB2), Color(0xFFEFF5FC))
    }
    "horizon" -> if (isDark) {
        AuraPalette(HorizonAqua, VelvetIndigo, Color(0xFF1A1F47))
    } else {
        AuraPalette(Color(0xFFB3E5FC), Color(0xFFC5D0FD), Color(0xFFF0F5FC))
    }
    else -> if (isDark) {
        AuraPalette(AuroraCyan, AuroraEmerald, Color(0xFF0E2942))
    } else {
        AuraPalette(Color(0xFFA7F3E8), Color(0xFFBAE6FD), Color(0xFFF0F7FC))
    }
}
