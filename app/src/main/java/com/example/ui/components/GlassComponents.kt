package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.PowerManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.R
import com.example.data.remote.ArtworkCache
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.auraPaletteForKey
import kotlin.math.cos
import kotlin.math.sin

@DrawableRes
fun artworkDrawableForKey(key: String): Int = when (key) {
    "solstice" -> R.drawable.img_cover_solstice_1797088459490
    "velvet" -> R.drawable.img_cover_velvet_1797088479191
    "horizon" -> R.drawable.img_cover_horizon_1797088458811
    else -> R.drawable.img_cover_aurora_1797088478771
}

/**
 * Water Liquid Glass full-screen caustic & dynamic blur backdrop.
 * Adapts seamlessly to Dark, Light, and System themes while pausing GPU animation
 * automatically when idle, in Eco Mode, or in Android Power Saver.
 */
@Composable
fun DynamicAuraBackground(
    artworkKey: String,
    artworkUrl: String,
    dynamicBlurEnabled: Boolean,
    ecoMode: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    // 100% True Pure Black AMOLED canvas in Dark Mode (OLED pixels completely OFF)
    if (colors.isDark) {
        Box(modifier = modifier.fillMaxSize().background(Color.Black))
        return
    }

    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val isSystemPowerSaver = remember(lifecycleState) {
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
    }

    val palette = auraPaletteForKey(artworkKey, isDark = false)
    val primaryGlow by animateColorAsState(
        targetValue = palette.primaryGlow,
        animationSpec = tween(durationMillis = 700),
        label = "primaryGlow"
    )
    val secondaryGlow by animateColorAsState(
        targetValue = palette.secondaryGlow,
        animationSpec = tween(durationMillis = 700),
        label = "secondaryGlow"
    )
    val tertiaryGlow by animateColorAsState(
        targetValue = palette.tertiaryGlow,
        animationSpec = tween(durationMillis = 700),
        label = "tertiaryGlow"
    )
    val bgBase by animateColorAsState(
        targetValue = colors.background,
        animationSpec = tween(durationMillis = 400),
        label = "bgBase"
    )

    val shouldAnimateLiquid = dynamicBlurEnabled && !ecoMode && !isSystemPowerSaver && isResumed
    val driftDurationMs = if (isPlaying) 16_000 else 28_000
    val infiniteTransition = rememberInfiniteTransition(label = "liquidWaterDrift")
    val phase by if (shouldAnimateLiquid) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = driftDurationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "liquidPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.85f) }
    }

    Box(modifier = modifier.fillMaxSize().background(bgBase)) {
        if (dynamicBlurEnabled && !isSystemPowerSaver && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            TrackArtwork(
                artworkUrl = artworkUrl,
                localKey = artworkKey,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(radius = 76.dp)
                    .alpha(if (colors.isDark) 0.34f else 0.11f)
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dx1 = cos(phase) * w * 0.14f
            val dy1 = sin(phase) * h * 0.06f
            val dx2 = sin(phase * 0.85f) * w * 0.16f
            val dy2 = cos(phase * 0.85f) * h * 0.07f
            val dx3 = cos(phase * 0.65f + 1.4f) * w * 0.12f

            // 1. Primary liquid caustic pool (top-left aurora water prism)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = if (colors.isDark) 0.46f else 0.34f),
                        primaryGlow.copy(alpha = if (colors.isDark) 0.12f else 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.16f + dx1, h * 0.12f + dy1),
                    radius = w * 0.92f
                ),
                radius = w * 0.92f,
                center = Offset(w * 0.16f + dx1, h * 0.12f + dy1)
            )

            // 2. Secondary liquid prism bloom (mid-right hydro glow)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryGlow.copy(alpha = if (colors.isDark) 0.36f else 0.28f),
                        secondaryGlow.copy(alpha = if (colors.isDark) 0.08f else 0.07f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.88f + dx2, h * 0.42f + dy2),
                    radius = w * 0.84f
                ),
                radius = w * 0.84f,
                center = Offset(w * 0.88f + dx2, h * 0.42f + dy2)
            )

            // 3. Deep ambient refraction pool (bottom-left lift behind dock)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = if (colors.isDark) 0.24f else 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.24f + dx3, h * 0.86f - dy1 * 0.5f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.24f + dx3, h * 0.86f - dy1 * 0.5f)
            )

            // 4. Adaptive crystal veil (keeps text razor-sharp over soft ambient glow, zero waves)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = if (colors.isDark) {
                        listOf(
                            bgBase.copy(alpha = 0.20f),
                            bgBase.copy(alpha = 0.48f),
                            bgBase.copy(alpha = 0.86f)
                        )
                    } else {
                        listOf(
                            bgBase.copy(alpha = 0.28f),
                            bgBase.copy(alpha = 0.50f),
                            bgBase.copy(alpha = 0.74f)
                        )
                    }
                )
            )
        }
    }
}

/**
 * Draws a clean, wave-free pure crystal-clear water liquid-glass texture across the Dock and UI
 * (smooth diagonal crystal water refraction sweep, curved upper convex water meniscus dome,
 * delicate inner surface-tension Fresnel bevel, and soft lower refraction glow) strictly BEHIND
 * child content so every text label & icon stays razor-sharp with zero waves and zero white dots.
 * In Dark Mode, uses deep oceanic obsidian-aqua glass optics with ZERO white glare/wash.
 */
fun DrawScope.drawPureWaterLiquidTexture(
    isDark: Boolean,
    whiteTextureAlpha: Float = 0.30f,
    subtleAccent: Color? = null,
    pureAquaLens: Boolean = false
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return
    val baseAlpha = whiteTextureAlpha.coerceIn(0.0f, 1.0f)
    if (baseAlpha <= 0.01f) return
    val effectiveAlpha = if (isDark) (baseAlpha * 0.62f).coerceAtMost(0.24f) else baseAlpha.coerceAtMost(0.46f)

    // In Dark Mode (or pureAquaLens mode), use crisp oceanic aqua crystal optics — zero white wash
    val hiTone = when {
        isDark -> Color(0xFF2889AD)
        pureAquaLens -> Color(0xFF42C8E8)
        else -> Color.White
    }
    val midTone = when {
        isDark -> Color(0xFF155470)
        pureAquaLens -> Color(0xFF179CC2)
        else -> Color(0xFFF3FAFF)
    }
    val deepTone = when {
        isDark -> Color(0xFF0B2F42)
        pureAquaLens -> Color(0xFF0A6E8F)
        else -> Color(0xFFE2F4FF)
    }

    // 1. Clean smooth diagonal crystal-water refraction sweep (zero waves, zero dots)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                hiTone.copy(alpha = effectiveAlpha * (if (isDark) 0.14f else 0.18f)),
                midTone.copy(alpha = effectiveAlpha * (if (isDark) 0.30f else 0.46f)),
                hiTone.copy(alpha = effectiveAlpha * (if (isDark) 0.42f else 0.66f)),
                deepTone.copy(alpha = effectiveAlpha * (if (isDark) 0.24f else 0.30f)),
                Color.Transparent
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )

    // 2. Curved Convex Upper Pure Water Meniscus Dome Highlight
    val topSheenHeight = (h * 0.38f).coerceIn(8f, 48f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                hiTone.copy(alpha = (effectiveAlpha * (if (isDark) 0.56f else 1.05f)).coerceAtMost(if (isDark) 0.16f else if (pureAquaLens) 0.34f else 0.56f)),
                midTone.copy(alpha = effectiveAlpha * (if (isDark) 0.22f else 0.36f)),
                Color.Transparent
            ),
            startY = 0f,
            endY = topSheenHeight
        ),
        topLeft = Offset(w * 0.03f, 1.2f),
        size = Size(w * 0.94f, topSheenHeight),
        cornerRadius = CornerRadius(topSheenHeight * 0.85f, topSheenHeight * 0.85f)
    )

    // 3. Delicate Inner Surface-Tension Water Refraction Bevel
    val inset = 2.0.dp.toPx()
    if (w > inset * 4f && h > inset * 4f) {
        val bevelCorner = ((h - inset * 2f) * 0.46f).coerceIn(8f, 32.dp.toPx())
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    hiTone.copy(alpha = effectiveAlpha * (if (isDark) 0.52f else if (pureAquaLens) 0.62f else 0.90f)),
                    deepTone.copy(alpha = effectiveAlpha * (if (isDark) 0.18f else 0.36f)),
                    midTone.copy(alpha = effectiveAlpha * (if (isDark) 0.34f else if (pureAquaLens) 0.48f else 0.70f))
                )
            ),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(bevelCorner, bevelCorner),
            style = Stroke(width = 0.95.dp.toPx())
        )
    }

    // 4. Lower Internal Crystal Water Refraction Pool
    val lowerTint = subtleAccent ?: deepTone
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                lowerTint.copy(alpha = effectiveAlpha * (if (isDark) 0.36f else 0.44f))
            ),
            startY = h * 0.68f,
            endY = h
        )
    )
}

/**
 * Draws clean outer specular top & bottom crystal-water glass rim hairlines along the perimeter.
 * Zero white glare in Dark Mode or pureAquaLens mode.
 */
fun DrawScope.drawPureWaterLiquidEdgeRims(
    isDark: Boolean,
    intensity: Float = 0.30f,
    pureAquaLens: Boolean = false
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return
    val strength = (intensity / 0.30f).coerceIn(0.0f, 1.5f)
    if (strength <= 0.01f) return
    val rimBright = when {
        isDark -> Color(0xFF36A9CC)
        pureAquaLens -> Color(0xFF28B5D8)
        else -> Color.White
    }
    val rimAqua = when {
        isDark -> Color(0xFF1A6280)
        pureAquaLens -> Color(0xFF008EB3)
        else -> Color(0xFFEAF7FF)
    }

    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                rimBright.copy(alpha = ((if (isDark) 0.28f else if (pureAquaLens) 0.56f else 0.78f) * strength).coerceAtMost(0.92f)),
                rimAqua.copy(alpha = ((if (isDark) 0.20f else 0.50f) * strength).coerceAtMost(0.82f)),
                Color.Transparent
            )
        ),
        start = Offset(w * 0.08f, 1.3f),
        end = Offset(w * 0.92f, 1.3f),
        strokeWidth = 1.3f
    )
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                rimAqua.copy(alpha = ((if (isDark) 0.18f else 0.48f) * strength).coerceAtMost(0.82f)),
                rimBright.copy(alpha = ((if (isDark) 0.24f else if (pureAquaLens) 0.48f else 0.68f) * strength).coerceAtMost(0.88f)),
                Color.Transparent
            )
        ),
        start = Offset(w * 0.14f, h - 1.3f),
        end = Offset(w * 0.86f, h - 1.3f),
        strokeWidth = 1.2f
    )
}

/**
 * Draws a 400% pure crystal-clear liquid water optical lens texture strictly inside sliding
 * water droplets (Dock & Theme Switcher): glossy curved wet meniscus specular dome, dual dynamic
 * crystal water refraction shafts gliding with motionPhase, crisp inner surface-tension Fresnel
 * water ring, and clean lower caustic glow — with ZERO waves, ZERO white dots, and ZERO white wash
 * in Dark Mode or pureAquaLens mode.
 */
private fun DrawScope.drawSuperWaterDropletTexture(
    isDark: Boolean,
    refractionPhase: Float,
    boostScale: Float,
    pureAquaLens: Boolean = false
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return
    val factor = (boostScale / 4.0f).coerceIn(0.5f, 1.2f)
    val useAquaOptics = isDark || pureAquaLens
    val waterBright = if (useAquaOptics) {
        if (isDark) Color(0xFF4AD9F5) else Color(0xFF56D8F2)
    } else Color.White
    val waterCrystal = if (useAquaOptics) {
        if (isDark) Color(0xFF289FC2) else Color(0xFF1BB2D8)
    } else Color(0xFFF5FBFF)
    val waterClearTint = if (useAquaOptics) {
        if (isDark) Color(0xFF156080) else Color(0xFF008DB5)
    } else Color(0xFFE0F4FF)
    val drift = sin(refractionPhase) * w * 0.18f
    val counterDrift = cos(refractionPhase * 0.85f) * w * 0.15f

    // 1. Primary crystal-clear pure water optical refraction shaft
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                waterClearTint.copy(alpha = (if (isDark) 0.24f else if (pureAquaLens) 0.26f else 0.38f) * factor),
                waterBright.copy(alpha = (if (isDark) 0.34f else if (pureAquaLens) 0.42f else 0.78f) * factor),
                waterCrystal.copy(alpha = (if (isDark) 0.26f else if (pureAquaLens) 0.32f else 0.52f) * factor),
                Color.Transparent
            ),
            start = Offset(w * 0.04f + drift, 0f),
            end = Offset(w * 0.76f + drift, h)
        )
    )

    // 2. Counter-angled secondary clean crystal refraction band
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                waterClearTint.copy(alpha = (if (isDark) 0.18f else if (pureAquaLens) 0.22f else 0.30f) * factor),
                waterCrystal.copy(alpha = (if (isDark) 0.28f else if (pureAquaLens) 0.34f else 0.54f) * factor),
                Color.Transparent
            ),
            start = Offset(w * 0.92f + counterDrift, 0f),
            end = Offset(w * 0.20f + counterDrift, h)
        )
    )

    // 3. Wet Curved Convex Pure Water Meniscus Dome along upper droplet contour
    val domeHeight = (h * 0.44f).coerceIn(10f, 34f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                waterBright.copy(alpha = (if (isDark) 0.36f else if (pureAquaLens) 0.48f else 0.92f) * factor),
                waterCrystal.copy(alpha = (if (isDark) 0.22f else if (pureAquaLens) 0.28f else 0.56f) * factor),
                Color.Transparent
            ),
            startY = 0f,
            endY = domeHeight
        ),
        topLeft = Offset(w * 0.05f, 1.5f),
        size = Size(w * 0.90f, domeHeight),
        cornerRadius = CornerRadius(domeHeight * 0.9f, domeHeight * 0.9f)
    )

    // 4. Inner Surface-Tension Fresnel Pure Water Lens Ring
    val inset = 2.5.dp.toPx()
    val ringCorner = ((h - inset * 2f) / 2f).coerceAtLeast(8f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                waterBright.copy(alpha = (if (isDark) 0.52f else if (pureAquaLens) 0.68f else 0.94f) * factor),
                waterClearTint.copy(alpha = (if (isDark) 0.24f else if (pureAquaLens) 0.36f else 0.54f) * factor),
                waterCrystal.copy(alpha = (if (isDark) 0.30f else if (pureAquaLens) 0.44f else 0.60f) * factor),
                waterBright.copy(alpha = (if (isDark) 0.46f else if (pureAquaLens) 0.62f else 0.90f) * factor)
            )
        ),
        topLeft = Offset(inset, inset),
        size = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(ringCorner, ringCorner),
        style = Stroke(width = 1.55.dp.toPx())
    )

    // 5. Clean Lower Underwater Total-Internal-Reflection Caustic Pool
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                waterClearTint.copy(alpha = (if (isDark) 0.24f else if (pureAquaLens) 0.28f else 0.44f) * factor),
                waterBright.copy(alpha = (if (isDark) 0.34f else if (pureAquaLens) 0.42f else 0.80f) * factor)
            ),
            startY = h * 0.54f,
            endY = h
        ),
        topLeft = Offset(w * 0.06f, h * 0.54f),
        size = Size(w * 0.88f, h * 0.44f),
        cornerRadius = CornerRadius(h * 0.35f, h * 0.35f)
    )
}

/**
 * Draws sculpted 3D surface color and micro-brushed tactile texture inside the Dock, Side Rail,
 * and Theme Switcher: 3D Obsidian-Black carbon texture in Dark Mode (zero white dots/glare) and
 * 3D Ceramic-White satin texture in Light Mode. Zero idle animations, 100% GPU-cached draws.
 */
fun DrawScope.drawDock3DSurfaceTexture(
    isDark: Boolean,
    cornerRadiusPx: Float
) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return

    // 1. Multi-stop 3D sculpted chassis body (3D Obsidian Black vs 3D Ceramic White)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF171C24), // top dark titanium bevel ridge
                    Color(0xFF0A0D12), // upper obsidian slope
                    Color(0xFF020305), // deep recessed black core
                    Color(0xFF10141B)  // lower 3D rim lift
                )
            } else {
                listOf(
                    Color(0xFFFFFFFF), // luminous 3D ceramic top
                    Color(0xFFF5F8FC), // clean satin white mid
                    Color(0xFFE3EBF4), // sculpted lower shadow slope
                    Color(0xFFF1F6FB)  // bottom reflected bevel
                )
            }
        ),
        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
    )

    // 2. Tactile 3D diagonal micro-brushed texture ridges (carbon-black in Dark Mode, satin-white in Light Mode)
    val stepPx = 5.5.dp.toPx().coerceAtLeast(10f)
    val ridgeColor = if (isDark) Color(0xFF232A36).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.42f)
    val grooveColor = if (isDark) Color(0xFF000000).copy(alpha = 0.50f) else Color(0xFFCBD5E1).copy(alpha = 0.22f)
    val ridgeStroke = 1.0.dp.toPx()
    var x = -h
    while (x < w + h) {
        drawLine(
            color = ridgeColor,
            start = Offset(x, h),
            end = Offset(x + h * 0.85f, 0f),
            strokeWidth = ridgeStroke
        )
        drawLine(
            color = grooveColor,
            start = Offset(x + stepPx * 0.45f, h),
            end = Offset(x + stepPx * 0.45f + h * 0.85f, 0f),
            strokeWidth = ridgeStroke * 0.8f
        )
        x += stepPx
    }

    // 3. Recessed 3D inner cavity shadow & sculpted inner bevel rim (zero white haze in Dark Mode)
    val inset = 1.6.dp.toPx()
    val innerCorner = (cornerRadiusPx - inset).coerceAtLeast(6f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF2A3342).copy(alpha = 0.55f),
                    Color.Transparent,
                    Color(0xFF000000).copy(alpha = 0.85f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.92f),
                    Color.Transparent,
                    Color(0xFF94A3B8).copy(alpha = 0.34f)
                )
            }
        ),
        topLeft = Offset(inset, inset),
        size = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(innerCorner, innerCorner),
        style = Stroke(width = 1.25.dp.toPx())
    )
}

/**
 * Draws sculpted 3D volume and tactile brushed texture inside the sliding Dock & Theme Switcher pill:
 * 3D Black sculpted obsidian-carbon bead in Dark Mode (zero white dots/spots) and
 * 3D White satin-ceramic bead in Light Mode.
 */
private fun DrawScope.drawBubble3DWaterVolume(
    isDark: Boolean,
    refractionPhase: Float,
    boostScale: Float
) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return
    val factor = (boostScale / 4.0f).coerceIn(0.6f, 1.2f)
    val driftX = sin(refractionPhase) * w * 0.12f

    // 1. Smooth cylindrical 3D depth shading (linear sweep—zero circular spotlight dots)
    drawRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF27303D).copy(alpha = 0.42f * factor),
                    Color(0xFF10151D).copy(alpha = 0.28f * factor),
                    Color(0xFF020305).copy(alpha = 0.58f * factor)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.62f * factor),
                    Color(0xFFEFF4FA).copy(alpha = 0.30f * factor),
                    Color(0xFF94A3B8).copy(alpha = 0.22f * factor)
                )
            }
        )
    )

    // 2. Fine tactile 3D brushed micro-texture inside the bead
    val stepPx = 5.dp.toPx().coerceAtLeast(9f)
    val texHighlight = if (isDark) Color(0xFF2D3646).copy(alpha = 0.22f * factor) else Color.White.copy(alpha = 0.46f * factor)
    val texShadow = if (isDark) Color(0xFF000000).copy(alpha = 0.45f * factor) else Color(0xFFCBD5E1).copy(alpha = 0.20f * factor)
    var x = -h
    while (x < w + h) {
        drawLine(
            color = texHighlight,
            start = Offset(x, h),
            end = Offset(x + h * 0.75f, 0f),
            strokeWidth = 0.9.dp.toPx()
        )
        drawLine(
            color = texShadow,
            start = Offset(x + stepPx * 0.48f, h),
            end = Offset(x + stepPx * 0.48f + h * 0.75f, 0f),
            strokeWidth = 0.8.dp.toPx()
        )
        x += stepPx
    }

    // 3. Subtle smooth 3D motion shading ribbon (glides only while dragging/switching, 0 idle ticks)
    val bandTone = if (isDark) Color(0xFF333E4E) else Color.White
    val midBandTone = if (isDark) Color(0xFF1A212C) else Color(0xFFEAF0F6)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                bandTone.copy(alpha = (if (isDark) 0.16f else 0.24f) * factor),
                midBandTone.copy(alpha = (if (isDark) 0.10f else 0.14f) * factor),
                Color.Transparent
            ),
            start = Offset(w * 0.10f + driftX, 0f),
            end = Offset(w * 0.86f - driftX * 0.5f, h)
        )
    )
}

/**
 * Draws sculpted 3D bevel curvature and lower contact shadow on the 3D Black / 3D White sliding bead
 * with zero white dot glare.
 */
private fun DrawScope.drawBubble3DSpecularOptics(
    isDark: Boolean,
    boostScale: Float
) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return
    val factor = (boostScale / 4.0f).coerceIn(0.6f, 1.2f)

    val topBevel = if (isDark) Color(0xFF3E4A5C) else Color.White
    val contactShadow = if (isDark) Color(0xFF000000) else Color(0xFF64748B)

    // 1. Lower 3D Contact Depth Arc (lifts the 3D bead physically above the Dock track)
    val rimPad = 2.8.dp.toPx()
    val arcW = (w - rimPad * 2f).coerceAtLeast(8f)
    val arcH = (h - rimPad * 2f).coerceAtLeast(8f)
    drawArc(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                contactShadow.copy(alpha = (if (isDark) 0.72f else 0.24f) * factor),
                topBevel.copy(alpha = (if (isDark) 0.22f else 0.22f) * factor),
                Color.Transparent
            )
        ),
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(rimPad, rimPad),
        size = Size(arcW, arcH),
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    )

    // 2. Sculpted 3D Inner Bevel Rim
    val inset = 1.7.dp.toPx()
    val ringCorner = ((h - inset * 2f) / 2f).coerceAtLeast(8f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                topBevel.copy(alpha = (if (isDark) 0.44f else 0.85f) * factor),
                Color.Transparent,
                contactShadow.copy(alpha = (if (isDark) 0.65f else 0.24f) * factor)
            )
        ),
        topLeft = Offset(inset, inset),
        size = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(ringCorner, ringCorner),
        style = Stroke(width = 1.3.dp.toPx())
    )
}

/**
 * Pure Crystal-Clear Sliding Liquid Glass Droplet Lens.
 * Setting [bubble3D] = true renders a sculpted 3D Black carbon-obsidian bead in Dark Mode
 * and a 3D White ceramic-satin bead in Light Mode, optimized for 0% idle CPU/GPU/battery drain.
 */
@Composable
fun PureWaterLiquidDroplet(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    motionPhase: Float = 0f,
    motionPhaseProvider: (() -> Float)? = null,
    animateAmbientRipple: Boolean = true,
    textureIntensity: Float? = null,
    pureAquaLens: Boolean = false,
    bubble3D: Boolean = false,
    ecoMode: Boolean = false
) {
    val colors = AuraGlassTheme.colors
    val liquidGlass = AuraGlassTheme.liquidGlassEnabled
    val rawIntensity = textureIntensity ?: 0.32f
    val isSuperWaterDroplet = rawIntensity >= 2.0f
    val resolvedWhiteAlpha = rawIntensity.coerceIn(0f, 1.0f)

    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val isPowerSaver = remember(lifecycleState) {
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
    }
    // Dock bubble3D stays 100% idle (0 CPU/GPU ticks) unless user is actively moving/sliding
    val shouldRunAmbientLoop = liquidGlass && isSuperWaterDroplet && !bubble3D &&
        animateAmbientRipple && isResumed && !ecoMode && !isPowerSaver
    val ambientPhaseState = if (shouldRunAmbientLoop) {
        val transition = rememberInfiniteTransition(label = "waterLensRefraction")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "waterLensAmbientPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.55f) }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    bubble3D && liquidGlass -> Brush.verticalGradient(
                        colors = if (colors.isDark) {
                            listOf(
                                Color(0xFF202732),
                                Color(0xFF10151D),
                                Color(0xFF040609),
                                Color(0xFF171D26)
                            )
                        } else {
                            listOf(
                                Color(0xFFFFFFFF),
                                Color(0xFFF5F8FC),
                                Color(0xFFE5EDF5),
                                Color(0xFFF8FAFC)
                            )
                        }
                    )
                    isSuperWaterDroplet && liquidGlass -> Brush.verticalGradient(
                        colors = when {
                            colors.isDark -> listOf(
                                Color(0x52186A8A),
                                Color(0x320C3F57),
                                Color(0x2608293A),
                                Color(0x46155E7D)
                            )
                            pureAquaLens -> listOf(
                                Color(0x6636C5E6),
                                Color(0x441AA6CE),
                                Color(0x380E8BB3),
                                Color(0x5C2BC0E0)
                            )
                            else -> listOf(
                                Color(0xEBFFFFFF),
                                Color(0x9EF0FAFF),
                                Color(0x78E0F4FF),
                                Color(0xD8F5FBFF)
                            )
                        }
                    )
                    else -> Brush.verticalGradient(
                        colors = when {
                            colors.isDark -> listOf(
                                Color(0xFF1B6482).copy(alpha = if (liquidGlass) 0.34f else 0.22f),
                                Color(0xFF0E3C52).copy(alpha = if (liquidGlass) 0.22f else 0.14f),
                                Color(0xFF082636).copy(alpha = if (liquidGlass) 0.16f else 0.10f),
                                Color(0xFF165773).copy(alpha = if (liquidGlass) 0.28f else 0.18f)
                            )
                            pureAquaLens -> listOf(
                                Color(0xFF32BEE0).copy(alpha = 0.34f),
                                Color(0xFF169EC4).copy(alpha = 0.22f),
                                Color(0xFF0E88AD).copy(alpha = 0.18f),
                                Color(0xFF28B5D9).copy(alpha = 0.30f)
                            )
                            else -> listOf(
                                Color.White.copy(alpha = if (liquidGlass) (resolvedWhiteAlpha + 0.30f).coerceAtMost(0.78f) else 0.55f),
                                Color(0xFFF3FAFF).copy(alpha = if (liquidGlass) resolvedWhiteAlpha else 0.35f),
                                Color(0xFFE4F6FF).copy(alpha = if (liquidGlass) resolvedWhiteAlpha * 0.80f else 0.30f),
                                Color.White.copy(alpha = if (liquidGlass) (resolvedWhiteAlpha + 0.20f).coerceAtMost(0.66f) else 0.45f)
                            )
                        }
                    )
                }
            )
            .drawWithContent {
                val activeMotion = motionPhaseProvider?.invoke() ?: motionPhase
                val combinedPhase = ambientPhaseState.value + activeMotion * 1.4f
                if (liquidGlass) {
                    when {
                        bubble3D -> drawBubble3DWaterVolume(
                            isDark = colors.isDark,
                            refractionPhase = combinedPhase,
                            boostScale = rawIntensity
                        )
                        isSuperWaterDroplet -> drawSuperWaterDropletTexture(
                            isDark = colors.isDark,
                            refractionPhase = combinedPhase,
                            boostScale = rawIntensity,
                            pureAquaLens = pureAquaLens
                        )
                        else -> drawPureWaterLiquidTexture(
                            isDark = colors.isDark,
                            whiteTextureAlpha = resolvedWhiteAlpha,
                            subtleAccent = if (colors.isDark || pureAquaLens) Color(0xFF22A0C4) else Color(0xFFEAF7FF),
                            pureAquaLens = pureAquaLens
                        )
                    }
                }
                drawContent()
                if (liquidGlass) {
                    if (bubble3D) {
                        drawBubble3DSpecularOptics(
                            isDark = colors.isDark,
                            boostScale = rawIntensity
                        )
                    } else {
                        drawPureWaterLiquidEdgeRims(
                            isDark = colors.isDark,
                            intensity = if (isSuperWaterDroplet) 0.45f else resolvedWhiteAlpha,
                            pureAquaLens = pureAquaLens
                        )
                    }
                }
            }
            .border(
                width = when {
                    bubble3D && liquidGlass -> 1.4.dp
                    isSuperWaterDroplet && liquidGlass -> 1.5.dp
                    else -> 1.2.dp
                },
                brush = when {
                    bubble3D && liquidGlass -> Brush.linearGradient(
                        colors = if (colors.isDark) {
                            listOf(
                                Color(0xFF3E4A5C),
                                Color(0xFF222934),
                                Color(0xFF07090D),
                                Color(0xFF2C3543)
                            )
                        } else {
                            listOf(
                                Color(0xFFFFFFFF).copy(alpha = 0.98f),
                                Color(0xFFE2E8F0).copy(alpha = 0.80f),
                                Color(0xFF94A3B8).copy(alpha = 0.56f),
                                Color(0xFFF1F5F9).copy(alpha = 0.90f)
                            )
                        }
                    )
                    isSuperWaterDroplet && liquidGlass -> Brush.linearGradient(
                        colors = when {
                            colors.isDark -> listOf(
                                Color(0xFF42D6F5).copy(alpha = 0.72f),
                                Color(0xFF1D7FA3).copy(alpha = 0.48f),
                                Color(0xFF0F4A63).copy(alpha = 0.32f),
                                Color(0xFF35BEE0).copy(alpha = 0.64f)
                            )
                            pureAquaLens -> listOf(
                                Color(0xFF46D4F2).copy(alpha = 0.85f),
                                Color(0xFF109AC2).copy(alpha = 0.62f),
                                Color(0xFF0A7CA1).copy(alpha = 0.44f),
                                Color(0xFF34C4E6).copy(alpha = 0.78f)
                            )
                            else -> listOf(
                                Color.White.copy(alpha = 1.0f),
                                Color(0xFFE4F6FF).copy(alpha = 0.88f),
                                Color.White.copy(alpha = 0.60f),
                                Color(0xFFF5FBFF).copy(alpha = 0.98f)
                            )
                        }
                    )
                    else -> Brush.linearGradient(
                        colors = when {
                            colors.isDark -> listOf(
                                Color(0xFF38B8D9).copy(alpha = 0.56f),
                                Color(0xFF1B6885).copy(alpha = 0.30f),
                                Color(0xFF0E3C52).copy(alpha = 0.22f),
                                Color(0xFF2A97B8).copy(alpha = 0.46f)
                            )
                            pureAquaLens -> listOf(
                                Color(0xFF32C0E3).copy(alpha = 0.74f),
                                Color(0xFF0D91B8).copy(alpha = 0.48f),
                                Color(0xFF0B7EA3).copy(alpha = 0.36f),
                                Color(0xFF26B2D6).copy(alpha = 0.64f)
                            )
                            else -> listOf(
                                Color.White.copy(alpha = 0.94f),
                                Color(0xFFEAF7FF).copy(alpha = 0.62f),
                                Color.White.copy(alpha = 0.40f),
                                Color(0xFFF3FAFF).copy(alpha = 0.86f)
                            )
                        }
                    )
                },
                shape = shape
            )
    )
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color? = null,
    borderWidth: Dp = 1.1.dp,
    accentBorder: Color? = null,
    elevationShadow: Dp = 0.dp,
    waterTextureIntensity: Float? = null,
    ripplePhase: Float = 0.72f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = AuraGlassTheme.colors
    val liquidGlass = AuraGlassTheme.liquidGlassEnabled
    val resolvedTint = tintColor ?: colors.glassSubtle
    // Clean, cohesive crystal-clear water liquid-glass texture across the entire UI
    val resolvedTextureIntensity = (waterTextureIntensity ?: if (colors.isDark) 0.30f else 0.34f).coerceIn(0f, 1.0f)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.972f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquidPressScale"
    )

    // Dual-axis Fresnel optical pure-water refraction border (zero white border glare in Dark Mode)
    val borderBrush = if (liquidGlass) {
        Brush.linearGradient(
            colors = if (colors.isDark) {
                listOf(
                    Color(0xFF2B7A9E).copy(alpha = 0.40f),
                    accentBorder?.copy(alpha = 0.68f) ?: Color(0xFF1A526E).copy(alpha = 0.34f),
                    colors.glassBorderBottom,
                    accentBorder?.copy(alpha = 0.38f) ?: Color(0xFF143D52).copy(alpha = 0.28f),
                    Color(0xFF216280).copy(alpha = 0.34f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    accentBorder?.copy(alpha = 0.82f) ?: Color(0xFFEAF7FF).copy(alpha = 0.78f),
                    colors.glassBorderBottom,
                    accentBorder?.copy(alpha = 0.44f) ?: Color(0xFFEAF7FF).copy(alpha = 0.40f),
                    Color.White.copy(alpha = 0.76f)
                )
            }
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                accentBorder?.copy(alpha = 0.55f) ?: colors.glassBorderBottom,
                accentBorder?.copy(alpha = 0.35f) ?: colors.glassBorderBottom
            )
        )
    }

    // Multi-stop smooth frosted liquid-glass body (pure dark base in Dark Mode, 30% white frost in Light Mode)
    val liquidBodyBrush = if (!liquidGlass) {
        val solidBase = if (colors.isDark) colors.elevated else colors.surface
        Brush.verticalGradient(listOf(solidBase, solidBase))
    } else if (colors.isDark) {
        if (resolvedTint.alpha < 0.95f) {
            // Accent-tinted active pills/buttons keep crisp tint over pure #000000 black
            Brush.verticalGradient(
                colors = listOf(
                    resolvedTint.copy(alpha = resolvedTint.alpha.coerceAtMost(0.28f)),
                    Color(0xF2020202),
                    Color.Black
                )
            )
        } else {
            // Standard cards, dialogs & dark panels stay clean pure black
            Brush.verticalGradient(
                colors = listOf(
                    resolvedTint,
                    Color.Black
                )
            )
        }
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = (resolvedTint.alpha * 0.52f).coerceIn(0.32f, 0.52f)),
                Color.White.copy(alpha = (resolvedTint.alpha * 0.36f).coerceIn(0.26f, 0.38f)),
                resolvedTint.copy(alpha = (resolvedTint.alpha * 0.30f).coerceIn(0.22f, 0.34f))
            )
        )
    }

    val shadowMod = if (elevationShadow > 0.dp && !colors.isDark) {
        Modifier.shadow(
            elevation = elevationShadow,
            shape = shape,
            ambientColor = (accentBorder ?: colors.accentPrimary).copy(alpha = 0.16f),
            spotColor = (accentBorder ?: colors.accentPrimary).copy(alpha = 0.13f)
        )
    } else Modifier

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = colors.accentPrimary.copy(alpha = 0.28f)),
            onClick = onClick
        )
    } else Modifier

    Box(
        modifier = modifier
            .scale(pressScale)
            .then(shadowMod)
            .clip(shape)
            .background(brush = liquidBodyBrush)
            .drawWithContent {
                // Draw clean 30% white liquid-glass texture BEHIND child content (zero waves, zero dots)
                if (liquidGlass && resolvedTextureIntensity > 0.01f) {
                    drawPureWaterLiquidTexture(
                        isDark = colors.isDark,
                        whiteTextureAlpha = resolvedTextureIntensity,
                        subtleAccent = accentBorder
                    )
                }
                drawContent()
                if (liquidGlass && resolvedTextureIntensity > 0.01f) {
                    drawPureWaterLiquidEdgeRims(
                        isDark = colors.isDark,
                        intensity = resolvedTextureIntensity
                    )
                }
            }
            .border(width = borderWidth, brush = borderBrush, shape = shape)
            .then(clickMod),
        content = content
    )
}

@Composable
fun GlassCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    containerColor: Color? = null,
    size: Dp = 48.dp,
    iconSize: Dp = 22.dp
) {
    val colors = AuraGlassTheme.colors
    GlassPanel(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(size),
        shape = CircleShape,
        tintColor = containerColor ?: colors.glassMedium,
        onClick = onClick
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: colors.textPrimary,
            modifier = Modifier
                .align(Alignment.Center)
                .size(iconSize)
        )
    }
}

@Composable
fun TrackArtwork(
    artworkUrl: String,
    localKey: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var loadedBitmap by remember(artworkUrl) {
        mutableStateOf<Bitmap?>(ArtworkCache.getMemoryCached(artworkUrl))
    }

    LaunchedEffect(artworkUrl) {
        if (artworkUrl.startsWith("https://") && loadedBitmap == null) {
            loadedBitmap = ArtworkCache.loadBitmap(context, artworkUrl)
        }
    }

    val bmp = loadedBitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = artworkDrawableForKey(localKey)),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@Composable
fun AnimatedWaveformBars(
    isPlaying: Boolean,
    ecoMode: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color? = null
) {
    val resolvedColor = barColor ?: AuraGlassTheme.colors.accentPrimary
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val shouldAnimate = isPlaying && !ecoMode && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val transition = rememberInfiniteTransition(label = "eqBars")

    val bar1 by if (shouldAnimate) {
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "b1"
        )
    } else remember(isPlaying) { mutableFloatStateOf(if (isPlaying) 0.72f else 0.30f) }

    val bar2 by if (shouldAnimate) {
        transition.animateFloat(
            initialValue = 0.95f,
            targetValue = 0.30f,
            animationSpec = infiniteRepeatable(
                animation = tween(560, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "b2"
        )
    } else remember(isPlaying) { mutableFloatStateOf(if (isPlaying) 0.95f else 0.45f) }

    val bar3 by if (shouldAnimate) {
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.90f,
            animationSpec = infiniteRepeatable(
                animation = tween(370, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "b3"
        )
    } else remember(isPlaying) { mutableFloatStateOf(if (isPlaying) 0.55f else 0.28f) }

    val bar4 by if (shouldAnimate) {
        transition.animateFloat(
            initialValue = 0.80f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(490, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "b4"
        )
    } else remember(isPlaying) { mutableFloatStateOf(if (isPlaying) 0.80f else 0.38f) }

    val heights = listOf(bar1, bar2, bar3, bar4)

    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((18f * frac).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(resolvedColor)
            )
        }
    }
}

@Composable
fun GlassSeekBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeStart: Color? = null,
    activeEnd: Color? = null
) {
    val colors = AuraGlassTheme.colors
    val startCol = activeStart ?: colors.accentPrimary
    val endCol = activeEnd ?: colors.accentCoral

    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val isDragging = dragFraction != null
    val displayFraction = (dragFraction ?: progress).coerceIn(0f, 1f)

    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.35f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "thumbDropletScale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / widthPx).coerceIn(0f, 1f)
                    onSeek(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragFraction?.let(onSeek)
                        dragFraction = null
                    },
                    onDragCancel = {
                        dragFraction = null
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
            val trackHeight = 6.dp.toPx()
            val centerY = size.height / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            drawRoundRect(
                color = colors.trackInactive,
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )

            val activeWidth = (size.width * displayFraction).coerceAtLeast(trackHeight)
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(startCol, endCol)),
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(activeWidth, trackHeight),
                cornerRadius = corner
            )

            drawRoundRect(
                color = if (colors.isDark) startCol.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.35f),
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(activeWidth, trackHeight * 0.32f),
                cornerRadius = corner
            )

            val thumbX = (size.width * displayFraction).coerceIn(9.dp.toPx(), size.width - 9.dp.toPx())
            drawCircle(
                color = startCol.copy(alpha = 0.35f),
                radius = 12.dp.toPx() * thumbScale,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = colors.accentPrimary,
                radius = 6.5.dp.toPx() * thumbScale,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

fun formatTimeMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

fun formatAlbumDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m ${"%02d".format(seconds)}s"
        else -> "${seconds}s"
    }
}

fun formatBytesMb(bytes: Long): String {
    if (bytes <= 0L) return "0.0 MB"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return if (mb < 0.1) "< 0.1 MB" else "%.1f MB".format(mb)
}
