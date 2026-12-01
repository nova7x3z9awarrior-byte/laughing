package com.nexaplay.video.playback

import android.os.Handler
import android.os.SystemClock

/**
 * Coordinates all seek requests (timeline drag, swipe seek, double-tap, +/- buttons, A-B loop)
 * so that:
 * 1. The latest requested target always takes priority (monotonically sequenced).
 * 2. Rapid consecutive seeks (scrubber drag / rapid taps) are coalesced instead of flooding LibVLC's input thread.
 * 3. Stale TimeChanged events from superseded seeks cannot pull the displayed progress backward.
 */
class SeekCoordinator(
    private val handler: Handler,
    private val dispatchSeek: (targetMs: Long, fast: Boolean) -> Unit,
    private val onUiTargetChanged: (targetMs: Long) -> Unit
) {
    private var seekSequence = 0L
    private var latestRequestedMs = -1L
    private var lastDispatchedMs = -1L
    private var lastDispatchElapsedMs = 0L
    private var ignoreStaleUntilElapsedMs = 0L
    private var pendingFastSeek = true
    private var isScrubbing = false

    private val coalescedRunnable = Runnable {
        val target = latestRequestedMs
        if (target >= 0L) {
            performDispatch(target, pendingFastSeek)
        }
    }

    fun reset() {
        handler.removeCallbacks(coalescedRunnable)
        seekSequence++
        latestRequestedMs = -1L
        lastDispatchedMs = -1L
        lastDispatchElapsedMs = 0L
        ignoreStaleUntilElapsedMs = 0L
        isScrubbing = false
    }

    fun beginScrub() {
        isScrubbing = true
    }

    fun endScrub(finalPositionMs: Long, durationMs: Long) {
        isScrubbing = false
        requestSeekImmediate(finalPositionMs, durationMs, fast = false)
    }

    fun currentBasePosition(playerTimeMs: Long): Long {
        val now = SystemClock.elapsedRealtime()
        return if (latestRequestedMs >= 0L && now < ignoreStaleUntilElapsedMs) {
            latestRequestedMs
        } else {
            playerTimeMs.coerceAtLeast(0L)
        }
    }

    fun requestSeekCoalesced(rawTargetMs: Long, durationMs: Long, fast: Boolean = true) {
        val clamped = clampTarget(rawTargetMs, durationMs)
        seekSequence++
        latestRequestedMs = clamped
        pendingFastSeek = fast
        ignoreStaleUntilElapsedMs = SystemClock.elapsedRealtime() + 850L
        onUiTargetChanged(clamped)

        val now = SystemClock.elapsedRealtime()
        val elapsedSinceDispatch = now - lastDispatchElapsedMs
        handler.removeCallbacks(coalescedRunnable)
        if (elapsedSinceDispatch >= 70L) {
            performDispatch(clamped, fast)
        } else {
            handler.postDelayed(coalescedRunnable, 70L - elapsedSinceDispatch)
        }
    }

    fun requestSeekImmediate(rawTargetMs: Long, durationMs: Long, fast: Boolean = true) {
        val clamped = clampTarget(rawTargetMs, durationMs)
        seekSequence++
        latestRequestedMs = clamped
        pendingFastSeek = fast
        ignoreStaleUntilElapsedMs = SystemClock.elapsedRealtime() + 900L
        handler.removeCallbacks(coalescedRunnable)
        onUiTargetChanged(clamped)
        performDispatch(clamped, fast)
    }

    fun shouldIgnoreTimeChanged(reportedTimeMs: Long): Boolean {
        if (isScrubbing) return true
        val now = SystemClock.elapsedRealtime()
        if (now < ignoreStaleUntilElapsedMs && latestRequestedMs >= 0L) {
            val delta = kotlin.math.abs(reportedTimeMs - latestRequestedMs)
            if (delta <= 1400L) {
                // Seek converged at destination
                ignoreStaleUntilElapsedMs = 0L
                return false
            }
            return true
        }
        return false
    }

    private fun performDispatch(targetMs: Long, fast: Boolean) {
        lastDispatchedMs = targetMs
        lastDispatchElapsedMs = SystemClock.elapsedRealtime()
        ignoreStaleUntilElapsedMs = lastDispatchElapsedMs + 900L
        dispatchSeek(targetMs, fast)
    }

    private fun clampTarget(rawMs: Long, durationMs: Long): Long {
        if (rawMs <= 0L) return 0L
        if (durationMs <= 0L) return rawMs
        val maxSafe = (durationMs - 200L).coerceAtLeast(0L)
        return rawMs.coerceIn(0L, maxSafe)
    }
}
