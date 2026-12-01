package com.nexaplay.video.playback

import android.animation.ValueAnimator
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.animation.DecelerateInterpolator
import com.nexaplay.video.data.media.MediaScanner
import com.nexaplay.video.data.model.AspectRatioMode
import com.nexaplay.video.data.model.ChapterOption
import com.nexaplay.video.data.model.DecoderMode
import com.nexaplay.video.data.model.PlaybackQueueHolder
import com.nexaplay.video.data.model.PlayerDiagnostics
import com.nexaplay.video.data.model.RepeatMode
import com.nexaplay.video.data.model.TrackOption
import com.nexaplay.video.data.model.VideoImageAdjustments
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.vault.VaultManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class PlayerUiState(
    val currentVideo: VideoItem? = null,
    val queueIndex: Int = 0,
    val queueSize: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val isMuted: Boolean = false,
    val volumeBoost: Int = 100,
    val audioDelayMs: Long = 0L,
    val subDelayMs: Long = 0L,
    val eqPresetIndex: Int = 0,
    val customEqBands: List<Float> = List(10) { 0f },
    val decoderMode: DecoderMode = DecoderMode.AUTO,
    val perVideoDecoderOverride: DecoderMode? = null,
    val aspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val zoomScale: Float = 1.0f,
    val isMirrored: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isShuffle: Boolean = false,
    val isBackgroundPlay: Boolean = false,
    val abPointA: Long = -1L,
    val abPointB: Long = -1L,
    val sleepTimerMode: String = "Off",
    val sleepRemainingSec: Int = 0,
    val audioTracks: List<TrackOption> = emptyList(),
    val selectedAudioTrackId: Int = -1,
    val subtitleTracks: List<TrackOption> = emptyList(),
    val selectedSubtitleTrackId: Int = -1,
    val chapters: List<ChapterOption> = emptyList(),
    val imageAdjustments: VideoImageAdjustments = VideoImageAdjustments(),
    val diagnostics: PlayerDiagnostics = PlayerDiagnostics(),
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val isPreparingVault: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0
)

class NexaPlayerController(
    context: Context,
    private val prefs: PrefsRepository,
    private val vaultManager: VaultManager,
    private val onFinishPlayer: () -> Unit
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var attachedLayout: VLCVideoLayout? = null
    private var viewsAttached = false

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var playbackSeq = 0L
    private var activeMedia: Media? = null
    private var tempVaultFile: File? = null
    private val tempSubFiles = mutableListOf<File>()
    private var tempIntentVideoFile: File? = null

    private var pendingStartResumeMs = 0L
    private var resumeSeekVerified = false
    private var voutCount = 0
    private var hasVideoTrack = false
    private var fallbackAttemptedForSeq = false
    private val fallbackLog = mutableListOf<String>()
    private var videoStartElapsedMs = 0L

    private var volumeFadeAnimator: ValueAnimator? = null
    private var pendingAudioRampRunnable: Runnable? = null
    private var currentAppliedVolume = 0
    private var audioFocusRequest: AudioFocusRequest? = null
    private var audioFocusListener: AudioManager.OnAudioFocusChangeListener? = null

    private var sleepAtEndOfVideo = false
    private var sleepAtEndOfQueue = false
    private var sleepDeadlineElapsedMs = 0L

    private var lastPositionSavedAtMs = 0L
    private var isRedrawingPausedFrame = false
    private var redrawPausedRunnable: Runnable? = null

    val seekCoordinator = SeekCoordinator(
        handler = mainHandler,
        dispatchSeek = { targetMs, fast ->
            mediaPlayer?.let { mp ->
                if (mp.isSeekable) {
                    mp.setTime(targetMs, fast)
                } else {
                    mp.setTime(targetMs, fast)
                }
            }
        },
        onUiTargetChanged = { targetMs ->
            _state.value = _state.value.copy(positionMs = targetMs)
        }
    )

    private val sleepTickerRunnable = object : Runnable {
        override fun run() {
            if (sleepDeadlineElapsedMs > 0L) {
                val remMs = sleepDeadlineElapsedMs - SystemClock.elapsedRealtime()
                if (remMs <= 0L) {
                    cancelSleepTimer()
                    pausePlayback()
                    _state.value = _state.value.copy(statusBanner = "Sleep timer ended")
                    onFinishPlayer()
                    return
                }
                _state.value = _state.value.copy(sleepRemainingSec = (remMs / 1000L).toInt())
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private val voutCheckRunnable = Runnable {
        val st = _state.value
        if (hasVideoTrack && voutCount == 0 && !fallbackAttemptedForSeq && st.decoderMode != DecoderMode.SOFTWARE) {
            if (prefs.settings.value.autoDecoderFallback) {
                triggerAutomaticSoftwareFallback("No hardware video output detected")
            }
        }
    }

    init {
        PlaybackService.activeController = this
        val s = prefs.settings.value
        _state.value = _state.value.copy(
            speed = s.defaultSpeed,
            decoderMode = s.defaultDecoderMode,
            aspectRatio = s.defaultAspectRatio,
            repeatMode = s.defaultRepeatMode,
            isShuffle = s.defaultShuffle,
            isBackgroundPlay = s.backgroundPlayDefault || PlaybackQueueHolder.startInBackground,
            audioDelayMs = s.defaultAudioDelayMs,
            subDelayMs = s.subDefaultDelayMs,
            eqPresetIndex = s.defaultEqPreset,
            volumeBoost = s.defaultVolumeBoost
        )
        initLibVlc()
        requestAudioFocusIfEnabled()
    }

    private fun initLibVlc() {
        val s = prefs.settings.value
        // Match the reference player's LibVLC runtime configuration.
        // Keep the reference cache/seek/decoder flags instead of the previous
        // larger cache and non-reference codec options.
        val opts = arrayListOf(
            "--aout=android_audiotrack",
            "--file-caching=200",
            "--network-caching=600",
            "--input-fast-seek",
            "--avcodec-fast",
            "--no-stats",
            "--no-video-title-show",
            "--subsdec-encoding=${s.subEncoding}",
            "--freetype-fontsize=${s.subFontSize}"
        )
        val preferredAudio = s.preferredAudioLanguage.trim()
            .takeUnless { it.isEmpty() || it.equals("Auto", ignoreCase = true) }
        if (preferredAudio != null) opts.add("--audio-language=$preferredAudio")
        val preferredSubtitles = s.preferredSubLanguage.trim()
            .takeUnless { it.isEmpty() || it.equals("Auto", ignoreCase = true) }
        if (preferredSubtitles != null) opts.add("--sub-language=$preferredSubtitles")
        if (s.stereoDownmixMono) {
            opts.add("--stereo-mode=4")
        }
        if (s.subBold) {
            opts.add("--freetype-bold")
        }
        if (s.subOutline) {
            opts.add("--freetype-outline-thickness=4")
        } else {
            opts.add("--freetype-outline-thickness=0")
        }
        if (s.subShadow) {
            opts.add("--freetype-shadow-opacity=160")
        } else {
            opts.add("--freetype-shadow-opacity=0")
        }
        val fgColorInt = parseVlcColorInt(s.subFontColorHex, 0xFFFFFF)
        opts.add("--freetype-color=$fgColorInt")
        val bgColorInt = parseVlcColorInt(s.subBgColorHex, 0x000000)
        opts.add("--freetype-background-color=$bgColorInt")
        opts.add("--freetype-background-opacity=${(s.subBgOpacity * 255) / 100}")
        opts.add("--sub-margin=${s.subVerticalOffset * 4}")

        try {
            val vlc = LibVLC(appContext, opts)
            val mp = MediaPlayer(vlc)
            libVlc = vlc
            mediaPlayer = mp
            setupMediaPlayerEvents(mp)
        } catch (t: Throwable) {
            _state.value = _state.value.copy(errorBanner = "Playback engine init failed: ${t.message}")
        }
    }

    private fun parseVlcColorInt(hex: String, defaultRgb: Int): Int {
        return try {
            hex.trim().removePrefix("#").takeLast(6).toInt(16)
        } catch (_: Exception) {
            defaultRgb
        }
    }

    fun attachVideoLayout(layout: VLCVideoLayout) {
        attachedLayout = layout
        val mp = mediaPlayer ?: return
        if (!viewsAttached) {
            mp.attachViews(layout, null, true, false)
            viewsAttached = true
            applyAspectAndScale(layout.width, layout.height)
        }
    }

    fun detachVideoLayoutIfNeeded(inPip: Boolean) {
        if (inPip || _state.value.isBackgroundPlay) return
        if (viewsAttached) {
            mediaPlayer?.detachViews()
            viewsAttached = false
        }
    }

    fun reattachIfNeeded() {
        val layout = attachedLayout ?: return
        val mp = mediaPlayer ?: return
        if (!viewsAttached) {
            mp.attachViews(layout, null, true, false)
            viewsAttached = true
            applyAspectAndScale(layout.width, layout.height)
            if (_state.value.currentVideo != null && mp.hasMedia() && !mp.isPlaying) {
                schedulePausedFrameRedraw(mp)
            }
        }
    }

    private fun schedulePausedFrameRedraw(mp: MediaPlayer) {
        redrawPausedRunnable?.let { mainHandler.removeCallbacks(it) }
        val savedPos = seekCoordinator.currentBasePosition(
            if (mp.time > 0L) mp.time else _state.value.positionMs
        )
        isRedrawingPausedFrame = true
        mp.setVolume(0)
        val kickRunnable = Runnable {
            val activeMp = mediaPlayer ?: return@Runnable
            if (!isRedrawingPausedFrame || activeMp.isPlaying) {
                isRedrawingPausedFrame = false
                return@Runnable
            }
            activeMp.setVolume(0)
            activeMp.play()
            mainHandler.postDelayed({
                val p = mediaPlayer ?: return@postDelayed
                if (isRedrawingPausedFrame) {
                    if (savedPos > 0L) {
                        p.setTime(savedPos, false)
                    }
                    p.pause()
                    val restoreVol = if (_state.value.isMuted) 0 else _state.value.volumeBoost
                    currentAppliedVolume = restoreVol
                    p.setVolume(restoreVol)
                    isRedrawingPausedFrame = false
                }
            }, 95L)
        }
        redrawPausedRunnable = kickRunnable
        mainHandler.postDelayed(kickRunnable, 45L)
    }

    fun playCurrentIndex() {
        val queue = PlaybackQueueHolder.queue
        if (queue.isEmpty()) {
            onFinishPlayer()
            return
        }
        if (PlaybackQueueHolder.currentIndex !in queue.indices) {
            PlaybackQueueHolder.currentIndex = 0
        }
        val seq = ++playbackSeq
        val item = queue[PlaybackQueueHolder.currentIndex]
        val s = prefs.settings.value

        seekCoordinator.reset()
        mainHandler.removeCallbacks(voutCheckRunnable)
        fallbackAttemptedForSeq = false
        voutCount = 0
        hasVideoTrack = false
        cleanupTempVaultFile()

        val perVideoDecoder = prefs.getPerVideoDecoder(item.stableKey)
        val effectiveDecoder = perVideoDecoder ?: s.defaultDecoderMode
        val effectiveSpeed = if (s.rememberSpeedPerVideo) {
            prefs.getPerVideoSpeed(item.stableKey) ?: s.defaultSpeed
        } else {
            s.defaultSpeed
        }
        val imgAdj = prefs.getVideoImageAdjustments(item.stableKey)

        _state.value = _state.value.copy(
            currentVideo = item,
            queueIndex = PlaybackQueueHolder.currentIndex,
            queueSize = queue.size,
            positionMs = 0L,
            durationMs = item.durationMs.coerceAtLeast(0L),
            videoWidth = item.width,
            videoHeight = item.height,
            speed = effectiveSpeed,
            decoderMode = effectiveDecoder,
            perVideoDecoderOverride = perVideoDecoder,
            imageAdjustments = imgAdj,
            abPointA = -1L,
            abPointB = -1L,
            errorBanner = null,
            isBuffering = true,
            audioTracks = emptyList(),
            subtitleTracks = emptyList(),
            chapters = emptyList(),
            diagnostics = PlayerDiagnostics(
                fileName = item.title,
                activeDecoderMode = effectiveDecoder.label,
                speed = effectiveSpeed,
                playbackState = "Opening"
            )
        )

        if (!item.isVaultItem) {
            prefs.recordPlayback(item.stableKey, item.title, item.folderId)
        }

        if (item.isVaultItem) {
            _state.value = _state.value.copy(isPreparingVault = true)
            scope.launch {
                val decrypted = withContext(Dispatchers.IO) { vaultManager.getPlayableTempFile(item) }
                if (seq != playbackSeq) {
                    decrypted?.delete()
                    return@launch
                }
                _state.value = _state.value.copy(isPreparingVault = false)
                if (decrypted != null && decrypted.isFile) {
                    tempVaultFile = decrypted
                    startMediaInternal(decrypted.absolutePath, item, effectiveDecoder, seq)
                } else {
                    _state.value = _state.value.copy(
                        isBuffering = false,
                        errorBanner = "Unable to decrypt private video."
                    )
                }
            }
        } else {
            val playPath = item.uriString?.takeIf { item.isSafItem || item.path.startsWith("content://") } ?: item.path
            startMediaInternal(playPath, item, effectiveDecoder, seq)
        }
    }

    private fun startMediaInternal(
        playSource: String,
        item: VideoItem,
        decoder: DecoderMode,
        seq: Long,
        overrideResumeMs: Long? = null
    ) {
        val vlc = libVlc ?: return
        val mp = mediaPlayer ?: return
        val s = prefs.settings.value

        try {
            activeMedia?.release()
            val media = if (playSource.startsWith("content://") || playSource.startsWith("file://")) {
                Media(vlc, Uri.parse(playSource))
            } else {
                Media(vlc, playSource)
            }
            activeMedia = media

            media.addOption(":file-caching=1000")

            val savedPos = overrideResumeMs ?: if (s.rememberPlaybackPosition && !item.isVaultItem) {
                val saved = prefs.getPosition(item.stableKey)
                val dur = item.durationMs
                if (saved > 1500L && (dur <= 0L || saved < dur - 2500L)) saved else 0L
            } else 0L

            pendingStartResumeMs = savedPos
            resumeSeekVerified = savedPos <= 0L
            if (savedPos > 1500L) {
                media.addOption(String.format(Locale.US, ":start-time=%.3f", savedPos / 1000.0))
            }

            // Apply video image adjustments only if non-default to avoid filter overhead
            val adj = _state.value.imageAdjustments
            if (adj.brightness != 1.0f || adj.contrast != 1.0f || adj.saturation != 1.0f || adj.hue != 0.0f || adj.gamma != 1.0f) {
                media.addOption(":video-filter=adjust")
                media.addOption(String.format(Locale.US, ":brightness=%.2f", adj.brightness))
                media.addOption(String.format(Locale.US, ":contrast=%.2f", adj.contrast))
                media.addOption(String.format(Locale.US, ":saturation=%.2f", adj.saturation))
                media.addOption(String.format(Locale.US, ":hue=%.1f", adj.hue))
                media.addOption(String.format(Locale.US, ":gamma=%.2f", adj.gamma))
            }
            if (adj.deinterlace) {
                media.addOption(":deinterlace=1")
            }

            when (decoder) {
                DecoderMode.SOFTWARE -> media.setHWDecoderEnabled(false, false)
                DecoderMode.HARDWARE -> media.setHWDecoderEnabled(true, false)
                DecoderMode.HARDWARE_PLUS -> media.setHWDecoderEnabled(true, true)
                DecoderMode.AUTO -> media.setHWDecoderEnabled(true, false)
            }

            mp.setMedia(media)
            media.parseAsync(IMedia.Parse.FetchLocal)

            // Initialize clean silent volume before play to prevent startup clicks/pops
            pendingAudioRampRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingAudioRampRunnable = null
            volumeFadeAnimator?.cancel()
            currentAppliedVolume = 0
            mp.setVolume(0)

            mp.rate = _state.value.speed
            if (_state.value.eqPresetIndex > 0) {
                try {
                    mp.setEqualizer(MediaPlayer.Equalizer.createFromPreset(_state.value.eqPresetIndex - 1))
                } catch (_: Exception) {}
            } else {
                applyCustomEqIfNonZero(mp)
            }
            if (_state.value.audioDelayMs != 0L) mp.setAudioDelay(_state.value.audioDelayMs * 1000L)
            if (_state.value.subDelayMs != 0L) mp.setSpuDelay(_state.value.subDelayMs * 1000L)

            videoStartElapsedMs = SystemClock.elapsedRealtime()
            mp.play()
            attachedLayout?.let { applyAspectAndScale(it.width, it.height) }

            // Auto-load local matching subtitles
            if (s.subAutoLoad && !playSource.startsWith("content://")) {
                scope.launch(Dispatchers.IO) {
                    val matches = MediaScanner.findMatchingSubtitles(playSource)
                    if (matches.isNotEmpty() && seq == playbackSeq) {
                        withContext(Dispatchers.Main) {
                            matches.forEachIndexed { idx, subPath ->
                                mp.addSlave(IMedia.Slave.Type.Subtitle, Uri.fromFile(File(subPath)), idx == 0)
                            }
                        }
                    }
                }
            }

            mainHandler.removeCallbacks(voutCheckRunnable)
            mainHandler.postDelayed(voutCheckRunnable, 2200L)

            if (_state.value.isBackgroundPlay && s.bgPlaybackNotification) {
                PlaybackService.startOrUpdate(appContext, item.title, true)
            }
        } catch (t: Throwable) {
            _state.value = _state.value.copy(
                isBuffering = false,
                errorBanner = "Cannot play video: ${t.message ?: "Unknown error"}"
            )
        }
    }

    private fun setupMediaPlayerEvents(mp: MediaPlayer) {
        mp.setEventListener { ev ->
            mainHandler.post {
                val activeMp = mediaPlayer ?: return@post
                when (ev.type) {
                    MediaPlayer.Event.LengthChanged -> {
                        val len = ev.lengthChanged
                        if (len > 0L) {
                            _state.value = _state.value.copy(durationMs = len)
                            refreshMediaInfo()
                        }
                    }

                    MediaPlayer.Event.Vout -> {
                        voutCount = ev.voutCount
                        if (voutCount > 0) {
                            mainHandler.removeCallbacks(voutCheckRunnable)
                            attachedLayout?.let { applyAspectAndScale(it.width, it.height) }
                        }
                        refreshMediaInfo()
                    }

                    MediaPlayer.Event.ESAdded, MediaPlayer.Event.ESSelected, MediaPlayer.Event.ESDeleted -> {
                        refreshTracksAndChapters()
                        refreshMediaInfo()
                    }

                    MediaPlayer.Event.Opening -> {
                        currentAppliedVolume = 0
                        activeMp.setVolume(0)
                        _state.value = _state.value.copy(
                            isBuffering = true,
                            diagnostics = _state.value.diagnostics.copy(playbackState = "Opening")
                        )
                    }

                    MediaPlayer.Event.Buffering -> {
                        val b = ev.buffering
                        _state.value = _state.value.copy(isBuffering = b < 100f)
                    }

                    MediaPlayer.Event.Playing -> {
                        if (isRedrawingPausedFrame) {
                            activeMp.setVolume(0)
                            return@post
                        }
                        val isInitialStart = (SystemClock.elapsedRealtime() - videoStartElapsedMs) < 2500L
                        if (isInitialStart) {
                            currentAppliedVolume = 0
                            activeMp.setVolume(0)
                        }
                        _state.value = _state.value.copy(
                            isPlaying = true,
                            isBuffering = false,
                            diagnostics = _state.value.diagnostics.copy(playbackState = "Playing")
                        )
                        if (!resumeSeekVerified && pendingStartResumeMs > 1500L) {
                            resumeSeekVerified = true
                            val currentT = activeMp.time
                            if (kotlin.math.abs(currentT - pendingStartResumeMs) > 2500L) {
                                seekCoordinator.requestSeekImmediate(pendingStartResumeMs, _state.value.durationMs, fast = false)
                            }
                        }
                        pendingAudioRampRunnable?.let { mainHandler.removeCallbacks(it) }
                        if (isInitialStart) {
                            val runnable = Runnable { rampAudioVolumeIn(isInitialStart = true) }
                            pendingAudioRampRunnable = runnable
                            mainHandler.postDelayed(runnable, 65L)
                        } else {
                            rampAudioVolumeIn(isInitialStart = false)
                        }
                        refreshTracksAndChapters()
                        refreshMediaInfo()
                        if (_state.value.isBackgroundPlay && prefs.settings.value.bgPlaybackNotification) {
                            PlaybackService.startOrUpdate(appContext, _state.value.currentVideo?.title ?: "Nexa Player", true)
                        }
                    }

                    MediaPlayer.Event.Paused -> {
                        if (isRedrawingPausedFrame) {
                            return@post
                        }
                        pendingAudioRampRunnable?.let { mainHandler.removeCallbacks(it) }
                        pendingAudioRampRunnable = null
                        volumeFadeAnimator?.cancel()
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            isBuffering = false,
                            diagnostics = _state.value.diagnostics.copy(playbackState = "Paused")
                        )
                        saveCurrentPositionNow()
                        if (_state.value.isBackgroundPlay && prefs.settings.value.bgPlaybackNotification) {
                            PlaybackService.startOrUpdate(appContext, _state.value.currentVideo?.title ?: "Nexa Player", false)
                        }
                    }

                    MediaPlayer.Event.TimeChanged -> {
                        val t = ev.timeChanged
                        val st = _state.value
                        if (st.abPointA >= 0L && st.abPointB > st.abPointA && t >= st.abPointB) {
                            seekCoordinator.requestSeekImmediate(st.abPointA, st.durationMs, fast = true)
                            return@post
                        }
                        if (seekCoordinator.shouldIgnoreTimeChanged(t)) {
                            return@post
                        }
                        _state.value = st.copy(
                            positionMs = t,
                            diagnostics = st.diagnostics.copy(positionMs = t)
                        )
                        // Check mark-completed threshold & periodic position save
                        val dur = st.durationMs
                        val curItem = st.currentVideo
                        if (curItem != null && !curItem.isVaultItem && dur > 0L) {
                            val pct = (t * 100L) / dur
                            if (pct >= prefs.settings.value.markCompletedPercent) {
                                prefs.markCompleted(curItem.stableKey, true)
                            }
                        }
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastPositionSavedAtMs >= 3000L) {
                            lastPositionSavedAtMs = now
                            saveCurrentPositionNow()
                        }
                    }

                    MediaPlayer.Event.EndReached -> {
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            diagnostics = _state.value.diagnostics.copy(playbackState = "Ended")
                        )
                        val cur = _state.value.currentVideo
                        if (cur != null && !cur.isVaultItem) {
                            prefs.savePosition(cur.stableKey, 0L)
                            prefs.markCompleted(cur.stableKey, true)
                        }
                        if (sleepAtEndOfVideo) {
                            cancelSleepTimer()
                            onFinishPlayer()
                            return@post
                        }
                        handleQueueCompletion()
                    }

                    MediaPlayer.Event.EncounteredError -> {
                        val st = _state.value
                        if (!fallbackAttemptedForSeq && prefs.settings.value.autoDecoderFallback && st.decoderMode != DecoderMode.SOFTWARE) {
                            triggerAutomaticSoftwareFallback("Decoder error encountered during playback")
                        } else {
                            _state.value = st.copy(
                                isPlaying = false,
                                isBuffering = false,
                                errorBanner = "Unable to decode this file or stream. Try switching decoder mode.",
                                diagnostics = st.diagnostics.copy(
                                    playbackState = "Error",
                                    lastError = "LibVLC EncounteredError in ${st.decoderMode.label} mode"
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private fun triggerAutomaticSoftwareFallback(reason: String) {
        val cur = _state.value.currentVideo ?: return
        fallbackAttemptedForSeq = true
        val resumePos = seekCoordinator.currentBasePosition(mediaPlayer?.time ?: _state.value.positionMs)
        val msg = "$reason -> switched to Software (SW) decoder at ${formatMs(resumePos)}"
        fallbackLog.add(msg)
        _state.value = _state.value.copy(
            decoderMode = DecoderMode.SOFTWARE,
            statusBanner = "Hardware failed; switched to Software decoder",
            diagnostics = _state.value.diagnostics.copy(
                activeDecoderMode = DecoderMode.SOFTWARE.label,
                hardwareStatus = "Software Fallback Active",
                fallbackEvents = fallbackLog.toList()
            )
        )
        val playPath = if (cur.isVaultItem && tempVaultFile != null) tempVaultFile!!.absolutePath
        else cur.uriString?.takeIf { cur.isSafItem || cur.path.startsWith("content://") } ?: cur.path
        startMediaInternal(playPath, cur, DecoderMode.SOFTWARE, playbackSeq, overrideResumeMs = resumePos)
    }

    private fun rampAudioVolumeIn(isInitialStart: Boolean) {
        val mp = mediaPlayer ?: return
        val targetVol = if (_state.value.isMuted) 0 else _state.value.volumeBoost
        volumeFadeAnimator?.cancel()

        val shouldFade = if (isInitialStart) prefs.settings.value.audioFadeInOnStart else true
        if (!shouldFade || targetVol == 0) {
            currentAppliedVolume = targetVol
            mp.setVolume(targetVol)
            return
        }

        val durationMs = if (isInitialStart) 200L else 60L
        volumeFadeAnimator = ValueAnimator.ofInt(currentAppliedVolume.coerceAtMost(targetVol), targetVol).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val v = anim.animatedValue as Int
                currentAppliedVolume = v
                mediaPlayer?.setVolume(v)
            }
            start()
        }
    }

    private fun handleQueueCompletion() {
        val queue = PlaybackQueueHolder.queue
        val st = _state.value
        when (st.repeatMode) {
            RepeatMode.ONE -> playCurrentIndex()
            RepeatMode.ALL -> {
                if (queue.isNotEmpty()) {
                    PlaybackQueueHolder.currentIndex = (PlaybackQueueHolder.currentIndex + 1) % queue.size
                    playCurrentIndex()
                }
            }
            RepeatMode.OFF -> {
                if (PlaybackQueueHolder.currentIndex + 1 < queue.size && prefs.settings.value.autoPlayNext) {
                    PlaybackQueueHolder.currentIndex++
                    playCurrentIndex()
                } else if (sleepAtEndOfQueue) {
                    cancelSleepTimer()
                    onFinishPlayer()
                }
            }
        }
    }

    fun togglePlayPause(forcePlay: Boolean? = null) {
        val mp = mediaPlayer ?: return
        val wantPlay = forcePlay ?: !mp.isPlaying
        if (wantPlay) {
            mp.play()
        } else {
            mp.pause()
        }
    }

    fun pausePlayback() {
        mediaPlayer?.let { if (it.isPlaying) it.pause() }
    }

    fun seekRelative(deltaMs: Long) {
        val mp = mediaPlayer ?: return
        val dur = maxOf(_state.value.durationMs, mp.length)
        val base = seekCoordinator.currentBasePosition(mp.time)
        seekCoordinator.requestSeekImmediate(base + deltaMs, dur, fast = true)
    }

    fun seekScrubTo(targetMs: Long) {
        val dur = maxOf(_state.value.durationMs, mediaPlayer?.length ?: 0L)
        seekCoordinator.requestSeekCoalesced(targetMs, dur, fast = true)
    }

    fun playNext(): Boolean {
        val queue = PlaybackQueueHolder.queue
        if (PlaybackQueueHolder.currentIndex + 1 < queue.size) {
            saveCurrentPositionNow()
            PlaybackQueueHolder.currentIndex++
            playCurrentIndex()
            return true
        }
        _state.value = _state.value.copy(statusBanner = "Last video in queue")
        return false
    }

    fun playPrevious(): Boolean {
        if (PlaybackQueueHolder.currentIndex > 0) {
            saveCurrentPositionNow()
            PlaybackQueueHolder.currentIndex--
            playCurrentIndex()
            return true
        }
        _state.value = _state.value.copy(statusBanner = "First video in queue")
        return false
    }

    fun playQueueIndex(index: Int) {
        if (index in PlaybackQueueHolder.queue.indices && index != PlaybackQueueHolder.currentIndex) {
            saveCurrentPositionNow()
            PlaybackQueueHolder.currentIndex = index
            playCurrentIndex()
        }
    }

    fun removeFromQueue(index: Int) {
        val q = PlaybackQueueHolder.queue
        if (index !in q.indices || q.size <= 1) return
        q.removeAt(index)
        if (index < PlaybackQueueHolder.currentIndex) {
            PlaybackQueueHolder.currentIndex--
        } else if (index == PlaybackQueueHolder.currentIndex) {
            PlaybackQueueHolder.currentIndex = PlaybackQueueHolder.currentIndex.coerceAtMost(q.lastIndex)
            playCurrentIndex()
            return
        }
        _state.value = _state.value.copy(queueIndex = PlaybackQueueHolder.currentIndex, queueSize = q.size)
    }

    fun moveQueueItem(from: Int, to: Int) {
        val q = PlaybackQueueHolder.queue
        if (from !in q.indices || to !in q.indices || from == to) return
        val curItem = q[PlaybackQueueHolder.currentIndex]
        val moved = q.removeAt(from)
        q.add(to, moved)
        PlaybackQueueHolder.currentIndex = q.indexOf(curItem).coerceAtLeast(0)
        _state.value = _state.value.copy(queueIndex = PlaybackQueueHolder.currentIndex, queueSize = q.size)
    }

    fun toggleShuffle() {
        val q = PlaybackQueueHolder.queue
        val next = !_state.value.isShuffle
        if (next && q.size > 1) {
            val cur = q[PlaybackQueueHolder.currentIndex]
            val rest = q.filterIndexed { i, _ -> i != PlaybackQueueHolder.currentIndex }.shuffled()
            q.clear()
            q.add(cur)
            q.addAll(rest)
            PlaybackQueueHolder.currentIndex = 0
        }
        _state.value = _state.value.copy(
            isShuffle = next,
            queueIndex = PlaybackQueueHolder.currentIndex,
            statusBanner = if (next) "Shuffle On" else "Shuffle Off"
        )
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.OFF
        }
        _state.value = _state.value.copy(repeatMode = next, statusBanner = next.label)
    }

    fun setSpeed(speed: Float, persistDefault: Boolean = false) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        mediaPlayer?.rate = clamped
        _state.value = _state.value.copy(
            speed = clamped,
            diagnostics = _state.value.diagnostics.copy(speed = clamped)
        )
        if (persistDefault) {
            prefs.setFloat("def_speed", clamped) { s, v -> s.copy(defaultSpeed = v) }
        }
        val cur = _state.value.currentVideo
        if (cur != null && prefs.settings.value.rememberSpeedPerVideo) {
            prefs.setPerVideoSpeed(cur.stableKey, clamped)
        }
    }

    fun setTemporarySpeed(speed: Float?) {
        val mp = mediaPlayer ?: return
        mp.rate = speed ?: _state.value.speed
    }

    fun setMuted(muted: Boolean) {
        _state.value = _state.value.copy(isMuted = muted)
        val vol = if (muted) 0 else _state.value.volumeBoost
        pendingAudioRampRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingAudioRampRunnable = null
        volumeFadeAnimator?.cancel()
        currentAppliedVolume = vol
        mediaPlayer?.setVolume(vol)
    }

    fun setVolumeBoost(boostPercent: Int) {
        val clamped = boostPercent.coerceIn(50, 200)
        _state.value = _state.value.copy(volumeBoost = clamped, isMuted = false)
        currentAppliedVolume = clamped
        mediaPlayer?.setVolume(clamped)
    }

    fun setAudioDelay(delayMs: Long) {
        _state.value = _state.value.copy(audioDelayMs = delayMs)
        mediaPlayer?.setAudioDelay(delayMs * 1000L)
    }

    fun setSubtitleDelay(delayMs: Long) {
        _state.value = _state.value.copy(subDelayMs = delayMs)
        mediaPlayer?.setSpuDelay(delayMs * 1000L)
    }

    fun setEqualizerPreset(index: Int) {
        _state.value = _state.value.copy(eqPresetIndex = index)
        val mp = mediaPlayer ?: return
        if (index == 0) {
            mp.setEqualizer(null)
        } else {
            try {
                mp.setEqualizer(MediaPlayer.Equalizer.createFromPreset(index - 1))
            } catch (_: Exception) {}
        }
    }

    fun setCustomEqualizerBand(bandIndex: Int, gainDb: Float) {
        val bands = _state.value.customEqBands.toMutableList()
        if (bandIndex in bands.indices) {
            bands[bandIndex] = gainDb.coerceIn(-20f, 20f)
        }
        _state.value = _state.value.copy(eqPresetIndex = -1, customEqBands = bands)
        mediaPlayer?.let { applyCustomEqIfNonZero(it) }
    }

    private fun applyCustomEqIfNonZero(mp: MediaPlayer) {
        if (_state.value.eqPresetIndex != -1) return
        try {
            val eq = MediaPlayer.Equalizer.create()
            _state.value.customEqBands.forEachIndexed { idx, amp ->
                eq.setAmp(idx, amp)
            }
            mp.setEqualizer(eq)
        } catch (_: Exception) {}
    }

    fun selectAudioTrack(id: Int) {
        mediaPlayer?.setAudioTrack(id)
        _state.value = _state.value.copy(selectedAudioTrackId = id)
        refreshTracksAndChapters()
    }

    fun selectSubtitleTrack(id: Int) {
        mediaPlayer?.setSpuTrack(id)
        _state.value = _state.value.copy(selectedSubtitleTrackId = id)
        refreshTracksAndChapters()
    }

    fun addExternalSubtitle(uri: Uri, displayName: String) {
        val mp = mediaPlayer ?: return
        scope.launch(Dispatchers.IO) {
            val safeName = if (displayName.contains('.')) displayName else "$displayName.srt"
            val dst = File(appContext.cacheDir, "ext_sub_${System.currentTimeMillis()}_$safeName")
            val copied = try {
                appContext.contentResolver.openInputStream(uri)?.use { ins ->
                    FileOutputStream(dst).use { outs -> ins.copyTo(outs, 65536) }
                }
                dst.isFile && dst.length() > 0
            } catch (_: Exception) {
                dst.delete()
                false
            }
            withContext(Dispatchers.Main) {
                if (copied) {
                    tempSubFiles.add(dst)
                    mp.addSlave(IMedia.Slave.Type.Subtitle, Uri.fromFile(dst), true)
                } else {
                    mp.addSlave(IMedia.Slave.Type.Subtitle, uri, true)
                }
                _state.value = _state.value.copy(statusBanner = "Loaded subtitle: $safeName")
                mainHandler.postDelayed({ refreshTracksAndChapters() }, 250L)
            }
        }
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        _state.value = _state.value.copy(aspectRatio = mode, zoomScale = 1.0f, statusBanner = "Ratio: ${mode.label}")
        attachedLayout?.let { applyAspectAndScale(it.width, it.height) }
    }

    fun cycleAspectRatio() {
        val entries = AspectRatioMode.entries
        val next = entries[(_state.value.aspectRatio.ordinal + 1) % entries.size]
        setAspectRatio(next)
    }

    fun setZoomScale(scale: Float) {
        val clamped = scale.coerceIn(0.5f, 3.5f)
        _state.value = _state.value.copy(zoomScale = clamped)
        val mp = mediaPlayer ?: return
        mp.scale = clamped
    }

    fun toggleMirror() {
        val next = !_state.value.isMirrored
        _state.value = _state.value.copy(isMirrored = next, statusBanner = if (next) "Mirror Flip: ON" else "Mirror Flip: OFF")
        attachedLayout?.scaleX = if (next) -1f else 1f
    }

    fun applyAspectAndScale(layoutW: Int, layoutH: Int) {
        val mp = mediaPlayer ?: return
        when (_state.value.aspectRatio) {
            AspectRatioMode.ORIGINAL -> { mp.aspectRatio = null; mp.scale = 1.0f }
            AspectRatioMode.FIT -> { mp.aspectRatio = null; mp.scale = 0f }
            AspectRatioMode.FILL, AspectRatioMode.CROP -> { mp.aspectRatio = null; mp.scale = 1.35f }
            AspectRatioMode.STRETCH -> {
                if (layoutW > 0 && layoutH > 0) mp.aspectRatio = "$layoutW:$layoutH"
                mp.scale = 0f
            }
            AspectRatioMode.RATIO_16_9 -> { mp.aspectRatio = "16:9"; mp.scale = 0f }
            AspectRatioMode.RATIO_4_3 -> { mp.aspectRatio = "4:3"; mp.scale = 0f }
        }
        if (_state.value.zoomScale != 1.0f) {
            mp.scale = _state.value.zoomScale
        }
    }

    fun switchDecoder(mode: DecoderMode, perVideoOnly: Boolean) {
        val cur = _state.value.currentVideo ?: return
        val resumePos = seekCoordinator.currentBasePosition(mediaPlayer?.time ?: _state.value.positionMs)
        if (perVideoOnly) {
            prefs.setPerVideoDecoder(cur.stableKey, mode)
        } else {
            prefs.setPerVideoDecoder(cur.stableKey, null)
            prefs.setInt("decoder_mode", mode.code) { s, v -> s.copy(defaultDecoderMode = DecoderMode.fromCode(v)) }
        }
        fallbackAttemptedForSeq = false
        _state.value = _state.value.copy(
            decoderMode = mode,
            perVideoDecoderOverride = if (perVideoOnly) mode else null,
            statusBanner = "Decoder: ${mode.label}"
        )
        val playPath = if (cur.isVaultItem && tempVaultFile != null) tempVaultFile!!.absolutePath
        else cur.uriString?.takeIf { cur.isSafItem || cur.path.startsWith("content://") } ?: cur.path
        startMediaInternal(playPath, cur, mode, playbackSeq, overrideResumeMs = resumePos)
    }

    fun updateImageAdjustments(adj: VideoImageAdjustments, savePerVideo: Boolean) {
        val cur = _state.value.currentVideo
        prefs.saveVideoImageAdjustments(if (savePerVideo) cur?.stableKey else null, adj)
        _state.value = _state.value.copy(imageAdjustments = adj)
        if (cur != null) {
            val resumePos = seekCoordinator.currentBasePosition(mediaPlayer?.time ?: _state.value.positionMs)
            val playPath = if (cur.isVaultItem && tempVaultFile != null) tempVaultFile!!.absolutePath
            else cur.uriString?.takeIf { cur.isSafItem || cur.path.startsWith("content://") } ?: cur.path
            startMediaInternal(playPath, cur, _state.value.decoderMode, playbackSeq, overrideResumeMs = resumePos)
        }
    }

    fun toggleAbPoint() {
        val curPos = seekCoordinator.currentBasePosition(mediaPlayer?.time ?: _state.value.positionMs)
        val st = _state.value
        when {
            st.abPointA < 0L -> _state.value = st.copy(abPointA = curPos, statusBanner = "A-B Point A set at ${formatMs(curPos)}")
            st.abPointB < 0L -> {
                if (curPos > st.abPointA + 500L) {
                    _state.value = st.copy(abPointB = curPos, statusBanner = "A-B Loop Active")
                } else {
                    _state.value = st.copy(statusBanner = "Point B must be after Point A")
                }
            }
            else -> _state.value = st.copy(abPointA = -1L, abPointB = -1L, statusBanner = "A-B Repeat Cleared")
        }
    }

    fun clearAbRepeat() {
        _state.value = _state.value.copy(abPointA = -1L, abPointB = -1L, statusBanner = "A-B Repeat Cleared")
    }

    fun stepFrameForward() {
        val mp = mediaPlayer ?: return
        if (mp.isPlaying) mp.pause()
        val dur = maxOf(_state.value.durationMs, mp.length)
        val base = seekCoordinator.currentBasePosition(mp.time)
        seekCoordinator.requestSeekImmediate(base + 42L, dur, fast = false)
        _state.value = _state.value.copy(statusBanner = "Frame Step +1")
    }

    fun jumpToChapter(chapterIndex: Int) {
        val mp = mediaPlayer ?: return
        mp.chapter = chapterIndex
        _state.value = _state.value.copy(statusBanner = "Chapter ${chapterIndex + 1}")
    }

    fun setSleepMinutes(minutes: Int) {
        cancelSleepTimer()
        if (minutes <= 0) return
        sleepDeadlineElapsedMs = SystemClock.elapsedRealtime() + minutes * 60_000L
        _state.value = _state.value.copy(
            sleepTimerMode = "$minutes min",
            sleepRemainingSec = minutes * 60,
            statusBanner = "Sleep timer: $minutes min"
        )
        mainHandler.post(sleepTickerRunnable)
    }

    fun setSleepAtEndOfVideo() {
        cancelSleepTimer()
        sleepAtEndOfVideo = true
        _state.value = _state.value.copy(sleepTimerMode = "End of Video", statusBanner = "Sleep after current video")
    }

    fun setSleepAtEndOfQueue() {
        cancelSleepTimer()
        sleepAtEndOfQueue = true
        _state.value = _state.value.copy(sleepTimerMode = "End of Queue", statusBanner = "Sleep after queue")
    }

    fun cancelSleepTimer() {
        sleepAtEndOfVideo = false
        sleepAtEndOfQueue = false
        sleepDeadlineElapsedMs = 0L
        mainHandler.removeCallbacks(sleepTickerRunnable)
        _state.value = _state.value.copy(sleepTimerMode = "Off", sleepRemainingSec = 0)
    }

    fun toggleBackgroundPlay() {
        val next = !_state.value.isBackgroundPlay
        _state.value = _state.value.copy(
            isBackgroundPlay = next,
            statusBanner = if (next) "Background Play: ON" else "Background Play: OFF"
        )
        if (next && prefs.settings.value.bgPlaybackNotification) {
            PlaybackService.startOrUpdate(appContext, _state.value.currentVideo?.title ?: "Nexa Player", _state.value.isPlaying)
        } else if (!next) {
            PlaybackService.stop(appContext)
        }
    }

    fun clearBanners() {
        _state.value = _state.value.copy(statusBanner = null, errorBanner = null)
    }

    fun saveCurrentPositionNow() {
        val cur = _state.value.currentVideo ?: return
        if (cur.isVaultItem || !prefs.settings.value.rememberPlaybackPosition) return
        val pos = seekCoordinator.currentBasePosition(mediaPlayer?.time ?: _state.value.positionMs)
        if (pos > 0L) {
            prefs.savePosition(cur.stableKey, pos)
        }
    }

    private fun refreshTracksAndChapters() {
        val mp = mediaPlayer ?: return
        val audioList = (mp.audioTracks ?: emptyArray()).map { td ->
            TrackOption(id = td.id, name = td.name?.trim()?.ifEmpty { "Audio Track ${td.id}" } ?: "Audio Track")
        }
        val subList = (mp.spuTracks ?: emptyArray()).map { td ->
            TrackOption(id = td.id, name = td.name?.trim()?.ifEmpty { "Subtitle ${td.id}" } ?: "Subtitle")
        }

        // Auto-select preferred language if available on first track load
        val prefAudio = prefs.settings.value.preferredAudioLanguage
        if (prefAudio != "Auto" && audioList.size > 1) {
            val match = audioList.firstOrNull { it.name.contains(prefAudio, ignoreCase = true) }
            if (match != null && mp.audioTrack != match.id) {
                mp.audioTrack = match.id
            }
        }
        val prefSub = prefs.settings.value.preferredSubLanguage
        if (prefSub != "Auto" && subList.isNotEmpty()) {
            val match = subList.firstOrNull { it.name.contains(prefSub, ignoreCase = true) }
            if (match != null && mp.spuTrack != match.id) {
                mp.spuTrack = match.id
            }
        }

        val chapArr = try { mp.getChapters(-1) } catch (_: Throwable) { null }
        val chapters = chapArr?.mapIndexed { idx, c ->
            ChapterOption(
                index = idx,
                name = c.name?.takeIf { it.isNotBlank() } ?: "Chapter ${idx + 1}",
                timeOffsetMs = c.timeOffset,
                durationMs = c.duration
            )
        } ?: emptyList()

        _state.value = _state.value.copy(
            audioTracks = audioList,
            selectedAudioTrackId = mp.audioTrack,
            subtitleTracks = subList,
            selectedSubtitleTrackId = mp.spuTrack,
            chapters = chapters
        )
    }

    private fun refreshMediaInfo() {
        val media = activeMedia ?: return
        val mp = mediaPlayer ?: return
        val cur = _state.value.currentVideo ?: return

        var videoCodec = "Unknown"
        var audioCodec = "Unknown"
        var effWidth = _state.value.videoWidth.takeIf { it > 0 } ?: cur.width
        var effHeight = _state.value.videoHeight.takeIf { it > 0 } ?: cur.height
        var res = if (effWidth > 0 && effHeight > 0) "${effWidth}x${effHeight}" else "Unknown"
        var fps = "Unknown"
        var bitrateStr = "Unavailable"
        var sampleRate = "Unknown"
        var channels = "Unknown"

        val count = try { media.trackCount } catch (_: Throwable) { 0 }
        for (i in 0 until count) {
            val tr = try { media.getTrack(i) } catch (_: Throwable) { null } ?: continue
            when (tr.type) {
                IMedia.Track.Type.Video -> {
                    hasVideoTrack = true
                    val vt = tr as? IMedia.VideoTrack
                    videoCodec = tr.codec ?: "Video"
                    if (vt != null) {
                        if (vt.width > 0 && vt.height > 0) {
                            val swapped = when (vt.orientation) {
                                IMedia.VideoTrack.Orientation.LeftBottom,
                                IMedia.VideoTrack.Orientation.RightTop,
                                IMedia.VideoTrack.Orientation.LeftTop,
                                IMedia.VideoTrack.Orientation.RightBottom -> true
                                else -> false
                            }
                            effWidth = if (swapped) vt.height else vt.width
                            effHeight = if (swapped) vt.width else vt.height
                            res = "${effWidth}x${effHeight}"
                        }
                        if (vt.frameRateDen > 0 && vt.frameRateNum > 0) {
                            fps = String.format(Locale.US, "%.2f fps", vt.frameRateNum.toFloat() / vt.frameRateDen.toFloat())
                        }
                    }
                    if (tr.bitrate > 0) {
                        bitrateStr = "${tr.bitrate / 1000} kbps"
                    }
                }
                IMedia.Track.Type.Audio -> {
                    val at = tr as? IMedia.AudioTrack
                    audioCodec = tr.codec ?: "Audio"
                    if (at != null) {
                        if (at.rate > 0) sampleRate = "${at.rate} Hz"
                        if (at.channels > 0) channels = when (at.channels) {
                            1 -> "1.0 (Mono)"
                            2 -> "2.0 (Stereo)"
                            6 -> "5.1 (6 ch)"
                            8 -> "7.1 (8 ch)"
                            else -> "${at.channels} channels"
                        }
                    }
                }
            }
        }

        val container = cur.title.substringAfterLast('.', "Unknown").uppercase(Locale.US)
        val selAudio = _state.value.audioTracks.firstOrNull { it.id == mp.audioTrack }?.name ?: "None"
        val selSub = _state.value.subtitleTracks.firstOrNull { it.id == mp.spuTrack }?.name ?: "Off"
        val hwStatus = when (_state.value.decoderMode) {
            DecoderMode.SOFTWARE -> "Software (LibVLC FFmpeg)"
            DecoderMode.HARDWARE, DecoderMode.HARDWARE_PLUS -> "Hardware Requested (${_state.value.decoderMode.label})"
            DecoderMode.AUTO -> if (fallbackAttemptedForSeq) "Software Fallback Active" else "Automatic (Hardware Preferred)"
        }

        _state.value = _state.value.copy(
            videoWidth = effWidth,
            videoHeight = effHeight,
            diagnostics = _state.value.diagnostics.copy(
                fileName = cur.title,
                container = container,
                videoCodec = videoCodec,
                audioCodec = audioCodec,
                resolution = res,
                bitDepth = if (videoCodec.contains("10", true)) "10-bit (reported)" else "Standard / Not reported by container",
                frameRate = fps,
                bitrate = bitrateStr,
                audioSampleRate = sampleRate,
                audioChannels = channels,
                selectedAudioTrack = selAudio,
                selectedSubtitleTrack = selSub,
                activeDecoderMode = _state.value.decoderMode.label,
                hardwareStatus = hwStatus,
                speed = _state.value.speed,
                positionMs = _state.value.positionMs,
                durationMs = _state.value.durationMs,
                fallbackEvents = fallbackLog.toList()
            )
        )
    }

    private fun requestAudioFocusIfEnabled() {
        if (!prefs.settings.value.audioFocusEnabled) return
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val listener = AudioManager.OnAudioFocusChangeListener { fc ->
            if (fc == AudioManager.AUDIOFOCUS_LOSS || fc == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                if (mediaPlayer?.isPlaying == true) pausePlayback()
            }
        }
        audioFocusListener = listener
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                .setOnAudioFocusChangeListener(listener)
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(listener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun abandonAudioFocus() {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioFocusListener?.let { am.abandonAudioFocus(it) }
        }
    }

    private fun cleanupTempVaultFile() {
        tempVaultFile?.let { if (it.exists()) it.delete() }
        tempVaultFile = null
    }

    fun release() {
        playbackSeq++
        if (PlaybackService.activeController === this) {
            PlaybackService.activeController = null
        }
        PlaybackService.stop(appContext)
        saveCurrentPositionNow()
        if (prefs.settings.value.restoreNormalSpeedOnExit) {
            prefs.setFloat("def_speed", 1.0f) { s, v -> s.copy(defaultSpeed = v) }
        }
        volumeFadeAnimator?.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        abandonAudioFocus()

        try {
            mediaPlayer?.let { mp ->
                mp.stop()
                if (viewsAttached) {
                    mp.detachViews()
                    viewsAttached = false
                }
                mp.release()
            }
        } catch (_: Throwable) {}
        mediaPlayer = null

        try { activeMedia?.release() } catch (_: Throwable) {}
        activeMedia = null

        try { libVlc?.release() } catch (_: Throwable) {}
        libVlc = null

        cleanupTempVaultFile()
        tempSubFiles.forEach { if (it.exists()) it.delete() }
        tempSubFiles.clear()
        tempIntentVideoFile?.let { if (it.exists()) it.delete() }
        scope.cancel()
    }

    companion object {
        fun formatMs(ms: Long): String {
            if (ms <= 0L) return "00:00"
            val s = ms / 1000L
            val hr = s / 3600L
            val min = (s % 3600L) / 60L
            val sec = s % 60L
            return if (hr > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hr, min, sec)
            } else {
                String.format(Locale.US, "%02d:%02d", min, sec)
            }
        }
    }
}
