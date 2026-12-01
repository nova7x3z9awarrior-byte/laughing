package com.nexaplay.video

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nexaplay.video.data.VaultManager
import com.nexaplay.video.data.VaultVideo
import com.nexaplay.video.data.VideoItem
import com.nexaplay.video.ui.NexaBlue
import com.nexaplay.video.ui.NexaMuted
import com.nexaplay.video.ui.NexaPage
import com.nexaplay.video.ui.NexaText
import com.nexaplay.video.ui.SectionHeading
import com.nexaplay.video.ui.SolidAction
import com.nexaplay.video.ui.VideoRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VaultActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE)
        val vault = VaultManager(this)
        setContent {
            val context = LocalContext.current
            var pin by remember { mutableStateOf("") }
            var confirmPin by remember { mutableStateOf("") }
            var unlocked by remember { mutableStateOf(false) }
            var selecting by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<String?>(null) }
            var videos by remember { mutableStateOf<List<VaultVideo>>(emptyList()) }
            var availableVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
            var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
            var hasVideoPermission by remember { mutableStateOf(false) }
            var busy by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf<String?>(null) }
            val scope = rememberCoroutineScope()
            val isFirstSetup = !vault.hasPin()
            val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO
                else Manifest.permission.READ_EXTERNAL_STORAGE

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasVideoPermission = granted
                if (granted && selecting) {
                    scope.launch { availableVideos = withContext(Dispatchers.IO) { scanVideos() } }
                } else if (!granted) {
                    message = "Video access is needed to choose videos for your Vault."
                }
            }

            LaunchedEffect(unlocked) {
                if (unlocked) videos = withContext(Dispatchers.IO) { vault.list() }
            }
            LaunchedEffect(unlocked, selecting) {
                if (unlocked && selecting) {
                    hasVideoPermission = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                    if (hasVideoPermission) {
                        availableVideos = withContext(Dispatchers.IO) { scanVideos() }
                    } else {
                        permissionLauncher.launch(permission)
                    }
                }
            }

            BackHandler {
                if (selecting) {
                    selecting = false
                    selectedUris = emptySet()
                } else finish()
            }

            NexaPage {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SolidAction(if (selecting) "‹  Vault" else "‹  Home", onClick = {
                            if (selecting) {
                                selecting = false
                                selectedUris = emptySet()
                            } else finish()
                        })
                        Spacer(Modifier.weight(1f))
                        Text(if (selecting) "IMPORT VIDEOS" else "PRIVATE VAULT", color = NexaText, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    }

                    if (!unlocked) {
                        Column(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("◈", color = NexaText, fontSize = 48.sp)
                            Text(if (isFirstSetup) "Create your Vault PIN" else "Unlock your Vault", color = NexaText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("Your videos and their names are encrypted on this device.", color = NexaMuted, modifier = Modifier.padding(top = 8.dp, bottom = 22.dp))
                            OutlinedTextField(
                                value = pin,
                                onValueChange = { pin = it.filter(Char::isDigit).take(12); error = null },
                                label = { Text("4–12 digit PIN") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true
                            )
                            if (isFirstSetup) {
                                OutlinedTextField(
                                    value = confirmPin,
                                    onValueChange = { confirmPin = it.filter(Char::isDigit).take(12); error = null },
                                    label = { Text("Confirm PIN") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.padding(top = 10.dp)
                                )
                            }
                            error?.let { Text(it, color = androidx.compose.ui.graphics.Color(0xFFFF7777), modifier = Modifier.padding(top = 8.dp)) }
                            SolidAction(if (isFirstSetup) "Create secure Vault" else "Unlock", onClick = {
                                try {
                                    if (isFirstSetup) {
                                        if (pin.length < 4 || pin != confirmPin) error = "PINs must match and contain at least 4 digits."
                                        else {
                                            vault.setPin(pin)
                                            unlocked = true
                                        }
                                    } else {
                                        if (vault.verifyPin(pin)) unlocked = true else error = "Incorrect PIN."
                                    }
                                } catch (t: Throwable) { error = t.message ?: "Unable to unlock Vault." }
                            }, modifier = Modifier.padding(top = 18.dp))
                        }
                    } else if (selecting) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Image(painterResource(R.mipmap.ic_launcher), contentDescription = "Nexa logo", modifier = Modifier.height(42.dp))
                            Column {
                                Text("NEXA", color = NexaText, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                                Text("SELECT VIDEOS FOR YOUR VAULT", color = NexaMuted, fontSize = 9.sp, letterSpacing = 1.sp)
                            }
                        }
                        SectionHeading("Choose videos", "Select one or more videos to encrypt")
                        if (!hasVideoPermission) {
                            Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(message ?: "Allow access to your video library.", color = NexaMuted)
                                SolidAction("Grant video access", onClick = { permissionLauncher.launch(permission) }, modifier = Modifier.padding(top = 12.dp))
                            }
                        } else if (availableVideos.isEmpty()) {
                            Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text("No videos found", color = NexaText, fontWeight = FontWeight.SemiBold)
                                Text("Your device video library is empty.", color = NexaMuted, modifier = Modifier.padding(top = 8.dp))
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(availableVideos, key = { it.id }) { item ->
                                    val selected = item.uri.toString() in selectedUris
                                    VideoRow(
                                        title = item.title,
                                        subtitle = item.width.toString() + " × " + item.height + "  •  " + formatBytes(item.sizeBytes),
                                        durationMs = item.durationMs,
                                        thumbnailUri = item.uri,
                                        onClick = {
                                            selectedUris = if (selected) selectedUris - item.uri.toString()
                                                else selectedUris + item.uri.toString()
                                        },
                                        trailing = {
                                            Text(if (selected) "✓" else "○", color = if (selected) NexaBlue else NexaMuted, fontSize = 22.sp, modifier = Modifier.padding(8.dp))
                                        }
                                    )
                                }
                            }
                        }
                        SolidAction(
                            "Encrypt selected (" + selectedUris.size + ")",
                            onClick = {
                                if (selectedUris.isNotEmpty() && !busy) {
                                    val chosen = availableVideos.filter { it.uri.toString() in selectedUris }
                                    scope.launch {
                                        busy = true
                                        message = "Encrypting selected videos…"
                                        val imported = withContext(Dispatchers.IO) {
                                            chosen.mapNotNull { item ->
                                                runCatching { vault.importVideo(item.uri, item.title) }.getOrNull()
                                            }
                                        }
                                        videos = withContext(Dispatchers.IO) { vault.list() }
                                        busy = false
                                        selecting = false
                                        selectedUris = emptySet()
                                        message = imported.size.toString() + " video(s) securely imported."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (busy) Text(message ?: "Encrypting…", color = NexaMuted)
                    } else {
                        SectionHeading("Your private videos", videos.size.toString() + " encrypted items")
                        SolidAction("＋  Import videos", onClick = {
                            message = null
                            selectedUris = emptySet()
                            selecting = true
                        }, modifier = Modifier.fillMaxWidth())
                        if (message != null) Text(message!!, color = NexaMuted, fontSize = 12.sp)
                        if (videos.isEmpty()) {
                            Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text("Your Vault is empty", color = NexaText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                Text("Import videos to encrypt and hide them here.", color = NexaMuted, modifier = Modifier.padding(top = 8.dp))
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(videos, key = { it.id }) { item ->
                                    VideoRow(
                                        title = item.title,
                                        subtitle = "Encrypted private video  •  " + formatBytes(item.sizeBytes),
                                        durationMs = 0L,
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                try {
                                                    val file = withContext(Dispatchers.IO) { vault.decryptToCache(item) }
                                                    startActivity(Intent(this@VaultActivity, PlayerActivity::class.java)
                                                        .putExtra(PlayerActivity.EXTRA_SINGLE_URI, Uri.fromFile(file).toString())
                                                        .putExtra(PlayerActivity.EXTRA_SINGLE_TITLE, item.title)
                                                        .putExtra(PlayerActivity.EXTRA_DELETE_TEMP, true))
                                                } catch (t: Throwable) { message = t.message ?: "Unable to open this video." }
                                                busy = false
                                            }
                                        },
                                        trailing = {
                                            Text("×", color = NexaMuted, fontSize = 22.sp, modifier = Modifier.padding(8.dp).clickable {
                                                scope.launch {
                                                    withContext(Dispatchers.IO) { vault.delete(item) }
                                                    videos = withContext(Dispatchers.IO) { vault.list() }
                                                }
                                            })
                                        }
                                    )
                                }
                            }
                        }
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

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> "%.0f MB".format(bytes / (1024.0 * 1024.0))
        else -> "%.0f KB".format(bytes / 1024.0)
    }
}
