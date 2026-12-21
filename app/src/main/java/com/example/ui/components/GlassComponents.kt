package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.PowerManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.R
import com.example.data.remote.ArtworkCache
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.IcyBlueCanvasBottom
import com.example.ui.theme.IcyBlueCanvasMid
import com.example.ui.theme.IcyBlueCanvasTop
import com.example.ui.theme.NeuHighlightWhite
import com.example.ui.theme.NeuShadowCool
import com.example.ui.theme.SoftLightBlue
import com.example.ui.theme.auraPaletteForKey
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

val LocalDisplayRefreshHz = compositionLocalOf { 120f }
val LocalPlaybackPositionMsState = compositionLocalOf<State<Long>> { mutableLongStateOf(0L) }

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

    val shouldAnimateLiquid = isPlaying && dynamicBlurEnabled && !ecoMode && !isSystemPowerSaver && isResumed
    val phaseState = remember { mutableFloatStateOf(0.85f) }
    LaunchedEffect(shouldAnimateLiquid) {
        if (!shouldAnimateLiquid) return@LaunchedEffect
        var lastTickNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastTickNanos == 0L) {
                    lastTickNanos = frameNanos
                } else {
                    val deltaNanos = frameNanos - lastTickNanos
                    // Pace slow ambient aurora drift at ~24 FPS to slash GPU shader power while leaving UI/touch at 60-185 Hz
                    if (deltaNanos >= 40_000_000L) {
                        val dtSec = (deltaNanos / 1_000_000_000f).coerceIn(0f, 0.1f)
                        phaseState.floatValue = (phaseState.floatValue + dtSec * 0.39f) % (2f * Math.PI.toFloat())
                        lastTickNanos = frameNanos
                    }
                }
            }
        }
    }

    val icyBackdropBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                IcyBlueCanvasTop,
                IcyBlueCanvasMid,
                IcyBlueCanvasBottom
            )
        )
    }

    val veilBrush = remember(bgBase) {
        Brush.verticalGradient(
            colors = listOf(
                IcyBlueCanvasTop.copy(alpha = 0.56f),
                IcyBlueCanvasMid.copy(alpha = 0.68f),
                IcyBlueCanvasBottom.copy(alpha = 0.78f)
            )
        )
    }

    var ambientBlurReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        ambientBlurReady = true
    }

    Box(modifier = modifier.fillMaxSize().background(icyBackdropBrush)) {
        if (ambientBlurReady && dynamicBlurEnabled && !ecoMode && !isSystemPowerSaver && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Render at 1/4 resolution (1/16th pixels) and GPU-upscale 4x for silky ambient tint with near-zero cost
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                TrackArtwork(
                    artworkUrl = artworkUrl,
                    localKey = artworkKey,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize(0.25f)
                        .blur(radius = 20.dp)
                        .graphicsLayer {
                            scaleX = 4f
                            scaleY = 4f
                            alpha = 0.04f
                        }
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val phase = phaseState.floatValue
            val w = size.width
            val h = size.height
            val dx1 = cos(phase) * w * 0.10f
            val dy1 = sin(phase) * h * 0.05f
            val dx2 = sin(phase * 0.85f) * w * 0.12f
            val dy2 = cos(phase * 0.85f) * h * 0.05f
            val dx3 = cos(phase * 0.65f + 1.4f) * w * 0.09f

            // 1. Soft top-left porcelain highlight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f),
                        primaryGlow.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f + dx1, h * 0.10f + dy1),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.18f + dx1, h * 0.10f + dy1)
            )

            // 2. Ultra-subtle mid-right cool blue mist
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFCFE0FF).copy(alpha = 0.28f),
                        secondaryGlow.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.88f + dx2, h * 0.44f + dy2),
                    radius = w * 0.80f
                ),
                radius = w * 0.80f,
                center = Offset(w * 0.88f + dx2, h * 0.44f + dy2)
            )

            // 3. Soft lavender-blue floor glow behind dock
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFDCE6FF).copy(alpha = 0.34f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.28f + dx3, h * 0.88f - dy1 * 0.4f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.28f + dx3, h * 0.88f - dy1 * 0.4f)
            )

            // 4. Calm icy-blue crystal veil for crisp dark-navy readability
            drawRect(brush = veilBrush)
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
    // In Dark Mode, keep the entire UI 100% pure black without blue/cyan background haze
    if (isDark) return

    val effectiveAlpha = baseAlpha.coerceAtMost(0.46f)
    val hiTone = if (pureAquaLens) Color(0xFF42C8E8) else Color.White
    val midTone = if (pureAquaLens) Color(0xFF179CC2) else Color(0xFFF3FAFF)
    val deepTone = if (pureAquaLens) Color(0xFF0A6E8F) else Color(0xFFE2F4FF)

    // 1. Clean smooth diagonal crystal-water refraction sweep (zero waves, zero dots)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                hiTone.copy(alpha = effectiveAlpha * 0.18f),
                midTone.copy(alpha = effectiveAlpha * 0.46f),
                hiTone.copy(alpha = effectiveAlpha * 0.66f),
                deepTone.copy(alpha = effectiveAlpha * 0.30f),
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
                hiTone.copy(alpha = (effectiveAlpha * 1.05f).coerceAtMost(if (pureAquaLens) 0.34f else 0.56f)),
                midTone.copy(alpha = effectiveAlpha * 0.36f),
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
                    hiTone.copy(alpha = effectiveAlpha * (if (pureAquaLens) 0.62f else 0.90f)),
                    deepTone.copy(alpha = effectiveAlpha * 0.36f),
                    midTone.copy(alpha = effectiveAlpha * (if (pureAquaLens) 0.48f else 0.70f))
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
                lowerTint.copy(alpha = effectiveAlpha * 0.44f)
            ),
            startY = h * 0.68f,
            endY = h
        )
    )
}

/**
 * Draws clean outer specular top & bottom crystal-water glass rim hairlines along the perimeter.
 * Zero glare or colored wash in Dark Mode so UI remains pure black.
 */
fun DrawScope.drawPureWaterLiquidEdgeRims(
    isDark: Boolean,
    intensity: Float = 0.30f,
    pureAquaLens: Boolean = false
) {
    if (isDark) return
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return
    val strength = (intensity / 0.30f).coerceIn(0.0f, 1.5f)
    if (strength <= 0.01f) return
    val rimBright = if (pureAquaLens) Color(0xFF28B5D8) else Color.White
    val rimAqua = if (pureAquaLens) Color(0xFF008EB3) else Color(0xFFEAF7FF)

    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                rimBright.copy(alpha = ((if (pureAquaLens) 0.56f else 0.78f) * strength).coerceAtMost(0.92f)),
                rimAqua.copy(alpha = (0.50f * strength).coerceAtMost(0.82f)),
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
                rimAqua.copy(alpha = (0.48f * strength).coerceAtMost(0.82f)),
                rimBright.copy(alpha = ((if (pureAquaLens) 0.48f else 0.68f) * strength).coerceAtMost(0.88f)),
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
 * Draws an 8K Ultra-HD pure-plane sculpted 3D surface inside the Dock, Side Rail,
 * Theme Switcher, and Layout pill bars: 10-stop pure-plane 3D Obsidian Black in Dark Mode
 * (zero lines, zero blue tint, zero white dots) and 10-stop pure-plane 3D Ceramic White in Light Mode
 * (zero lines, zero grain) with zero color banding and 0% idle CPU/GPU cost.
 */
fun DrawScope.drawDock3DSurfaceTexture(
    isDark: Boolean,
    cornerRadiusPx: Float
) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return

    // 1. 10-stop 8K Ultra-HD pure-plane sculpted 3D chassis (zero gradient banding, zero lines, zero dots)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF19191E), // crisp 8K top bevel lip
                    Color(0xFF101014), // upper obsidian curve
                    Color(0xFF0A0A0C), // mid-upper slope
                    Color(0xFF050506), // deep slope
                    Color(0xFF010102), // near-black basin
                    Color(0xFF000000), // true OLED black recessed center bed
                    Color(0xFF000000), // pure black depth floor
                    Color(0xFF030304), // lower floor rise
                    Color(0xFF08080A), // subtle lower curve
                    Color(0xFF111115)  // sculpted 3D bottom lip
                )
            } else {
                listOf(
                    Color(0xFFFFFFFF), // 8K luminous ceramic white crown
                    Color(0xFFFCFEFF), // ultra-fine pearl shoulder
                    Color(0xFFF8FBFE), // satin pure white slope
                    Color(0xFFF3F7FC), // clean optical mid-upper
                    Color(0xFFEDF3FA), // sculpted smooth valley
                    Color(0xFFE7EFF8), // recessed liquid bed
                    Color(0xFFE1EAF5), // soft 3D lower depth
                    Color(0xFFE9F1FA), // lower reflected rise
                    Color(0xFFF2F7FC), // crisp satin lip
                    Color(0xFFFAFCFF)  // bottom reflected bevel
                )
            }
        ),
        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
    )

    // 2. Sub-pixel 8K dual-rim inner cavity Fresnel bevel (laser-cut edge precision)
    val outerInset = 0.75.dp.toPx()
    val outerCorner = (cornerRadiusPx - outerInset).coerceAtLeast(6f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF34343D).copy(alpha = 0.90f),
                    Color(0xFF1A1A20).copy(alpha = 0.45f),
                    Color.Transparent,
                    Color(0xFF000000)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 1.0f),
                    Color(0xFFF1F5F9).copy(alpha = 0.70f),
                    Color.Transparent,
                    Color(0xFF94A3B8).copy(alpha = 0.36f)
                )
            }
        ),
        topLeft = Offset(outerInset, outerInset),
        size = Size((w - outerInset * 2f).coerceAtLeast(1f), (h - outerInset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(outerCorner, outerCorner),
        style = Stroke(width = 0.8.dp.toPx())
    )

    val inset = 1.65.dp.toPx()
    val innerCorner = (cornerRadiusPx - inset).coerceAtLeast(6f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF232329).copy(alpha = 0.65f),
                    Color.Transparent,
                    Color(0xFF000000).copy(alpha = 0.95f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.92f),
                    Color.Transparent,
                    Color(0xFF94A3B8).copy(alpha = 0.24f)
                )
            }
        ),
        topLeft = Offset(inset, inset),
        size = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(innerCorner, innerCorner),
        style = Stroke(width = 0.95.dp.toPx())
    )
}

/**
 * Draws 8K Ultra-HD pure-plane 3D water-drop optical volume inside the sliding Dock,
 * Side Rail, Theme Switcher, and Layout droplet: 10-stop continuous curvature, zero lines,
 * zero stripes, zero white dots—pure 8K 3D sculpted Obsidian Black in Dark Mode and
 * pure 8K 3D Ceramic Crystal White in Light Mode.
 */
private fun DrawScope.drawBubble3DWaterVolume(
    isDark: Boolean,
    refractionPhase: Float,
    boostScale: Float,
    stretchAmount: Float = 0f
) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return
    val factor = (boostScale / 4.0f).coerceIn(0.6f, 1.25f)
    val activeStretch = stretchAmount.coerceIn(0f, 1.5f)
    val driftX = sin(refractionPhase) * w * (0.15f + activeStretch * 0.09f)

    // 1. 10-stop 8K Ultra-HD pure-plane cylindrical water curvature (zero banding, zero dots)
    drawRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF313139).copy(alpha = 0.62f * factor),
                    Color(0xFF23232A).copy(alpha = 0.52f * factor),
                    Color(0xFF17171C).copy(alpha = 0.44f * factor),
                    Color(0xFF0E0E12).copy(alpha = 0.38f * factor),
                    Color(0xFF070709).copy(alpha = 0.44f * factor),
                    Color(0xFF020203).copy(alpha = 0.60f * factor),
                    Color(0xFF000000).copy(alpha = 0.78f * factor),
                    Color(0xFF060608).copy(alpha = 0.66f * factor),
                    Color(0xFF121216).copy(alpha = 0.54f * factor),
                    Color(0xFF1D1D23).copy(alpha = 0.48f * factor)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.94f * factor),
                    Color(0xFFFCFEFF).copy(alpha = 0.80f * factor),
                    Color(0xFFF8FBFF).copy(alpha = 0.66f * factor),
                    Color(0xFFF2F7FC).copy(alpha = 0.50f * factor),
                    Color(0xFFEAF2FA).copy(alpha = 0.36f * factor),
                    Color(0xFFE2ECF6).copy(alpha = 0.28f * factor),
                    Color(0xFF94A3B8).copy(alpha = 0.22f * factor),
                    Color(0xFFDCE6F2).copy(alpha = 0.36f * factor),
                    Color(0xFFEEF4FB).copy(alpha = 0.56f * factor),
                    Color(0xFFF9FCFF).copy(alpha = 0.78f * factor)
                )
            }
        )
    )

    // 2. Silky 8K liquid-lens refraction sheen (intensifies smoothly during elastic stretch & bounce)
    val motionBoost = 1f + activeStretch * 0.62f
    val bandTone = if (isDark) Color(0xFF42424C) else Color.White
    val midBandTone = if (isDark) Color(0xFF212128) else Color(0xFFEEF5FC)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                midBandTone.copy(alpha = ((if (isDark) 0.14f else 0.22f) * factor * motionBoost).coerceAtMost(0.48f)),
                bandTone.copy(alpha = ((if (isDark) 0.26f else 0.42f) * factor * motionBoost).coerceAtMost(0.72f)),
                midBandTone.copy(alpha = ((if (isDark) 0.12f else 0.20f) * factor * motionBoost).coerceAtMost(0.44f)),
                Color.Transparent
            ),
            start = Offset(w * 0.06f + driftX, 0f),
            end = Offset(w * 0.90f - driftX * 0.65f, h)
        )
    )
}

/**
 * Draws 8K Ultra-HD sculpted 3D bevel curvature, optical meniscus crown, lower internal caustic
 * lens reflection, and soft contact shadow on the pure-plane 3D water droplet with zero white dot glare.
 */
private fun DrawScope.drawBubble3DSpecularOptics(
    isDark: Boolean,
    boostScale: Float,
    stretchAmount: Float = 0f
) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return
    val factor = (boostScale / 4.0f).coerceIn(0.6f, 1.25f)
    val activeStretch = stretchAmount.coerceIn(0f, 1.5f)

    val topBevel = if (isDark) Color(0xFF484854) else Color.White
    val midBevel = if (isDark) Color(0xFF25252D) else Color(0xFFE2E8F0)
    val lowerCaustic = if (isDark) Color(0xFF2C2C35) else Color.White
    val contactShadow = if (isDark) Color(0xFF000000) else Color(0xFF64748B)

    // 1. Soft Upper Pure-Plane Convex Meniscus Crown (curved 8K liquid dome without dots/stripes)
    val crownH = (h * 0.36f).coerceIn(8f, 30f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                topBevel.copy(alpha = (if (isDark) 0.30f else 0.64f) * factor),
                midBevel.copy(alpha = (if (isDark) 0.14f else 0.24f) * factor),
                Color.Transparent
            ),
            startY = 0f,
            endY = crownH
        ),
        topLeft = Offset(w * 0.05f, 1.0.dp.toPx()),
        size = Size(w * 0.90f, crownH),
        cornerRadius = CornerRadius(crownH * 0.92f, crownH * 0.92f)
    )

    // 2. Lower Internal Optical Caustic Pool (gives crystal 8K refractive volume at droplet base)
    val causticH = (h * 0.26f).coerceIn(6f, 20f)
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                lowerCaustic.copy(alpha = (if (isDark) 0.22f else 0.42f) * factor)
            ),
            startY = h - causticH - 2.dp.toPx(),
            endY = h - 2.dp.toPx()
        ),
        topLeft = Offset(w * 0.12f, h - causticH - 2.dp.toPx()),
        size = Size(w * 0.76f, causticH)
    )

    // 3. Lower 3D Contact Depth Arc (lifts the bouncy 8K water drop cleanly off the Dock surface)
    val rimPad = 2.2.dp.toPx()
    val arcW = (w - rimPad * 2f).coerceAtLeast(8f)
    val arcH = (h - rimPad * 2f).coerceAtLeast(8f)
    drawArc(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                contactShadow.copy(alpha = (if (isDark) 0.92f else 0.32f) * factor),
                topBevel.copy(alpha = (if (isDark) 0.30f else 0.32f) * factor),
                Color.Transparent
            )
        ),
        startAngle = 16f,
        sweepAngle = 148f,
        useCenter = false,
        topLeft = Offset(rimPad, rimPad),
        size = Size(arcW, arcH),
        style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round)
    )

    // 4. Dual-Depth 8K Sub-Pixel Surface-Tension Fresnel Bevel Rims
    val outerInset = 0.7.dp.toPx()
    val outerCorner = ((h - outerInset * 2f) / 2f).coerceAtLeast(8f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                topBevel.copy(alpha = ((if (isDark) 0.78f else 1.0f) * factor * (1f + activeStretch * 0.12f)).coerceAtMost(1f)),
                midBevel.copy(alpha = (if (isDark) 0.28f else 0.44f) * factor),
                Color.Transparent,
                contactShadow.copy(alpha = (if (isDark) 0.85f else 0.28f) * factor)
            )
        ),
        topLeft = Offset(outerInset, outerInset),
        size = Size((w - outerInset * 2f).coerceAtLeast(1f), (h - outerInset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(outerCorner, outerCorner),
        style = Stroke(width = 0.65.dp.toPx())
    )

    val inset = 1.55.dp.toPx()
    val ringCorner = ((h - inset * 2f) / 2f).coerceAtLeast(8f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                topBevel.copy(alpha = ((if (isDark) 0.54f else 0.90f) * factor * (1f + activeStretch * 0.15f)).coerceAtMost(1f)),
                midBevel.copy(alpha = (if (isDark) 0.18f else 0.34f) * factor),
                Color.Transparent,
                contactShadow.copy(alpha = (if (isDark) 0.74f else 0.22f) * factor)
            )
        ),
        topLeft = Offset(inset, inset),
        size = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(ringCorner, ringCorner),
        style = Stroke(width = 1.0.dp.toPx())
    )
}

/**
 * Renders the 8K Ultra-HD optical volume & hydrodynamic caustic lens of a crystal water droplet:
 * 12-stop band-free curved liquid dome gradient, moving internal elliptical caustic focus,
 * silky multi-band diagonal aqua refraction, and zero white dots or white color.
 */
private fun DrawScope.drawIosLiquidGlassVolume(
    isDark: Boolean,
    refractionPhase: Float,
    stretchAmount: Float,
    liftAmount: Float
) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return
    val activeStretch = stretchAmount.coerceIn(0f, 1.75f)
    val lift = liftAmount.coerceIn(0f, 1f)
    val motionIntensity = maxOf(activeStretch * 0.78f, lift).coerceIn(0f, 1f)
    val phaseSin = sin(refractionPhase)
    val phaseCos = cos(refractionPhase * 0.85f)
    val sweepX = phaseSin * w * (0.24f + activeStretch * 0.16f)

    // 1. Unified 3D transparent crystal dome (pure transparent center; identical crystal optics in Light & Dark)
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = if (isDark) {
                arrayOf(
                    0.00f to Color(0xFFCBD5E1).copy(alpha = (0.22f + 0.08f * lift + 0.05f * motionIntensity).coerceAtMost(0.36f)),
                    0.10f to Color(0xFF94A3B8).copy(alpha = 0.11f + 0.03f * motionIntensity),
                    0.26f to Color.Transparent,
                    0.52f to Color.Transparent,
                    0.72f to Color(0xFF64748B).copy(alpha = 0.07f),
                    0.86f to Color(0xFF94A3B8).copy(alpha = 0.13f + 0.05f * motionIntensity),
                    0.95f to Color(0xFFCBD5E1).copy(alpha = 0.18f + 0.06f * motionIntensity),
                    1.00f to Color(0xFF94A3B8).copy(alpha = 0.22f + 0.06f * motionIntensity)
                )
            } else {
                arrayOf(
                    0.00f to Color(0xFF94A3B8).copy(alpha = (0.14f + 0.06f * lift + 0.04f * motionIntensity).coerceAtMost(0.28f)),
                    0.10f to Color(0xFFCBD5E1).copy(alpha = 0.08f),
                    0.26f to Color.Transparent,
                    0.50f to Color.Transparent,
                    0.70f to Color(0xFF94A3B8).copy(alpha = 0.06f),
                    0.85f to Color(0xFF64748B).copy(alpha = 0.12f + 0.05f * motionIntensity),
                    0.94f to Color(0xFF475569).copy(alpha = 0.17f + 0.06f * motionIntensity),
                    1.00f to Color(0xFF334155).copy(alpha = 0.22f + 0.06f * motionIntensity)
                )
            }
        )
    )

    // 2. Neutral 3D transparent optical caustic focus (consistent crystal refraction in Light & Dark)
    val causticRadius = maxOf(w, h) * (0.68f + 0.18f * activeStretch)
    val causticCenter = Offset(
        x = w * 0.50f - sweepX * 0.42f,
        y = h * (0.48f - lift * 0.06f)
    )
    drawRect(
        brush = Brush.radialGradient(
            colorStops = if (isDark) {
                arrayOf(
                    0.00f to Color(0xFFCBD5E1).copy(alpha = 0.12f + 0.12f * motionIntensity),
                    0.44f to Color(0xFF94A3B8).copy(alpha = 0.06f + 0.06f * motionIntensity),
                    1.00f to Color.Transparent
                )
            } else {
                arrayOf(
                    0.00f to Color(0xFF64748B).copy(alpha = 0.09f + 0.10f * motionIntensity),
                    0.44f to Color(0xFF94A3B8).copy(alpha = 0.05f + 0.05f * motionIntensity),
                    1.00f to Color.Transparent
                )
            },
            center = causticCenter,
            radius = causticRadius
        )
    )

    // 3. Secondary counter-flowing transparent 3D ripple sheen when sliding/flexing
    if (motionIntensity > 0.03f) {
        val trailRadius = maxOf(w, h) * (0.54f + 0.12f * activeStretch)
        val trailCenter = Offset(
            x = w * 0.50f + sweepX * 0.34f + phaseCos * w * 0.08f,
            y = h * 0.56f
        )
        val trailTone = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to trailTone.copy(alpha = (if (isDark) 0.14f else 0.10f) * motionIntensity),
                    0.52f to trailTone.copy(alpha = (if (isDark) 0.06f else 0.04f) * motionIntensity),
                    1.00f to Color.Transparent
                ),
                center = trailCenter,
                radius = trailRadius
            )
        )
    }

    // 4. Silky diagonal colorless optical refraction wave synced to fluid velocity
    val waveTone = if (isDark) Color(0xFFCBD5E1) else Color(0xFF64748B)
    val waveAlpha = (if (isDark) 0.15f else 0.12f) * (0.35f + motionIntensity * 0.80f)
    drawRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.Transparent,
                0.24f to waveTone.copy(alpha = waveAlpha * 0.35f),
                0.50f to waveTone.copy(alpha = waveAlpha),
                0.76f to waveTone.copy(alpha = waveAlpha * 0.35f),
                1.00f to Color.Transparent
            ),
            start = Offset(w * 0.10f + sweepX, 0f),
            end = Offset(w.times(0.90f) + sweepX * 0.55f, h)
        )
    )
}

private fun DrawScope.drawIosLiquidGlassRimOptics(
    isDark: Boolean,
    stretchAmount: Float,
    liftAmount: Float
) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return
    val activeStretch = stretchAmount.coerceIn(0f, 1.75f)
    val lift = liftAmount.coerceIn(0f, 1f)
    val energy = maxOf(activeStretch * 0.72f, lift).coerceIn(0f, 1f)

    // 1. Subsurface neutral 3D optical rim refraction while sliding/stretching (zero color tint)
    if (energy > 0.02f) {
        val rimPad = 1.5.dp.toPx()
        val corner = ((h - rimPad * 2f) / 2f).coerceAtLeast(8f)
        val glowBright = if (isDark) Color(0xFFE2E8F0) else Color(0xFF94A3B8)
        val glowMid = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to glowBright.copy(alpha = 0.34f * energy),
                    0.36f to glowMid.copy(alpha = 0.24f * energy),
                    0.68f to glowBright.copy(alpha = 0.30f * energy),
                    1.00f to glowMid.copy(alpha = 0.28f * energy)
                )
            ),
            topLeft = Offset(rimPad, rimPad),
            size = Size((w - rimPad * 2f).coerceAtLeast(1f), (h - rimPad * 2f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = (1.15.dp.toPx() + 0.55.dp.toPx() * energy))
        )
    }

    // 2. Inner 3D crystal thickness bevel (consistent transparent glass wall thickness in Light & Dark)
    val innerInset = 2.0.dp.toPx()
    val innerCorner = ((h - innerInset * 2f) / 2f).coerceAtLeast(8f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFFE2E8F0).copy(alpha = 0.40f + 0.16f * energy),
                    Color.Transparent,
                    Color(0xFF94A3B8).copy(alpha = 0.30f + 0.14f * energy)
                )
            } else {
                listOf(
                    Color(0xFF94A3B8).copy(alpha = 0.42f + 0.14f * energy),
                    Color.Transparent,
                    Color(0xFF334155).copy(alpha = 0.34f + 0.12f * energy)
                )
            }
        ),
        topLeft = Offset(innerInset, innerInset),
        size = Size((w - innerInset * 2f).coerceAtLeast(1f), (h - innerInset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(innerCorner, innerCorner),
        style = Stroke(width = 0.90.dp.toPx())
    )

    // 3. Continuous razor-sharp outer 3D transparent meniscus lip (zero dark wash, zero white dots)
    val outerInset = 0.55.dp.toPx()
    val outerCorner = ((h - outerInset * 2f) / 2f).coerceAtLeast(8f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colorStops = if (isDark) {
                arrayOf(
                    0.00f to Color(0xFFE2E8F0).copy(alpha = 0.64f + 0.18f * energy),
                    0.30f to Color(0xFF94A3B8).copy(alpha = 0.42f + 0.14f * energy),
                    0.70f to Color(0xFF64748B).copy(alpha = 0.40f + 0.14f * energy),
                    1.00f to Color(0xFFCBD5E1).copy(alpha = 0.54f + 0.16f * energy)
                )
            } else {
                arrayOf(
                    0.00f to Color(0xFFCBD5E1).copy(alpha = 0.80f + 0.14f * energy),
                    0.30f to Color(0xFF94A3B8).copy(alpha = 0.50f + 0.14f * energy),
                    0.70f to Color(0xFF64748B).copy(alpha = 0.46f + 0.14f * energy),
                    1.00f to Color(0xFF334155).copy(alpha = 0.58f + 0.16f * energy)
                )
            }
        ),
        topLeft = Offset(outerInset, outerInset),
        size = Size((w - outerInset * 2f).coerceAtLeast(1f), (h - outerInset * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(outerCorner, outerCorner),
        style = Stroke(width = 1.05.dp.toPx())
    )
}

/**
 * Pure Crystal-Clear Sliding Liquid Glass Droplet Lens.
 * Setting [iosDialerLens] = true renders the iPhone dialer (Recents / Contacts) Liquid Glass
 * sliding capsule with 8K sub-pixel water dome optics, hydrodynamic caustics, smooth meniscus rim,
 * and zero white dots or white color. Setting [bubble3D] = true renders the sculpted 3D water bead.
 */
@Composable
fun PureWaterLiquidDroplet(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    motionPhase: Float = 0f,
    motionPhaseProvider: (() -> Float)? = null,
    stretchProvider: (() -> Float)? = null,
    lensLiftProvider: (() -> Float)? = null,
    animateAmbientRipple: Boolean = true,
    textureIntensity: Float? = null,
    pureAquaLens: Boolean = false,
    bubble3D: Boolean = false,
    iosDialerLens: Boolean = false,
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
    // Dock & Switcher bubble3D / iosDialerLens stay 100% idle (0 CPU/GPU ticks) unless sliding
    val shouldRunAmbientLoop = liquidGlass && isSuperWaterDroplet && !bubble3D && !iosDialerLens &&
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

    val boxModifier = modifier.clip(shape)
    val backgroundedModifier = if (iosDialerLens) {
        // drawIosLiquidGlassVolume renders the entire 12-stop optical volume directly in Canvas (zero overdraw)
        boxModifier
    } else {
        boxModifier.background(
            when {
                bubble3D && liquidGlass -> Brush.verticalGradient(
                    colors = if (colors.isDark) {
                        listOf(
                            Color(0xFF282830),
                            Color(0xFF1A1A20),
                            Color(0xFF101014),
                            Color(0xFF08080B),
                            Color(0xFF020203),
                            Color(0xFF000000),
                            Color(0xFF07070A),
                            Color(0xFF131318),
                            Color(0xFF1F1F26)
                        )
                    } else {
                        listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFFCFEFF),
                            Color(0xFFF8FBFF),
                            Color(0xFFF2F7FC),
                            Color(0xFFEBF2FA),
                            Color(0xFFE3ECF6),
                            Color(0xFFDBE6F2),
                            Color(0xFFE8F1FA),
                            Color(0xFFF8FBFF)
                        )
                    }
                )
                isSuperWaterDroplet && liquidGlass -> Brush.verticalGradient(
                    colors = when {
                        colors.isDark -> listOf(
                            Color(0xFF1A1A1E),
                            Color(0xFF0B0B0D),
                            Color(0xFF000000),
                            Color(0xFF131317)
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
                            Color(0xFF141417),
                            Color(0xFF08080A),
                            Color(0xFF000000),
                            Color(0xFF0F0F12)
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
    }

    val drawnModifier = backgroundedModifier.drawWithContent {
        val activeMotion = motionPhaseProvider?.invoke() ?: motionPhase
        val activeStretch = stretchProvider?.invoke() ?: 0f
        val activeLift = lensLiftProvider?.invoke() ?: 0f
        val combinedPhase = ambientPhaseState.value + activeMotion * 1.45f
        if (liquidGlass || iosDialerLens) {
            when {
                iosDialerLens -> drawIosLiquidGlassVolume(
                    isDark = colors.isDark,
                    refractionPhase = combinedPhase,
                    stretchAmount = activeStretch,
                    liftAmount = activeLift
                )
                bubble3D -> drawBubble3DWaterVolume(
                    isDark = colors.isDark,
                    refractionPhase = combinedPhase,
                    boostScale = rawIntensity,
                    stretchAmount = activeStretch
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
                    subtleAccent = if (colors.isDark) null else if (pureAquaLens) Color(0xFF22A0C4) else Color(0xFFEAF7FF),
                    pureAquaLens = pureAquaLens
                )
            }
        }
        drawContent()
        if (liquidGlass || iosDialerLens) {
            when {
                iosDialerLens -> drawIosLiquidGlassRimOptics(
                    isDark = colors.isDark,
                    stretchAmount = activeStretch,
                    liftAmount = activeLift
                )
                bubble3D -> drawBubble3DSpecularOptics(
                    isDark = colors.isDark,
                    boostScale = rawIntensity,
                    stretchAmount = activeStretch
                )
                else -> drawPureWaterLiquidEdgeRims(
                    isDark = colors.isDark,
                    intensity = if (isSuperWaterDroplet) 0.45f else resolvedWhiteAlpha,
                    pureAquaLens = pureAquaLens
                )
            }
        }
    }

    Box(
        modifier = if (iosDialerLens) {
            // drawIosLiquidGlassRimOptics renders the 3-layer optical meniscus border in Canvas (zero duplicate border stroke)
            drawnModifier
        } else {
            drawnModifier.border(
                width = when {
                    bubble3D && liquidGlass -> 1.25.dp
                    isSuperWaterDroplet && liquidGlass -> 1.45.dp
                    else -> 1.15.dp
                },
                brush = when {
                    bubble3D && liquidGlass -> Brush.linearGradient(
                        colors = if (colors.isDark) {
                            listOf(
                                Color(0xFF444450),
                                Color(0xFF2D2D35),
                                Color(0xFF191920),
                                Color(0xFF0A0A0D),
                                Color(0xFF020203),
                                Color(0xFF32323B)
                            )
                        } else {
                            listOf(
                                Color(0xFFFFFFFF).copy(alpha = 1.0f),
                                Color(0xFFF8FAFC).copy(alpha = 0.96f),
                                Color(0xFFE2E8F0).copy(alpha = 0.84f),
                                Color(0xFFCBD5E1).copy(alpha = 0.64f),
                                Color(0xFF94A3B8).copy(alpha = 0.50f),
                                Color(0xFFFFFFFF).copy(alpha = 0.98f)
                            )
                        }
                    )
                    isSuperWaterDroplet && liquidGlass -> Brush.linearGradient(
                        colors = when {
                            colors.isDark -> listOf(
                                Color(0xFF2A2A2E),
                                Color(0xFF161618),
                                Color(0xFF08080A),
                                Color(0xFF202024)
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
                                Color(0xFF28282B),
                                Color(0xFF161618),
                                Color(0xFF0A0A0B),
                                Color(0xFF1E1E20)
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
        }
    )
}

/**
 * Shared 4K Ultra-HD, GPU-composited stretchy, bouncy, flexible 3D liquid water segmented bar.
 * Applied across Theme Setting, Layout Era/Filter controls, and Settings segmented pills
 * in both Pure Black Dark Mode and Ceramic White Light Mode with 0% idle battery drain.
 */
data class LiquidSegmentItem(
    val label: String,
    val testTag: String,
    val activeColor: Color? = null
)

@Composable
fun LiquidWaterSegmentedBar(
    items: List<LiquidSegmentItem>,
    selectedIndex: Int,
    ecoMode: Boolean,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp,
    outerCornerRadius: Dp = 26.dp,
    textStyle: TextStyle? = null
) {
    if (items.isEmpty()) return
    val colors = AuraGlassTheme.colors
    val liquidGlass = AuraGlassTheme.liquidGlassEnabled
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val clampedSelected = selectedIndex.coerceIn(0, items.lastIndex)
    val dropletIndex = remember { Animatable(clampedSelected.toFloat()) }
    val dropletSquish = remember { Animatable(0f) }
    val touchFlex = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val dragVelocityBoostState = remember { mutableFloatStateOf(0f) }

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val isSystemPowerSaver = remember(lifecycleState) {
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
    }
    val isLowPowerMode = ecoMode || isSystemPowerSaver
    val displayRefreshHz = LocalDisplayRefreshHz.current
    val hzScale = (displayRefreshHz / 120f).coerceIn(0.5f, 1.6f)

    LaunchedEffect(clampedSelected, isDragging, isResumed, isLowPowerMode) {
        if (!isResumed) {
            isDragging = false
            dragVelocityBoostState.floatValue = 0f
            touchFlex.snapTo(0f)
            dropletIndex.snapTo(clampedSelected.toFloat())
            dropletSquish.snapTo(0f)
        } else if (!isDragging) {
            if (isLowPowerMode) {
                dropletSquish.snapTo(0f)
                touchFlex.snapTo(0f)
                dropletIndex.animateTo(
                    targetValue = clampedSelected.toFloat(),
                    animationSpec = tween(durationMillis = 140)
                )
            } else {
                val jumping = abs(clampedSelected.toFloat() - dropletIndex.value) > 0.08f
                if (jumping) {
                    launch {
                        dropletSquish.animateTo(
                            targetValue = 0.82f,
                            animationSpec = tween(durationMillis = 70)
                        )
                        dropletSquish.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.36f,
                                stiffness = 190f
                            )
                        )
                    }
                }
                dropletIndex.animateTo(
                    targetValue = clampedSelected.toFloat(),
                    animationSpec = spring(
                        dampingRatio = 0.48f,
                        stiffness = 175f
                    )
                )
            }
        }
    }

    val innerCornerRadius = (outerCornerRadius - 4.dp).coerceAtLeast(12.dp)
    val resolvedTextStyle = textStyle ?: MaterialTheme.typography.labelLarge

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(
                if (liquidGlass && !isLowPowerMode) {
                    Modifier.shadow(
                        elevation = if (colors.isDark) 10.dp else 11.dp,
                        shape = RoundedCornerShape(outerCornerRadius),
                        ambientColor = if (colors.isDark) Color.Black.copy(alpha = 0.90f) else Color(0xFF0F172A).copy(alpha = 0.14f),
                        spotColor = if (colors.isDark) Color.Black.copy(alpha = 0.84f) else Color(0xFF0F172A).copy(alpha = 0.10f)
                    )
                } else Modifier
            ),
        shape = RoundedCornerShape(outerCornerRadius),
        tintColor = if (colors.isDark) Color(0xFF000000) else Color(0xFFEDF3FC),
        borderWidth = 1.2.dp,
        accentBorder = if (colors.isDark) Color(0xFF242428) else Color(0xFFD0DEF4),
        waterTextureIntensity = 0.0f
    ) {
        // Pure-plane 4K 3D Black (Dark Mode) / Pure-plane 4K 3D White (Light Mode)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(outerCornerRadius))
                .drawBehind {
                    drawDock3DSurfaceTexture(
                        isDark = colors.isDark,
                        cornerRadiusPx = outerCornerRadius.toPx()
                    )
                }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp, vertical = 5.dp)
                .pointerInput(items.size, isLowPowerMode, hzScale) {
                    val slotPx = (size.width.toFloat() / items.size).coerceAtLeast(1f)
                    val velocityTracker = VelocityTracker()
                    val dragFilter = (0.48f / hzScale).coerceIn(0.24f, 0.72f)
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            velocityTracker.resetTracking()
                            val target = ((offset.x / slotPx) - 0.5f).coerceIn(0f, (items.size - 1).toFloat())
                            scope.launch {
                                if (!isLowPowerMode) {
                                    launch {
                                        touchFlex.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(dampingRatio = 0.56f, stiffness = 380f)
                                        )
                                    }
                                }
                                dropletIndex.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(dampingRatio = 0.70f, stiffness = 380f)
                                )
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val instantBoost = (abs(dragAmount) * hzScale / 13f).coerceIn(0f, 1.55f)
                            dragVelocityBoostState.floatValue =
                                dragVelocityBoostState.floatValue * (1f - dragFilter) + instantBoost * dragFilter
                            val nextPos = (dropletIndex.value + dragAmount / slotPx)
                                .coerceIn(-0.12f, (items.size - 0.88f))
                            scope.launch { dropletIndex.snapTo(nextPos) }
                        },
                        onDragEnd = {
                            isDragging = false
                            dragVelocityBoostState.floatValue = 0f
                            val velocityPxPerSec = velocityTracker.calculateVelocity().x
                            val velocitySlotsPerSec = (velocityPxPerSec / slotPx).coerceIn(-14f, 14f)
                            val projectedIndex = (dropletIndex.value + velocitySlotsPerSec * 0.09f)
                                .roundToInt()
                                .coerceIn(0, items.lastIndex)
                            onSelectIndex(projectedIndex)
                            scope.launch {
                                launch {
                                    touchFlex.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.44f, stiffness = 250f)
                                    )
                                }
                                if (!isLowPowerMode) {
                                    launch {
                                        dropletSquish.animateTo(
                                            targetValue = 0.80f,
                                            animationSpec = tween(durationMillis = 70)
                                        )
                                        dropletSquish.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.36f, stiffness = 190f)
                                        )
                                    }
                                }
                                dropletIndex.animateTo(
                                    targetValue = projectedIndex.toFloat(),
                                    initialVelocity = if (isLowPowerMode) 0f else velocitySlotsPerSec,
                                    animationSpec = if (isLowPowerMode) {
                                        tween(durationMillis = 140)
                                    } else {
                                        spring(dampingRatio = 0.48f, stiffness = 175f)
                                    }
                                )
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragVelocityBoostState.floatValue = 0f
                            scope.launch {
                                touchFlex.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 280f))
                                dropletIndex.animateTo(
                                    targetValue = clampedSelected.toFloat(),
                                    animationSpec = if (isLowPowerMode) {
                                        tween(durationMillis = 140)
                                    } else {
                                        spring(dampingRatio = 0.48f, stiffness = 175f)
                                    }
                                )
                            }
                        }
                    )
                }
        ) {
            val slotWidth = maxWidth / items.size
            val slotWidthPx = with(density) { slotWidth.toPx() }

            val computeStretch = {
                if (isLowPowerMode) {
                    0f
                } else {
                    val pos = dropletIndex.value
                    val vel = (dropletIndex.velocity / 6.2f).coerceIn(-1.65f, 1.65f)
                    val signedDelta = (clampedSelected.toFloat() - pos).coerceIn(-1.75f, 1.75f)
                    val motionEnergy = maxOf(abs(signedDelta) * 0.86f, abs(vel) * 1.0f).coerceIn(0f, 1.55f)
                    (motionEnergy + dragVelocityBoostState.floatValue * 0.68f + touchFlex.value * 0.18f).coerceIn(0f, 1.65f)
                }
            }

            PureWaterLiquidDroplet(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val pos = dropletIndex.value
                        val vel = (dropletIndex.velocity / 6.2f).coerceIn(-1.65f, 1.65f)
                        val signedDelta = (clampedSelected.toFloat() - pos).coerceIn(-1.75f, 1.75f)
                        val stretch = computeStretch()
                        val squish = if (isLowPowerMode) 0f else dropletSquish.value
                        val flex = if (isLowPowerMode) 0f else touchFlex.value
                        val dirBias = if (abs(vel) > 0.05f) vel else signedDelta
                        val pivotX = (0.5f - dirBias.coerceIn(-1.2f, 1.2f) * 0.22f).coerceIn(0.22f, 0.78f)

                        transformOrigin = TransformOrigin(pivotX, 0.5f)
                        translationX = pos * slotWidthPx
                        translationY = -stretch * 2.1f + squish * 1.1f
                        scaleX = 1f + stretch * 0.38f - squish * 0.13f + flex * 0.08f
                        scaleY = 1f - stretch * 0.14f + squish * 0.12f - flex * 0.05f
                        rotationZ = if (isLowPowerMode) 0f else signedDelta * 2.4f + vel * 1.4f
                        cameraDistance = 14f * density.density
                    },
                shape = RoundedCornerShape(innerCornerRadius),
                motionPhaseProvider = {
                    dropletIndex.value * 1.45f + dragVelocityBoostState.floatValue * 1.2f
                },
                stretchProvider = computeStretch,
                animateAmbientRipple = false,
                textureIntensity = 4.0f,
                bubble3D = true,
                ecoMode = isLowPowerMode
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val isSelectedSegment = clampedSelected == idx
                    val activeTextColor = item.activeColor ?: if (colors.isDark) colors.accentPrimary else SoftLightBlue
                    val segmentTextColor by animateColorAsState(
                        targetValue = when {
                            isSelectedSegment -> activeTextColor
                            colors.isDark -> colors.textSecondary
                            else -> Color(0xFF3E4C63)
                        },
                        animationSpec = tween(durationMillis = 200),
                        label = "segColor_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(innerCornerRadius))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = colors.accentPrimary.copy(alpha = 0.22f)),
                                onClick = { onSelectIndex(idx) }
                            )
                            .testTag(item.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.label,
                            style = resolvedTextStyle,
                            color = segmentTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .graphicsLayer {
                                    val rawProx = (1f - abs(dropletIndex.value - idx.toFloat())).coerceIn(0f, 1f)
                                    val prox = rawProx * rawProx * (3f - 2f * rawProx)
                                    val itemScale = 0.96f + prox * 0.08f
                                    scaleX = itemScale
                                    scaleY = itemScale
                                }
                                .padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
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
    // Soft 3D Glass Neumorphism bevel border (white top-left sheen, subtle icy-blue/accent bottom-right rim)
    val resolvedTextureIntensity = if (colors.isDark) 0f else (waterTextureIntensity ?: 0.14f).coerceIn(0f, 1.0f)
    val borderBrush = remember(liquidGlass, colors.isDark, accentBorder, colors.glassBorderBottom) {
        if (liquidGlass) {
            Brush.linearGradient(
                colors = if (colors.isDark) {
                    listOf(
                        Color(0xFF1E1E20),
                        accentBorder?.copy(alpha = 0.58f) ?: Color(0xFF141416),
                        colors.glassBorderBottom,
                        accentBorder?.copy(alpha = 0.34f) ?: Color(0xFF101012),
                        Color(0xFF1A1A1C)
                    )
                } else {
                    listOf(
                        NeuHighlightWhite.copy(alpha = 0.98f),
                        accentBorder?.copy(alpha = 0.72f) ?: Color(0xFFEAF2FF).copy(alpha = 0.90f),
                        accentBorder?.copy(alpha = 0.50f) ?: Color(0xFFCFDDF2).copy(alpha = 0.85f),
                        NeuHighlightWhite.copy(alpha = 0.72f)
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
    }

    // Translucent white-glass neumorphic body honoring resolvedTint in Light Mode; pure OLED black in Dark Mode
    val liquidBodyBrush = remember(liquidGlass, colors.isDark, resolvedTint, colors.surface) {
        if (!liquidGlass) {
            val solidBase = if (colors.isDark) Color(0xFF090D16) else colors.surface
            Brush.verticalGradient(listOf(solidBase, solidBase))
        } else if (colors.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF000000),
                    Color(0xFF000000)
                )
            )
        } else {
            val topLight = lerp(Color.White, resolvedTint, 0.28f).copy(alpha = 0.94f)
            val midBody = lerp(Color(0xFFF6F9FF), resolvedTint, 0.58f).copy(alpha = 0.88f)
            val bottomSoft = lerp(Color(0xFFEAF2FD), resolvedTint, 0.72f).copy(alpha = 0.84f)
            Brush.linearGradient(
                colors = listOf(topLight, midBody, bottomSoft)
            )
        }
    }

    val shadowMod = if (elevationShadow > 0.dp && !colors.isDark) {
        Modifier.shadow(
            elevation = elevationShadow,
            shape = shape,
            ambientColor = NeuShadowCool.copy(alpha = 0.42f),
            spotColor = (accentBorder ?: NeuShadowCool).copy(alpha = 0.30f)
        )
    } else Modifier

    val interactiveMod = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScaleState = animateFloatAsState(
            targetValue = if (isPressed) 0.972f else 1.0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "liquidPressScale"
        )
        Modifier
            .graphicsLayer {
                val s = pressScaleState.value
                scaleX = s
                scaleY = s
            }
            .then(shadowMod)
            .clip(shape)
            .background(brush = liquidBodyBrush)
            .drawWithContent {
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
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.accentPrimary.copy(alpha = 0.28f)),
                onClick = onClick
            )
    } else {
        Modifier
            .then(shadowMod)
            .clip(shape)
            .background(brush = liquidBodyBrush)
            .drawWithContent {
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
    }

    Box(
        modifier = modifier.then(interactiveMod),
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
    val colors = AuraGlassTheme.colors
    val resolvedColor = barColor ?: colors.accentPrimary
    val secondaryColor = colors.accentEmerald
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val isPowerSaver = remember(lifecycleState) {
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
    }
    val shouldAnimate = isPlaying && !ecoMode && isResumed && !isPowerSaver
    val phaseState = remember { mutableFloatStateOf(0.8f) }

    val activeEnvelope by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.16f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 140f),
        label = "waveformEnvelope"
    )

    val barBrush = remember(resolvedColor, secondaryColor) {
        Brush.verticalGradient(
            colors = listOf(resolvedColor, secondaryColor.copy(alpha = 0.85f))
        )
    }

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastTickNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastTickNanos == 0L) {
                    lastTickNanos = frameNanos
                } else {
                    val deltaNanos = frameNanos - lastTickNanos
                    // Smooth ~30 FPS waveform pace cuts GPU draw passes significantly on 120-185 Hz displays
                    if (deltaNanos >= 32_000_000L) {
                        val dt = (deltaNanos / 1_000_000_000f).coerceIn(0f, 0.08f)
                        phaseState.floatValue += dt * 4.8f
                        lastTickNanos = frameNanos
                    }
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .width(20.dp)
            .height(18.dp)
    ) {
        val barCount = 4
        val gap = 2.4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
        val t = phaseState.floatValue
        val env = activeEnvelope

        for (i in 0 until barCount) {
            val w1 = sin(t * (1.15f + i * 0.24f) + i * 1.1f)
            val w2 = cos(t * (1.85f - i * 0.15f) + i * 0.7f)
            val normalized = (0.50f + 0.34f * w1 + 0.16f * w2).coerceIn(0.14f, 1.0f)
            val frac = (0.20f + (normalized - 0.20f) * env).coerceIn(0.16f, 1.0f)
            val barH = size.height * frac
            val x = i * (barWidth + gap)
            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(x, size.height - barH),
                size = Size(barWidth, barH),
                cornerRadius = corner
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
    activeEnd: Color? = null,
    progressProvider: (() -> Float)? = null
) {
    val colors = AuraGlassTheme.colors
    val startCol = activeStart ?: colors.accentPrimary
    val endCol = activeEnd ?: colors.accentCoral
    val activeBrush = remember(startCol, endCol) {
        Brush.horizontalGradient(listOf(startCol, endCol))
    }

    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val isDragging = dragFraction != null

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
            val displayFraction = (dragFraction ?: progressProvider?.invoke() ?: progress).coerceIn(0f, 1f)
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
                brush = activeBrush,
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

            val thumbPad = 9.dp.toPx()
            val maxThumbX = (size.width - thumbPad).coerceAtLeast(thumbPad)
            val thumbX = if (size.width <= thumbPad * 2f) {
                size.width / 2f
            } else {
                (size.width * displayFraction).coerceIn(thumbPad, maxThumbX)
            }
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

/**
 * Subtle sculpted 3D icon with natural cast shadow, micro-bevel extrusion,
 * crisp colored face, and delicate top-left specular highlight.
 */
@Composable
fun Neu3DIcon(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val extrudeColor = lerp(tint, if (colors.isDark) Color.Black else Color(0xFF0B1E48), if (colors.isDark) 0.50f else 0.34f)
    val shadowColor = (if (colors.isDark) Color.Black else Color(0xFF0B1E48)).copy(alpha = if (colors.isDark) 0.60f else 0.16f)

    Box(
        modifier = modifier.size(size + 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = shadowColor,
            modifier = Modifier
                .size(size)
                .offset(x = 0.6.dp, y = 1.6.dp)
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = extrudeColor,
            modifier = Modifier
                .size(size)
                .offset(x = 0.15.dp, y = 0.85.dp)
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size)
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (colors.isDark) 0.22f else 0.32f),
            modifier = Modifier
                .size(size)
                .offset(x = (-0.25).dp, y = (-0.3).dp)
        )
    }
}

/**
 * Soft raised 3D circular neumorphic icon badge for section headers and accents.
 */
@Composable
fun Neu3DCircularBadge(
    icon: ImageVector,
    tint: Color,
    backgroundColor: Color,
    borderColor: Color = tint.copy(alpha = 0.32f),
    size: Dp = 28.dp,
    iconSize: Dp = 15.dp,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val badgeBrush = remember(colors.isDark, backgroundColor) {
        if (colors.isDark) {
            Brush.linearGradient(
                colors = listOf(
                    tint.copy(alpha = 0.28f),
                    tint.copy(alpha = 0.14f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    backgroundColor,
                    lerp(backgroundColor, tint, 0.12f)
                )
            )
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (!colors.isDark) {
                    Modifier.shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        ambientColor = NeuShadowCool.copy(alpha = 0.45f),
                        spotColor = tint.copy(alpha = 0.22f)
                    )
                } else Modifier
            )
            .clip(CircleShape)
            .background(badgeBrush)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = if (colors.isDark) {
                        listOf(tint.copy(alpha = 0.48f), tint.copy(alpha = 0.18f))
                    } else {
                        listOf(Color.White.copy(alpha = 0.98f), borderColor)
                    }
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Neu3DIcon(
            icon = icon,
            contentDescription = null,
            tint = tint,
            size = iconSize
        )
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
