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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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

    val wavePath = remember { Path() }
    val secondaryWavePath = remember { Path() }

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

            // 4. Dual layered translucent water caustic wave ribbons
            if (dynamicBlurEnabled) {
                wavePath.reset()
                val baseY = h * 0.28f + sin(phase) * h * 0.022f
                wavePath.moveTo(0f, baseY)
                wavePath.cubicTo(
                    w * 0.32f, baseY - h * 0.055f * cos(phase),
                    w * 0.68f, baseY + h * 0.055f * sin(phase),
                    w, baseY - h * 0.018f
                )
                wavePath.lineTo(w, h)
                wavePath.lineTo(0f, h)
                wavePath.close()

                drawPath(
                    path = wavePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = if (colors.isDark) 0.12f else 0.14f),
                            tertiaryGlow.copy(alpha = if (colors.isDark) 0.34f else 0.20f),
                            Color.Transparent
                        ),
                        startY = baseY - h * 0.06f,
                        endY = h
                    )
                )

                secondaryWavePath.reset()
                val baseY2 = h * 0.56f + cos(phase * 0.85f) * h * 0.024f
                secondaryWavePath.moveTo(0f, baseY2)
                secondaryWavePath.cubicTo(
                    w * 0.28f, baseY2 + h * 0.05f * sin(phase * 0.9f),
                    w * 0.72f, baseY2 - h * 0.05f * cos(phase * 0.9f),
                    w, baseY2 + h * 0.015f
                )
                secondaryWavePath.lineTo(w, h)
                secondaryWavePath.lineTo(0f, h)
                secondaryWavePath.close()

                drawPath(
                    path = secondaryWavePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            secondaryGlow.copy(alpha = if (colors.isDark) 0.09f else 0.11f),
                            Color.Transparent
                        ),
                        startY = baseY2 - h * 0.04f,
                        endY = h
                    )
                )
            }

            // 5. Adaptive crystal veil (keeps text razor-sharp while letting liquid caustics shine through glass)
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
 * Draws a 100% pure crystal-clear liquid water surface texture (organic flowing water ripple waves,
 * curved meniscus glass sheen, and lower total-internal-reflection caustic glow) strictly BEHIND
 * child content so every text label & icon stays razor-sharp with zero white dots.
 */
fun DrawScope.drawPureWaterLiquidTexture(
    isDark: Boolean,
    wavePathPrimary: Path,
    wavePathSecondary: Path,
    ripplePhase: Float = 0.65f,
    intensity: Float = 1.0f,
    subtleAccent: Color? = null
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return
    val scale = intensity.coerceIn(0.0f, 3.2f)
    if (scale <= 0.01f) return
    val richBoost = (scale - 1f).coerceAtLeast(0f)
    val waterCrystal = Color(0xFFEAF7FF)
    val waterCool = Color(0xFFCDEEFF)
    val waterAquaTint = Color(0xFFB3E5FF)
    val crestStrokeWidth = (1.15f + richBoost * 0.52f).coerceAtMost(2.2f)

    // 1. Primary organic flowing liquid water wave ribbon
    wavePathPrimary.reset()
    val y1 = h * (0.42f + sin(ripplePhase) * (0.065f + richBoost * 0.012f))
    wavePathPrimary.moveTo(0f, y1)
    wavePathPrimary.cubicTo(
        w * 0.26f, y1 - h * ((0.14f + richBoost * 0.03f) * cos(ripplePhase * 0.9f)),
        w * 0.68f, y1 + h * ((0.14f + richBoost * 0.03f) * sin(ripplePhase * 0.85f)),
        w, y1 - h * 0.04f
    )
    wavePathPrimary.lineTo(w, h)
    wavePathPrimary.lineTo(0f, h)
    wavePathPrimary.close()
    drawPath(
        path = wavePathPrimary,
        brush = Brush.verticalGradient(
            colors = listOf(
                waterCrystal.copy(alpha = ((if (isDark) 0.11f else 0.30f) * scale).coerceAtMost(if (isDark) 0.42f else 0.64f)),
                waterCool.copy(alpha = ((if (isDark) 0.055f else 0.14f) * scale).coerceAtMost(if (isDark) 0.24f else 0.34f)),
                Color.Transparent
            ),
            startY = (y1 - h * 0.14f).coerceAtLeast(0f),
            endY = h
        )
    )
    // Crisp sunlit water ripple crest line along wave 1
    drawPath(
        path = wavePathPrimary,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = ((if (isDark) 0.22f else 0.62f) * scale).coerceAtMost(if (isDark) 0.86f else 0.96f)),
                waterCrystal.copy(alpha = ((if (isDark) 0.16f else 0.46f) * scale).coerceAtMost(if (isDark) 0.72f else 0.84f)),
                Color.Transparent
            )
        ),
        style = Stroke(width = crestStrokeWidth)
    )

    // 2. Secondary counter-flowing liquid water ripple (clean layered water depth, zero white dots)
    wavePathSecondary.reset()
    val y2 = h * (0.62f + cos(ripplePhase * 1.15f) * (0.055f + richBoost * 0.01f))
    wavePathSecondary.moveTo(0f, y2)
    wavePathSecondary.cubicTo(
        w * 0.34f, y2 + h * ((0.13f + richBoost * 0.025f) * sin(ripplePhase + 1.1f)),
        w * 0.72f, y2 - h * ((0.13f + richBoost * 0.025f) * cos(ripplePhase + 0.6f)),
        w, y2 + h * 0.03f
    )
    wavePathSecondary.lineTo(w, h)
    wavePathSecondary.lineTo(0f, h)
    wavePathSecondary.close()
    drawPath(
        path = wavePathSecondary,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = ((if (isDark) 0.085f else 0.26f) * scale).coerceAtMost(if (isDark) 0.34f else 0.54f)),
                waterAquaTint.copy(alpha = ((if (isDark) 0.045f else 0.12f) * scale).coerceAtMost(if (isDark) 0.20f else 0.28f)),
                Color.Transparent
            ),
            startY = (y2 - h * 0.10f).coerceAtLeast(0f),
            endY = h
        )
    )
    // Secondary sunlit water ripple crest line for vivid liquid depth
    if (scale >= 1.15f) {
        drawPath(
            path = wavePathSecondary,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    waterCrystal.copy(alpha = ((if (isDark) 0.17f else 0.48f) * scale).coerceAtMost(if (isDark) 0.70f else 0.86f)),
                    Color.White.copy(alpha = ((if (isDark) 0.21f else 0.56f) * scale).coerceAtMost(if (isDark) 0.80f else 0.92f)),
                    Color.Transparent
                )
            ),
            style = Stroke(width = (crestStrokeWidth * 0.88f).coerceAtLeast(1.05f))
        )
    }

    // 3. High-intensity 3rd cross-caustic upper water surface ripple (for 200% boosted Dock water liquid glass)
    if (scale > 1.35f) {
        val boostFactor = ((scale - 1.35f) / 1.65f).coerceIn(0f, 1f)
        wavePathPrimary.reset()
        val y3 = h * (0.27f + sin(ripplePhase * 1.45f + 2.1f) * 0.05f)
        wavePathPrimary.moveTo(0f, y3)
        wavePathPrimary.cubicTo(
            w * 0.22f, y3 + h * (0.11f * cos(ripplePhase * 1.3f + 0.4f)),
            w * 0.56f, y3 - h * (0.12f * sin(ripplePhase * 1.25f + 1.4f)),
            w, y3 + h * 0.04f
        )
        drawPath(
            path = wavePathPrimary,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    waterAquaTint.copy(alpha = (if (isDark) 0.58f else 0.72f) * boostFactor),
                    Color.White.copy(alpha = (if (isDark) 0.74f else 0.92f) * boostFactor),
                    waterCrystal.copy(alpha = (if (isDark) 0.48f else 0.68f) * boostFactor),
                    Color.Transparent
                )
            ),
            style = Stroke(width = (1.1f + boostFactor * 0.85f))
        )

        // Luminous diagonal liquid water caustic refraction ribbon across the water body
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    waterCrystal.copy(alpha = (if (isDark) 0.14f else 0.28f) * boostFactor),
                    Color.White.copy(alpha = (if (isDark) 0.18f else 0.36f) * boostFactor),
                    waterAquaTint.copy(alpha = (if (isDark) 0.10f else 0.22f) * boostFactor),
                    Color.Transparent
                ),
                start = Offset(w * (0.08f + 0.12f * sin(ripplePhase * 0.7f)), 0f),
                end = Offset(w * (0.86f + 0.08f * cos(ripplePhase * 0.7f)), h)
            )
        )
    }

    // 4. Curved Convex Water Meniscus Dome along upper contour (smooth horizontal sheen, no white dots)
    val topSheenHeight = (h * 0.38f).coerceIn(8f, 54f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = ((if (isDark) 0.14f else 0.72f) * scale).coerceAtMost(if (isDark) 0.44f else 0.92f)),
                waterCrystal.copy(alpha = ((if (isDark) 0.05f else 0.24f) * scale).coerceAtMost(if (isDark) 0.18f else 0.42f)),
                Color.Transparent
            ),
            startY = 0f,
            endY = topSheenHeight
        ),
        topLeft = Offset(w * 0.03f, 1.2f),
        size = Size(w * 0.94f, topSheenHeight),
        cornerRadius = CornerRadius(topSheenHeight * 0.75f, topSheenHeight * 0.75f)
    )

    // 5. Bottom Total-Internal-Reflection Water Caustic Pool
    val lowerTint = subtleAccent ?: waterCrystal
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                lowerTint.copy(alpha = ((if (isDark) 0.09f else 0.18f) * scale).coerceAtMost(if (isDark) 0.34f else 0.38f))
            ),
            startY = h * 0.68f,
            endY = h
        )
    )
}

/**
 * Draws only the outer specular top & bottom glass rim hairlines along the perimeter.
 */
fun DrawScope.drawPureWaterLiquidEdgeRims(
    isDark: Boolean,
    intensity: Float = 1.0f
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return
    val scale = intensity.coerceIn(0.0f, 2.2f)
    if (scale <= 0.01f) return
    val waterCrystal = Color(0xFFEAF7FF)
    val rimBoost = (scale - 1f).coerceAtLeast(0f)

    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = ((if (isDark) 0.42f else 0.92f) * scale).coerceAtMost(1.0f)),
                Color.White.copy(alpha = ((if (isDark) 0.26f else 0.76f) * scale).coerceAtMost(0.95f)),
                Color.Transparent
            )
        ),
        start = Offset(w * 0.08f, 1.3f),
        end = Offset(w * 0.92f, 1.3f),
        strokeWidth = (1.35f + rimBoost * 0.45f).coerceAtMost(1.9f)
    )
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                waterCrystal.copy(alpha = ((if (isDark) 0.30f else 0.74f) * scale).coerceAtMost(0.96f)),
                Color.White.copy(alpha = ((if (isDark) 0.36f else 0.86f) * scale).coerceAtMost(1.0f)),
                Color.Transparent
            )
        ),
        start = Offset(w * 0.12f, h - 1.3f),
        end = Offset(w * 0.88f, h - 1.3f),
        strokeWidth = (1.25f + rimBoost * 0.40f).coerceAtMost(1.75f)
    )
}

/**
 * 100% Pure Crystal-Clear Sliding Liquid Water Droplet Lens with living water ripple texture.
 * Zero white dots in Dark Mode; clean transparent crystal water optics across Dock, Era bar & Settings.
 */
@Composable
fun PureWaterLiquidDroplet(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    motionPhase: Float = 0f,
    animateAmbientRipple: Boolean = true,
    textureIntensity: Float? = null
) {
    val colors = AuraGlassTheme.colors
    val liquidGlass = AuraGlassTheme.liquidGlassEnabled
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val transition = rememberInfiniteTransition(label = "waterDropletRipple")
    val ambientPhase by if (liquidGlass && animateAmbientRipple && isResumed) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "waterDropletAmbientPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.7f) }
    }
    val wavePrimary = remember { Path() }
    val waveSecondary = remember { Path() }
    val combinedPhase = ambientPhase + motionPhase * 1.45f
    val resolvedDropletIntensity = textureIntensity ?: if (colors.isDark) 1.35f else 1.10f
    val highWaterBoost = resolvedDropletIntensity > 1.8f

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = if (colors.isDark) {
                        listOf(
                            Color.White.copy(alpha = if (liquidGlass) (if (highWaterBoost) 0.24f else 0.17f) else 0.12f),
                            Color(if (highWaterBoost) 0x22EAF7FF else 0x12EAF7FF),
                            Color(if (highWaterBoost) 0x0EFFFFFF else 0x06FFFFFF),
                            Color(if (highWaterBoost) 0x24CDEEFF else 0x16EAF7FF)
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = if (liquidGlass) (if (highWaterBoost) 0.88f else 0.82f) else 0.72f),
                            Color(if (highWaterBoost) 0x5CEAF7FF else 0x42EAF7FF),
                            Color(if (highWaterBoost) 0x3ACDEEFF else 0x24D6EEFF),
                            Color.White.copy(alpha = if (liquidGlass) (if (highWaterBoost) 0.78f else 0.70f) else 0.58f)
                        )
                    }
                )
            )
            .drawWithContent {
                if (liquidGlass) {
                    drawPureWaterLiquidTexture(
                        isDark = colors.isDark,
                        wavePathPrimary = wavePrimary,
                        wavePathSecondary = waveSecondary,
                        ripplePhase = combinedPhase,
                        intensity = resolvedDropletIntensity,
                        subtleAccent = Color(0xFFCDEEFF)
                    )
                }
                drawContent()
                if (liquidGlass) {
                    drawPureWaterLiquidEdgeRims(
                        isDark = colors.isDark,
                        intensity = resolvedDropletIntensity.coerceAtMost(2.0f)
                    )
                }
            }
            .border(
                width = if (highWaterBoost) 1.45.dp else 1.25.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (colors.isDark) (if (highWaterBoost) 0.82f else 0.68f) else 0.98f),
                        Color(0xFFCDEEFF).copy(alpha = if (colors.isDark) (if (highWaterBoost) 0.46f else 0.28f) else 0.72f),
                        Color.White.copy(alpha = if (colors.isDark) (if (highWaterBoost) 0.22f else 0.14f) else 0.48f),
                        Color(0xFFEAF7FF).copy(alpha = if (colors.isDark) (if (highWaterBoost) 0.68f else 0.52f) else 0.94f)
                    )
                ),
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
    // In Dark Mode, standard cards stay pure deep black (#000000) with subtle sleek rim & zero white dots;
    // callers like the Dock can pass an explicit waterTextureIntensity.
    val resolvedTextureIntensity = waterTextureIntensity ?: if (colors.isDark) 0.32f else 0.62f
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
    val wavePrimary = remember { Path() }
    val waveSecondary = remember { Path() }

    // Dual-axis Fresnel optical refraction border
    val borderBrush = if (liquidGlass) {
        Brush.linearGradient(
            colors = listOf(
                if (colors.isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.96f),
                accentBorder?.copy(alpha = if (colors.isDark) 0.80f else 0.82f)
                    ?: Color(0xFFEAF7FF).copy(alpha = if (colors.isDark) 0.22f else 0.82f),
                colors.glassBorderBottom,
                accentBorder?.copy(alpha = if (colors.isDark) 0.44f else 0.44f)
                    ?: Color(0xFFEAF7FF).copy(alpha = if (colors.isDark) 0.16f else 0.36f),
                if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.78f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                accentBorder?.copy(alpha = 0.55f) ?: colors.glassBorderBottom,
                accentBorder?.copy(alpha = 0.35f) ?: colors.glassBorderBottom
            )
        )
    }

    // Multi-stop optical water-glass body: 100% pure deep black in Dark Mode, pure crystal water in Light Mode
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
            // Standard cards, dialogs & dark panels stay 100% pure deep black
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
                Color.White.copy(alpha = (resolvedTint.alpha * 1.06f).coerceIn(0.58f, 0.90f)),
                Color(0xCCF2FAFF).copy(alpha = (resolvedTint.alpha * 0.80f).coerceIn(0.44f, 0.78f)),
                resolvedTint.copy(alpha = (resolvedTint.alpha * 0.68f).coerceIn(0.36f, 0.70f))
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
                // Draw pure liquid water texture BEHIND child content so text & icons stay 100% sharp!
                if (liquidGlass && resolvedTextureIntensity > 0.01f) {
                    drawPureWaterLiquidTexture(
                        isDark = colors.isDark,
                        wavePathPrimary = wavePrimary,
                        wavePathSecondary = waveSecondary,
                        ripplePhase = ripplePhase,
                        intensity = resolvedTextureIntensity,
                        subtleAccent = accentBorder
                    )
                }
                drawContent()
                if (liquidGlass && resolvedTextureIntensity > 0.01f) {
                    drawPureWaterLiquidEdgeRims(
                        isDark = colors.isDark,
                        intensity = resolvedTextureIntensity.coerceAtMost(1.85f)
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
                color = Color.White.copy(alpha = 0.35f),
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
                color = if (colors.isDark) Color.White else colors.accentPrimary,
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
