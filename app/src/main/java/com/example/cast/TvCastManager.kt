package com.example.cast

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.WindowManager
import com.example.model.AudioAnalysisFrame
import com.example.model.LyricsUiState
import com.example.model.PlaybackMetadata
import com.example.model.VisualizerConfig
import com.example.service.AudioMonitorService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

class TvCastManager(
    private val appContext: Context,
    private val configFlow: StateFlow<VisualizerConfig>,
    private val playbackFlow: StateFlow<PlaybackMetadata>,
    private val lyricsFlow: StateFlow<LyricsUiState>,
    private val albumBitmapFlow: StateFlow<Bitmap?>,
    private val composeColorsFlow: StateFlow<Pair<androidx.compose.ui.graphics.Color?, androidx.compose.ui.graphics.Color?>>,
    private val delayedFrameProvider: (Int) -> AudioAnalysisFrame
) {
    private val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val mediaRouter = runCatching {
        appContext.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
    }.getOrNull()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _castState = MutableStateFlow(
        TvCastState(isBackgroundCapable = canDrawOverlayWindows())
    )
    val castState: StateFlow<TvCastState> = _castState.asStateFlow()

    private var activityRef: WeakReference<Activity>? = null
    private var presentation: TvVisualizerPresentation? = null
    private var activeDisplayId: Int? = null
    private var started = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            refreshDisplays()
        }

        override fun onDisplayChanged(displayId: Int) {
            refreshDisplays()
        }

        override fun onDisplayRemoved(displayId: Int) {
            if (activeDisplayId == displayId) {
                stopCastingInternal("TV display disconnected")
            }
            refreshDisplays()
        }
    }

    private val mediaRouterCallback = object : MediaRouter.SimpleCallback() {
        override fun onRoutePresentationDisplayChanged(router: MediaRouter?, info: MediaRouter.RouteInfo?) {
            refreshDisplays()
        }

        override fun onRouteSelected(router: MediaRouter?, type: Int, info: MediaRouter.RouteInfo?) {
            refreshDisplays()
        }

        override fun onRouteUnselected(router: MediaRouter?, type: Int, info: MediaRouter.RouteInfo?) {
            refreshDisplays()
        }
    }

    fun startMonitoring() {
        if (started) return
        started = true
        displayManager.registerDisplayListener(displayListener, mainHandler)
        runCatching {
            mediaRouter?.addCallback(
                MediaRouter.ROUTE_TYPE_LIVE_VIDEO,
                mediaRouterCallback
            )
        }
        refreshDisplays()
    }

    fun stopMonitoring() {
        if (!started) return
        started = false
        runCatching { displayManager.unregisterDisplayListener(displayListener) }
        runCatching { mediaRouter?.removeCallback(mediaRouterCallback) }
        stopCastingInternal(null)
    }

    fun attachActivity(activity: Activity) {
        activityRef = WeakReference(activity)
        refreshDisplays()
        val pendingId = activeDisplayId
        if (pendingId != null) {
            val canOverlay = canDrawOverlayWindows()
            val needsUpgrade = _castState.value.isCasting && !_castState.value.isBackgroundPersistent && canOverlay
            if (presentation?.isShowing != true || needsUpgrade) {
                findPresentationDisplayById(pendingId)?.let { showPresentationOn(it, activity) }
            }
        }
    }

    fun detachActivity(activity: Activity) {
        if (activityRef?.get() === activity) {
            // If running as a background overlay presentation, keep it alive when switching apps or rotating!
            if (_castState.value.isBackgroundPersistent && !activity.isFinishing) {
                activityRef = null
                return
            }
            if (_castState.value.isBackgroundPersistent && activity.isFinishing) {
                // Even if user closes MainActivity UI, keep background casting alive via AudioMonitorService
                activityRef = null
                return
            }
            if (activity.isFinishing) {
                stopCastingInternal(null)
                activityRef = null
            } else {
                dismissPresentationWindowOnly()
            }
        }
    }

    fun refreshDisplays() {
        val targets = queryExternalDisplays()
        val currentActive = _castState.value.activeDisplay?.let { prev ->
            targets.firstOrNull { it.displayId == prev.displayId }
        }
        val bgCapable = canDrawOverlayWindows()
        if (_castState.value.isCasting && currentActive == null) {
            stopCastingInternal("TV display disconnected")
            return
        }
        _castState.value = _castState.value.copy(
            availableDisplays = targets,
            activeDisplay = currentActive ?: _castState.value.activeDisplay,
            isBackgroundCapable = bgCapable
        )
    }

    fun startCasting(displayId: Int? = null): Boolean {
        refreshDisplays()
        val targets = _castState.value.availableDisplays
        val chosen = if (displayId != null) {
            targets.firstOrNull { it.displayId == displayId }
        } else {
            targets.firstOrNull()
        } ?: return false

        val display = findPresentationDisplayById(chosen.displayId) ?: return false
        ensureMonitorServiceRunning()
        return showPresentationOn(display, activityRef?.get())
    }

    fun stopCasting() {
        stopCastingInternal(null)
    }

    fun clearStatusMessage() {
        _castState.value = _castState.value.copy(statusMessage = null)
    }

    fun canDrawOverlayWindows(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(appContext)
    }

    private fun ensureMonitorServiceRunning() {
        val intent = Intent(appContext, AudioMonitorService::class.java).apply {
            action = AudioMonitorService.ACTION_START
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                appContext.startService(intent)
            }
        }
    }

    private fun showPresentationOn(display: Display, activity: Activity?): Boolean {
        dismissPresentationWindowOnly()
        val canOverlay = canDrawOverlayWindows()
        val hostContext: Context? = if (canOverlay) {
            AudioMonitorService.activeInstance ?: appContext
        } else {
            activity?.takeIf { !it.isFinishing && !it.isDestroyed }
        }

        if (hostContext == null) {
            _castState.value = _castState.value.copy(
                statusMessage = "Grant 'Display over other apps' or keep app open to start TV casting"
            )
            return false
        }

        return runCatching {
            val pres = TvVisualizerPresentation(
                outerContext = hostContext,
                display = display,
                configFlow = configFlow,
                playbackFlow = playbackFlow,
                lyricsFlow = lyricsFlow,
                albumBitmapFlow = albumBitmapFlow,
                albumColorsFlow = composeColorsFlow,
                delayedFrameProvider = delayedFrameProvider,
                useOverlayWindowType = canOverlay
            )
            if (canOverlay) {
                pres.window?.setType(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    } else {
                        @Suppress("DEPRECATION")
                        WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
                    }
                )
            }
            pres.setOnDismissListener {
                if (presentation === pres) {
                    presentation = null
                    if (activeDisplayId == display.displayId && activityRef?.get()?.isChangingConfigurations != true) {
                        val stillPresent = findPresentationDisplayById(display.displayId) != null
                        if (!stillPresent) {
                            stopCastingInternal("TV display disconnected")
                        }
                    }
                }
            }
            pres.show()
            presentation = pres
            activeDisplayId = display.displayId
            val target = toExternalDisplayTarget(display)
            AudioMonitorService.activeInstance?.updateCastStatus(isCasting = true, displayName = target.name)
            _castState.value = _castState.value.copy(
                activeDisplay = target,
                isCasting = true,
                isBackgroundCapable = canOverlay,
                isBackgroundPersistent = canOverlay,
                statusMessage = if (canOverlay) {
                    "Casting to ${target.name} (active in background)"
                } else {
                    "Casting to ${target.name} (foreground only — enable overlay for app switching)"
                }
            )
            true
        }.getOrElse { err ->
            Log.e("TvCastManager", "Failed to show TV Presentation: ${err.message}", err)
            _castState.value = _castState.value.copy(
                isCasting = false,
                isBackgroundPersistent = false,
                activeDisplay = null,
                statusMessage = "Could not start TV presentation: ${err.message}"
            )
            false
        }
    }

    private fun stopCastingInternal(message: String?) {
        activeDisplayId = null
        dismissPresentationWindowOnly()
        AudioMonitorService.activeInstance?.updateCastStatus(isCasting = false, displayName = null)
        _castState.value = _castState.value.copy(
            isCasting = false,
            isBackgroundPersistent = false,
            activeDisplay = null,
            statusMessage = message
        )
    }

    private fun dismissPresentationWindowOnly() {
        val current = presentation
        presentation = null
        if (current != null) {
            runCatching {
                if (current.isShowing) current.dismiss()
            }
        }
    }

    private fun queryExternalDisplays(): List<ExternalDisplayTarget> {
        val presDisplays = displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .orEmpty()
            .filter { it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF }
        val routeDisplay = runCatching {
            mediaRouter?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)?.presentationDisplay
        }.getOrNull()

        val byId = LinkedHashMap<Int, ExternalDisplayTarget>()
        for (d in presDisplays) {
            byId[d.displayId] = toExternalDisplayTarget(d)
        }
        if (routeDisplay != null &&
            routeDisplay.displayId != Display.DEFAULT_DISPLAY &&
            routeDisplay.state != Display.STATE_OFF &&
            !byId.containsKey(routeDisplay.displayId)
        ) {
            byId[routeDisplay.displayId] = toExternalDisplayTarget(routeDisplay)
        }
        return byId.values.toList()
    }

    private fun findPresentationDisplayById(displayId: Int): Display? {
        val pres = displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .orEmpty()
            .firstOrNull { it.displayId == displayId }
        if (pres != null) return pres
        val routeDisp = runCatching {
            mediaRouter?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)?.presentationDisplay
        }.getOrNull()
        if (routeDisp?.displayId == displayId) return routeDisp
        return displayManager.getDisplay(displayId)
            ?.takeIf { it.displayId != Display.DEFAULT_DISPLAY && (it.flags and Display.FLAG_PRESENTATION) != 0 }
    }

    @Suppress("DEPRECATION")
    private fun toExternalDisplayTarget(display: Display): ExternalDisplayTarget {
        val widthPx: Int
        val heightPx: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val mode = display.mode
            widthPx = mode.physicalWidth
            heightPx = mode.physicalHeight
        } else {
            val pt = Point()
            display.getRealSize(pt)
            widthPx = pt.x
            heightPx = pt.y
        }
        val name = display.name?.takeIf { it.isNotBlank() } ?: "External TV Display"
        return ExternalDisplayTarget(
            displayId = display.displayId,
            name = name,
            widthPx = widthPx,
            heightPx = heightPx,
            refreshRateHz = display.refreshRate,
            isPresentationCategory = true
        )
    }
}
