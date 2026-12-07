package com.example.cast

import android.app.Presentation
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.model.AudioAnalysisFrame
import com.example.model.LyricsUiState
import com.example.model.PlaybackMetadata
import com.example.model.VisualizerConfig
import com.example.model.VisualizerStyle
import com.example.ui.lyrics.AnimatedLyricLineBanner
import com.example.ui.lyrics.BigVisualizerLyricsOverlay
import com.example.ui.theme.AAVisualizerTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.visualizer.VisualizerCanvas
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TvVisualizerPresentation(
    outerContext: Context,
    display: Display,
    private val configFlow: StateFlow<VisualizerConfig>,
    private val playbackFlow: StateFlow<PlaybackMetadata>,
    private val lyricsFlow: StateFlow<LyricsUiState>,
    private val albumBitmapFlow: StateFlow<Bitmap?>,
    private val albumColorsFlow: StateFlow<Pair<Color?, Color?>>,
    private val delayedFrameProvider: (Int) -> AudioAnalysisFrame,
    private val useOverlayWindowType: Boolean = false
) : Presentation(outerContext, display),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (useOverlayWindowType) {
            window?.setType(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
                }
            )
        }
        window?.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        )

        savedStateController.performRestore(savedInstanceState)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(this@TvVisualizerPresentation)
            setViewTreeViewModelStoreOwner(this@TvVisualizerPresentation)
            setViewTreeSavedStateRegistryOwner(this@TvVisualizerPresentation)
            setContent {
                val config by configFlow.collectAsStateWithLifecycle()
                val playback by playbackFlow.collectAsStateWithLifecycle()
                val lyricsState by lyricsFlow.collectAsStateWithLifecycle()
                val albumBitmap by albumBitmapFlow.collectAsStateWithLifecycle()
                val albumColors by albumColorsFlow.collectAsStateWithLifecycle()

                AAVisualizerTheme(
                    themeStyle = config.themeStyle,
                    accentHex = config.customAccentHex
                ) {
                    TvLandscapeStage(
                        config = config,
                        playback = playback,
                        lyricsState = lyricsState,
                        albumBitmap = albumBitmap,
                        albumColors = albumColors,
                        delayedFrameProvider = delayedFrameProvider
                    )
                }
            }
        }

        window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        setContentView(composeView)
    }

    override fun onStart() {
        super.onStart()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStop() {
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        super.onStop()
    }

    override fun dismiss() {
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED) &&
            lifecycleRegistry.currentState != Lifecycle.State.DESTROYED
        ) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
        super.dismiss()
    }
}

@Composable
private fun TvLandscapeStage(
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    lyricsState: LyricsUiState,
    albumBitmap: Bitmap?,
    albumColors: Pair<Color?, Color?>,
    delayedFrameProvider: (Int) -> AudioAnalysisFrame
) {
    val phaseState = remember { mutableFloatStateOf(0f) }
    val renderedFrameState = remember { mutableStateOf(delayedFrameProvider(config.castLatencyMs)) }
    val peaks = remember { FloatArray(68) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (isActive) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }

    LaunchedEffect(config.animationSpeed, config.targetFps, config.castLatencyMs) {
        val fps = config.targetFps.coerceIn(15, 60)
        val intervalNs = (1_000_000_000L / fps).coerceAtLeast(16_000_000L)
        var lastTickNs = 0L
        while (isActive) {
            withFrameNanos { frameTimeNanos ->
                if (lastTickNs == 0L) {
                    lastTickNs = frameTimeNanos
                    renderedFrameState.value = delayedFrameProvider(config.castLatencyMs)
                } else if (frameTimeNanos - lastTickNs >= intervalNs) {
                    val dtSec = ((frameTimeNanos - lastTickNs) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                    lastTickNs = frameTimeNanos
                    phaseState.floatValue += dtSec * config.animationSpeed
                    renderedFrameState.value = delayedFrameProvider(config.castLatencyMs)
                }
            }
        }
    }

    val tvActiveLyric = remember(lyricsState, playback.positionMs, config.castLatencyMs) {
        val lines = lyricsState.lyrics?.lines
        if (lines.isNullOrEmpty()) {
            null
        } else {
            val adjusted = playback.positionMs + lyricsState.syncOffsetMs - config.castLatencyMs.toLong()
            var idx = -1
            for (i in lines.indices) {
                if (lines[i].timeMs <= adjusted) idx = i else break
            }
            lines.getOrNull(idx)?.text
        }
    }

    val clockStr = remember(nowMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs))
    }

    // Enforce full-screen landscape presentation even if an external display reports portrait bounds
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(if (config.useOledBlackBg) Color.Black else Color(config.backgroundHex))
    ) {
        val forceRotateLandscape = maxHeight > maxWidth
        val stageModifier = if (forceRotateLandscape) {
            Modifier
                .layout { measurable, constraints ->
                    val swapped = Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxWidth
                    )
                    val placeable = measurable.measure(swapped)
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val dx = (constraints.maxWidth - placeable.width) / 2
                        val dy = (constraints.maxHeight - placeable.height) / 2
                        placeable.place(dx, dy)
                    }
                }
                .graphicsLayer { rotationZ = 90f }
        } else {
            Modifier.fillMaxSize()
        }

        Box(modifier = stageModifier.clipToBounds()) {
            if (config.showAlbumArtBg &&
                albumBitmap != null &&
                !config.useOledBlackBg &&
                config.activeStyle != VisualizerStyle.ANALOG_STEREO_VU &&
                config.activeStyle != VisualizerStyle.VFD_STEREO_VU &&
                config.activeStyle != VisualizerStyle.GOLD_WATTS_VU
            ) {
                Image(
                    bitmap = albumBitmap.asImageBitmap(),
                    contentDescription = "Album artwork backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.22f)
                )
            }

            VisualizerCanvas(
                frameProvider = { renderedFrameState.value },
                config = config,
                phaseProvider = { phaseState.floatValue },
                peaks = peaks,
                albumPrimary = albumColors.first,
                albumSecondary = albumColors.second,
                albumBitmap = albumBitmap,
                modifier = Modifier.fillMaxSize()
            )

            if (config.showBigVisualizerLyrics &&
                config.showLyricsOverlay &&
                !tvActiveLyric.isNullOrBlank()
            ) {
                BigVisualizerLyricsOverlay(
                    lyricText = tvActiveLyric,
                    config = config,
                    albumBitmap = albumBitmap,
                    albumPrimary = albumColors.first,
                    albumSecondary = albumColors.second,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (config.showLyricsOverlay &&
                !config.showBigVisualizerLyrics &&
                !tvActiveLyric.isNullOrBlank()
            ) {
                AnimatedLyricLineBanner(
                    lyricText = tvActiveLyric,
                    fontSize = config.lyricFontSize,
                    transitionEffect = config.lyricTransitionEffect,
                    onCycleFontSize = {},
                    onCycleTransitionEffect = {},
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp, start = 36.dp, end = 36.dp)
                        .widthIn(max = 780.dp)
                )
            }

            if (config.showClockOverlay) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(20.dp)
                ) {
                    Text(
                        text = clockStr,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            if (config.showTrackOverlay) {
                TvNowPlayingCornerCard(
                    playback = playback,
                    albumBitmap = albumBitmap,
                    styleTitle = config.activeStyle.title,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(24.dp)
                        .widthIn(min = 280.dp, max = 460.dp)
                )
            }
        }
    }
}

@Composable
private fun TvNowPlayingCornerCard(
    playback: PlaybackMetadata,
    albumBitmap: Bitmap?,
    styleTitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    if (albumBitmap != null) {
                        Image(
                            bitmap = albumBitmap.asImageBitmap(),
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = styleTitle.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = playback.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subLine = listOf(playback.artist, playback.album)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                        .ifEmpty { playback.appLabel }
                    Text(
                        text = subLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (playback.durationMs > 0L) {
                val safeDur = playback.durationMs.coerceAtLeast(1L)
                val fraction = (playback.positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatTvMs(playback.positionMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction.coerceAtLeast(0.01f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Text(
                        text = formatTvMs(safeDur),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

private fun formatTvMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
