package com.example.auto

import android.app.PendingIntent
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaDescription
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Bundle
import android.service.media.MediaBrowserService
import com.example.AAVisualizerApp
import com.example.MainActivity
import com.example.audio.LocalAudioLibrary
import com.example.model.AudioInputSource
import com.example.model.PlaybackMetadata
import com.example.model.PlaybackStatus
import com.example.service.MediaSessionBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Android Auto MediaBrowserService integration.
 * Allows Android Auto (including sideloaded / Unknown Sources builds) to discover AA Visualizer
 * in the car launcher, mirror external music players, browse and play local audio files,
 * and forward transport controls.
 */
class AAVisualizerMediaBrowserService : MediaBrowserService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSession
    private lateinit var app: AAVisualizerApp

    override fun onCreate() {
        super.onCreate()
        app = applicationContext as AAVisualizerApp

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession(this, "AAVisualizerMediaSession").apply {
            setSessionActivity(sessionActivity)
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (isLocalPlayerActive()) {
                        app.container.builtinPlayer.togglePlayPause()
                    } else {
                        MediaSessionBridge.togglePlayPause()
                    }
                }

                override fun onPause() {
                    if (isLocalPlayerActive()) {
                        app.container.builtinPlayer.pause()
                    } else {
                        MediaSessionBridge.togglePlayPause()
                    }
                }

                override fun onSkipToNext() {
                    if (isLocalPlayerActive()) {
                        val next = LocalAudioLibrary.nextTrack(
                            this@AAVisualizerMediaBrowserService,
                            app.container.builtinPlayer.currentUri
                        )
                        if (next != null) {
                            playLocalTrackUri(Uri.parse(next.uriString))
                        }
                    } else {
                        MediaSessionBridge.skipNext()
                    }
                }

                override fun onSkipToPrevious() {
                    if (isLocalPlayerActive()) {
                        val prev = LocalAudioLibrary.previousTrack(
                            this@AAVisualizerMediaBrowserService,
                            app.container.builtinPlayer.currentUri
                        )
                        if (prev != null) {
                            playLocalTrackUri(Uri.parse(prev.uriString))
                        }
                    } else {
                        MediaSessionBridge.skipPrev()
                    }
                }

                override fun onSeekTo(pos: Long) {
                    if (isLocalPlayerActive()) {
                        app.container.builtinPlayer.seekTo(pos)
                    } else {
                        MediaSessionBridge.seekTo(pos)
                    }
                }

                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                    when {
                        mediaId == MEDIA_NOW_PLAYING -> onPlay()
                        mediaId == MEDIA_OPEN_PHONE_APP -> {
                            runCatching {
                                startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                        mediaId?.startsWith(PREFIX_SESSION) == true -> {
                            val pkg = mediaId.removePrefix(PREFIX_SESSION)
                            MediaSessionBridge.selectMediaApp(this@AAVisualizerMediaBrowserService, pkg)
                            onPlay()
                        }
                        mediaId?.startsWith(PREFIX_LOCAL) == true -> {
                            val uriStr = mediaId.removePrefix(PREFIX_LOCAL)
                            runCatching { Uri.parse(uriStr) }.getOrNull()?.let { uri ->
                                playLocalTrackUri(uri)
                            }
                        }
                        else -> onPlay()
                    }
                }
            })
            isActive = true
        }
        sessionToken = mediaSession.sessionToken

        scope.launch {
            MediaSessionBridge.pollActiveSessions(this@AAVisualizerMediaBrowserService)
            app.container.currentPlayback.collectLatest { meta ->
                syncSessionWithPlayback(meta)
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        runCatching {
            mediaSession.isActive = false
            mediaSession.release()
        }
        super.onDestroy()
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?
    ): BrowserRoot {
        return BrowserRoot(ROOT_ID, null)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowser.MediaItem>>
    ) {
        val meta = app.container.currentPlayback.value
        val items = mutableListOf<MediaBrowser.MediaItem>()

        when (parentId) {
            ROOT_ID -> {
                items.add(
                    MediaBrowser.MediaItem(
                        MediaDescription.Builder()
                            .setMediaId(NODE_EXTERNAL_MIRROR)
                            .setTitle("Now Playing")
                            .setSubtitle(meta.title)
                            .build(),
                        MediaBrowser.MediaItem.FLAG_BROWSABLE
                    )
                )
                items.add(
                    MediaBrowser.MediaItem(
                        MediaDescription.Builder()
                            .setMediaId(NODE_SESSIONS)
                            .setTitle("Media Sessions")
                            .setSubtitle("Mirror & control external music apps")
                            .build(),
                        MediaBrowser.MediaItem.FLAG_BROWSABLE
                    )
                )
                val localCount = LocalAudioLibrary.listTracks(this).size
                items.add(
                    MediaBrowser.MediaItem(
                        MediaDescription.Builder()
                            .setMediaId(NODE_LOCAL_AUDIO)
                            .setTitle("Local Audio")
                            .setSubtitle(
                                if (localCount > 0) "$localCount track${if (localCount == 1) "" else "s"} on phone"
                                else "Add local audio files on phone"
                            )
                            .build(),
                        MediaBrowser.MediaItem.FLAG_BROWSABLE
                    )
                )
            }
            NODE_EXTERNAL_MIRROR -> {
                val descBuilder = MediaDescription.Builder()
                    .setMediaId(MEDIA_NOW_PLAYING)
                    .setTitle(meta.title)
                    .setSubtitle(meta.artist.ifBlank { meta.appLabel })
                    .setDescription("${meta.appLabel} • ${meta.status.label}")
                meta.artworkBytes?.let { bytes ->
                    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
                        .getOrNull()
                        ?.let { descBuilder.setIconBitmap(it) }
                }
                items.add(
                    MediaBrowser.MediaItem(
                        descBuilder.build(),
                        MediaBrowser.MediaItem.FLAG_PLAYABLE
                    )
                )
            }
            NODE_SESSIONS -> {
                val sessions = MediaSessionBridge.activeSessionsList.value
                if (sessions.isEmpty()) {
                    items.add(
                        MediaBrowser.MediaItem(
                            MediaDescription.Builder()
                                .setMediaId(MEDIA_OPEN_PHONE_APP)
                                .setTitle("No External Player Detected")
                                .setSubtitle("Start Spotify, YouTube Music, or Poweramp on your phone")
                                .build(),
                            MediaBrowser.MediaItem.FLAG_PLAYABLE
                        )
                    )
                } else {
                    sessions.take(15).forEach { session ->
                        val descBuilder = MediaDescription.Builder()
                            .setMediaId("$PREFIX_SESSION${session.packageName}")
                            .setTitle(session.appLabel)
                            .setSubtitle("${session.title} — ${session.status.label}")
                        session.artworkBytes?.let { bytes ->
                            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
                                .getOrNull()
                                ?.let { descBuilder.setIconBitmap(it) }
                        }
                        items.add(
                            MediaBrowser.MediaItem(
                                descBuilder.build(),
                                MediaBrowser.MediaItem.FLAG_PLAYABLE
                            )
                        )
                    }
                }
            }
            NODE_LOCAL_AUDIO -> {
                val tracks = LocalAudioLibrary.listTracks(this)
                if (tracks.isEmpty()) {
                    items.add(
                        MediaBrowser.MediaItem(
                            MediaDescription.Builder()
                                .setMediaId(MEDIA_OPEN_PHONE_APP)
                                .setTitle("No Local Tracks Added")
                                .setSubtitle("Open AA Visualizer on your phone and add local audio files")
                                .build(),
                            MediaBrowser.MediaItem.FLAG_PLAYABLE
                        )
                    )
                } else {
                    tracks.take(60).forEach { track ->
                        items.add(
                            MediaBrowser.MediaItem(
                                MediaDescription.Builder()
                                    .setMediaId("$PREFIX_LOCAL${track.uriString}")
                                    .setTitle(track.title)
                                    .setSubtitle(track.artist)
                                    .setDescription(track.album)
                                    .build(),
                                MediaBrowser.MediaItem.FLAG_PLAYABLE
                            )
                        )
                    }
                }
            }
        }

        result.sendResult(items)
    }

    private fun playLocalTrackUri(uri: Uri) {
        scope.launch {
            app.container.repository.setAudioInputSource(AudioInputSource.LOCAL_FILE)
            app.container.analysisEngine.switchSource(AudioInputSource.LOCAL_FILE)
            app.container.builtinPlayer.playLocalFile(uri)
            notifyChildrenChanged(NODE_LOCAL_AUDIO)
            notifyChildrenChanged(NODE_EXTERNAL_MIRROR)
        }
    }

    private fun isLocalPlayerActive(): Boolean {
        return app.container.analysisEngine.activeSource.value == AudioInputSource.LOCAL_FILE ||
            app.container.currentPlayback.value.packageName == packageName
    }

    private fun syncSessionWithPlayback(meta: PlaybackMetadata) {
        val pbState = when (meta.status) {
            PlaybackStatus.PLAYING -> PlaybackState.STATE_PLAYING
            PlaybackStatus.PAUSED -> PlaybackState.STATE_PAUSED
            PlaybackStatus.STOPPED -> PlaybackState.STATE_STOPPED
            PlaybackStatus.IDLE -> PlaybackState.STATE_PAUSED
        }

        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_PLAY_FROM_MEDIA_ID

        mediaSession.setPlaybackState(
            PlaybackState.Builder()
                .setActions(actions)
                .setState(pbState, meta.positionMs, if (meta.isPlaying) 1.0f else 0f)
                .build()
        )

        val metaBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, meta.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, meta.artist.ifBlank { meta.appLabel })
            .putString(MediaMetadata.METADATA_KEY_ALBUM, meta.album)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, meta.durationMs)

        meta.artworkBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
                .getOrNull()
                ?.let { bmp ->
                    metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
                    metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, bmp)
                }
        }

        mediaSession.setMetadata(metaBuilder.build())
    }

    companion object {
        private const val ROOT_ID = "aa_visualizer_root"
        private const val NODE_EXTERNAL_MIRROR = "node_now_playing"
        private const val NODE_SESSIONS = "node_sessions"
        private const val NODE_LOCAL_AUDIO = "node_local_audio"
        private const val MEDIA_NOW_PLAYING = "media_now_playing"
        private const val MEDIA_OPEN_PHONE_APP = "media_open_phone_app"
        private const val PREFIX_SESSION = "session:"
        private const val PREFIX_LOCAL = "local:"
    }
}
