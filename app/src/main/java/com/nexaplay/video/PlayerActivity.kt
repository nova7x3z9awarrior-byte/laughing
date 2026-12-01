package com.nexaplay.video

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.nexaplay.video.data.formatDuration
import com.nexaplay.video.ui.NexaBlue
import com.nexaplay.video.ui.NexaMuted
import com.nexaplay.video.ui.NexaSurface
import com.nexaplay.video.ui.NexaSurfaceRaised
import com.nexaplay.video.ui.NexaText
import kotlinx.coroutines.delay
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File

class PlayerActivity : ComponentActivity() {
    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var temporaryFile: File? = null
    private var queue = arrayListOf<String>()
    private var titles = arrayListOf<String>()
    private var currentIndex = 0
    private var activeTitle by mutableStateOf("Video")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        queue = intent.getStringArrayListExtra(EXTRA_QUEUE) ?: arrayListOf()
        titles = intent.getStringArrayListExtra(EXTRA_TITLES) ?: arrayListOf()
        currentIndex = intent.getIntExtra(EXTRA_INDEX, 0)
        val singleUri = intent.getStringExtra(EXTRA_SINGLE_URI) ?: if (intent.action == Intent.ACTION_VIEW) intent.data?.toString() else null
        val singleTitle = intent.getStringExtra(EXTRA_SINGLE_TITLE)
        if (singleUri != null) {
            queue = arrayListOf(singleUri)
            titles = arrayListOf(singleTitle ?: "Video")
            currentIndex = 0
            if (intent.getBooleanExtra(EXTRA_DELETE_TEMP, false)) {
                temporaryFile = File(Uri.parse(singleUri).path ?: "")
            }
        }
        if (queue.isNotEmpty()) activeTitle = titles.getOrNull(currentIndex) ?: "Video"
        if (queue.isEmpty()) {
            finish()
            return
        }

        val options = arrayListOf(
            "--aout=android_audiotrack",
            "--file-caching=200",
            "--network-caching=600",
            "--input-fast-seek",
            "--avcodec-fast",
            "--no-stats",
            "--no-video-title-show"
        )
        try {
            libVlc = LibVLC(this, options)
            mediaPlayer = MediaPlayer(libVlc)
        } catch (_: Throwable) {
            finish()
            return
        }

        setContent {
            PlayerSurface(
                player = mediaPlayer!!,
                title = activeTitle,
                onReady = { playIndex(currentIndex) },
                onBack = { finish() },
                onPrevious = { if (currentIndex > 0) { currentIndex--; playIndex(currentIndex) } },
                onNext = { if (currentIndex < queue.lastIndex) { currentIndex++; playIndex(currentIndex) } }
            )
        }
    }

    private fun playIndex(index: Int) {
        val player = mediaPlayer ?: return
        val engine = libVlc ?: return
        activeTitle = titles.getOrNull(index) ?: "Video"
        runCatching {
            val media = Media(engine, Uri.parse(queue[index]))
            player.media = media
            media.release()
            player.play()
        }
    }

    override fun onDestroy() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.detachViews() }
        runCatching { mediaPlayer?.release() }
        runCatching { libVlc?.release() }
        temporaryFile?.delete()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_QUEUE = "queue"
        const val EXTRA_TITLES = "titles"
        const val EXTRA_INDEX = "index"
        const val EXTRA_SINGLE_URI = "single_uri"
        const val EXTRA_SINGLE_TITLE = "single_title"
        const val EXTRA_DELETE_TEMP = "delete_temp"
    }
}

@Composable
private fun PlayerSurface(
    player: MediaPlayer,
    title: String,
    onReady: () -> Unit,
    onBack: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("player_controls", 0) }
    var showControls by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var customize by remember { mutableStateOf(false) }
    var speedMenu by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(true) }
    var progressThickness by remember { mutableFloatStateOf(prefs.getFloat("progress_thickness", 3f)) }
    var progressWidth by remember { mutableFloatStateOf(prefs.getFloat("progress_width", 1f)) }
    var aspect by remember { mutableStateOf("Fit") }

    LaunchedEffect(Unit) {
        while (true) {
            position = player.time.coerceAtLeast(0L)
            duration = player.length.coerceAtLeast(0L)
            playing = player.isPlaying
            delay(250)
        }
    }
    LaunchedEffect(showControls, locked, customize) {
        if (showControls && !locked && !customize) {
            delay(3600)
            showControls = false
        }
    }
    DisposableEffect(showControls) {
        val activity = context as? ComponentActivity
        if (activity != null) {
            val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            if (showControls) controller.show(WindowInsetsCompat.Type.systemBars())
            else controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { }
    }

    BackHandler { onBack() }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { viewContext ->
                VLCVideoLayout(viewContext).also { layout ->
                    player.attachViews(layout, null, false, false)
                    onReady()
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier.fillMaxSize().pointerInput(locked) {
                detectTapGestures {
                    if (locked) showControls = true else showControls = !showControls
                }
            }
        )

        if (locked) {
            Surface(
                color = NexaSurface,
                shape = RoundedCornerShape(50),
                modifier = Modifier.align(Alignment.CenterEnd).padding(18.dp)
                    .clickable { locked = false; showControls = true }
            ) {
                Text("Unlock", color = NexaText, modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp))
            }
        }

        if (showControls && !locked) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF10151D)).padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("‹", color = NexaText, fontSize = 30.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 14.dp))
                        Text(title, color = NexaText, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                        Text("Lock", color = NexaMuted, modifier = Modifier.clickable { locked = true; showControls = false }.padding(8.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayerTool("Speed") { speedMenu = true }
                        PlayerTool(aspect) { aspect = when (aspect) { "Fit" -> "Fill"; "Fill" -> "Crop"; else -> "Fit" }; player.aspectRatio = when (aspect) { "Fill" -> "16:9"; "Crop" -> "4:3"; else -> null } }
                        PlayerTool("Customize") { customize = !customize }
                        DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                                DropdownMenuItem(
                                    text = { Text("${value}×") },
                                    onClick = { speed = value; player.setRate(value); speedMenu = false }
                                )
                            }
                        }
                    }
                }

                if (customize) {
                    Surface(color = Color(0xFF151B24), shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp)) {
                            Text("Playback controls", color = NexaText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Progress thickness", color = NexaMuted, modifier = Modifier.padding(top = 12.dp))
                            Slider(value = progressThickness, onValueChange = { progressThickness = it }, valueRange = 1f..8f)
                            Text("Progress bar width", color = NexaMuted)
                            Slider(value = progressWidth, onValueChange = { progressWidth = it }, valueRange = 0.55f..1f)
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                PlayerTool("Done") {
                                    prefs.edit().putFloat("progress_thickness", progressThickness)
                                        .putFloat("progress_width", progressWidth).apply()
                                    customize = false
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().background(Color(0xFF10151D)).padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatDuration(position), color = NexaText, fontSize = 12.sp)
                            Text(formatDuration(duration), color = NexaMuted, fontSize = 12.sp)
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Canvas(
                                modifier = Modifier.fillMaxWidth(progressWidth).height(28.dp)
                                    .pointerInput(duration) {
                                        detectTapGestures { tap ->
                                            if (duration > 0) player.time = (duration * (tap.x / size.width).coerceIn(0f, 1f)).toLong()
                                        }
                                    }
                                    .pointerInput(duration) {
                                        detectDragGestures { change, _ ->
                                            if (duration > 0) player.time = (duration * (change.position.x / size.width).coerceIn(0f, 1f)).toLong()
                                        }
                                    }
                            ) {
                                val centerY = size.height / 2f
                                val endX = size.width
                                val progressX = if (duration > 0) endX * (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                                val stroke = progressThickness.dp.toPx()
                                drawLine(Color(0xFF3A4553), Offset(0f, centerY), Offset(endX, centerY), strokeWidth = stroke)
                                drawLine(NexaBlue, Offset(0f, centerY), Offset(progressX, centerY), strokeWidth = stroke)
                                drawCircle(NexaBlue, radius = stroke * 1.35f, center = Offset(progressX, centerY))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Previous", color = NexaMuted, modifier = Modifier.clickable(onClick = onPrevious).padding(14.dp))
                            Text(if (playing) "Ⅱ" else "▶", color = NexaText, fontSize = 30.sp, modifier = Modifier.clickable {
                                if (player.isPlaying) player.pause() else player.play()
                                playing = player.isPlaying
                            }.padding(horizontal = 28.dp, vertical = 8.dp))
                            Text("Next", color = NexaMuted, modifier = Modifier.clickable(onClick = onNext).padding(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerTool(label: String, onClick: () -> Unit) {
    Surface(
        color = NexaSurfaceRaised,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(label, color = NexaText, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp))
    }
}