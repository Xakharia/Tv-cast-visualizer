package com.example.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.cast.TvCastState
import com.example.model.ALLOWED_FPS_OPTIONS
import com.example.model.AppThemeStyle
import com.example.model.AudioAnalysisFrame
import com.example.model.AudioInputSource
import com.example.model.PlaybackMetadata
import com.example.model.VisualizerColorScheme
import com.example.model.VisualizerConfig
import com.example.ui.theme.AccentPaletteOptions
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.visualizer.VisualizerCanvas
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsAndToolsScreen(
    activeSource: AudioInputSource,
    engineStatus: String,
    config: VisualizerConfig,
    frame: AudioAnalysisFrame,
    playback: PlaybackMetadata,
    albumColors: Pair<Color?, Color?> = null to null,
    screensaverPreview: Boolean,
    onSetScreensaverPreview: (Boolean) -> Unit,
    onSelectInputSource: (AudioInputSource) -> Unit,
    onPickLocalFile: (Uri) -> Unit,
    onAddLocalFiles: (List<Uri>) -> Unit = {},
    onMediaProjectionResult: (Int, Intent) -> Unit,
    onSetTargetFps: (Int) -> Unit,
    onUpdateConfig: ((VisualizerConfig) -> VisualizerConfig) -> Unit,
    castState: TvCastState = TvCastState(),
    onOpenCastPicker: () -> Unit = {},
    onSetCastLatencyMs: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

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
                if (activeSource == AudioInputSource.PLAYBACK_CAPTURE) {
                    val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    projectionLauncher.launch(mpm.createScreenCaptureIntent())
                } else {
                    onSelectInputSource(activeSource)
                }
            }
        }
    )

    val localAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onPickLocalFile) }
    )

    val multiAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> if (uris.isNotEmpty()) onAddLocalFiles(uris) }
    )

    if (screensaverPreview) {
        BackHandler { onSetScreensaverPreview(false) }
        ScreensaverPreviewOverlay(
            frame = frame,
            config = config,
            playback = playback,
            albumColors = albumColors,
            onDismiss = { onSetScreensaverPreview(false) }
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // TV Casting & Bluetooth Latency
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Cast, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("TV Casting (Landscape Mode)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = if (castState.availableDisplays.isEmpty()) "No TV" else "${castState.availableDisplays.size} Ready",
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "Shows the visualizer, album art, synced lyrics, and song info in full-screen landscape on your TV while turning your phone into an OLED battery-saving remote (continues in background when switching apps).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpenCastPicker,
                    modifier = Modifier.fillMaxWidth().testTag("settings_cast_to_tv_button")
                ) {
                    Icon(Icons.Default.Cast, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Cast to TV / Display Setup")
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Bluetooth Audio Sync Latency", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "${if (config.castLatencyMs > 0) "+" else ""}${config.castLatencyMs} ms",
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.castLatencyMs.toFloat(),
                    onValueChange = { onSetCastLatencyMs(it.toInt()) },
                    valueRange = -500f..500f
                )
            }
        }

        // Display Frame Rate
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Display Frame Rate", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${config.targetFps} FPS",
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    "Lower frame rates reduce battery and GPU usage while higher rates provide smoother motion.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ALLOWED_FPS_OPTIONS.forEach { fps ->
                        FilterChip(
                            selected = config.targetFps == fps,
                            onClick = { onSetTargetFps(fps) },
                            label = { Text("$fps FPS") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("fps_option_$fps")
                        )
                    }
                }
            }
        }

        // Personalization & Theme Styles
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Personalization & Visual Style", style = MaterialTheme.typography.titleMedium)

                val matchSongArt = config.colorScheme == VisualizerColorScheme.ALBUM_ART
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Match Colors to Song Artwork", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Automatically adapts visualizer palettes from the active external player cover image.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = matchSongArt,
                        onCheckedChange = { enabled ->
                            onUpdateConfig {
                                it.copy(
                                    colorScheme = if (enabled) VisualizerColorScheme.ALBUM_ART
                                    else VisualizerColorScheme.CYBER_CYAN
                                )
                            }
                        },
                        modifier = Modifier.testTag("match_artwork_palette_switch")
                    )
                }

                if (matchSongArt && (albumColors.first != null || albumColors.second != null)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Active Song Colors:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        albumColors.first?.let { c ->
                            Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(c))
                        }
                        albumColors.second?.let { c ->
                            Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(c))
                        }
                    }
                }

                Text("Visualizer Color Palette", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VisualizerColorScheme.entries) { scheme ->
                        FilterChip(
                            selected = config.colorScheme == scheme,
                            onClick = { onUpdateConfig { it.copy(colorScheme = scheme) } },
                            label = { Text(scheme.label) },
                            modifier = Modifier.testTag("color_scheme_${scheme.name}")
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppThemeStyle.entries) { style ->
                        FilterChip(
                            selected = config.themeStyle == style,
                            onClick = { onUpdateConfig { it.copy(themeStyle = style) } },
                            label = { Text(style.label) }
                        )
                    }
                }
                Text("Custom Accent Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentPaletteOptions.forEach { (_, hex) ->
                        val selected = config.customAccentHex == hex
                        Box(
                            modifier = Modifier
                                .size(if (selected) 36.dp else 30.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { onUpdateConfig { it.copy(customAccentHex = hex) } }
                        )
                    }
                }
            }
        }

        // Charging Screensaver & Android Auto Info
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Screensaver & Car", style = MaterialTheme.typography.titleMedium)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Charging Screensaver Brightness", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${(config.screensaverBrightness * 100).toInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.screensaverBrightness,
                    onValueChange = { v -> onUpdateConfig { it.copy(screensaverBrightness = v) } },
                    valueRange = 0.2f..1.0f
                )

                Button(
                    onClick = { onSetScreensaverPreview(true) },
                    modifier = Modifier.fillMaxWidth().testTag("preview_screensaver_button")
                ) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Screensaver")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "Android Auto CarAppService displays Album Art, Track Metadata, Playback State & Synced Lyrics via templated Car UI; full visualizer modes run on the Car Dashboard display.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Audio Input Source Selection (bottom of Engine page)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier.testTag("input_section_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Input", style = MaterialTheme.typography.titleMedium)
                Text(
                    engineStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                AudioInputSource.entries.forEach { src ->
                    val selected = src == activeSource
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                when (src) {
                                    AudioInputSource.LOCAL_FILE -> {
                                        onSelectInputSource(src)
                                        localAudioPicker.launch(arrayOf("audio/*"))
                                    }
                                    AudioInputSource.EXTERNAL_SESSION,
                                    AudioInputSource.MICROPHONE -> {
                                        onSelectInputSource(src)
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                    AudioInputSource.PLAYBACK_CAPTURE -> {
                                        onSelectInputSource(src)
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                            projectionLauncher.launch(mpm.createScreenCaptureIntent())
                                        } else {
                                            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                }
                            }
                            .testTag("input_source_${src.name}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(src.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                src.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { multiAudioPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_local_music_library_button")
                ) {
                    Icon(Icons.Default.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Add Local Music for Android Auto")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ScreensaverPreviewOverlay(
    frame: AudioAnalysisFrame,
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    albumColors: Pair<Color?, Color?>,
    onDismiss: () -> Unit
) {
    val phaseState = remember { mutableFloatStateOf(0f) }
    val renderedFrameState = remember { mutableStateOf(frame) }
    val latestFrame by rememberUpdatedState(frame)
    val peaks = remember { FloatArray(68) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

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
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }

    val clock = remember(nowMs) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs)) }
    val oledCfg = config.copy(useOledBlackBg = true, brightness = config.screensaverBrightness)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { onDismiss() }
    ) {
        VisualizerCanvas(
            frameProvider = { renderedFrameState.value },
            config = oledCfg,
            phaseProvider = { phaseState.floatValue },
            peaks = peaks,
            albumPrimary = albumColors.first,
            albumSecondary = albumColors.second,
            modifier = Modifier.fillMaxSize()
        )
        Column(modifier = Modifier.align(Alignment.TopStart).padding(28.dp)) {
            Text(
                clock,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 44.sp,
                color = Color.White.copy(alpha = config.screensaverBrightness)
            )
            Text(
                "${playback.title} • ${playback.artist}",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.7f * config.screensaverBrightness)
            )
        }
        Text(
            "Tap anywhere to exit OLED Charging Screensaver",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)
        )
    }
}
