package com.example.cast

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.model.ALLOWED_FPS_OPTIONS
import com.example.model.AudioInputSource
import com.example.model.BigLyricAnimation
import com.example.model.BigLyricColorOption
import com.example.model.LyricFontSize
import com.example.model.LyricTransitionEffect
import com.example.model.LyricsUiState
import com.example.model.OutputDeviceType
import com.example.model.PlaybackMetadata
import com.example.model.VisualizerCategory
import com.example.model.VisualizerColorScheme
import com.example.model.VisualizerConfig
import com.example.model.VisualizerStyle
import com.example.ui.dashboard.ExpandableSeekProgressBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure-black OLED battery-saving remote control displayed on the phone while
 * the TV Presentation renders the full-screen landscape visualizer, album art,
 * lyrics, and song info.
 */
@Composable
fun TvRemoteControlScreen(
    castState: TvCastState,
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    lyricsState: LyricsUiState,
    activeSource: AudioInputSource,
    engineStatus: String,
    currentDevice: OutputDeviceType,
    audioRoutes: List<AudioRouteOption>,
    selectedPreferredRouteId: Int?,
    mediaVolumePercent: Int,
    autoLyricsEnabled: Boolean,
    onStopCasting: () -> Unit,
    onSelectAudioRoute: (AudioRouteOption?) -> Unit,
    onSetCastLatencyMs: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onAdjustVolume: (Int) -> Int,
    onSelectStyle: (Int) -> Unit,
    onCycleVisualizer: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onSetFavoritesOnly: (Boolean) -> Unit,
    onUpdateConfig: ((VisualizerConfig) -> VisualizerConfig) -> Unit,
    onSetTargetFps: (Int) -> Unit,
    onSetAutoLyrics: (Boolean) -> Unit,
    onRefreshLyrics: (String, String, Int) -> Unit,
    onAdjustLyricsOffset: (Long) -> Unit,
    onSelectInputSource: (AudioInputSource) -> Unit,
    onPickLocalFile: (Uri) -> Unit,
    onMediaProjectionResult: (Int, Intent) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var dimPhoneScreen by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf<VisualizerCategory?>(null) }

    // Dim OLED brightness slightly while remote-controlling; restore on exit
    DisposableEffect(dimPhoneScreen) {
        val activity = context as? Activity
        val window = activity?.window
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = if (dimPhoneScreen) 0.08f else -1f
            window.attributes = lp
        }
        onDispose {
            val act = context as? Activity
            act?.window?.let { w ->
                val lp = w.attributes
                lp.screenBrightness = -1f
                w.attributes = lp
            }
        }
    }

    BackHandler { onStopCasting() }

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

    val filteredStyles = remember(selectedCategory, config.favoritesOnlyMode, config.favoriteStyleIndices) {
        val base = if (config.favoritesOnlyMode && config.favoriteStyleIndices.isNotEmpty()) {
            VisualizerStyle.entries.filter { it.index in config.favoriteStyleIndices }
        } else {
            VisualizerStyle.entries
        }
        if (selectedCategory == null) base else base.filter { it.category == selectedCategory }
    }

    val currentLyricText = remember(lyricsState, playback.positionMs, config.castLatencyMs) {
        val lines = lyricsState.lyrics?.lines ?: return@remember null
        val adjusted = playback.positionMs + lyricsState.syncOffsetMs - config.castLatencyMs.toLong()
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= adjusted) idx = i else break
        }
        lines.getOrNull(idx)?.text
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("tv_remote_control_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Cast Status + Battery Saver Header
        RemoteCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CastConnected,
                            contentDescription = "TV Casting Active",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            text = "TV REMOTE • BATTERY SAVER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = castState.activeDisplay?.name ?: "External TV Display",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = (castState.activeDisplay?.resolutionLabel ?: "Landscape Fullscreen") +
                                if (castState.isBackgroundPersistent) {
                                    " • Background cast active"
                                } else {
                                    " • Phone visualizer paused"
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (castState.isBackgroundPersistent) {
                                Color(0xFF00E676)
                            } else {
                                Color.White.copy(alpha = 0.65f)
                            }
                        )
                    }
                }

                Button(
                    onClick = onStopCasting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("stop_tv_cast_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop Cast")
                }
            }

            if (!castState.isBackgroundPersistent) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Allow 'Display over other apps' so TV casting keeps running when switching to other apps.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        OutlinedButton(
                            onClick = { openOverlayPermissionSettings(context) },
                            modifier = Modifier.testTag("enable_background_cast_button")
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.BatterySaver,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "OLED Low-Brightness Dimming",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                Switch(
                    checked = dimPhoneScreen,
                    onCheckedChange = { dimPhoneScreen = it },
                    modifier = Modifier.testTag("remote_oled_dim_switch")
                )
            }
        }

        // 2. Now Playing, Transport & Volume Remote
        RemoteCard {
            Text(
                text = "${playback.appLabel.uppercase()} • ${playback.status.label.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = playback.title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOf(playback.artist, playback.album).filter { it.isNotBlank() }.joinToString(" • ")
                    .ifEmpty { activeSource.label },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!currentLyricText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lyrics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = currentLyricText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (playback.durationMs > 0L) {
                ExpandableSeekProgressBar(
                    positionMs = playback.positionMs,
                    durationMs = playback.durationMs,
                    onSeekTo = onSeekTo,
                    textColor = Color.White
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onAdjustVolume(-1) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Volume down", tint = Color.White)
                }
                IconButton(
                    onClick = onPrevTrack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                        .testTag("remote_prev_button")
                ) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous track", tint = Color.White)
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(Color.Black)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .testTag("remote_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                IconButton(
                    onClick = onNextTrack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                        .testTag("remote_next_button")
                ) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next track", tint = Color.White)
                }
                IconButton(
                    onClick = { onAdjustVolume(1) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume up", tint = Color.White)
                }
            }
            Text(
                text = "Media Volume: $mediaVolumePercent% • Output: ${currentDevice.label}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f)
            )
        }

        // 3. Audio Output & Bluetooth Sync Latency Bar
        RemoteCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Audio Route & Sync Latency", style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                Text(
                    text = "${if (config.castLatencyMs > 0) "+" else ""}${config.castLatencyMs} ms",
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "TV audio routes automatically over HDMI/Wireless Display. When using Bluetooth speakers, adjust latency (+ms) so TV visuals and lyrics wait for Bluetooth audio.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f)
            )

            Slider(
                value = config.castLatencyMs.toFloat(),
                onValueChange = { onSetCastLatencyMs(it.roundToInt()) },
                valueRange = -500f..500f,
                modifier = Modifier.testTag("cast_latency_slider")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedButton(onClick = { onSetCastLatencyMs((config.castLatencyMs - 25).coerceIn(-500, 500)) }) {
                        Text("-25 ms")
                    }
                }
                item {
                    FilterChip(
                        selected = config.castLatencyMs == 0,
                        onClick = { onSetCastLatencyMs(0) },
                        label = { Text("0 ms (TV)") }
                    )
                }
                item {
                    FilterChip(
                        selected = config.castLatencyMs == 180,
                        onClick = { onSetCastLatencyMs(180) },
                        label = { Text("+180 ms (BT)") }
                    )
                }
                item {
                    FilterChip(
                        selected = config.castLatencyMs == 250,
                        onClick = { onSetCastLatencyMs(250) },
                        label = { Text("+250 ms (BT)") }
                    )
                }
                item {
                    OutlinedButton(onClick = { onSetCastLatencyMs((config.castLatencyMs + 25).coerceIn(-500, 500)) }) {
                        Text("+25 ms")
                    }
                }
            }

            if (audioRoutes.isNotEmpty()) {
                Text(
                    text = if (activeSource == AudioInputSource.LOCAL_FILE) {
                        "Local Player Audio Output:"
                    } else {
                        "Detected Audio Outputs (system-managed for external apps):"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedPreferredRouteId == null,
                            onClick = { onSelectAudioRoute(null) },
                            label = { Text("Auto (TV / System)") },
                            leadingIcon = { Icon(Icons.Default.Tv, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    items(audioRoutes, key = { it.id }) { route ->
                        val icon = when (route.kind) {
                            AudioRouteOption.Kind.TV_HDMI -> Icons.Default.Tv
                            AudioRouteOption.Kind.BLUETOOTH -> Icons.Default.BluetoothAudio
                            else -> Icons.Default.Speaker
                        }
                        FilterChip(
                            selected = selectedPreferredRouteId == route.id,
                            onClick = { onSelectAudioRoute(route) },
                            label = { Text(route.label) },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { openSystemAudioOrBluetoothSettings(context, bluetooth = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.BluetoothAudio, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bluetooth Audio", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { openSystemAudioOrCastSettings(context) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Tv, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Display / Cast", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 4. Visualizer Style & Favorites Remote
        RemoteCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Visualizer Engine", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(
                        text = "#${config.activeStyle.index + 1} ${config.activeStyle.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val isFav = config.styleIndex in config.favoriteStyleIndices
                    IconButton(onClick = { onToggleFavorite(config.styleIndex) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorite style",
                            tint = if (isFav) Color(0xFFFFD54F) else Color.White
                        )
                    }
                    OutlinedButton(onClick = { onCycleVisualizer(-1) }) { Text("Prev") }
                    OutlinedButton(onClick = { onCycleVisualizer(1) }) { Text("Next") }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Favorites Only (${config.favoriteStyleIndices.size})", color = Color.White.copy(alpha = 0.85f))
                Switch(checked = config.favoritesOnlyMode, onCheckedChange = onSetFavoritesOnly)
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") }
                    )
                }
                items(VisualizerCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(filteredStyles, key = { it.index }) { style ->
                    val selected = style.index == config.styleIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .width(156.dp)
                            .clickable { onSelectStyle(style.index) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "#${style.index + 1} • ${style.category.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = style.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Text("Color Scheme", style = MaterialTheme.typography.labelLarge, color = Color.White)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VisualizerColorScheme.entries) { scheme ->
                    FilterChip(
                        selected = config.colorScheme == scheme,
                        onClick = { onUpdateConfig { it.copy(colorScheme = scheme) } },
                        label = { Text(scheme.label) }
                    )
                }
            }

            Text("TV Render Frame Rate", style = MaterialTheme.typography.labelLarge, color = Color.White)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ALLOWED_FPS_OPTIONS.forEach { fps ->
                    FilterChip(
                        selected = config.targetFps == fps,
                        onClick = { onSetTargetFps(fps) },
                        label = { Text("$fps FPS") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 5. TV Overlays, Visual Tuning & Lyrics Remote
        RemoteCard {
            Text("TV Display Overlays & Tuning", style = MaterialTheme.typography.titleMedium, color = Color.White)
            RemoteToggleRow("Album Artwork Backdrop", config.showAlbumArtBg) { v ->
                onUpdateConfig { it.copy(showAlbumArtBg = v) }
            }
            RemoteToggleRow("TV Song Info Card", config.showTrackOverlay) { v ->
                onUpdateConfig { it.copy(showTrackOverlay = v) }
            }
            RemoteToggleRow("TV Synced Lyrics", config.showLyricsOverlay) { v ->
                onUpdateConfig { it.copy(showLyricsOverlay = v) }
            }
            RemoteToggleRow("TV Clock", config.showClockOverlay) { v ->
                onUpdateConfig { it.copy(showClockOverlay = v) }
            }
            RemoteToggleRow("Pure Black TV Background", config.useOledBlackBg) { v ->
                onUpdateConfig { it.copy(useOledBlackBg = v) }
            }

            RemoteSlider("Intensity", config.intensity, 0.3f..2.0f) { v ->
                onUpdateConfig { it.copy(intensity = v) }
            }
            RemoteSlider("Sensitivity", config.sensitivity, 0.3f..2.5f) { v ->
                onUpdateConfig { it.copy(sensitivity = v) }
            }
            RemoteSlider("Glow & Blur Softness", config.glowBlur, 0f..1f) { v ->
                onUpdateConfig { it.copy(glowBlur = v) }
            }
            RemoteSlider("Animation Speed", config.animationSpeed, 0.3f..2.0f) { v ->
                onUpdateConfig { it.copy(animationSpeed = v) }
            }
            RemoteSlider("Brightness", config.brightness, 0.2f..1.0f) { v ->
                onUpdateConfig { it.copy(brightness = v) }
            }
        }

        // 6. Lyrics Controls Remote
        RemoteCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("TV Lyrics Remote", style = MaterialTheme.typography.titleMedium, color = Color.White)
                TextButton(
                    onClick = {
                        onRefreshLyrics(
                            playback.title,
                            playback.artist,
                            (playback.durationMs / 1000L).toInt()
                        )
                    }
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh")
                }
            }

            RemoteToggleRow("Auto-Fetch Lyrics", autoLyricsEnabled, onSetAutoLyrics)
            RemoteToggleRow("Big Center TV Lyrics", config.showBigVisualizerLyrics) { v ->
                onUpdateConfig { it.copy(showBigVisualizerLyrics = v) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lyric Offset: ${lyricsState.syncOffsetMs} ms",
                    fontFamily = JetBrainsMonoFontFamily,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onAdjustLyricsOffset(-500L) }) { Text("-0.5s") }
                    OutlinedButton(onClick = { onAdjustLyricsOffset(500L) }) { Text("+0.5s") }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LyricFontSize.entries) { fs ->
                    FilterChip(
                        selected = config.lyricFontSize == fs,
                        onClick = { onUpdateConfig { it.copy(lyricFontSize = fs) } },
                        label = { Text(fs.label) }
                    )
                }
                items(LyricTransitionEffect.entries) { eff ->
                    FilterChip(
                        selected = config.lyricTransitionEffect == eff,
                        onClick = { onUpdateConfig { it.copy(lyricTransitionEffect = eff) } },
                        label = { Text(eff.label) }
                    )
                }
            }

            if (config.showBigVisualizerLyrics) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BigLyricAnimation.entries) { anim ->
                        FilterChip(
                            selected = config.bigLyricAnimation == anim,
                            onClick = { onUpdateConfig { it.copy(bigLyricAnimation = anim) } },
                            label = { Text(anim.label) }
                        )
                    }
                    items(BigLyricColorOption.entries) { colorOpt ->
                        FilterChip(
                            selected = config.bigLyricColor == colorOpt,
                            onClick = { onUpdateConfig { it.copy(bigLyricColor = colorOpt) } },
                            label = { Text(colorOpt.label) }
                        )
                    }
                }
            }
        }

        // 7. Audio Input Source Remote
        RemoteCard {
            Text("Audio Input Source", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                text = engineStatus,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AudioInputSource.entries) { src ->
                    FilterChip(
                        selected = activeSource == src,
                        onClick = {
                            if (src == AudioInputSource.PLAYBACK_CAPTURE) {
                                launchInternalCapture()
                            } else if (src == AudioInputSource.LOCAL_FILE) {
                                audioPicker.launch(arrayOf("audio/*"))
                            } else {
                                onSelectInputSource(src)
                            }
                        },
                        label = { Text(src.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (src == AudioInputSource.LOCAL_FILE) Icons.Default.AudioFile else Icons.Default.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun RemoteCard(
    borderColor: Color = Color.White.copy(alpha = 0.16f),
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0A0A0D),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun RemoteToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun RemoteSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            Text(
                text = "%.2f".format(Locale.US, value),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

internal fun openOverlayPermissionSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
    }
}

internal fun openSystemAudioOrCastSettings(context: Context) {
    val castIntent = Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val displayIntent = Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(castIntent) }
        .onFailure { runCatching { context.startActivity(displayIntent) } }
}

internal fun openSystemAudioOrBluetoothSettings(context: Context, bluetooth: Boolean) {
    if (!bluetooth && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val volPanel = Intent(Settings.Panel.ACTION_VOLUME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(volPanel) }.isSuccess) return
    }
    val btIntent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val soundIntent = Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(btIntent) }
        .onFailure { runCatching { context.startActivity(soundIntent) } }
}
