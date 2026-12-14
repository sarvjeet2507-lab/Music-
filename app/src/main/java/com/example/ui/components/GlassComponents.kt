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
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val isSystemPowerSaver = remember(lifecycleState) {
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
    }

    val palette = auraPaletteForKey(artworkKey, isDark = colors.isDark)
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

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color? = null,
    borderWidth: Dp = 1.dp,
    accentBorder: Color? = null,
    elevationShadow: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = AuraGlassTheme.colors
    val resolvedTint = tintColor ?: colors.glassSubtle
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

    // Dual-axis Fresnel refraction border: razor-crisp white specular top-left fading into chromatic aqua bottom-right
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (colors.isDark) Color.White.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.96f),
            accentBorder?.copy(alpha = 0.78f) ?: colors.glassBorderTop.copy(alpha = 0.65f),
            colors.glassBorderBottom,
            accentBorder?.copy(alpha = 0.36f) ?: colors.accentPrimary.copy(alpha = if (colors.isDark) 0.16f else 0.14f)
        )
    )
    // Multi-stop hydro-glass body gradient simulating light passing through curved water
    val liquidBodyBrush = Brush.verticalGradient(
        colors = listOf(
            resolvedTint.copy(alpha = (resolvedTint.alpha * 1.16f).coerceAtMost(0.95f)),
            resolvedTint.copy(alpha = (resolvedTint.alpha * 0.94f).coerceAtLeast(0.06f)),
            if (colors.isDark) colors.glassBottomDepth else resolvedTint.copy(alpha = (resolvedTint.alpha * 0.86f).coerceAtLeast(0.55f))
        )
    )

    val shadowMod = if (elevationShadow > 0.dp) {
        Modifier.shadow(
            elevation = elevationShadow,
            shape = shape,
            ambientColor = (accentBorder ?: colors.accentPrimary).copy(alpha = if (colors.isDark) 0.28f else 0.16f),
            spotColor = (accentBorder ?: colors.accentPrimary).copy(alpha = if (colors.isDark) 0.24f else 0.14f)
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
                drawContent()
                // 1. Curved liquid meniscus dome reflection along top surface
                val topSheenHeight = (size.height * 0.38f).coerceIn(10f, 72f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            colors.glassMeniscus,
                            colors.glassMeniscus.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = topSheenHeight
                    ),
                    topLeft = Offset(size.width * 0.03f, 1.2f),
                    size = Size(size.width * 0.94f, topSheenHeight),
                    cornerRadius = CornerRadius(topSheenHeight * 0.7f, topSheenHeight * 0.7f)
                )
                // 2. Crisp specular top rim light hairline (liquid glass refraction edge)
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (colors.isDark) 0.42f else 0.92f),
                            Color.White.copy(alpha = if (colors.isDark) 0.26f else 0.70f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.10f, 1.5f),
                    end = Offset(size.width * 0.90f, 1.5f),
                    strokeWidth = 1.6f
                )
                // 3. Subtle bottom internal caustic bounce
                val causticColor = accentBorder ?: colors.accentPrimary
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            causticColor.copy(alpha = if (colors.isDark) 0.08f else 0.055f)
                        ),
                        startY = size.height * 0.72f,
                        endY = size.height
                    )
                )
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
