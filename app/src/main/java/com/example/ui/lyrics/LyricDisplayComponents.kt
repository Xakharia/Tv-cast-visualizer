package com.example.ui.lyrics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LyricFontFamily
import com.example.model.LyricFontSize
import com.example.model.LyricTransitionEffect
import com.example.ui.theme.toComposeFontFamily
import kotlinx.coroutines.delay

/**
 * Detects Persian/Farsi, Arabic, and general RTL script characters so lyrics
 * automatically render right-to-left with proper bidirectional ordering.
 */
fun containsRtlScript(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val inRtlBlock = cp in 0x0600..0x06FF || // Arabic & Persian/Farsi
            cp in 0x0750..0x077F || // Arabic Supplement
            cp in 0x0870..0x08FF || // Arabic Extended-A / Extended-B
            cp in 0xFB50..0xFDFF || // Arabic Presentation Forms-A
            cp in 0xFE70..0xFEFF || // Arabic Presentation Forms-B
            cp in 0x0590..0x05FF    // Hebrew
        if (inRtlBlock) return true
        val dir = Character.getDirectionality(cp)
        if (dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
            dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
        ) {
            return true
        }
        i += Character.charCount(cp)
    }
    return false
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnimatedLyricLineBanner(
    lyricText: String,
    fontSize: LyricFontSize,
    transitionEffect: LyricTransitionEffect,
    onCycleFontSize: () -> Unit,
    onCycleTransitionEffect: () -> Unit,
    modifier: Modifier = Modifier,
    fontFamily: LyricFontFamily = LyricFontFamily.DEFAULT,
    onLongClickBanner: () -> Unit = onCycleTransitionEffect,
    longClickLabel: String = "Show big lyrics on visualizer",
    containerColor: Color = Color.Black.copy(alpha = 0.65f),
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
    textColor: Color = MaterialTheme.colorScheme.primary
) {
    val isRtl = remember(lyricText) { containsRtlScript(lyricText) }
    var feedbackLabel by remember { mutableStateOf<String?>(null) }
    var firstFontRender by remember { mutableStateOf(true) }
    var firstEffectRender by remember { mutableStateOf(true) }

    LaunchedEffect(fontSize) {
        if (firstFontRender) {
            firstFontRender = false
        } else {
            feedbackLabel = "Font: ${fontSize.label}"
        }
    }
    LaunchedEffect(transitionEffect) {
        if (firstEffectRender) {
            firstEffectRender = false
        } else {
            feedbackLabel = "Effect: ${transitionEffect.label}"
        }
    }
    LaunchedEffect(feedbackLabel) {
        if (feedbackLabel != null) {
            delay(1800)
            feedbackLabel = null
        }
    }

    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(shape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Change lyric font size",
                onLongClickLabel = longClickLabel,
                onClick = onCycleFontSize,
                onLongClick = onLongClickBanner
            )
            .testTag("lyric_banner_interactive")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp)
                .clipToBounds(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnimatedContent(
                targetState = lyricText,
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    when (transitionEffect) {
                        LyricTransitionEffect.NORMAL -> {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                        LyricTransitionEffect.FADE -> {
                            fadeIn(tween(380)) togetherWith fadeOut(tween(260))
                        }
                        LyricTransitionEffect.SLIDE_RTL -> {
                            (slideInHorizontally(tween(340)) { width -> width } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(300)) { width -> -width } + fadeOut(tween(200)))
                        }
                        LyricTransitionEffect.FLOW -> {
                            (slideInVertically(
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) { h -> h / 2 } + fadeIn(tween(360)) + scaleIn(
                                initialScale = 0.94f,
                                animationSpec = tween(360)
                            )) togetherWith (slideOutVertically(tween(280)) { h -> -h / 2 } +
                                fadeOut(tween(240)) + scaleOut(
                                    targetScale = 1.04f,
                                    animationSpec = tween(240)
                                ))
                        }
                    }
                },
                label = "lyricBannerTransition"
            ) { currentLine ->
                val lineRtl = remember(currentLine) { containsRtlScript(currentLine) }
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (lineRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = currentLine,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = fontFamily.toComposeFontFamily(),
                            fontSize = fontSize.overlaySp.sp,
                            lineHeight = (fontSize.overlaySp * 1.32f).sp,
                            fontWeight = FontWeight.Bold,
                            textDirection = if (lineRtl) TextDirection.Rtl else TextDirection.Content
                        ),
                        textAlign = TextAlign.Center,
                        color = textColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            AnimatedVisibility(visible = feedbackLabel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isRtl) Arrangement.Start else Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feedbackLabel.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.testTag("lyric_banner_feedback")
                    )
                }
            }
        }
    }
}
