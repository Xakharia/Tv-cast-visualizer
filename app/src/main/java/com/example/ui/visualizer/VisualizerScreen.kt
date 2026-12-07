package com.example.ui.visualizer

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.model.AudioAnalysisFrame
import com.example.model.AudioInputSource
import com.example.model.BigLyricAnimation
import com.example.model.LyricsUiState
import com.example.model.PlaybackMetadata
import com.example.model.VisualizerCategory
import com.example.model.VisualizerColorScheme
import com.example.model.VisualizerConfig
import com.example.model.VisualizerStyle
import com.example.ui.dashboard.ExpandableSeekProgressBar
import com.example.ui.lyrics.AnimatedLyricLineBanner
import com.example.ui.lyrics.BigVisualizerLyricsOverlay
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisualizerScreen(
    frame: AudioAnalysisFrame,
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    lyricsState: LyricsUiState,
    albumBitmap: Bitmap?,
    albumColors: Pair<Color?, Color?>,
    activeSource: AudioInputSource,
    engineStatus: String,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPickLocalFile: (Uri) -> Unit,
    onMediaProjectionResult: (Int, Intent) -> Unit = { _, _ -> },
    onSelectStyle: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onSetFavoritesOnly: (Boolean) -> Unit,
    onCycleVisualizer: (Int) -> Unit,
    onCycleColorScheme: () -> VisualizerColorScheme,
    onUpdateConfig: ((VisualizerConfig) -> VisualizerConfig) -> Unit,
    onCycleLyricFontSize: () -> Unit = {},
    onCycleLyricTransitionEffect: () -> Unit = {},
    onSetBigVisualizerLyrics: (Boolean) -> Unit = { enabled ->
        onUpdateConfig { it.copy(showBigVisualizerLyrics = enabled) }
    },
    onCycleBigLyricAnimation: () -> BigLyricAnimation = {
        val next = config.bigLyricAnimation.next()
        onUpdateConfig { it.copy(bigLyricAnimation = it.bigLyricAnimation.next()) }
        next
    },
    hasAvailableTvDisplays: Boolean = false,
    onOpenCastPicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val phaseState = remember { mutableFloatStateOf(0f) }
    val renderedFrameState = remember { mutableStateOf(frame) }
    val latestFrame by rememberUpdatedState(frame)
    val peaks = remember { FloatArray(68) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf<VisualizerCategory?>(null) }
    var dismissedStereoCapturePrompt by remember { mutableStateOf(false) }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            val data = result.data
            if (result.resultCode == Activity.RESULT_OK && data != null) {
                onMediaProjectionResult(result.resultCode, data)
            }
        }
    )
    val recordAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                projectionLauncher.launch(mpm.createScreenCaptureIntent())
            }
        }
    )
    val launchInternalCapture = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projectionLauncher.launch(mpm.createScreenCaptureIntent())
        } else {
            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onPickLocalFile) }
    )

    LaunchedEffect(config.animationSpeed, config.targetFps) {
        val fps = config.targetFps.coerceIn(15, 60)
        val intervalNs = (1_000_000_000L / fps).coerceAtLeast(16_000_000L)
        var lastTickNs = 0L
        while (isActive) {
            withFrameNanos { frameTimeNanos ->
                if (lastTickNs == 0L) {
                    lastTickNs = frameTimeNanos
                    renderedFrameState.value = latestFrame
                } else if (frameTimeNanos - lastTickNs >= intervalNs) {
                    val dtSec = ((frameTimeNanos - lastTickNs) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                    lastTickNs = frameTimeNanos
                    phaseState.floatValue += dtSec * config.animationSpeed
                    renderedFrameState.value = latestFrame
                }
            }
        }
    }

    val stageLyric = lyricsState.lyrics?.lines?.getOrNull(lyricsState.activeLineIndex)?.text

    if (isFullscreen) {
        BackHandler { onToggleFullscreen() }
        FullscreenVisualizerStage(
            frameProvider = { renderedFrameState.value },
            config = config,
            playback = playback,
            lyricsState = lyricsState,
            albumBitmap = albumBitmap,
            albumColors = albumColors,
            phaseProvider = { phaseState.floatValue },
            peaks = peaks,
            onExitFullscreen = onToggleFullscreen,
            onTogglePlayPause = onTogglePlayPause,
            onCycleVisualizer = onCycleVisualizer,
            onCycleColorScheme = onCycleColorScheme,
            onCycleLyricFontSize = onCycleLyricFontSize,
            onCycleLyricTransitionEffect = onCycleLyricTransitionEffect,
            onSetBigVisualizerLyrics = onSetBigVisualizerLyrics,
            onCycleBigLyricAnimation = onCycleBigLyricAnimation,
            hasAvailableTvDisplays = hasAvailableTvDisplays,
            onOpenCastPicker = onOpenCastPicker
        )
        return
    }

    val filteredStyles = remember(selectedCategory, config.favoritesOnlyMode, config.favoriteStyleIndices) {
        val base = if (config.favoritesOnlyMode && config.favoriteStyleIndices.isNotEmpty()) {
            VisualizerStyle.entries.filter { it.index in config.favoriteStyleIndices }
        } else {
            VisualizerStyle.entries
        }
        if (selectedCategory == null) base
        else base.filter { it.category == selectedCategory }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight && maxWidth >= 600.dp

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                VisualizerStageCard(
                    frameProvider = { renderedFrameState.value },
                    peakDb = frame.peakDb,
                    bass = frame.bass,
                    mid = frame.mid,
                    treble = frame.treble,
                    config = config,
                    playback = playback,
                    activeLyric = stageLyric,
                    albumBitmap = albumBitmap,
                    albumColors = albumColors,
                    phaseProvider = { phaseState.floatValue },
                    peaks = peaks,
                    engineStatus = engineStatus,
                    onToggleFullscreen = onToggleFullscreen,
                    onOpenCustomize = { showCustomizeSheet = true },
                    onCycleVisualizer = onCycleVisualizer,
                    onCycleColorScheme = onCycleColorScheme,
                    onCycleLyricFontSize = onCycleLyricFontSize,
                    onCycleLyricTransitionEffect = onCycleLyricTransitionEffect,
                    onSetBigVisualizerLyrics = onSetBigVisualizerLyrics,
                    onCycleBigLyricAnimation = onCycleBigLyricAnimation,
                    hasAvailableTvDisplays = hasAvailableTvDisplays,
                    onOpenCastPicker = onOpenCastPicker,
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlaybackControlCard(
                        playback = playback,
                        activeSource = activeSource,
                        onTogglePlayPause = onTogglePlayPause,
                        onPrevTrack = onPrevTrack,
                        onNextTrack = onNextTrack,
                        onSeekTo = onSeekTo,
                        onOpenFilePicker = { audioPicker.launch(arrayOf("audio/*")) }
                    )
                    StyleSelectorSection(
                        styles = filteredStyles,
                        selectedStyleIndex = config.styleIndex,
                        favoriteStyleIndices = config.favoriteStyleIndices,
                        favoritesOnlyMode = config.favoritesOnlyMode,
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        onSelectStyle = onSelectStyle,
                        onToggleFavorite = onToggleFavorite,
                        onSetFavoritesOnly = onSetFavoritesOnly
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                VisualizerStageCard(
                    frameProvider = { renderedFrameState.value },
                    peakDb = frame.peakDb,
                    bass = frame.bass,
                    mid = frame.mid,
                    treble = frame.treble,
                    config = config,
                    playback = playback,
                    activeLyric = stageLyric,
                    albumBitmap = albumBitmap,
                    albumColors = albumColors,
                    phaseProvider = { phaseState.floatValue },
                    peaks = peaks,
                    engineStatus = engineStatus,
                    onToggleFullscreen = onToggleFullscreen,
                    onOpenCustomize = { showCustomizeSheet = true },
                    onCycleVisualizer = onCycleVisualizer,
                    onCycleColorScheme = onCycleColorScheme,
                    onCycleLyricFontSize = onCycleLyricFontSize,
                    onCycleLyricTransitionEffect = onCycleLyricTransitionEffect,
                    onSetBigVisualizerLyrics = onSetBigVisualizerLyrics,
                    onCycleBigLyricAnimation = onCycleBigLyricAnimation,
                    hasAvailableTvDisplays = hasAvailableTvDisplays,
                    onOpenCastPicker = onOpenCastPicker,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                )

                val isStereoStyle = config.activeStyle == VisualizerStyle.STEREO_LED_VERTICAL ||
                    config.activeStyle == VisualizerStyle.STEREO_LED_HORIZONTAL ||
                    config.activeStyle == VisualizerStyle.ANALOG_STEREO_VU ||
                    config.activeStyle == VisualizerStyle.VFD_STEREO_VU ||
                    config.activeStyle == VisualizerStyle.GOLD_WATTS_VU
                if (isStereoStyle &&
                    activeSource == AudioInputSource.EXTERNAL_SESSION &&
                    !dismissedStereoCapturePrompt &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Switch to Internal Audio Capture for true separated L/R stereo dB",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(onClick = launchInternalCapture) {
                                Text("Enable")
                            }
                            IconButton(
                                onClick = { dismissedStereoCapturePrompt = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss")
                            }
                        }
                    }
                }

                PlaybackControlCard(
                    playback = playback,
                    activeSource = activeSource,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevTrack = onPrevTrack,
                    onNextTrack = onNextTrack,
                    onSeekTo = onSeekTo,
                    onOpenFilePicker = { audioPicker.launch(arrayOf("audio/*")) }
                )

                StyleSelectorSection(
                    styles = filteredStyles,
                    selectedStyleIndex = config.styleIndex,
                    favoriteStyleIndices = config.favoriteStyleIndices,
                    favoritesOnlyMode = config.favoritesOnlyMode,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    onSelectStyle = onSelectStyle,
                    onToggleFavorite = onToggleFavorite,
                    onSetFavoritesOnly = onSetFavoritesOnly
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showCustomizeSheet) {
        ModalBottomSheet(onDismissRequest = { showCustomizeSheet = false }) {
            VisualizerCustomizationSheet(
                config = config,
                onUpdateConfig = onUpdateConfig
            )
        }
    }
}

@Composable
private fun VisualizerStageCard(
    frameProvider: () -> AudioAnalysisFrame,
    peakDb: Float,
    bass: Float,
    mid: Float,
    treble: Float,
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    activeLyric: String?,
    albumBitmap: Bitmap?,
    albumColors: Pair<Color?, Color?>,
    phaseProvider: () -> Float,
    peaks: FloatArray,
    engineStatus: String,
    onToggleFullscreen: () -> Unit,
    onOpenCustomize: () -> Unit,
    onCycleVisualizer: (Int) -> Unit,
    onCycleColorScheme: () -> VisualizerColorScheme,
    onCycleLyricFontSize: () -> Unit,
    onCycleLyricTransitionEffect: () -> Unit,
    onSetBigVisualizerLyrics: (Boolean) -> Unit,
    onCycleBigLyricAnimation: () -> BigLyricAnimation,
    hasAvailableTvDisplays: Boolean = false,
    onOpenCastPicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val bgColor = if (config.useOledBlackBg) Color.Black else Color(config.backgroundHex)
    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    var bigLyricFeedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(bigLyricFeedback) {
        if (bigLyricFeedback != null) {
            delay(1600)
            bigLyricFeedback = null
        }
    }

    Surface(
        modifier = modifier
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccumulator += dragAmount },
                    onDragEnd = {
                        if (dragAccumulator > 64f) onCycleVisualizer(-1)
                        else if (dragAccumulator < -64f) onCycleVisualizer(1)
                        dragAccumulator = 0f
                    }
                )
            }
            .pointerInput(config.showBigVisualizerLyrics, config.showLyricsOverlay, config.bigLyricAnimation) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        val inCenter = offset.x in (size.width * 0.18f)..(size.width * 0.82f) &&
                            offset.y in (size.height * 0.16f)..(size.height * 0.84f)
                        if (config.showBigVisualizerLyrics && config.showLyricsOverlay && inCenter) {
                            val nextAnim = onCycleBigLyricAnimation()
                            bigLyricFeedback = "Big Lyric: ${nextAnim.label}"
                        } else {
                            onCycleColorScheme()
                        }
                    },
                    onLongPress = { offset ->
                        val inCenter = offset.x in (size.width * 0.18f)..(size.width * 0.82f) &&
                            offset.y in (size.height * 0.16f)..(size.height * 0.84f)
                        if (config.showBigVisualizerLyrics && inCenter) {
                            onSetBigVisualizerLyrics(false)
                            bigLyricFeedback = "Returned to Lyric Box"
                        }
                    }
                )
            },
        shape = RoundedCornerShape(24.dp),
        color = bgColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                        .alpha(0.2f)
                )
            }

            VisualizerCanvas(
                frameProvider = frameProvider,
                config = config,
                phaseProvider = phaseProvider,
                peaks = peaks,
                albumPrimary = albumColors.first,
                albumSecondary = albumColors.second,
                albumBitmap = albumBitmap,
                modifier = Modifier.fillMaxSize()
            )

            if (config.showBigVisualizerLyrics && config.showLyricsOverlay && !activeLyric.isNullOrBlank()) {
                BigVisualizerLyricsOverlay(
                    lyricText = activeLyric,
                    config = config,
                    albumBitmap = albumBitmap,
                    albumPrimary = albumColors.first,
                    albumSecondary = albumColors.second,
                    modifier = Modifier.fillMaxSize()
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = bigLyricFeedback != null,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = bigLyricFeedback.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // Top telemetry + controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "${config.activeStyle.title} • ${peakDb.toInt()} dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onOpenCastPicker,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(
                                if (hasAvailableTvDisplays) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                else Color.Black.copy(alpha = 0.5f),
                                CircleShape
                            )
                            .testTag("visualizer_cast_tv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cast,
                            contentDescription = "Cast to TV",
                            tint = if (hasAvailableTvDisplays) MaterialTheme.colorScheme.primary else Color.White
                        )
                    }
                    IconButton(
                        onClick = onOpenCustomize,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .testTag("customize_visualizer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Customize visualizer",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .testTag("fullscreen_visualizer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Enter fullscreen visualizer",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom small lyric banner + frequency energy strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                if (config.showLyricsOverlay && !config.showBigVisualizerLyrics && !activeLyric.isNullOrBlank()) {
                    AnimatedLyricLineBanner(
                        lyricText = activeLyric,
                        fontSize = config.lyricFontSize,
                        transitionEffect = config.lyricTransitionEffect,
                        onCycleFontSize = onCycleLyricFontSize,
                        onCycleTransitionEffect = onCycleLyricTransitionEffect,
                        onLongClickBanner = {
                            onSetBigVisualizerLyrics(true)
                            bigLyricFeedback = "Big Lyrics: ${config.bigLyricAnimation.label}"
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playback.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${playback.artist} • $engineStatus",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EnergyBadge("BASS", bass, MaterialTheme.colorScheme.primary)
                        EnergyBadge("MID", mid, MaterialTheme.colorScheme.secondary)
                        EnergyBadge("HIGH", treble, MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }
}

@Composable
private fun EnergyBadge(label: String, value: Float, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = Color.White.copy(alpha = 0.7f))
        Text(
            "${(value * 100).toInt()}%",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun PlaybackControlCard(
    playback: PlaybackMetadata,
    activeSource: AudioInputSource,
    onTogglePlayPause: () -> Unit,
    onPrevTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenFilePicker: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${playback.appLabel.uppercase()} • ${playback.status.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = playback.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOf(playback.artist, playback.album).filter { it.isNotBlank() }.joinToString(" • ")
                            .ifEmpty { activeSource.label },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevTrack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous track")
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color.Black)
                            .border(1.5.dp, Color(0xFF2196F3), CircleShape)
                            .testTag("play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playback.isPlaying) "Pause" else "Play",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = onNextTrack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next track")
                    }
                }
            }

            if (playback.durationMs > 0L) {
                ExpandableSeekProgressBar(
                    positionMs = playback.positionMs,
                    durationMs = playback.durationMs,
                    onSeekTo = onSeekTo,
                    textColor = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = activeSource == AudioInputSource.LOCAL_FILE,
                    onClick = onOpenFilePicker,
                    label = { Text("Pick Local Audio File") },
                    leadingIcon = { Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("pick_audio_file_chip")
                )
                Text(
                    text = "Swipe visualizer left/right to switch style",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StyleSelectorSection(
    styles: List<VisualizerStyle>,
    selectedStyleIndex: Int,
    favoriteStyleIndices: Set<Int>,
    favoritesOnlyMode: Boolean,
    selectedCategory: VisualizerCategory?,
    onSelectCategory: (VisualizerCategory?) -> Unit,
    onSelectStyle: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onSetFavoritesOnly: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (favoritesOnlyMode) "Favorite Visualizers (${styles.size})" else "${VisualizerStyle.entries.size} Visualizer Engines",
                style = MaterialTheme.typography.titleMedium
            )
            FilterChip(
                selected = favoritesOnlyMode,
                onClick = { onSetFavoritesOnly(!favoritesOnlyMode) },
                label = { Text("Favorites Only (${favoriteStyleIndices.size})") },
                leadingIcon = {
                    Icon(
                        if (favoritesOnlyMode) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("favorites_only_chip")
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All") }
                )
            }
            items(VisualizerCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat.label) }
                )
            }
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(styles, key = { it.index }) { style ->
                val selected = style.index == selectedStyleIndex
                val isFav = style.index in favoriteStyleIndices
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .width(168.dp)
                        .clickable { onSelectStyle(style.index) }
                        .testTag("visualizer_style_${style.index}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${style.index + 1} • ${style.category.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onToggleFavorite(style.index) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .testTag("favorite_star_${style.index}")
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = if (isFav) "Remove ${style.title} from favorites" else "Add ${style.title} to favorites",
                                    tint = if (isFav) Color(0xFFFFD54F) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = style.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = style.description,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualizerCustomizationSheet(
    config: VisualizerConfig,
    onUpdateConfig: ((VisualizerConfig) -> VisualizerConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Visualizer Customization", style = MaterialTheme.typography.titleLarge)

        Text("Color Scheme", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VisualizerColorScheme.entries) { scheme ->
                FilterChip(
                    selected = config.colorScheme == scheme,
                    onClick = { onUpdateConfig { it.copy(colorScheme = scheme) } },
                    label = { Text(scheme.label) }
                )
            }
        }

        ToggleRow("Pure Black OLED Background", config.useOledBlackBg) { checked ->
            onUpdateConfig { it.copy(useOledBlackBg = checked) }
        }
        ToggleRow("Album Artwork Backdrop", config.showAlbumArtBg) { checked ->
            onUpdateConfig { it.copy(showAlbumArtBg = checked) }
        }
        ToggleRow("Fullscreen Track Info", config.showTrackOverlay) { checked ->
            onUpdateConfig { it.copy(showTrackOverlay = checked) }
        }
        ToggleRow("Fullscreen Synced Lyrics", config.showLyricsOverlay) { checked ->
            onUpdateConfig { it.copy(showLyricsOverlay = checked) }
        }
        ToggleRow("Fullscreen Digital Clock", config.showClockOverlay) { checked ->
            onUpdateConfig { it.copy(showClockOverlay = checked) }
        }

        SliderParam("Intensity", config.intensity, 0.3f..2.0f) { v ->
            onUpdateConfig { it.copy(intensity = v) }
        }
        SliderParam("Glow & Blur Softness", config.glowBlur, 0.0f..1.0f) { v ->
            onUpdateConfig { it.copy(glowBlur = v) }
        }
        SliderParam("Sensitivity", config.sensitivity, 0.3f..2.5f) { v ->
            onUpdateConfig { it.copy(sensitivity = v) }
        }
        SliderParam("Frequency Response Tilt", config.frequencyTilt, -1.0f..1.0f) { v ->
            onUpdateConfig { it.copy(frequencyTilt = v) }
        }
        SliderParam("Animation Speed", config.animationSpeed, 0.3f..2.0f) { v ->
            onUpdateConfig { it.copy(animationSpeed = v) }
        }
        SliderParam("Brightness", config.brightness, 0.2f..1.0f) { v ->
            onUpdateConfig { it.copy(brightness = v) }
        }
        SliderParam("Transparency", config.transparency, 0.2f..1.0f) { v ->
            onUpdateConfig { it.copy(transparency = v) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderParam(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                "%.2f".format(Locale.US, value),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun FullscreenVisualizerStage(
    frameProvider: () -> AudioAnalysisFrame,
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    lyricsState: LyricsUiState,
    albumBitmap: Bitmap?,
    albumColors: Pair<Color?, Color?>,
    phaseProvider: () -> Float,
    peaks: FloatArray,
    onExitFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onCycleVisualizer: (Int) -> Unit,
    onCycleColorScheme: () -> VisualizerColorScheme,
    onCycleLyricFontSize: () -> Unit,
    onCycleLyricTransitionEffect: () -> Unit,
    onSetBigVisualizerLyrics: (Boolean) -> Unit,
    onCycleBigLyricAnimation: () -> BigLyricAnimation,
    hasAvailableTvDisplays: Boolean = false,
    onOpenCastPicker: () -> Unit = {}
) {
    var showHud by remember { mutableStateOf(true) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    var bigLyricFeedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }
    LaunchedEffect(bigLyricFeedback) {
        if (bigLyricFeedback != null) {
            delay(1600)
            bigLyricFeedback = null
        }
    }
    val clockStr = remember(nowMs) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs)) }
    val activeLyric = lyricsState.lyrics?.lines?.getOrNull(lyricsState.activeLineIndex)?.text

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (config.useOledBlackBg) Color.Black else Color(config.backgroundHex))
    ) {
        AnimatedVisibility(visible = showHud) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onOpenCastPicker,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(
                                if (hasAvailableTvDisplays) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                else Color.Black.copy(alpha = 0.6f),
                                CircleShape
                            )
                            .testTag("fullscreen_cast_tv_button")
                    ) {
                        Icon(
                            Icons.Default.Cast,
                            contentDescription = "Cast to TV",
                            tint = if (hasAvailableTvDisplays) MaterialTheme.colorScheme.primary else Color.White
                        )
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(Color.Black, CircleShape)
                            .border(1.5.dp, Color(0xFF2196F3), CircleShape)
                    ) {
                        Icon(
                            if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play or pause",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onExitFullscreen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            .testTag("exit_fullscreen_button")
                    ) {
                        Icon(Icons.Default.FullscreenExit, contentDescription = "Exit fullscreen", tint = Color.White)
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum > 64f) onCycleVisualizer(-1)
                            else if (dragAccum < -64f) onCycleVisualizer(1)
                            dragAccum = 0f
                        }
                    )
                }
                .pointerInput(config.showBigVisualizerLyrics, config.showLyricsOverlay, config.bigLyricAnimation) {
                    detectTapGestures(
                        onTap = { showHud = !showHud },
                        onDoubleTap = { offset ->
                            val inCenter = offset.x in (size.width * 0.18f)..(size.width * 0.82f) &&
                                offset.y in (size.height * 0.16f)..(size.height * 0.84f)
                            if (config.showBigVisualizerLyrics && config.showLyricsOverlay && inCenter) {
                                val nextAnim = onCycleBigLyricAnimation()
                                bigLyricFeedback = "Big Lyric: ${nextAnim.label}"
                            } else {
                                onCycleColorScheme()
                            }
                        },
                        onLongPress = { offset ->
                            val inCenter = offset.x in (size.width * 0.18f)..(size.width * 0.82f) &&
                                offset.y in (size.height * 0.16f)..(size.height * 0.84f)
                            if (config.showBigVisualizerLyrics && inCenter) {
                                onSetBigVisualizerLyrics(false)
                                bigLyricFeedback = "Returned to Lyric Box"
                            }
                        }
                    )
                }
        ) {
            if (config.showAlbumArtBg &&
                albumBitmap != null &&
                !config.useOledBlackBg &&
                config.activeStyle != VisualizerStyle.ANALOG_STEREO_VU &&
                config.activeStyle != VisualizerStyle.VFD_STEREO_VU &&
                config.activeStyle != VisualizerStyle.GOLD_WATTS_VU
            ) {
                Image(
                    bitmap = albumBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(0.18f)
                )
            }
            VisualizerCanvas(
                frameProvider = frameProvider,
                config = config,
                phaseProvider = phaseProvider,
                peaks = peaks,
                albumPrimary = albumColors.first,
                albumSecondary = albumColors.second,
                albumBitmap = albumBitmap,
                modifier = Modifier.fillMaxSize()
            )
            if (config.showBigVisualizerLyrics && config.showLyricsOverlay && !activeLyric.isNullOrBlank()) {
                BigVisualizerLyricsOverlay(
                    lyricText = activeLyric,
                    config = config,
                    albumBitmap = albumBitmap,
                    albumPrimary = albumColors.first,
                    albumSecondary = albumColors.second,
                    modifier = Modifier.fillMaxSize()
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = bigLyricFeedback != null,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = bigLyricFeedback.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = showHud) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (config.showClockOverlay) {
                    Text(clockStr, fontFamily = JetBrainsMonoFontFamily, fontSize = 24.sp, color = Color.White.copy(alpha = 0.9f))
                }
                if (config.showTrackOverlay) {
                    Text(playback.title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(playback.artist, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f))
                }
                if (config.showLyricsOverlay && !config.showBigVisualizerLyrics && !activeLyric.isNullOrBlank()) {
                    AnimatedLyricLineBanner(
                        lyricText = activeLyric,
                        fontSize = config.lyricFontSize,
                        transitionEffect = config.lyricTransitionEffect,
                        onCycleFontSize = onCycleLyricFontSize,
                        onCycleTransitionEffect = onCycleLyricTransitionEffect,
                        onLongClickBanner = {
                            onSetBigVisualizerLyrics(true)
                            bigLyricFeedback = "Big Lyrics: ${config.bigLyricAnimation.label}"
                        },
                        containerColor = Color.Black.copy(alpha = 0.62f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}
