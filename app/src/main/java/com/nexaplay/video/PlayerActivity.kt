package com.nexaplay.video

import android.app.PictureInPictureParams
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Rational
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexaplay.video.data.media.FileOperations
import com.nexaplay.video.data.model.OrientationPref
import com.nexaplay.video.data.model.PlaybackQueueHolder
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.vault.VaultManager
import com.nexaplay.video.playback.NexaPlayerController
import com.nexaplay.video.ui.player.PlayerScreen
import com.nexaplay.video.ui.theme.NexaTheme
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File
import java.io.FileOutputStream

class PlayerActivity : AppCompatActivity() {
    private lateinit var prefs: PrefsRepository
    private lateinit var vaultManager: VaultManager
    private lateinit var controller: NexaPlayerController
    private var isInPipState by mutableStateOf(false)
    private var brightnessFraction by mutableStateOf(-1f)
    private var volumePercentState by mutableIntStateOf(50)
    private var manualOrientationOverride by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        prefs = PrefsRepository.getInstance(this)
        vaultManager = VaultManager.getInstance(this)
        controller = NexaPlayerController(
            context = this,
            prefs = prefs,
            vaultManager = vaultManager,
            onFinishPlayer = { finish() }
        )

        handleLaunchIntent(intent)
        val initialVideo = PlaybackQueueHolder.queue.getOrNull(PlaybackQueueHolder.currentIndex)
        applyOrientationPreference(
            pref = prefs.settings.value.defaultOrientation,
            videoWidth = initialVideo?.width ?: 0,
            videoHeight = initialVideo?.height ?: 0
        )
        updateKeepScreenOn(prefs.settings.value.keepScreenOn)
        syncInitialVolumePercent()

        if (prefs.settings.value.immersiveStart) {
            updateSystemBars(controlsVisible = false)
        }

        setContent {
            val settings by prefs.settings.collectAsStateWithLifecycle()
            val playerState by controller.state.collectAsStateWithLifecycle()

            LaunchedEffect(settings.keepScreenOn) {
                updateKeepScreenOn(settings.keepScreenOn)
            }

            LaunchedEffect(playerState.currentVideo?.stableKey) {
                manualOrientationOverride = false
            }

            LaunchedEffect(
                settings.defaultOrientation,
                playerState.videoWidth,
                playerState.videoHeight,
                manualOrientationOverride
            ) {
                if (!manualOrientationOverride) {
                    applyOrientationPreference(
                        pref = settings.defaultOrientation,
                        videoWidth = playerState.videoWidth,
                        videoHeight = playerState.videoHeight
                    )
                }
            }

            val subPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val name = FileOperations.resolveDisplayName(this@PlayerActivity, uri)
                    controller.addExternalSubtitle(uri, name)
                }
            }

            BackHandler {
                finish()
            }

            NexaTheme(settings = settings) {
                PlayerScreen(
                    controller = controller,
                    state = playerState,
                    settings = settings,
                    prefs = prefs,
                    isInPip = isInPipState,
                    brightnessPercent = ((if (brightnessFraction < 0f) 0.5f else brightnessFraction) * 100f).toInt(),
                    volumePercent = volumePercentState,
                    onAdjustBrightness = { delta -> adjustBrightness(delta) },
                    onAdjustVolume = { delta -> adjustVolume(delta) },
                    onControlsVisibilityChanged = { visible -> updateSystemBars(visible) },
                    onToggleOrientation = { cycleOrientation() },
                    onPickExternalSubtitle = { subPicker.launch(arrayOf("*/*")) },
                    onEnterPip = { enterPipIfSupported() },
                    onOpenSettings = { startActivity(Intent(this@PlayerActivity, SettingsActivity::class.java)) },
                    onBack = { finish() }
                )
            }
        }

        controller.playCurrentIndex()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (handleLaunchIntent(intent)) {
            controller.playCurrentIndex()
        }
    }

    private fun handleLaunchIntent(intent: Intent?): Boolean {
        val dataUri: Uri? = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && dataUri != null) {
            val name = FileOperations.resolveDisplayName(this, dataUri)
            val extItem = VideoItem(
                id = null,
                title = name,
                path = dataUri.toString(),
                uriString = dataUri.toString(),
                folderId = "external",
                folderName = "External",
                isSafItem = dataUri.scheme == "content"
            )
            PlaybackQueueHolder.queue = mutableListOf(extItem)
            PlaybackQueueHolder.currentIndex = 0
            PlaybackQueueHolder.startInBackground = false
            return true
        }
        return false
    }

    private fun updateSystemBars(controlsVisible: Boolean) {
        val s = prefs.settings.value
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (!controlsVisible) {
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            if (s.showStatusBarClock) insetsController.show(WindowInsetsCompat.Type.statusBars())
            else insetsController.hide(WindowInsetsCompat.Type.statusBars())
            if (s.showNavBarWithControls) insetsController.show(WindowInsetsCompat.Type.navigationBars())
            else insetsController.hide(WindowInsetsCompat.Type.navigationBars())
        }
    }

    private fun updateKeepScreenOn(keep: Boolean) {
        if (keep) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun applyOrientationPreference(
        pref: OrientationPref,
        videoWidth: Int = 0,
        videoHeight: Int = 0
    ) {
        requestedOrientation = when (pref) {
            OrientationPref.LANDSCAPE, OrientationPref.ROTATE_90 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationPref.PORTRAIT, OrientationPref.ROTATE_180 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            OrientationPref.ROTATE_270 -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            OrientationPref.SYSTEM_SENSOR -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
            OrientationPref.AUTO_VIDEO -> when {
                videoWidth > 0 && videoHeight > 0 && videoWidth > videoHeight ->
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                videoWidth > 0 && videoHeight > 0 ->
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    private fun cycleOrientation() {
        manualOrientationOverride = true
        val currentlyLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        requestedOrientation = if (currentlyLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    private fun syncInitialVolumePercent() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        volumePercentState = ((cur.toFloat() / max) * 100f).toInt().coerceIn(0, 100)
    }

    private fun adjustBrightness(deltaNorm: Float): Int {
        if (brightnessFraction < 0f) {
            val cur = window.attributes.screenBrightness
            brightnessFraction = if (cur in 0f..1f) cur else 0.5f
        }
        brightnessFraction = (brightnessFraction + deltaNorm).coerceIn(0.01f, 1.0f)
        val lp = window.attributes
        lp.screenBrightness = brightnessFraction
        window.attributes = lp
        return (brightnessFraction * 100f).toInt().coerceIn(1, 100)
    }

    private var accumVolDelta = 0f
    private fun adjustVolume(deltaNorm: Float): Int {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return volumePercentState
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        accumVolDelta += deltaNorm * max
        val step = accumVolDelta.toInt()
        if (step != 0) {
            accumVolDelta -= step
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val next = (cur + step).coerceIn(0, max)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
            volumePercentState = ((next.toFloat() / max) * 100f).toInt().coerceIn(0, 100)
        } else {
            val pct = (volumePercentState + (deltaNorm * 100f)).toInt().coerceIn(0, 100)
            volumePercentState = pct
        }
        return volumePercentState
    }

    private fun captureVideoScreenshot(layout: VLCVideoLayout?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(this, "Screenshot requires Android 8.0+", Toast.LENGTH_SHORT).show()
            return
        }
        val surfaceView = findSurfaceView(layout)
        val w = (surfaceView?.width ?: window.decorView.width).coerceAtLeast(1)
        val h = (surfaceView?.height ?: window.decorView.height).coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val handler = Handler(Looper.getMainLooper())
        val callback = PixelCopy.OnPixelCopyFinishedListener { res ->
            if (res == PixelCopy.SUCCESS) {
                val saved = saveScreenshotBitmap(bmp)
                Toast.makeText(this, if (saved) "Screenshot saved to Pictures/NexaPlayer" else "Failed to save screenshot", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Unable to capture frame", Toast.LENGTH_SHORT).show()
            }
            bmp.recycle()
        }
        try {
            if (surfaceView != null && surfaceView.holder.surface.isValid) {
                PixelCopy.request(surfaceView, bmp, callback, handler)
            } else {
                PixelCopy.request(window, bmp, callback, handler)
            }
        } catch (_: Exception) {
            bmp.recycle()
            Toast.makeText(this, "Screenshot unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun findSurfaceView(root: View?): SurfaceView? {
        if (root == null) return null
        if (root is SurfaceView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findSurfaceView(root.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private fun saveScreenshotBitmap(bmp: Bitmap): Boolean {
        val name = "NexaShot_${System.currentTimeMillis()}.png"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cv = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NexaPlayer")
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return false
                contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                true
            } else {
                val dir = File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "NexaPlayer").apply { mkdirs() }
                FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun enterPipIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: Exception) {
                Toast.makeText(this, "Picture-in-Picture unavailable", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (prefs.settings.value.autoPipOnLeave && controller.state.value.isPlaying) {
            enterPipIfSupported()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipState = isInPictureInPictureMode
    }

    override fun onPause() {
        super.onPause()
        controller.saveCurrentPositionNow()
        val keepPlaying = isInPipState || controller.state.value.isBackgroundPlay
        if (!keepPlaying && !isFinishing) {
            controller.pausePlayback()
        }
    }

    override fun onStop() {
        super.onStop()
        val keepPlaying = isInPipState || controller.state.value.isBackgroundPlay
        if (!keepPlaying) {
            controller.detachVideoLayoutIfNeeded(isInPipState)
        }
    }

    override fun onRestart() {
        super.onRestart()
        controller.reattachIfNeeded()
    }

    override fun onDestroy() {
        controller.release()
        super.onDestroy()
    }
}
