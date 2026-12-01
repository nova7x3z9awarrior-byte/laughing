package com.nexaplay.video

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nexaplay.video.data.VideoItem
import com.nexaplay.video.ui.NexaBlue
import com.nexaplay.video.ui.NexaMuted
import com.nexaplay.video.ui.NexaPage
import com.nexaplay.video.ui.NexaText
import com.nexaplay.video.ui.SectionHeading
import com.nexaplay.video.ui.SolidAction
import com.nexaplay.video.ui.VideoRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
            var loading by remember { mutableStateOf(true) }
            var permissionGranted by remember { mutableStateOf(false) }
            var refreshKey by remember { mutableStateOf(0) }

            val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO
                else Manifest.permission.READ_EXTERNAL_STORAGE
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                permissionGranted = granted
                if (granted) refreshKey++
                loading = false
            }

            LaunchedEffect(Unit) {
                permissionGranted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                // Defer the permission prompt until the user taps Grant access.
                // This avoids launching an activity-result dialog during first composition.
                loading = false
            }

            LaunchedEffect(permissionGranted, refreshKey) {
                if (permissionGranted) {
                    loading = true
                    videos = withContext(Dispatchers.IO) {
                        runCatching { scanVideos() }.getOrElse { emptyList() }
                    }
                    loading = false
                }
            }

            NexaPage {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(painterResource(R.mipmap.ic_launcher), contentDescription = "Nexa Player logo", modifier = Modifier.height(42.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("NEXA", color = NexaText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            Text("VIDEO PLAYER", color = NexaMuted, fontSize = 10.sp, letterSpacing = 2.sp)
                        }
                        SolidAction("Vault", onClick = { startActivity(Intent(this@MainActivity, VaultActivity::class.java)) })
                    }

                    SectionHeading("Your videos", if (permissionGranted) "${videos.size} videos on this device" else "Allow video access to build your library")

                    if (loading) {
                        Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(color = NexaBlue)
                            Text("Scanning your library…", color = NexaMuted, modifier = Modifier.padding(top = 12.dp))
                        }
                    } else if (!permissionGranted) {
                        Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text("Your videos stay on your device.", color = NexaText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("Grant video access to show your library.", color = NexaMuted, modifier = Modifier.padding(vertical = 12.dp))
                            SolidAction("Grant access", onClick = { permissionLauncher.launch(permission) })
                        }
                    } else if (videos.isEmpty()) {
                        Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text("No videos found", color = NexaText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text("Videos stored on this device will appear here.", color = NexaMuted, modifier = Modifier.padding(top = 8.dp))
                            SolidAction("Refresh library", onClick = { refreshKey++ }, modifier = Modifier.padding(top = 16.dp))
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(videos, key = { _, item -> item.id }) { index, item ->
                                VideoRow(
                                    title = item.title,
                                    subtitle = item.width.toString() + " × " + item.height + "  •  " + formatBytes(item.sizeBytes),
                                    durationMs = item.durationMs,
                                    thumbnailUri = item.uri,
                                    onClick = { openPlayer(videos, index) }
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        Text("PRIVATE BY DESIGN  •  VIDEO WITH SOUND", color = NexaMuted, fontSize = 10.sp, letterSpacing = 1.sp)
                    }
                }
            }
        }
    }

    private fun scanVideos(): List<VideoItem> {
        val result = mutableListOf<VideoItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )
        contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            MediaStore.Video.Media.DATE_ADDED + " DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                result += VideoItem(
                    id = id,
                    title = cursor.getString(nameCol) ?: "Video",
                    uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
                    durationMs = cursor.getLong(durationCol),
                    sizeBytes = cursor.getLong(sizeCol),
                    width = cursor.getInt(widthCol),
                    height = cursor.getInt(heightCol)
                )
            }
        }
        return result
    }

    private fun openPlayer(list: List<VideoItem>, index: Int) {
        val intent = Intent(this, PlayerActivity::class.java)
            .putStringArrayListExtra(PlayerActivity.EXTRA_QUEUE, ArrayList(list.map { it.uri.toString() }))
            .putStringArrayListExtra(PlayerActivity.EXTRA_TITLES, ArrayList(list.map { it.title }))
            .putExtra(PlayerActivity.EXTRA_INDEX, index)
        startActivity(intent)
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> "%.0f MB".format(bytes / (1024.0 * 1024.0))
        else -> "%.0f KB".format(bytes / 1024.0)
    }
}