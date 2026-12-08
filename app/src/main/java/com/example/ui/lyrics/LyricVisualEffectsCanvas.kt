package com.example.ui.lyrics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import com.example.model.LyricVisualEffect
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

data class LyricEffectAppearance(
    val textColor: Color,
    val shadowColor: Color,
    val shadowBlur: Float
)

fun resolveLyricEffectAppearance(
    effect: LyricVisualEffect,
    baseTextColor: Color,
    baseShadowColor: Color,
    isAutoColor: Boolean
): LyricEffectAppearance {
    return when (effect) {
        LyricVisualEffect.NONE -> LyricEffectAppearance(
            textColor = baseTextColor,
            shadowColor = baseShadowColor,
            shadowBlur = 14f
        )
        LyricVisualEffect.FIRE -> LyricEffectAppearance(
            textColor = if (isAutoColor) lerp(baseTextColor, Color(0xFFFFE082), 0.45f) else baseTextColor,
            shadowColor = Color(0xFFFF5722).copy(alpha = 0.92f),
            shadowBlur = 20f
        )
        LyricVisualEffect.WATER_DROP -> LyricEffectAppearance(
            textColor = if (isAutoColor) lerp(baseTextColor, Color(0xFFB3E5FC), 0.36f) else baseTextColor,
            shadowColor = Color(0xFF00B0FF).copy(alpha = 0.85f),
            shadowBlur = 18f
        )
        LyricVisualEffect.FROZEN -> LyricEffectAppearance(
            textColor = if (isAutoColor) lerp(baseTextColor, Color(0xFFE0F7FA), 0.52f) else baseTextColor,
            shadowColor = Color(0xFF4DD0E1).copy(alpha = 0.90f),
            shadowBlur = 20f
        )
        LyricVisualEffect.SMOKE -> LyricEffectAppearance(
            textColor = if (isAutoColor) lerp(baseTextColor, Color(0xFFECEFF1), 0.32f) else baseTextColor,
            shadowColor = Color(0xFF37474F).copy(alpha = 0.92f),
            shadowBlur = 22f
        )
        LyricVisualEffect.MIST -> LyricEffectAppearance(
            textColor = if (isAutoColor) lerp(baseTextColor, Color(0xFFF5FAFF), 0.45f) else baseTextColor,
            shadowColor = Color(0xFFB0BEC5).copy(alpha = 0.82f),
            shadowBlur = 22f
        )
    }
}

/**
 * Renders an atmospheric effect tightly localized around the active lyric text box:
 * - Fire burns/scorches briefly right under the letters while thin flames/sparks lick off the text.
 * - Frozen crystallizes/freezes the surface directly beneath the letters for a short burst.
 * - Water Drop sits the text over water, sending elliptical ripples outward beneath the letters.
 * - Smoke & Mist curl closely off the active text AND show the previous lyric's smoke/mist rising upward and fading out.
 */
@Composable
fun LyricTextEffectAura(
    effect: LyricVisualEffect,
    lineKey: String,
    modifier: Modifier = Modifier,
    textBaselineFractionY: Float = 0.62f,
    compact: Boolean = false
) {
    if (effect == LyricVisualEffect.NONE) return

    val infinite = rememberInfiniteTransition(label = "lyricTextAuraLoop")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (compact) 3200 else 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lyricTextAuraPhase"
    )

    val linePulse = remember { Animatable(0f) }
    val prevTrail = remember { Animatable(1f) }
    var lastLineKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lineKey, effect) {
        val changed = lastLineKey != null && lastLineKey != lineKey
        lastLineKey = lineKey

        launch {
            linePulse.snapTo(0f)
            linePulse.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing)
            )
        }

        if (changed) {
            launch {
                prevTrail.snapTo(0f)
                prevTrail.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 2400, easing = LinearOutSlowInEasing)
                )
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val pulse = linePulse.value.coerceIn(0f, 1f)
        val trail = prevTrail.value.coerceIn(0f, 1f)
        when (effect) {
            LyricVisualEffect.NONE -> Unit
            LyricVisualEffect.FIRE -> drawLocalizedFire(phase, pulse, trail, textBaselineFractionY, compact)
            LyricVisualEffect.WATER_DROP -> drawLocalizedWaterRipples(phase, pulse, textBaselineFractionY, compact)
            LyricVisualEffect.FROZEN -> drawLocalizedFrozen(phase, pulse, textBaselineFractionY, compact)
            LyricVisualEffect.SMOKE -> drawLocalizedSmoke(phase, pulse, trail, textBaselineFractionY, compact)
            LyricVisualEffect.MIST -> drawLocalizedMist(phase, pulse, trail, textBaselineFractionY, compact)
        }
    }
}

/**
 * Renders only a rising/fading trail for a departing previous lyric row in the synchronized list.
 */
@Composable
fun LyricDepartingTrailAura(
    effect: LyricVisualEffect,
    triggerKey: String,
    modifier: Modifier = Modifier
) {
    if (effect != LyricVisualEffect.SMOKE && effect != LyricVisualEffect.MIST) return
    val trail = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey, effect) {
        trail.snapTo(0f)
        trail.animateTo(1f, tween(durationMillis = 2200, easing = LinearOutSlowInEasing))
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = trail.value.coerceIn(0f, 1f)
        if (p >= 0.99f) return@Canvas
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@Canvas
        val fade = (1f - p).pow(1.4f).coerceIn(0f, 1f)
        val count = 6
        for (i in 0 until count) {
            val t = (i + 0.5f) / count
            val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)
            val cx = w * (0.20f + t * 0.60f) + sin(p * 4.5 + i * 1.4).toFloat() * (w * 0.03f)
            val cy = h * (0.58f - p * 0.50f)
            val r = (min(w, h) * 0.36f * (0.8f + p * 0.6f)).coerceAtLeast(8f)
            val c = if (effect == LyricVisualEffect.SMOKE) Color(0xFF90A4AE) else Color(0xFFE1F5FE)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.copy(alpha = 0.28f * fade * bell), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r
                ),
                radius = r,
                center = Offset(cx, cy)
            )
        }
    }
}

private fun DrawScope.drawLocalizedFire(
    phase: Float,
    pulse: Float,
    trail: Float,
    baselineFracY: Float,
    compact: Boolean
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return

    val cx = w * 0.5f
    val baseY = h * baselineFracY
    // Intense surface burn right under the text when a line appears, cooling slightly afterward
    val burnEnvelope = (1f - pulse * 0.48f).coerceIn(0.45f, 1f)
    val flickerPulse = 0.90f + 0.10f * sin(phase * 2.0 * PI).toFloat()

    // Tight elliptical scorched/burning bed directly beneath the letters
    val scorchW = (w * 0.72f).coerceAtLeast(24f)
    val scorchH = (h * (if (compact) 0.34f else 0.26f)).coerceAtLeast(10f)
    scale(scaleX = 1f, scaleY = scorchH / scorchW, pivot = Offset(cx, baseY + h * 0.08f)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFD54F).copy(alpha = 0.36f * burnEnvelope * flickerPulse),
                    Color(0xFFFF5722).copy(alpha = 0.42f * burnEnvelope),
                    Color(0xFFBF360C).copy(alpha = 0.22f * burnEnvelope),
                    Color.Transparent
                ),
                center = Offset(cx, baseY + h * 0.08f),
                radius = (scorchW * 0.52f).coerceAtLeast(10f)
            ),
            radius = (scorchW * 0.52f).coerceAtLeast(10f),
            center = Offset(cx, baseY + h * 0.08f)
        )
    }

    // Flame tongues rising straight off the lyric text width, tapering cleanly to zero near edges
    val flames = if (compact) 8 else 11
    for (i in 0 until flames) {
        val t = (i + 0.5f) / flames
        val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)
        val localPhase = (phase * 1.4f + t * 0.85f) % 1f
        val sway = sin(phase * 2.0 * PI + i * 1.9).toFloat() * (w * 0.015f)
        val fx = w * (0.16f + t * 0.68f) + sway
        val fy = baseY - h * (0.04f + localPhase * (if (compact) 0.30f else 0.36f))
        val radius = (min(w, h) * (if (compact) 0.14f else 0.11f) * (0.6f + 0.4f * bell) * (1f - localPhase * 0.55f))
            .coerceAtLeast(4f)
        val alpha = (1f - localPhase).pow(1.25f) * 0.48f * bell * burnEnvelope

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFECB3).copy(alpha = alpha),
                    Color(0xFFFF6D00).copy(alpha = alpha * 0.65f),
                    Color.Transparent
                ),
                center = Offset(fx, fy),
                radius = radius
            ),
            radius = radius,
            center = Offset(fx, fy)
        )
    }

    // Tiny sparks lifting briefly off the letters (and previous line dying sparks if transitioning)
    val sparks = if (compact) 9 else 14
    for (i in 0 until sparks) {
        val seed = (i * 0.618034f) % 1f
        val bell = sin((0.12f + seed * 0.76f) * PI).toFloat().coerceIn(0f, 1f)
        val rise = (phase * 1.3f + seed) % 1f
        val sx = w * (0.18f + seed * 0.64f) + sin(rise * 5.2 + i).toFloat() * (w * 0.018f)
        val sy = baseY - h * (0.02f + rise * (if (compact) 0.40f else 0.46f))
        val a = (1f - rise).pow(1.5f) * 0.85f * bell
        val r = (if (compact) 2.2f else 3.2f) * (1f - rise * 0.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE082).copy(alpha = a), Color(0xFFFF3D00).copy(alpha = a * 0.35f), Color.Transparent),
                center = Offset(sx, sy),
                radius = (r * 2.2f).coerceAtLeast(2.5f)
            ),
            radius = (r * 2.2f).coerceAtLeast(2.5f),
            center = Offset(sx, sy)
        )
    }

    if (trail < 0.96f) {
        val trailFade = (1f - trail).pow(1.6f) * 0.45f
        for (i in 0 until 5) {
            val t = (i + 0.5f) / 5f
            val ex = w * (0.28f + t * 0.44f) + sin(trail * 4.0 + i).toFloat() * (w * 0.02f)
            val ey = baseY - h * (0.24f + trail * 0.28f)
            drawCircle(
                color = Color(0xFFFF8A65).copy(alpha = trailFade),
                radius = if (compact) 1.6f else 2.2f,
                center = Offset(ex, ey)
            )
        }
    }
}

private fun DrawScope.drawLocalizedFrozen(
    phase: Float,
    pulse: Float,
    baselineFracY: Float,
    compact: Boolean
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return

    val cx = w * 0.5f
    val iceY = h * (baselineFracY + 0.08f).coerceAtMost(0.86f)
    // Strongest freeze right as text lands, then partially thaws toward steady frost
    val freezeStrength = (1f - ((pulse - 0.35f).coerceAtLeast(0f) * 0.7f)).coerceIn(0.48f, 1f)
    val iceSpread = (0.45f + (pulse * 2.4f).coerceAtMost(0.55f))

    // Localized frozen ice crust directly under the letters
    val frostW = (w * 0.70f * iceSpread).coerceAtLeast(24f)
    val frostH = (h * (if (compact) 0.30f else 0.24f)).coerceAtLeast(10f)
    scale(scaleX = 1f, scaleY = frostH / frostW, pivot = Offset(cx, iceY)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE0F7FA).copy(alpha = 0.38f * freezeStrength),
                    Color(0xFF4DD0E1).copy(alpha = 0.26f * freezeStrength),
                    Color(0xFF00ACC1).copy(alpha = 0.12f * freezeStrength),
                    Color.Transparent
                ),
                center = Offset(cx, iceY),
                radius = (frostW * 0.52f).coerceAtLeast(10f)
            ),
            radius = (frostW * 0.52f).coerceAtLeast(10f),
            center = Offset(cx, iceY)
        )
    }

    // Branching frost fracture lines directly beneath the font
    val veins = if (compact) 8 else 12
    for (i in 0 until veins) {
        val t = (i + 0.5f) / veins
        val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)
        val vx = w * (0.18f + t * 0.64f)
        val angle = (if (i % 2 == 0) 0.35f else -0.35f) + (t - 0.5f) * 0.9f
        val len = (w * 0.065f * bell * iceSpread).coerceAtLeast(4f)
        val dx = cos(angle) * len
        val dy = sin(angle) * len * 0.45f
        val alpha = 0.55f * bell * freezeStrength
        drawLine(
            color = Color(0xFFE0F7FA).copy(alpha = alpha),
            start = Offset(vx, iceY),
            end = Offset(vx + dx, iceY + dy),
            strokeWidth = if (compact) 1.1f else 1.5f,
            cap = StrokeCap.Round
        )
    }

    // Crisp micro ice crystals clinging tightly around the active letters
    val crystals = if (compact) 6 else 9
    for (i in 0 until crystals) {
        val t = (i + 0.5f) / crystals
        val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)
        val shimmer = 0.55f + 0.45f * sin(phase * 2.0 * PI + i * 1.3).toFloat()
        val kx = w * (0.18f + t * 0.64f)
        val ky = h * (baselineFracY - 0.10f + (if (i % 2 == 0) -0.09f else 0.11f))
        val cr = (if (compact) 3.6f else 5.2f) * bell.coerceAtLeast(0.45f)
        val rot = phase * 0.8f * PI.toFloat() + i * 0.6f
        val ca = 0.72f * shimmer * freezeStrength * bell
        for (arm in 0 until 3) {
            val a = rot + arm * (PI.toFloat() / 3f)
            val dx = cos(a) * cr
            val dy = sin(a) * cr
            drawLine(
                color = Color(0xFFE0F7FA).copy(alpha = ca),
                start = Offset(kx - dx, ky - dy),
                end = Offset(kx + dx, ky + dy),
                strokeWidth = if (compact) 1.0f else 1.35f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawLocalizedWaterRipples(
    phase: Float,
    pulse: Float,
    baselineFracY: Float,
    compact: Boolean
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return

    val cx = w * 0.5f
    val waterY = h * (baselineFracY + 0.11f).coerceAtMost(0.88f)
    val poolW = (w * 0.76f).coerceAtLeast(24f)
    val poolH = (h * (if (compact) 0.28f else 0.22f)).coerceAtLeast(10f)

    // Subtle reflective water surface shimmer directly beneath the lyric text
    scale(scaleX = 1f, scaleY = poolH / poolW, pivot = Offset(cx, waterY)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF40C4FF).copy(alpha = 0.24f),
                    Color(0xFF0091EA).copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = Offset(cx, waterY),
                radius = (poolW * 0.50f).coerceAtLeast(10f)
            ),
            radius = (poolW * 0.50f).coerceAtLeast(10f),
            center = Offset(cx, waterY)
        )
    }

    // Concentric foreshortened elliptical ripples radiating beneath the letters
    val rippleOrigins = if (compact) listOf(0.50f, 0.34f, 0.66f) else listOf(0.50f, 0.30f, 0.70f, 0.42f)
    rippleOrigins.forEachIndexed { idx, xFrac ->
        val waveProgress = if (idx == 0) {
            (pulse * 1.35f) % 1f
        } else {
            (phase + idx * 0.27f) % 1f
        }
        val rx = (w * (0.04f + waveProgress * (if (idx == 0) 0.34f else 0.22f))).coerceAtLeast(6f)
        val ry = (rx * (if (compact) 0.22f else 0.18f)).coerceAtLeast(2.5f)
        val rxFade = (1f - waveProgress).pow(1.25f).coerceIn(0f, 1f)
        val ox = w * xFrac
        drawOval(
            color = Color(0xFF80D8FF).copy(alpha = 0.65f * rxFade),
            topLeft = Offset(ox - rx, waterY - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = ((if (compact) 1.6f else 2.2f) * (1f - waveProgress * 0.55f)).coerceAtLeast(0.7f))
        )
    }

    // Tiny micro-droplets splashing lightly right around the text waterline
    val drops = if (compact) 5 else 8
    for (i in 0 until drops) {
        val t = (i + 0.5f) / drops
        val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)
        val hop = (phase * 1.4f + t * 0.9f) % 1f
        val arcY = sin(hop * PI).toFloat() * (h * (if (compact) 0.14f else 0.16f))
        val dx = w * (0.20f + t * 0.60f)
        val dy = waterY - arcY - h * 0.04f
        val alpha = sin(hop * PI).toFloat() * 0.78f * bell
        drawCircle(
            color = Color(0xFFB3E5FC).copy(alpha = alpha),
            radius = (if (compact) 1.8f else 2.6f) * bell.coerceAtLeast(0.5f),
            center = Offset(dx, dy)
        )
    }
}

private fun DrawScope.drawLocalizedSmoke(
    phase: Float,
    pulse: Float,
    trail: Float,
    baselineFracY: Float,
    compact: Boolean
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return

    val baseY = h * baselineFracY

    // Active smoke wisps curling closely off the tops of the letters
    val activeWisps = if (compact) 7 else 10
    for (i in 0 until activeWisps) {
        val t = (i + 0.5f) / activeWisps
        val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)
        val rise = (phase * 0.95f + t * 0.77f) % 1f
        val sway = sin(rise * 4.5 + i * 1.3).toFloat() * (w * 0.025f)
        val sx = w * (0.18f + t * 0.64f) + sway
        val sy = baseY - h * (0.04f + rise * (if (compact) 0.34f else 0.38f))
        val r = (min(w, h) * (if (compact) 0.22f else 0.17f) * (0.6f + rise * 0.55f)).coerceAtLeast(6f)
        val envelope = sin(rise * PI).toFloat().coerceIn(0f, 1f) * bell
        val puffColor = if (i % 2 == 0) Color(0xFFB0BEC5) else Color(0xFF78909C)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    puffColor.copy(alpha = 0.30f * envelope),
                    Color(0xFFCFD8DC).copy(alpha = 0.12f * envelope),
                    Color.Transparent
                ),
                center = Offset(sx, sy),
                radius = r
            ),
            radius = r,
            center = Offset(sx, sy)
        )
    }

    // Previous lyric smoke rising steadily above the current line and fading away
    val departingProgress = if (trail < 0.99f) trail else (pulse * 0.9f).coerceAtMost(0.95f)
    if (departingProgress < 0.98f) {
        val fade = (1f - departingProgress).pow(1.3f).coerceIn(0f, 1f)
        val prevPuffs = if (compact) 5 else 8
        for (i in 0 until prevPuffs) {
            val t = (i + 0.5f) / prevPuffs
            val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)
            val px = w * (0.22f + t * 0.56f) + sin(departingProgress * 3.8 + i).toFloat() * (w * 0.03f)
            val py = baseY - h * (0.18f + departingProgress * (if (compact) 0.42f else 0.46f))
            val r = (min(w, h) * (if (compact) 0.26f else 0.21f) * (0.85f + departingProgress * 0.55f))
                .coerceAtLeast(8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFCFD8DC).copy(alpha = 0.34f * fade * bell),
                        Color(0xFF90A4AE).copy(alpha = 0.14f * fade * bell),
                        Color.Transparent
                    ),
                    center = Offset(px, py),
                    radius = r
                ),
                radius = r,
                center = Offset(px, py)
            )
        }
    }
}

private fun DrawScope.drawLocalizedMist(
    phase: Float,
    pulse: Float,
    trail: Float,
    baselineFracY: Float,
    compact: Boolean
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return

    val baseY = h * baselineFracY

    // Cool mist curling horizontally around the active text baseline
    val ribbons = if (compact) 6 else 9
    for (i in 0 until ribbons) {
        val t = (i + 0.5f) / ribbons
        val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)
        val drift = sin(phase * 2.0 * PI + i * 1.1).toFloat() * (w * 0.035f)
        val mx = w * (0.16f + t * 0.68f) + drift
        val my = baseY + (if (i % 2 == 0) -1f else 1f) * h * 0.06f
        val r = (min(w, h) * (if (compact) 0.26f else 0.20f) * bell.coerceAtLeast(0.5f)).coerceAtLeast(8f)
        val alpha = 0.26f * bell

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFF5FAFF).copy(alpha = alpha),
                    Color(0xFFB0BEC5).copy(alpha = alpha * 0.45f),
                    Color.Transparent
                ),
                center = Offset(mx, my),
                radius = r
            ),
            radius = r,
            center = Offset(mx, my)
        )
    }

    // Previous lyric mist rising upward off the fonts and evaporating smoothly
    val departingProgress = if (trail < 0.99f) trail else (pulse * 0.85f).coerceAtMost(0.95f)
    if (departingProgress < 0.98f) {
        val fade = (1f - departingProgress).pow(1.35f).coerceIn(0f, 1f)
        val mistClouds = if (compact) 5 else 7
        for (i in 0 until mistClouds) {
            val t = (i + 0.5f) / mistClouds
            val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)
            val cx = w * (0.20f + t * 0.60f) + cos(departingProgress * 3.0 + i).toFloat() * (w * 0.03f)
            val cy = baseY - h * (0.14f + departingProgress * (if (compact) 0.44f else 0.48f))
            val r = (min(w, h) * (if (compact) 0.30f else 0.23f) * (0.85f + departingProgress * 0.5f))
                .coerceAtLeast(8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE1F5FE).copy(alpha = 0.30f * fade * bell),
                        Color(0xFFCFD8DC).copy(alpha = 0.14f * fade * bell),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = r
                ),
                radius = r,
                center = Offset(cx, cy)
            )
        }
    }
}
