package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core 100% Pure Black AMOLED Canvas (True OLED Pixels-Off Black)
val ObsidianDeep = Color(0xFF000000)
val ObsidianSurface = Color(0xFF000000)
val ObsidianElevated = Color(0xFF040404)

// Core Crystal Water Light Canvas (Luminous Glacial Ice Mist so white liquid glass gleams clearly)
val CrystalLightBg = Color(0xFFFFFFFF)
val CrystalLightSurface = Color(0xFFFFFFFF)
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

// Pure Black Liquid Glass Tokens (True OLED Black Defaults - Zero Blue/Grey Wash)
val GlassFillSubtle = Color(0xFF000000)
val GlassFillMedium = Color(0xFF020202)
val GlassFillStrong = Color(0xFF050505)
val GlassBorderTop = Color(0xFF1E1E1E)
val GlassBorderBottom = Color(0xFF0E0E0E)
val GlassHighlight = Color(0xFF0B0B0B)

// Soft Multi-Color Pastel & 3D Neumorphism Theme Accents
val SoftLogoBlue = Color(0xFF4F6DF5)
val SoftLogoPurple = Color(0xFF7C3AED)
val ElegantAppTitleBlue = Color(0xFF1D4ED8)
val IcyBlueCanvasTop = Color(0xFFEDF4FF)
val IcyBlueCanvasMid = Color(0xFFE2ECFC)
val IcyBlueCanvasBottom = Color(0xFFE9F1FE)
val NeuShadowCool = Color(0xFFAEC2E0)
val NeuHighlightWhite = Color(0xFFFFFFFF)

val SoftLavender = Color(0xFF7C5CE6)
val SoftLavenderBg = Color(0xFFEEE9FF)
val SoftLavenderBorder = Color(0xFFD7CCFC)
val SoftPurplePlayStart = Color(0xFF9F7AEA)
val SoftPurplePlayEnd = Color(0xFF6D4AFF)
val SoftPurplePlayRing = Color(0xFFD9CCFC)

val SoftTeal = Color(0xFF0D9488)
val SoftTealBg = Color(0xFFE0F7F4)
val SoftTealBorder = Color(0xFF99E6DC)
val SoftPeachOrange = Color(0xFFEA8439)
val SoftPeachBg = Color(0xFFFFEFE2)
val SoftPeachBorder = Color(0xFFFAD3B4)
val SoftMintGreen = Color(0xFF15803D)
val SoftMintBg = Color(0xFFE2F7EA)
val SoftMintBorder = Color(0xFFA7E3BE)
val SoftLightBlue = Color(0xFF2563EB)
val SoftLightBlueBg = Color(0xFFDCEBFF)
val SoftLightBlueBorder = Color(0xFFB3D1FC)
val DarkNavyTitle = Color(0xFF0B1E48)
val MutedDarkGrey = Color(0xFF3E4C63)
val SoftIndigo = Color(0xFF5561D6)
val SoftIndigoBg = Color(0xFFE9ECFE)
val SoftIndigoBorder = Color(0xFFC9CFF8)
val SoftSlateBlue = Color(0xFF3B5578)
val SoftSlateBlueBg = Color(0xFFE5ECF5)
val SoftRosePink = Color(0xFFE05D79)
val SoftRoseBg = Color(0xFFFFE9EE)
val SoftRoseBorder = Color(0xFFF9C6D2)
val SubtleBlue = Color(0xFF3B76E8)
val SubtleBlueBg = Color(0xFFE0ECFF)
val SubtleBlueBorder = Color(0xFFBCD5FC)
val SoftGreen = Color(0xFF1B9E68)
val SoftGreenBg = Color(0xFFDCF5EA)
val SoftGreenBorder = Color(0xFFA5DFC4)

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
    glassMedium = Color(0xFF020202),
    glassStrong = Color(0xFF050505),
    glassBorderTop = Color(0xFF1E1E1E),
    glassBorderBottom = Color(0xFF0E0E0E),
    glassMeniscus = Color(0xFF050505),
    glassBottomDepth = Color(0xFF000000),
    textPrimary = Color(0xFFEAF4FA),
    textSecondary = Color(0xFFB5C9D8),
    textMuted = Color(0xFF7F99AD),
    trackInactive = Color(0xFF161616)
)

val LightAuraGlassColors = AuraGlassColors(
    isDark = false,
    background = IcyBlueCanvasMid,
    surface = Color(0xFFF3F7FE),
    elevated = Color(0xFFFFFFFF),
    accentPrimary = SoftLavender,
    accentEmerald = SoftGreen,
    accentCoral = SoftRosePink,
    accentAmber = SoftPeachOrange,
    onAccent = Color.White,
    glassSubtle = Color(0xFFF0F5FD),
    glassMedium = Color(0xFFF6F9FF),
    glassStrong = Color(0xFFFAFDFE),
    glassBorderTop = Color(0xFFFFFFFF),
    glassBorderBottom = Color(0xFFCEDCF2),
    glassMeniscus = Color(0xFFFFFFFF),
    glassBottomDepth = Color(0xFFC5D5EE),
    textPrimary = DarkNavyTitle,
    textSecondary = Color(0xFF475A7B),
    textMuted = Color(0xFF6B7E9E),
    trackInactive = Color(0xFFD9E4F5)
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
