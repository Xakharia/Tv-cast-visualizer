package com.example.ui.lyrics

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BigLyricAnimation
import com.example.model.BigLyricColorOption
import com.example.model.LyricFontFamily
import com.example.model.LyricFontSize
import com.example.model.LyricVisualEffect
import com.example.model.VisualizerConfig
import com.example.model.VisualizerStyle
import com.example.ui.theme.toComposeFontFamily
import com.example.ui.visualizer.resolveVisualizerPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

@Immutable
data class BigLyricResolvedColors(
    val textColor: Color,
    val shadowColor: Color,
    val accentBurstColor: Color
)

private fun sampleCenterBitmapColor(bmp: Bitmap?): Color? {
    if (bmp == null || bmp.width <= 0 || bmp.height <= 0) return null
    val startX = (bmp.width * 0.25f).toInt().coerceIn(0, bmp.width - 1)
    val endX = (bmp.width * 0.75f).toInt().coerceIn(startX + 1, bmp.width)
    val startY = (bmp.height * 0.25f).toInt().coerceIn(0, bmp.height - 1)
    val endY = (bmp.height * 0.75f).toInt().coerceIn(startY + 1, bmp.height)
    val stepX = ((endX - startX) / 5).coerceAtLeast(1)
    val stepY = ((endY - startY) / 5).coerceAtLeast(1)

    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0
    var y = startY
    while (y < endY) {
        var x = startX
        while (x < endX) {
            val px = bmp.getPixel(x, y)
            rSum += android.graphics.Color.red(px)
            gSum += android.graphics.Color.green(px)
            bSum += android.graphics.Color.blue(px)
            count++
            x += stepX
        }
        y += stepY
    }
    if (count == 0) return null
    return Color(
        red = (rSum / count).toInt().coerceIn(0, 255),
        green = (gSum / count).toInt().coerceIn(0, 255),
        blue = (bSum / count).toInt().coerceIn(0, 255)
    )
}

private fun contrastRatio(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun colorDistance(a: Color, b: Color): Float {
    val dr = a.red - b.red
    val dg = a.green - b.green
    val db = a.blue - b.blue
    return kotlin.math.sqrt(dr * dr + dg * dg + db * db)
}

/**
 * Automatically selects a high-contrast, highly legible lyric color against both
 * the album artwork backdrop and the active visualizer foreground/style.
 */
fun resolveBigLyricColors(
    config: VisualizerConfig,
    albumBitmap: Bitmap?,
    albumPrimary: Color?,
    albumSecondary: Color?
): BigLyricResolvedColors {
    val palette = resolveVisualizerPalette(config, albumPrimary, albumSecondary)
    val baseBg = if (config.useOledBlackBg) Color.Black else Color(config.backgroundHex)

    val styleSurfaceColor = when (config.activeStyle) {
        VisualizerStyle.GOLD_WATTS_VU -> Color(0xFFE0B437)
        VisualizerStyle.VFD_STEREO_VU -> Color(0xFF0A1014)
        else -> baseBg
    }

    val sampledAlbumCenter = if (config.showAlbumArtBg && albumBitmap != null && !config.useOledBlackBg) {
        sampleCenterBitmapColor(albumBitmap)
    } else {
        null
    }

    val effectiveBackdrop = when {
        config.activeStyle == VisualizerStyle.GOLD_WATTS_VU -> styleSurfaceColor
        sampledAlbumCenter != null && config.activeStyle == VisualizerStyle.ANALOG_STEREO_VU ->
            lerp(baseBg, sampledAlbumCenter, 0.55f)
        sampledAlbumCenter != null -> lerp(baseBg, sampledAlbumCenter, 0.35f)
        else -> styleSurfaceColor
    }

    if (config.bigLyricColor != BigLyricColorOption.AUTO) {
        val chosen = Color(config.bigLyricColor.argbHex ?: 0xFFFFFFFF)
        val shadow = if (chosen.luminance() > 0.38f) {
            Color.Black.copy(alpha = 0.78f)
        } else {
            Color.White.copy(alpha = 0.72f)
        }
        return BigLyricResolvedColors(
            textColor = chosen,
            shadowColor = shadow,
            accentBurstColor = chosen
        )
    }

    val candidates = listOf(
        Color(0xFFF8FAFF),
        Color(0xFF0B0E16),
        Color(0xFFFFF3B0),
        Color(0xFF80F5FF),
        Color(0xFFFF9EC4)
    )

    val best = candidates.maxByOrNull { candidate ->
        val bgContrast = contrastRatio(candidate, effectiveBackdrop)
        val artContrast = sampledAlbumCenter?.let { contrastRatio(candidate, it) } ?: bgContrast
        val minBackdropContrast = min(bgContrast, artContrast * 0.92f)
        val visSeparation = colorDistance(candidate, palette.primary.copy(alpha = 1f))
        val visContrast = contrastRatio(candidate, palette.primary.copy(alpha = 1f))
        minBackdropContrast * 1.4f + visSeparation * 2.2f + visContrast * 0.35f
    } ?: Color.White

    val shadow = if (best.luminance() > 0.42f) {
        Color.Black.copy(alpha = 0.82f)
    } else {
        Color(0xFFFFF7D6).copy(alpha = 0.72f)
    }

    return BigLyricResolvedColors(
        textColor = best,
        shadowColor = shadow,
        accentBurstColor = palette.highlight.copy(alpha = 1f)
    )
}

@Composable
fun BigVisualizerLyricsOverlay(
    lyricText: String,
    config: VisualizerConfig,
    albumBitmap: Bitmap?,
    albumPrimary: Color?,
    albumSecondary: Color?,
    modifier: Modifier = Modifier,
    previousLyric: String? = null,
    nextLyric: String? = null,
    onUpdatePosition: ((Float, Float) -> Unit)? = null
) {
    val resolvedColors = remember(
        config.bigLyricColor,
        config.colorScheme,
        config.backgroundHex,
        config.useOledBlackBg,
        config.showAlbumArtBg,
        config.styleIndex,
        albumBitmap,
        albumPrimary,
        albumSecondary
    ) {
        resolveBigLyricColors(config, albumBitmap, albumPrimary, albumSecondary)
    }

    val appearance = remember(
        config.lyricVisualEffect,
        resolvedColors.textColor,
        resolvedColors.shadowColor,
        config.bigLyricColor
    ) {
        resolveLyricEffectAppearance(
            effect = config.lyricVisualEffect,
            baseTextColor = resolvedColors.textColor,
            baseShadowColor = resolvedColors.shadowColor,
            isAutoColor = config.bigLyricColor == BigLyricColorOption.AUTO
        )
    }

    val opacity = ((100 - config.bigLyricTransparencyPercent.coerceIn(0, 85)) / 100f)
        .coerceIn(0.15f, 1.0f)

    var currentLine by remember { mutableStateOf(lyricText) }
    var previousAnimLine by remember { mutableStateOf<String?>(null) }
    val progress = remember { Animatable(1f) }

    var dragFracX by remember { mutableFloatStateOf(config.bigLyricOffsetX.coerceIn(-0.42f, 0.42f)) }
    var dragFracY by remember { mutableFloatStateOf(config.bigLyricOffsetY.coerceIn(-0.42f, 0.42f)) }
    LaunchedEffect(config.bigLyricOffsetX, config.bigLyricOffsetY) {
        dragFracX = config.bigLyricOffsetX.coerceIn(-0.42f, 0.42f)
        dragFracY = config.bigLyricOffsetY.coerceIn(-0.42f, 0.42f)
    }

    LaunchedEffect(lyricText, config.bigLyricAnimation) {
        if (lyricText != currentLine) {
            previousAnimLine = currentLine
            currentLine = lyricText
        }
        val durationMs = when (config.bigLyricAnimation) {
            BigLyricAnimation.SCROLL_UP -> 440
            BigLyricAnimation.TOP_ZOOM_SCROLL -> 520
            BigLyricAnimation.FLY_IN_OUT -> 480
            BigLyricAnimation.ROTATE -> 520
            BigLyricAnimation.DISTORTION -> 540
            BigLyricAnimation.BOUNCE -> 620
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
        previousAnimLine = null
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .alpha(opacity)
            .testTag("big_visualizer_lyrics_overlay"),
        contentAlignment = Alignment.Center
    ) {
        val p = progress.value.coerceIn(0f, 1f)
        val stageMin = min(maxWidth.value, maxHeight.value)
        val sizeMult = when (config.lyricFontSize) {
            LyricFontSize.NORMAL -> 1.0f
            LyricFontSize.BIG -> 1.18f
            LyricFontSize.VERY_BIG -> 1.36f
        }
        val baseSp = (stageMin * 0.088f).coerceIn(18f, 34f)
        val fontSp = (baseSp * sizeMult).coerceIn(18f, 48f)

        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = dragFracX * widthPx
                    translationY = dragFracY * heightPx
                }
                .pointerInput(widthPx, heightPx, onUpdatePosition) {
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragFracX = (dragFracX + dragAmount.x / widthPx).coerceIn(-0.42f, 0.42f)
                            dragFracY = (dragFracY + dragAmount.y / heightPx).coerceIn(-0.42f, 0.42f)
                        },
                        onDragEnd = {
                            onUpdatePosition?.invoke(dragFracX, dragFracY)
                        },
                        onDragCancel = {
                            onUpdatePosition?.invoke(dragFracX, dragFracY)
                        }
                    )
                }
                .testTag("big_lyric_draggable_container"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (config.bigLyricAnimation == BigLyricAnimation.SCROLL_UP && !previousLyric.isNullOrBlank()) {
                AnimatedContent(
                    targetState = previousLyric,
                    transitionSpec = { fadeIn(tween(340)) togetherWith fadeOut(tween(240)) },
                    label = "bigPrevScrollUp"
                ) { prevText ->
                    FadedContextBigLyricLine(
                        text = prevText,
                        fontFamily = config.lyricFontFamily,
                        fontSp = (fontSp * 0.62f).coerceAtLeast(14f),
                        textColor = appearance.textColor.copy(alpha = 0.42f),
                        shadowColor = appearance.shadowColor.copy(alpha = 0.55f),
                        modifier = Modifier.testTag("big_lyric_previous_text")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .wrapContentWidth()
                    .widthIn(min = 120.dp, max = (this@BoxWithConstraints.maxWidth * 0.94f).coerceAtLeast(180.dp))
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                if (config.lyricVisualEffect != LyricVisualEffect.NONE) {
                    LyricTextEffectAura(
                        effect = config.lyricVisualEffect,
                        lineKey = currentLine,
                        textBaselineFractionY = 0.62f,
                        compact = false,
                        modifier = Modifier.matchParentSize()
                    )
                }
                val outgoing = previousAnimLine
                if (!outgoing.isNullOrBlank() && p < 0.98f) {
                    AnimatedBigLyricTextInstance(
                        text = outgoing,
                        isIncoming = false,
                        progress = p,
                        animation = config.bigLyricAnimation,
                        fontFamily = config.lyricFontFamily,
                        fontSp = fontSp,
                        appearance = appearance,
                        visualEffect = config.lyricVisualEffect,
                        widthPx = widthPx,
                        heightPx = heightPx,
                        isPrimaryTag = false
                    )
                }

                AnimatedBigLyricTextInstance(
                    text = currentLine,
                    isIncoming = true,
                    progress = p,
                    animation = config.bigLyricAnimation,
                    fontFamily = config.lyricFontFamily,
                    fontSp = fontSp,
                    appearance = appearance,
                    visualEffect = config.lyricVisualEffect,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    isPrimaryTag = true
                )
            }

            if (config.bigLyricAnimation == BigLyricAnimation.SCROLL_UP && !nextLyric.isNullOrBlank()) {
                AnimatedContent(
                    targetState = nextLyric,
                    transitionSpec = { fadeIn(tween(340)) togetherWith fadeOut(tween(240)) },
                    label = "bigNextScrollUp"
                ) { nextText ->
                    FadedContextBigLyricLine(
                        text = nextText,
                        fontFamily = config.lyricFontFamily,
                        fontSp = (fontSp * 0.62f).coerceAtLeast(14f),
                        textColor = appearance.textColor.copy(alpha = 0.42f),
                        shadowColor = appearance.shadowColor.copy(alpha = 0.55f),
                        modifier = Modifier.testTag("big_lyric_next_text")
                    )
                }
            }

            if (config.bigLyricAnimation == BigLyricAnimation.TOP_ZOOM_SCROLL && !previousLyric.isNullOrBlank() && p >= 0.92f) {
                FadedContextBigLyricLine(
                    text = previousLyric,
                    fontFamily = config.lyricFontFamily,
                    fontSp = (fontSp * 0.54f).coerceAtLeast(13f),
                    textColor = appearance.textColor.copy(alpha = 0.36f),
                    shadowColor = appearance.shadowColor.copy(alpha = 0.45f),
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = 0.86f
                            scaleY = 0.86f
                        }
                        .testTag("big_lyric_zoomed_out_previous")
                )
            }
        }
    }
}

@Composable
private fun FadedContextBigLyricLine(
    text: String,
    fontFamily: LyricFontFamily,
    fontSp: Float,
    textColor: Color,
    shadowColor: Color,
    modifier: Modifier = Modifier
) {
    val isRtl = remember(text) { containsRtlScript(text) }
    CompositionLocalProvider(
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = fontFamily.toComposeFontFamily(),
                fontSize = fontSp.sp,
                lineHeight = (fontSp * 1.24f).sp,
                fontWeight = FontWeight.Bold,
                textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Content,
                shadow = Shadow(
                    color = shadowColor,
                    offset = Offset(0f, 2f),
                    blurRadius = 10f
                )
            ),
            textAlign = TextAlign.Center,
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        )
    }
}

@Composable
private fun AnimatedBigLyricTextInstance(
    text: String,
    isIncoming: Boolean,
    progress: Float,
    animation: BigLyricAnimation,
    fontFamily: LyricFontFamily,
    fontSp: Float,
    appearance: LyricEffectAppearance,
    visualEffect: LyricVisualEffect,
    widthPx: Float,
    heightPx: Float,
    isPrimaryTag: Boolean
) {
    val isRtl = remember(text) { containsRtlScript(text) }
    val easeOut = 1f - (1f - progress).pow(3)

    var alphaVal = 1f
    var scaleXVal = 1f
    var scaleYVal = 1f
    var transX = 0f
    var transY = 0f
    var rotZ = 0f
    var rotX = 0f

    when (animation) {
        BigLyricAnimation.SCROLL_UP -> {
            if (isIncoming) {
                val inv = 1f - easeOut
                transY = heightPx * 0.24f * inv
                alphaVal = (progress * 1.65f).coerceIn(0f, 1f)
                val s = 0.92f + 0.08f * easeOut
                scaleXVal = s
                scaleYVal = s
            } else {
                transY = -heightPx * 0.24f * easeOut
                alphaVal = (1f - progress * 1.35f).coerceIn(0f, 1f)
                val s = 1f - 0.12f * easeOut
                scaleXVal = s
                scaleYVal = s
            }
        }
        BigLyricAnimation.TOP_ZOOM_SCROLL -> {
            if (isIncoming) {
                val inv = 1f - easeOut
                // New lyric arrives prominently at the top
                transY = -heightPx * 0.14f * inv
                val s = 0.90f + 0.10f * easeOut
                scaleXVal = s
                scaleYVal = s
                alphaVal = (progress * 1.9f).coerceIn(0f, 1f)
            } else {
                // Old lyric drops below and zooms out cleanly
                val zoomOut = (1f - 0.54f * easeOut).coerceAtLeast(0.42f)
                transY = heightPx * 0.22f * easeOut
                scaleXVal = zoomOut
                scaleYVal = zoomOut
                alphaVal = (1f - progress * 1.25f).coerceIn(0f, 1f)
            }
        }
        BigLyricAnimation.FLY_IN_OUT -> {
            val dir = if (isRtl) -1f else 1f
            if (isIncoming) {
                val inv = 1f - easeOut
                transX = dir * widthPx * 0.52f * inv
                transY = heightPx * 0.14f * inv
                rotZ = dir * 7f * inv
                alphaVal = (progress * 1.8f).coerceIn(0f, 1f)
            } else {
                val eIn = progress.pow(2)
                transX = -dir * widthPx * 0.52f * eIn
                transY = -heightPx * 0.14f * eIn
                rotZ = -dir * 7f * eIn
                alphaVal = (1f - progress * 1.4f).coerceIn(0f, 1f)
            }
        }
        BigLyricAnimation.ROTATE -> {
            if (isIncoming) {
                val inv = 1f - easeOut
                rotZ = -26f * inv
                rotX = -38f * inv
                val s = 0.72f + 0.28f * easeOut
                scaleXVal = s
                scaleYVal = s
                alphaVal = (progress * 1.7f).coerceIn(0f, 1f)
            } else {
                rotZ = 24f * progress
                rotX = 38f * progress
                val s = 1f - 0.28f * progress
                scaleXVal = s
                scaleYVal = s
                alphaVal = (1f - progress * 1.5f).coerceIn(0f, 1f)
            }
        }
        BigLyricAnimation.DISTORTION -> {
            val decay = (1f - progress).coerceIn(0f, 1f)
            val wave = sin(progress * 5f * PI.toFloat()) * decay
            if (isIncoming) {
                scaleXVal = 1f + 0.22f * wave
                scaleYVal = 1f - 0.12f * wave
                transX = 18f * sin(progress * 16f) * decay
                rotZ = 4.5f * sin(progress * 12f) * decay
                alphaVal = (progress * 1.6f).coerceIn(0f, 1f)
            } else {
                scaleXVal = 1f + 0.28f * progress
                scaleYVal = (1f - 0.35f * progress).coerceAtLeast(0.4f)
                transX = -22f * sin(progress * 16f) * decay
                alphaVal = (1f - progress * 1.7f).coerceIn(0f, 1f)
            }
        }
        BigLyricAnimation.BOUNCE -> {
            if (isIncoming) {
                val damp = exp(-progress * 4.2f)
                val bounceOsc = abs(cos(progress * 2.5f * PI.toFloat())) * damp
                transY = -heightPx * 0.20f * bounceOsc
                val squash = sin(progress * 3.0f * PI.toFloat()) * 0.14f * damp
                scaleXVal = 1f + squash
                scaleYVal = 1f - squash
                alphaVal = (progress * 2.5f).coerceIn(0f, 1f)
            } else {
                transY = heightPx * 0.18f * progress
                val s = (1f - 0.25f * progress).coerceAtLeast(0.6f)
                scaleXVal = s
                scaleYVal = s
                alphaVal = (1f - progress * 1.8f).coerceIn(0f, 1f)
            }
        }
    }

    val textStyle = MaterialTheme.typography.headlineMedium.copy(
        fontFamily = fontFamily.toComposeFontFamily(),
        fontSize = fontSp.sp,
        lineHeight = (fontSp * 1.24f).sp,
        fontWeight = FontWeight.ExtraBold,
        textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Content,
        shadow = Shadow(
            color = appearance.shadowColor,
            offset = Offset(0f, 3f),
            blurRadius = appearance.shadowBlur
        )
    )

    CompositionLocalProvider(
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (animation == BigLyricAnimation.DISTORTION && isIncoming && progress < 0.94f) {
                val split = (1f - progress) * 14f
                Text(
                    text = text,
                    style = textStyle,
                    textAlign = TextAlign.Center,
                    color = Color(0xFF00E5FF).copy(alpha = 0.55f * (1f - progress)),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationX = transX + split
                            translationY = transY - split * 0.35f
                            scaleX = scaleXVal
                            scaleY = scaleYVal
                            rotationZ = rotZ
                        }
                )
                Text(
                    text = text,
                    style = textStyle,
                    textAlign = TextAlign.Center,
                    color = Color(0xFFFF2A85).copy(alpha = 0.55f * (1f - progress)),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationX = transX - split
                            translationY = transY + split * 0.35f
                            scaleX = scaleXVal
                            scaleY = scaleYVal
                            rotationZ = rotZ
                        }
                )
            }

            if (visualEffect != LyricVisualEffect.NONE && isIncoming) {
                LyricCastShadowText(
                    text = text,
                    style = textStyle,
                    effect = visualEffect,
                    appearance = appearance,
                    maxLines = 4,
                    alphaMultiplier = alphaVal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scaleXVal
                            scaleY = scaleYVal
                            translationX = transX
                            translationY = transY
                            rotationZ = rotZ
                            rotationX = rotX
                            cameraDistance = 12f * density
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }
                )
            }

            Text(
                text = text,
                style = textStyle,
                textAlign = TextAlign.Center,
                color = appearance.textColor,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = alphaVal
                        scaleX = scaleXVal
                        scaleY = scaleYVal
                        translationX = transX
                        translationY = transY
                        rotationZ = rotZ
                        rotationX = rotX
                        cameraDistance = 12f * density
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                    .then(if (isPrimaryTag) Modifier.testTag("big_visualizer_lyric_text") else Modifier)
            )
        }
    }
}
