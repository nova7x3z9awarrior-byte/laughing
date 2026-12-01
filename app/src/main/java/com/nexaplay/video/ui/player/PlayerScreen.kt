package com.nexaplay.video.ui.player

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nexaplay.video.data.model.DecoderMode
import com.nexaplay.video.data.prefs.PlayerStripAction
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.prefs.SettingsSnapshot
import com.nexaplay.video.data.prefs.ThemeResolver
import com.nexaplay.video.playback.NexaPlayerController
import com.nexaplay.video.playback.PlayerUiState
import com.nexaplay.video.ui.components.NexaSlimSlider
import com.nexaplay.video.ui.components.PlaylistPickerDialog
import com.nexaplay.video.ui.theme.NexaThemeTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.videolan.libvlc.util.VLCVideoLayout
import kotlin.math.abs

private enum class GestureAxis { NONE, BRIGHTNESS, VOLUME, SEEK }

@Composable
fun PlayerScreen(
    controller: NexaPlayerController,
    state: PlayerUiState,
    settings: SettingsSnapshot,
    prefs: PrefsRepository,
    isInPip: Boolean,
    brightnessPercent: Int,
    volumePercent: Int,
    onAdjustBrightness: (Float) -> Int,
    onAdjustVolume: (Float) -> Int,
    onControlsVisibilityChanged: (Boolean) -> Unit,
    onToggleOrientation: () -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    val playerTheme = NexaThemeTokens.playerTheme
    val view = LocalView.current
    val density = LocalDensity.current

    val accent = ThemeResolver.parseHexColor(playerTheme.progressBarHex) ?: colors.playbackAccent
    val seekColor = ThemeResolver.parseHexColor(playerTheme.seekIndicatorHex) ?: accent
    val iconColor = ThemeResolver.parseHexColor(playerTheme.buttonIconHex) ?: Color.White
    val panelAlpha = playerTheme.panelOpacity

    var surfaceSize by remember { mutableStateOf(IntSize(1, 1)) }
    var controlsVisible by remember { mutableStateOf(settings.showControlsOnStart) }
    var stripExpanded by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var unlockButtonVisible by remember { mutableStateOf(false) }
    var showRemaining by remember(settings.showRemainingTime) { mutableStateOf(settings.showRemainingTime) }
    var activePanel by remember { mutableStateOf(ActivePlayerPanel.NONE) }
    var showPlaylistPicker by remember { mutableStateOf(false) }

    // Compact Gesture HUD states
    var compactBrightnessText by remember { mutableStateOf<String?>(null) }
    var compactVolumeText by remember { mutableStateOf<String?>(null) }
    var seekHudText by remember { mutableStateOf<Pair<String, String>?>(null) }
    var doubleTapHudText by remember { mutableStateOf<String?>(null) }
    var tempSpeedActive by remember { mutableStateOf(false) }
    var hudClearNonce by remember { mutableIntStateOf(0) }

    // Scrubbing state
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableLongStateOf(0L) }

    if (activePanel != ActivePlayerPanel.NONE) {
        BackHandler {
            activePanel = ActivePlayerPanel.NONE
        }
    }

    // Sync system bars whenever overlay visibility changes
    LaunchedEffect(controlsVisible, isInPip, isLocked, activePanel) {
        onControlsVisibilityChanged(controlsVisible && !isInPip && !isLocked && activePanel == ActivePlayerPanel.NONE)
    }

    // Pause/Resume auto visibility rules
    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying && settings.showControlsWhenPaused && !isLocked && !isInPip && activePanel == ActivePlayerPanel.NONE) {
            controlsVisible = true
        } else if (state.isPlaying && settings.hideControlsWhenResumed && !isScrubbing) {
            controlsVisible = false
        }
    }

    val gestureScope = rememberCoroutineScope()
    val touchSlopPx = with(density) { settings.gestureThresholdDp.dp.toPx() }
    val currentIsLocked by rememberUpdatedState(isLocked)
    val currentSettings by rememberUpdatedState(settings)
    val currentState by rememberUpdatedState(state)
    val currentSurfaceSize by rememberUpdatedState(surfaceSize)
    val currentControlsVisible by rememberUpdatedState(controlsVisible)
    val currentStripExpanded by rememberUpdatedState(stripExpanded)
    val currentOnAdjustBrightness by rememberUpdatedState(onAdjustBrightness)
    val currentOnAdjustVolume by rememberUpdatedState(onAdjustVolume)

    // Auto-hide timer for controls (also collapses expanded strip when hiding)
    LaunchedEffect(controlsVisible, state.isPlaying, isScrubbing, activePanel, stripExpanded, settings.autoHideMs) {
        if (controlsVisible && state.isPlaying && settings.autoHideControls && !isScrubbing && activePanel == ActivePlayerPanel.NONE) {
            delay(settings.autoHideMs.toLong())
            controlsVisible = false
            stripExpanded = false
        }
    }

    // Auto-hide gesture HUDs
    LaunchedEffect(hudClearNonce) {
        if (hudClearNonce > 0) {
            delay(950L)
            compactBrightnessText = null
            compactVolumeText = null
            seekHudText = null
            doubleTapHudText = null
        }
    }

    // Auto-hide unlock pill
    LaunchedEffect(unlockButtonVisible, isLocked) {
        if (unlockButtonVisible && isLocked) {
            delay(2800L)
            unlockButtonVisible = false
        }
    }

    // Auto-dismiss transient status banner
    LaunchedEffect(state.statusBanner) {
        if (state.statusBanner != null) {
            delay(2200L)
            controller.clearBanners()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { surfaceSize = it }
    ) {
        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).also { layout ->
                    controller.attachVideoLayout(layout)
                }
            },
            update = { layout ->
                layout.scaleX = if (state.isMirrored) -1f else 1f
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("player_video_surface")
        )

        // Unified Gesture Detection Layer (disabled when in PiP)
        if (!isInPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var lastTapTimeMs = 0L
                        var lastTapPos = Offset.Zero
                        var pendingSingleTapJob: Job? = null

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            var axis = GestureAxis.NONE
                            var isPinching = false
                            var longPressTriggered = false
                            var movedPastSlop = false
                            var totalDx = 0f
                            var totalDy = 0f
                            var seekBaseMs = 0L
                            var lastSeekTargetMs = 0L
                            var prevPinchDist = 0f

                            val longPressJob = gestureScope.launch {
                                delay(viewConfiguration.longPressTimeoutMillis)
                                if (!movedPastSlop && !isPinching && !currentIsLocked && currentSettings.gestureLongPressSpeed) {
                                    longPressTriggered = true
                                    tempSpeedActive = true
                                    controller.setTemporarySpeed(currentSettings.longPressSpeedValue)
                                    if (currentSettings.hapticFeedback) {
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    }
                                }
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    longPressJob.cancel()
                                    if (!currentIsLocked && currentSettings.gesturePinchZoom) {
                                        val dist = (pressed[0].position - pressed[1].position).getDistance()
                                        if (!isPinching) {
                                            isPinching = true
                                            prevPinchDist = dist
                                        } else if (prevPinchDist > 12f) {
                                            val zoom = dist / prevPinchDist
                                            if (abs(zoom - 1f) > 0.008f) {
                                                controller.setZoomScale(currentState.zoomScale * zoom)
                                                prevPinchDist = dist
                                            }
                                        }
                                    }
                                    pressed.forEach { it.consume() }
                                    continue
                                }

                                val change = pressed[0]
                                if (!isPinching && !longPressTriggered) {
                                    val delta = change.position - change.previousPosition
                                    totalDx += delta.x
                                    totalDy += delta.y

                                    val h = currentSurfaceSize.height.toFloat().coerceAtLeast(1f)
                                    val w = currentSurfaceSize.width.toFloat().coerceAtLeast(1f)

                                    if (!movedPastSlop && (abs(totalDx) > touchSlopPx || abs(totalDy) > touchSlopPx)) {
                                        movedPastSlop = true
                                        longPressJob.cancel()
                                        if (!currentIsLocked) {
                                            axis = if (abs(totalDx) > abs(totalDy) * 1.15f) {
                                                if (currentSettings.gestureSwipeSeek) {
                                                    seekBaseMs = controller.seekCoordinator.currentBasePosition(currentState.positionMs)
                                                    lastSeekTargetMs = seekBaseMs
                                                    GestureAxis.SEEK
                                                } else {
                                                    GestureAxis.NONE
                                                }
                                            } else if (abs(totalDy) > abs(totalDx) * 1.15f) {
                                                val isLeft = startPos.x < w / 2f
                                                val targetIsBright = (isLeft && currentSettings.brightnessSide == 0) || (!isLeft && currentSettings.brightnessSide == 1)
                                                when {
                                                    targetIsBright && currentSettings.gestureBrightness -> GestureAxis.BRIGHTNESS
                                                    !targetIsBright && currentSettings.gestureVolume -> GestureAxis.VOLUME
                                                    else -> GestureAxis.NONE
                                                }
                                            } else {
                                                GestureAxis.NONE
                                            }
                                        }
                                    }

                                    if (axis != GestureAxis.NONE && !currentIsLocked) {
                                        change.consume()
                                        when (axis) {
                                            GestureAxis.BRIGHTNESS -> {
                                                val deltaNorm = (-delta.y / h) * currentSettings.brightnessSensitivity
                                                val pct = currentOnAdjustBrightness(deltaNorm)
                                                compactVolumeText = null
                                                compactBrightnessText = "$pct%"
                                                hudClearNonce++
                                            }
                                            GestureAxis.VOLUME -> {
                                                val deltaNorm = (-delta.y / h) * currentSettings.volumeSensitivity
                                                val pct = currentOnAdjustVolume(deltaNorm)
                                                compactBrightnessText = null
                                                compactVolumeText = "$pct%"
                                                hudClearNonce++
                                            }
                                            GestureAxis.SEEK -> {
                                                val dur = currentState.durationMs
                                                if (dur > 0L) {
                                                    val deltaMs = ((totalDx / w) * currentSettings.swipeSeekSpanSec * 1000f).toLong()
                                                    val target = (seekBaseMs + deltaMs).coerceIn(0L, dur)
                                                    lastSeekTargetMs = target
                                                    controller.seekScrubTo(target)
                                                    val diffSec = (target - seekBaseMs) / 1000L
                                                    val sign = if (diffSec >= 0) "+" else ""
                                                    seekHudText = NexaPlayerController.formatMs(target) to "${sign}${diffSec}s"
                                                    hudClearNonce++
                                                }
                                            }
                                            GestureAxis.NONE -> {}
                                        }
                                    }
                                }
                            }

                            longPressJob.cancel()
                            if (tempSpeedActive) {
                                tempSpeedActive = false
                                controller.setTemporarySpeed(null)
                            }
                            if (axis == GestureAxis.SEEK && currentState.durationMs > 0L) {
                                controller.seekCoordinator.requestSeekImmediate(lastSeekTargetMs, currentState.durationMs, fast = false)
                            }
                            if (axis != GestureAxis.NONE) {
                                hudClearNonce++
                            } else if (!movedPastSlop && !isPinching && !longPressTriggered) {
                                val now = System.currentTimeMillis()
                                if (currentIsLocked) {
                                    pendingSingleTapJob?.cancel()
                                    unlockButtonVisible = !unlockButtonVisible
                                } else if (!currentSettings.gestureDoubleTap) {
                                    pendingSingleTapJob?.cancel()
                                    if (currentControlsVisible && currentStripExpanded) {
                                        stripExpanded = false
                                    } else if (currentSettings.gestureTap) {
                                        controlsVisible = if (currentControlsVisible && currentSettings.tapToHideControls) false
                                        else if (!currentControlsVisible && currentSettings.tapToShowControls) true
                                        else currentControlsVisible
                                        if (!controlsVisible) stripExpanded = false
                                    }
                                } else {
                                    val tapDist = (startPos - lastTapPos).getDistance()
                                    val isDoubleTap = (now - lastTapTimeMs) <= viewConfiguration.doubleTapTimeoutMillis && tapDist < touchSlopPx * 5f
                                    if (isDoubleTap) {
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = null
                                        lastTapTimeMs = 0L
                                        val w = currentSurfaceSize.width.toFloat().coerceAtLeast(1f)
                                        val xFrac = startPos.x / w
                                        val deltaMs = currentSettings.defaultSeekSec * 1000L
                                        when {
                                            xFrac < 0.34f -> {
                                                controller.seekRelative(-deltaMs)
                                                doubleTapHudText = "-${currentSettings.defaultSeekSec}s"
                                                hudClearNonce++
                                            }
                                            xFrac > 0.66f -> {
                                                controller.seekRelative(deltaMs)
                                                doubleTapHudText = "+${currentSettings.defaultSeekSec}s"
                                                hudClearNonce++
                                            }
                                            else -> {
                                                controller.togglePlayPause()
                                                doubleTapHudText = if (currentState.isPlaying) "Paused" else "Playing"
                                                hudClearNonce++
                                            }
                                        }
                                        if (currentSettings.hapticFeedback) {
                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        }
                                    } else {
                                        lastTapTimeMs = now
                                        lastTapPos = startPos
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = gestureScope.launch {
                                            delay(viewConfiguration.doubleTapTimeoutMillis)
                                            if (!currentIsLocked) {
                                                if (currentControlsVisible && currentStripExpanded) {
                                                    stripExpanded = false
                                                } else if (currentSettings.gestureTap) {
                                                    controlsVisible = if (currentControlsVisible && currentSettings.tapToHideControls) false
                                                    else if (!currentControlsVisible && currentSettings.tapToShowControls) true
                                                    else currentControlsVisible
                                                    if (!controlsVisible) stripExpanded = false
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
            )
        }

        // Buffering / Vault Decryption Indicator
        if (state.isBuffering || state.isPreparingVault) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(44.dp))
                if (state.isPreparingVault) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Decrypting Private Video...", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Instant Brightness / Volume / Seek / DoubleTap HUDs (no animations)
        if (compactBrightnessText != null && !isInPip) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 42.dp)
                    .testTag("compact_brightness_hud")
            ) {
                CompactIconPercentHud(
                    icon = Icons.Filled.BrightnessHigh,
                    percentText = compactBrightnessText ?: "$brightnessPercent%",
                    accentColor = seekColor
                )
            }
        }

        if (compactVolumeText != null && !isInPip) {
            val pctNum = compactVolumeText?.removeSuffix("%")?.toIntOrNull() ?: volumePercent
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 42.dp)
                    .testTag("compact_volume_hud")
            ) {
                CompactIconPercentHud(
                    icon = if (pctNum == 0) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    percentText = compactVolumeText ?: "$volumePercent%",
                    accentColor = seekColor
                )
            }
        }

        if (seekHudText != null && !isInPip) {
            seekHudText?.let { (target, delta) ->
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, seekColor.copy(alpha = 0.6f)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(target, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(delta, style = MaterialTheme.typography.labelLarge, color = seekColor)
                    }
                }
            }
        }

        if (doubleTapHudText != null && !isInPip) {
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = doubleTapHudText ?: "",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        if (tempSpeedActive && !isInPip) {
            Surface(
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp)
            ) {
                Text(
                    text = "${settings.longPressSpeedValue}x Speed >>",
                    color = accent,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Transient Status / Error Banner
        val banner = state.errorBanner ?: state.statusBanner
        if (banner != null && !isInPip) {
            Surface(
                color = if (state.errorBanner != null) colors.errorDelete.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (controlsVisible) 118.dp else 36.dp, start = 20.dp, end = 20.dp)
            ) {
                Text(
                    text = banner,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // Locked Screen Unlock Button (stays in exact same bottom corner as Lock button)
        if (isLocked && unlockButtonVisible && !isInPip) {
            val verticalPadDp = playerTheme.bottomControlsVerticalPaddingDp.coerceIn(2, 28).dp
            val lockIconDp = playerTheme.lockButtonSizeDp.coerceIn(18, 36).dp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 14.dp, vertical = verticalPadDp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (playerTheme.swapBottomSideTools) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    IconButton(
                        onClick = {
                            isLocked = false
                            unlockButtonVisible = false
                            controlsVisible = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_unlock_button")
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, accent),
                            modifier = Modifier.size((playerTheme.lockButtonSizeDp + 16).coerceIn(34, 46).dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.LockOpen,
                                    contentDescription = "Unlock screen",
                                    tint = accent,
                                    modifier = Modifier.size(lockIconDp)
                                )
                            }
                        }
                    }
                    if (!playerTheme.swapBottomSideTools) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Main Player Control Overlay (Instant Show/Hide — Zero Animations)
        if (controlsVisible && !isInPip && !isLocked && activePanel == ActivePlayerPanel.NONE) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Scrim + Top Bar + Expandable Strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = panelAlpha), Color.Transparent)
                            )
                        )
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(48.dp).testTag("player_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = iconColor)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.currentVideo?.displayTitle(settings.showFileExtensions) ?: "Nexa Player",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.queueSize > 1) {
                                Text(
                                    text = "Queue ${state.queueIndex + 1} / ${state.queueSize}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }
                        IconButton(
                            onClick = { activePanel = ActivePlayerPanel.AUDIO_TRACK },
                            modifier = Modifier.size(44.dp).testTag("player_audio_button")
                        ) {
                            Icon(Icons.Filled.Audiotrack, contentDescription = "Audio Track", tint = iconColor)
                        }
                        IconButton(
                            onClick = { activePanel = ActivePlayerPanel.QUEUE },
                            modifier = Modifier.size(44.dp).testTag("player_queue_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Queue", tint = iconColor)
                        }
                        IconButton(
                            onClick = onToggleOrientation,
                            modifier = Modifier.size(44.dp).testTag("player_rotate_button")
                        ) {
                            Icon(Icons.Filled.ScreenRotation, contentDescription = "Rotate screen", tint = iconColor)
                        }
                        IconButton(
                            onClick = { activePanel = ActivePlayerPanel.MORE_MENU },
                            modifier = Modifier.size(44.dp).testTag("player_more_button")
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = iconColor)
                        }
                    }

                    // Expandable Circular Control Strip directly below Title Bar (tap arrow OR swipe right/left)
                    val pinnedActions = remember(playerTheme.pinnedStripActions, playerTheme.pinnedStripCount) {
                        val mapped = playerTheme.pinnedStripActions.mapNotNull { PlayerStripAction.fromId(it) }.distinct()
                        val base = if (mapped.isNotEmpty()) mapped else PlayerStripAction.DEFAULT_PINNED.mapNotNull { PlayerStripAction.fromId(it) }
                        base.take(playerTheme.pinnedStripCount.coerceIn(3, 4))
                    }
                    val allStripActions = remember(pinnedActions) {
                        (pinnedActions + PlayerStripAction.entries.filter { it !in pinnedActions })
                    }
                    val visibleStripActions = if (stripExpanded) allStripActions else pinnedActions

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var totalDx = 0f
                                    var switched = false
                                    while (true) {
                                        val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                        val active = ev.changes.firstOrNull { it.pressed } ?: break
                                        totalDx += (active.position.x - active.previousPosition.x)
                                        if (!switched) {
                                            if (totalDx > 26f) {
                                                stripExpanded = true
                                                switched = true
                                            } else if (totalDx < -26f) {
                                                stripExpanded = false
                                                switched = true
                                            }
                                        }
                                    }
                                }
                            }
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleStripActions.forEach { action ->
                            StripActionCircle(
                                action = action,
                                state = state,
                                accentColor = accent,
                                iconColor = iconColor,
                                onTrigger = { act ->
                                    when (act) {
                                        PlayerStripAction.SPEED -> activePanel = ActivePlayerPanel.SPEED
                                        PlayerStripAction.SUBTITLES -> activePanel = ActivePlayerPanel.SUBTITLES
                                        PlayerStripAction.EQUALIZER -> activePanel = ActivePlayerPanel.EQUALIZER
                                        PlayerStripAction.BG_PLAY -> controller.toggleBackgroundPlay()
                                        PlayerStripAction.DECODER -> activePanel = ActivePlayerPanel.DECODER
                                        PlayerStripAction.MUTE -> controller.setMuted(!state.isMuted)
                                    }
                                }
                            )
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.56f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .testTag("player_strip_arrow")
                                .clickable { stripExpanded = !stripExpanded }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (stripExpanded) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
                                    contentDescription = if (stripExpanded) "Collapse quick tools" else "Expand quick tools",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom Scrim + Slim Scrubber + Customizable Controls Row
                val bottomVPadDp = playerTheme.bottomControlsVerticalPaddingDp.coerceIn(2, 28).dp
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = panelAlpha))
                            )
                        )
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 14.dp, vertical = bottomVPadDp)
                ) {
                    val dispPos = if (isScrubbing) scrubMs else state.positionMs
                    val dur = state.durationMs.coerceAtLeast(1L)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = NexaPlayerController.formatMs(dispPos),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            NexaSlimSlider(
                                value = dispPos.toFloat().coerceIn(0f, dur.toFloat()),
                                valueRange = 0f..dur.toFloat(),
                                onValueChange = {
                                    // Keep scrubbing responsive by updating only the local preview.
                                    // Dispatch a single decoder seek when the user releases the thumb.
                                    isScrubbing = true
                                    scrubMs = it.toLong()
                                },
                                onValueChangeFinished = {
                                    controller.seekCoordinator.requestSeekImmediate(scrubMs, dur, fast = false)
                                    isScrubbing = false
                                },
                                activeColor = accent,
                                inactiveColor = Color.White.copy(alpha = 0.28f),
                                thumbColor = Color.White,
                                trackHeight = playerTheme.progressBarHeightDp.dp,
                                thumbRadius = playerTheme.progressThumbRadiusDp.dp,
                                modifier = Modifier
                                    .fillMaxWidth(playerTheme.progressBarWidthPercent.coerceIn(70, 100) / 100f)
                                    .testTag("player_scrubber")
                            )
                        }
                        Text(
                            text = if (showRemaining) "-${NexaPlayerController.formatMs((dur - dispPos).coerceAtLeast(0L))}" else NexaPlayerController.formatMs(dur),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.clickable { showRemaining = !showRemaining }
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Bottom Row: Lock | Prev / Play / Next | Aspect + PiP
                    val iconDp = playerTheme.controlIconSizeDp.coerceIn(18, 38).dp
                    val playIconDp = playerTheme.playButtonSizeDp.coerceIn(24, 48).dp
                    val lockIconDp = playerTheme.lockButtonSizeDp.coerceIn(18, 36).dp
                    val spacingDp = playerTheme.bottomControlsSpacingDp.coerceIn(4, 32).dp
                    val toolIconDp = playerTheme.controlIconSizeDp.coerceIn(18, 32).dp

                    @Composable
                    fun LockToolButton() {
                        IconButton(
                            onClick = {
                                isLocked = true
                                controlsVisible = false
                                stripExpanded = false
                                unlockButtonVisible = true
                            },
                            modifier = Modifier.size(48.dp).testTag("player_lock_button")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = "Lock screen", tint = iconColor, modifier = Modifier.size(lockIconDp))
                        }
                    }

                    @Composable
                    fun AspectAndPipTools() {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { controller.cycleAspectRatio() },
                                modifier = Modifier.size(48.dp).testTag("player_aspect_button")
                            ) {
                                Icon(Icons.Filled.AspectRatio, contentDescription = "Aspect ratio (${state.aspectRatio.label})", tint = iconColor, modifier = Modifier.size(toolIconDp))
                            }
                            IconButton(
                                onClick = onEnterPip,
                                modifier = Modifier.size(48.dp).testTag("player_pip_button")
                            ) {
                                Icon(Icons.Filled.PictureInPictureAlt, contentDescription = "Picture-in-Picture", tint = iconColor, modifier = Modifier.size(toolIconDp))
                            }
                        }
                    }

                    val alignMode = playerTheme.bottomControlsAlignment
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = if (alignMode == 0) Modifier.weight(1f) else Modifier,
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (playerTheme.swapBottomSideTools) AspectAndPipTools() else LockToolButton()
                        }

                        if (alignMode == 1) {
                            Spacer(modifier = Modifier.width(spacingDp))
                        } else if (alignMode == 2) {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacingDp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { controller.playPrevious() },
                                modifier = Modifier.size(48.dp).testTag("player_prev_button")
                            ) {
                                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = iconColor, modifier = Modifier.size(iconDp))
                            }
                            IconButton(
                                onClick = { controller.togglePlayPause() },
                                modifier = Modifier.size(maxOf(48.dp, playIconDp + 10.dp)).testTag("player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = iconColor,
                                    modifier = Modifier.size(playIconDp)
                                )
                            }
                            IconButton(
                                onClick = { controller.playNext() },
                                modifier = Modifier.size(48.dp).testTag("player_next_button")
                            ) {
                                Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = iconColor, modifier = Modifier.size(iconDp))
                            }
                        }

                        if (alignMode == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else if (alignMode == 2) {
                            Spacer(modifier = Modifier.width(spacingDp))
                        }

                        Box(
                            modifier = if (alignMode == 0) Modifier.weight(1f) else Modifier,
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            if (playerTheme.swapBottomSideTools) LockToolButton() else AspectAndPipTools()
                        }
                    }
                }
            }
        }

        // Context-Anchored Semi-Transparent Floating Panels
        if (activePanel != ActivePlayerPanel.NONE && !isInPip) {
            val isBottomSheetSpeed = activePanel == ActivePlayerPanel.SPEED
            val alignment = when (activePanel) {
                ActivePlayerPanel.AUDIO_TRACK,
                ActivePlayerPanel.QUEUE,
                ActivePlayerPanel.MORE_MENU -> Alignment.TopEnd
                ActivePlayerPanel.SPEED,
                ActivePlayerPanel.SUBTITLES -> Alignment.BottomCenter
                ActivePlayerPanel.EQUALIZER,
                ActivePlayerPanel.DECODER -> Alignment.TopCenter
                else -> Alignment.Center
            }
            val panelWidthMax = when (activePanel) {
                ActivePlayerPanel.MORE_MENU -> 280.dp
                ActivePlayerPanel.QUEUE,
                ActivePlayerPanel.AUDIO_TRACK -> 320.dp
                ActivePlayerPanel.SPEED -> 720.dp
                else -> 400.dp
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { activePanel = ActivePlayerPanel.NONE }
                    .then(
                        if (isBottomSheetSpeed) {
                            Modifier
                        } else {
                            Modifier
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        }
                    )
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.86f),
                    shape = if (isBottomSheetSpeed) {
                        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                    } else {
                        RoundedCornerShape(16.dp)
                    },
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .align(alignment)
                        .then(if (isBottomSheetSpeed) Modifier.fillMaxWidth() else Modifier.widthIn(max = panelWidthMax))
                        .heightIn(max = 440.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                ) {
                    Box(
                        modifier = Modifier
                            .then(if (isBottomSheetSpeed) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                            .padding(14.dp)
                    ) {
                        when (activePanel) {
                            ActivePlayerPanel.AUDIO_TRACK -> AudioTrackFloatingPanel(
                                state = state,
                                controller = controller,
                                accentColor = accent,
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.QUEUE -> QueueFloatingPanel(
                                state = state,
                                controller = controller,
                                accentColor = accent,
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.MORE_MENU -> MoreMenuFloatingPanel(
                                state = state,
                                isFavorite = state.currentVideo?.let { prefs.isFavorite(it.stableKey) } ?: false,
                                accentColor = accent,
                                onCustomizeControls = { activePanel = ActivePlayerPanel.CUSTOMIZE },
                                onOpenDecoder = { activePanel = ActivePlayerPanel.DECODER },
                                onOpenAspectImage = { activePanel = ActivePlayerPanel.ASPECT_IMAGE },
                                onOpenBookmarks = { activePanel = ActivePlayerPanel.BOOKMARKS_CHAPTERS },
                                onToggleAbRepeat = controller::toggleAbPoint,
                                onFrameStep = controller::stepFrameForward,
                                onToggleMirror = controller::toggleMirror,
                                onAddToPlaylist = { showPlaylistPicker = true },
                                onToggleFavorite = { state.currentVideo?.let { prefs.toggleFavorite(it.stableKey) } },
                                onOpenDiagnostics = { activePanel = ActivePlayerPanel.DIAGNOSTICS },
                                onOpenSettings = onOpenSettings,
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.SPEED -> SpeedFloatingPanel(
                                currentSpeed = state.speed,
                                accentColor = accent,
                                onSelectSpeed = { spd, persist -> controller.setSpeed(spd, persist) },
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.EQUALIZER -> EqualizerFloatingPanel(
                                state = state,
                                controller = controller,
                                accentColor = accent,
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.SUBTITLES -> SubtitleFloatingPanel(
                                state = state,
                                controller = controller,
                                accentColor = accent,
                                onPickExternalSubtitle = onPickExternalSubtitle,
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.DECODER -> DecoderFloatingPanel(
                                state = state,
                                controller = controller,
                                accentColor = accent,
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.ASPECT_IMAGE -> AspectAndImageFloatingPanel(
                                state = state,
                                controller = controller,
                                accentColor = accent,
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.BOOKMARKS_CHAPTERS -> BookmarksChaptersFloatingPanel(
                                state = state,
                                prefs = prefs,
                                controller = controller,
                                accentColor = accent,
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.DIAGNOSTICS -> DiagnosticsFloatingPanel(
                                diag = state.diagnostics,
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.CUSTOMIZE -> PlayerCustomizeFloatingPanel(
                                playerTheme = playerTheme,
                                accentColor = accent,
                                autoHideMs = settings.autoHideMs,
                                onUpdateAutoHideMs = { ms -> prefs.setInt("autohide_ms", ms) { s, v -> s.copy(autoHideMs = v) } },
                                onUpdateTheme = { prefs.setPlayerTheme(it) },
                                onDismiss = { activePanel = ActivePlayerPanel.NONE }
                            )
                            ActivePlayerPanel.NONE -> {}
                        }
                    }
                }
            }
        }
    }

    if (showPlaylistPicker && state.currentVideo != null) {
        PlaylistPickerDialog(
            playlists = prefs.getPlaylists(),
            onSelectPlaylist = { pl -> prefs.addToPlaylist(pl.id, listOf(state.currentVideo.stableKey)) },
            onCreatePlaylist = { name -> prefs.createPlaylist(name, listOf(state.currentVideo.stableKey)) },
            onDismiss = { showPlaylistPicker = false }
        )
    }
}

@Composable
private fun StripActionCircle(
    action: PlayerStripAction,
    state: PlayerUiState,
    accentColor: Color,
    iconColor: Color,
    onTrigger: (PlayerStripAction) -> Unit
) {
    val active = when (action) {
        PlayerStripAction.SPEED -> kotlin.math.abs(state.speed - 1.0f) > 0.02f
        PlayerStripAction.SUBTITLES -> state.selectedSubtitleTrackId >= 0
        PlayerStripAction.EQUALIZER -> state.eqPresetIndex != 0
        PlayerStripAction.BG_PLAY -> state.isBackgroundPlay
        PlayerStripAction.DECODER -> false
        PlayerStripAction.MUTE -> state.isMuted
    }
    val tint = if (active) accentColor else iconColor
    val contentDesc = when (action) {
        PlayerStripAction.SPEED -> "Playback speed ${state.speed}x"
        PlayerStripAction.DECODER -> "Decoder ${state.decoderMode.label}"
        PlayerStripAction.MUTE -> if (state.isMuted) "Unmute" else "Mute"
        else -> action.label
    }

    Surface(
        color = if (active) accentColor.copy(alpha = 0.26f) else Color.Black.copy(alpha = 0.54f),
        shape = CircleShape,
        border = BorderStroke(1.dp, if (active) accentColor else Color.White.copy(alpha = 0.18f)),
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .testTag("player_strip_${action.id.lowercase()}")
            .clickable { onTrigger(action) }
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (action) {
                PlayerStripAction.SPEED -> {
                    val spdLabel = if (state.speed % 1f == 0f) "${state.speed.toInt()}X" else "${state.speed}X"
                    Text(
                        text = spdLabel,
                        color = tint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                PlayerStripAction.DECODER -> {
                    val decLabel = when (state.decoderMode) {
                        DecoderMode.HARDWARE -> "HW"
                        DecoderMode.HARDWARE_PLUS -> "HW+"
                        DecoderMode.SOFTWARE -> "SW"
                        DecoderMode.AUTO -> "AUTO"
                    }
                    Text(
                        text = decLabel,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                PlayerStripAction.SUBTITLES -> Icon(Icons.Filled.Subtitles, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(20.dp))
                PlayerStripAction.EQUALIZER -> Icon(Icons.Filled.GraphicEq, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(20.dp))
                PlayerStripAction.BG_PLAY -> Icon(Icons.Filled.Headphones, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(20.dp))
                PlayerStripAction.MUTE -> Icon(
                    if (state.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = contentDesc,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactIconPercentHud(
    icon: ImageVector,
    percentText: String,
    accentColor: Color
) {
    Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            Text(
                text = percentText,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
        }
    }
}
