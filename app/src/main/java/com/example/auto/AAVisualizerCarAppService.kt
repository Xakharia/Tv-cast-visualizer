package com.example.auto

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.AAVisualizerApp
import com.example.service.MediaSessionBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Android Auto Car App Library Service (androidx.car.app).
 * Displays third-party player playback state, song metadata, album art, synced lyrics,
 * and transport controls on the car's head unit via distraction-optimized templates.
 */
class AAVisualizerCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(sessionInfo: SessionInfo): Session = AAVisualizerSession()

    @Deprecated("Deprecated in Car App Library 1.2+")
    override fun onCreateSession(): Session = AAVisualizerSession()
}

class AAVisualizerSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        return CarDashboardScreen(carContext)
    }
}

class CarDashboardScreen(carContext: CarContext) : Screen(carContext) {
    private val app = carContext.applicationContext as AAVisualizerApp
    private val container = app.container
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private data class DashboardSnapshot(
        val title: String,
        val artist: String,
        val album: String,
        val appLabel: String,
        val statusLabel: String,
        val isPlaying: Boolean,
        val artworkHash: Int,
        val sessionCount: Int,
        val accessGranted: Boolean,
        val lyric: String?
    )

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                MediaSessionBridge.pollActiveSessions(carContext)
                scope.launch {
                    combine(
                        container.currentPlayback,
                        container.lyricsState,
                        MediaSessionBridge.activeSessionsList,
                        MediaSessionBridge.notificationAccessGranted
                    ) { meta, lyrics, sessions, accessGranted ->
                        DashboardSnapshot(
                            title = meta.title,
                            artist = meta.artist,
                            album = meta.album,
                            appLabel = meta.appLabel,
                            statusLabel = meta.status.label,
                            isPlaying = meta.isPlaying,
                            artworkHash = meta.artworkBytes?.contentHashCode() ?: 0,
                            sessionCount = sessions.size,
                            accessGranted = accessGranted,
                            lyric = lyrics.lyrics?.lines?.getOrNull(lyrics.activeLineIndex)?.text
                        )
                    }
                        .distinctUntilChanged()
                        .collect { invalidate() }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
    }

    override fun onGetTemplate(): Template {
        val meta = container.currentPlayback.value
        val lyrics = container.lyricsState.value
        val currentLyric = lyrics.lyrics?.lines?.getOrNull(lyrics.activeLineIndex)?.text
        val sessions = MediaSessionBridge.activeSessionsList.value
        val accessGranted = MediaSessionBridge.notificationAccessGranted.value

        val artworkIcon = buildArtworkCarIcon(meta.artworkBytes)

        val subtitle = buildString {
            if (meta.artist.isNotBlank()) append(meta.artist)
            if (meta.album.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(meta.album)
            }
        }.ifEmpty { meta.appLabel }

        val trackRowBuilder = Row.Builder()
            .setTitle(meta.title)
            .addText(subtitle)
            .addText("${meta.appLabel} • ${meta.status.label}")

        if (artworkIcon != null && carContext.carAppApiLevel < 4) {
            trackRowBuilder.setImage(artworkIcon, Row.IMAGE_TYPE_LARGE)
        }

        val paneBuilder = Pane.Builder()
            .addRow(trackRowBuilder.build())

        if (artworkIcon != null && carContext.carAppApiLevel >= 4) {
            paneBuilder.setImage(artworkIcon)
        }

        if (!currentLyric.isNullOrBlank()) {
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Synced Lyric")
                    .addText(currentLyric)
                    .build()
            )
        } else if (!accessGranted) {
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Media Access Required")
                    .addText("Enable Notification Access on your phone to mirror Spotify, YouTube Music, or Poweramp.")
                    .build()
            )
        }

        paneBuilder
            .addAction(
                Action.Builder()
                    .setTitle(if (meta.isPlaying) "Pause" else "Play")
                    .setBackgroundColor(CarColor.PRIMARY)
                    .setOnClickListener {
                        if (container.builtinPlayer.playbackState.value.status == com.example.model.PlaybackStatus.PLAYING &&
                            meta.packageName == carContext.packageName
                        ) {
                            container.builtinPlayer.togglePlayPause()
                        } else {
                            MediaSessionBridge.togglePlayPause()
                        }
                        invalidate()
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Next")
                    .setOnClickListener {
                        MediaSessionBridge.skipNext()
                        invalidate()
                    }
                    .build()
            )

        val actionStripBuilder = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Prev")
                    .setOnClickListener {
                        MediaSessionBridge.skipPrev()
                        invalidate()
                    }
                    .build()
            )

        if (sessions.isNotEmpty()) {
            actionStripBuilder.addAction(
                Action.Builder()
                    .setTitle("Players (${sessions.size})")
                    .setOnClickListener {
                        screenManager.push(CarActivePlayersScreen(carContext))
                    }
                    .build()
            )
        }

        return PaneTemplate.Builder(paneBuilder.build())
            .setTitle("AA Visualizer")
            .setHeaderAction(Action.APP_ICON)
            .setActionStrip(actionStripBuilder.build())
            .build()
    }

    private fun buildArtworkCarIcon(artworkBytes: ByteArray?): CarIcon? {
        if (artworkBytes == null || artworkBytes.isEmpty()) return null
        val bmp = runCatching {
            BitmapFactory.decodeByteArray(artworkBytes, 0, artworkBytes.size)
        }.getOrNull() ?: return null
        return CarIcon.Builder(IconCompat.createWithBitmap(bmp)).build()
    }
}

class CarActivePlayersScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val sessions = MediaSessionBridge.activeSessionsList.value
        val activePkg = MediaSessionBridge.externalPlayback.value?.packageName

        val maxItems = runCatching {
            carContext.getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
        }.getOrDefault(6).coerceIn(3, 12)

        val listBuilder = ItemList.Builder()
        sessions.take(maxItems).forEach { session ->
            val marker = if (session.packageName == activePkg) " (Active)" else ""
            val rowBuilder = Row.Builder()
                .setTitle("${session.appLabel}$marker")
                .addText("${session.title} — ${session.status.label}")
                .setOnClickListener {
                    MediaSessionBridge.selectMediaApp(carContext, session.packageName)
                    screenManager.pop()
                }
            session.artworkBytes?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()?.let { bmp ->
                    rowBuilder.setImage(CarIcon.Builder(IconCompat.createWithBitmap(bmp)).build(), Row.IMAGE_TYPE_SMALL)
                }
            }
            listBuilder.addItem(rowBuilder.build())
        }

        return ListTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setTitle("Active Media Players")
            .setHeaderAction(Action.BACK)
            .build()
    }
}
