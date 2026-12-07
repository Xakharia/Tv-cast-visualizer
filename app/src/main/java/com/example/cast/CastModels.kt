package com.example.cast

import androidx.compose.runtime.Immutable
import com.example.model.AudioAnalysisFrame

@Immutable
data class ExternalDisplayTarget(
    val displayId: Int,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val refreshRateHz: Float,
    val isPresentationCategory: Boolean
) {
    val resolutionLabel: String
        get() = "${widthPx}×${heightPx} • ${refreshRateHz.toInt()}Hz"
}

@Immutable
data class AudioRouteOption(
    val id: Int,
    val label: String,
    val kind: Kind
) {
    enum class Kind {
        TV_HDMI,
        BLUETOOTH,
        PHONE_SPEAKER,
        WIRED_OR_USB
    }
}

@Immutable
data class TvCastState(
    val availableDisplays: List<ExternalDisplayTarget> = emptyList(),
    val activeDisplay: ExternalDisplayTarget? = null,
    val isCasting: Boolean = false,
    val isBackgroundCapable: Boolean = false,
    val isBackgroundPersistent: Boolean = false,
    val statusMessage: String? = null
)

/**
 * Timestamped frame ring buffer used to compensate for Bluetooth speaker audio latency
 * when casting the visualizer to a TV secondary display.
 *
 * Positive [delayMs] delays visualizer frames to match delayed Bluetooth audio output.
 */
class AnalysisLatencyBuffer(private val capacity: Int = 120) {
    private data class Entry(
        val timestampMs: Long,
        val frame: AudioAnalysisFrame
    )

    private val lock = Any()
    private val entries = ArrayDeque<Entry>(capacity)

    fun push(frame: AudioAnalysisFrame, nowMs: Long = frame.timestampMs) {
        synchronized(lock) {
            if (entries.size >= capacity) {
                entries.removeFirst()
            }
            entries.addLast(Entry(nowMs, frame))
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
        }
    }

    fun sampleAtDelay(delayMs: Int, nowMs: Long = System.currentTimeMillis()): AudioAnalysisFrame? {
        synchronized(lock) {
            if (entries.isEmpty()) return null
            if (delayMs <= 0) return entries.last().frame

            val targetTs = nowMs - delayMs.toLong()
            var candidate: AudioAnalysisFrame? = null
            for (entry in entries) {
                if (entry.timestampMs <= targetTs) {
                    candidate = entry.frame
                } else {
                    break
                }
            }
            return candidate ?: entries.first().frame
        }
    }
}
