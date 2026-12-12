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

    val shouldAnimateLiquid = dynamicBlurEnabled && !ecoMode && !isSystemPowerSaver && isResumed && isPlaying
    val infiniteTransition = rememberInfiniteTransition(label = "liquidWaterDrift")
    val phase by if (shouldAnimateLiquid) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "liquidPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.85f) }
    }

    val wavePath = remember { Path() }

    Box(modifier = modifier.fillMaxSize().background(bgBase)) {
        if (dynamicBlurEnabled && !isSystemPowerSaver && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            TrackArtwork(
                artworkUrl = artworkUrl,
                localKey = artworkKey,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(radius = 72.dp)
                    .alpha(if (colors.isDark) 0.34f else 0.08f)
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dx1 = cos(phase) * w * 0.16f
            val dy1 = sin(phase) * h * 0.08f
            val dx2 = sin(phase * 0.85f) * w * 0.18f
            val dy2 = cos(phase * 0.85f) * h * 0.09f

            // 1. Primary liquid caustic pool
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = if (colors.isDark) 0.44f else 0.22f),
                        primaryGlow.copy(alpha = if (colors.isDark) 0.10f else 0.04f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f + dx1, h * 0.15f + dy1),
                    radius = w * 0.90f
                ),
                radius = w * 0.90f,
                center = Offset(w * 0.18f + dx1, h * 0.15f + dy1)
            )

            // 2. Secondary liquid prism bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryGlow.copy(alpha = if (colors.isDark) 0.34f else 0.18f),
                        secondaryGlow.copy(alpha = if (colors.isDark) 0.07f else 0.03f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.85f + dx2, h * 0.48f + dy2),
                    radius = w * 0.82f
                ),
                radius = w * 0.82f,
                center = Offset(w * 0.85f + dx2, h * 0.48f + dy2)
            )

            // 3. Soft translucent water caustic wave band
            if (dynamicBlurEnabled) {
                wavePath.reset()
                val baseY = h * 0.34f + sin(phase) * h * 0.025f
                wavePath.moveTo(0f, baseY)
                wavePath.cubicTo(
                    w * 0.33f, baseY - h * 0.055f * cos(phase),
                    w * 0.66f, baseY + h * 0.055f * sin(phase),
                    w, baseY - h * 0.02f
                )
                wavePath.lineTo(w, h)
                wavePath.lineTo(0f, h)
                wavePath.close()

                drawPath(
                    path = wavePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = if (colors.isDark) 0.09f else 0.08f),
                            tertiaryGlow.copy(alpha = if (colors.isDark) 0.36f else 0.16f),
                            Color.Transparent
                        ),
                        startY = baseY - h * 0.06f,
                        endY = h
                    )
                )
            }

            // 4. Adaptive contrast veil (keeps default Light wallpaper luminous pure white)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = if (colors.isDark) {
                        listOf(
                            bgBase.copy(alpha = 0.22f),
                            bgBase.copy(alpha = 0.54f),
                            bgBase.copy(alpha = 0.88f)
                        )
                    } else {
                        listOf(
                            bgBase.copy(alpha = 0.52f),
                            bgBase.copy(alpha = 0.72f),
                            bgBase.copy(alpha = 0.90f)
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
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = AuraGlassTheme.colors
    val resolvedTint = tintColor ?: colors.glassSubtle
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.975f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquidPressScale"
    )

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accentBorder?.copy(alpha = 0.72f) ?: colors.glassBorderTop,
            colors.glassBorderTop.copy(alpha = 0.45f),
            colors.glassBorderBottom,
            accentBorder?.copy(alpha = 0.28f) ?: colors.glassBorderBottom
        )
    )
    val liquidBodyBrush = Brush.verticalGradient(
        colors = listOf(
            resolvedTint.copy(alpha = (resolvedTint.alpha * 1.18f).coerceAtMost(0.95f)),
            resolvedTint,
            colors.glassBottomDepth
        )
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = colors.accentPrimary.copy(alpha = 0.32f)),
            onClick = onClick
        )
    } else Modifier

    Box(
        modifier = modifier
            .scale(pressScale)
            .clip(shape)
            .background(brush = liquidBodyBrush)
            .drawWithContent {
                drawContent()
                // Liquid meniscus top specular reflection highlight
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            colors.glassMeniscus,
                            colors.glassMeniscus.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = (size.height * 0.34f).coerceAtLeast(12f)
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
