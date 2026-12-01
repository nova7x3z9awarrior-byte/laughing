package com.nexaplay.video

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.weight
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexaplay.video.data.VaultManager
import com.nexaplay.video.data.VaultVideo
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
        val vault = VaultManager(this)
        setContent {
            var pin by remember { mutableStateOf("") }
            var confirmPin by remember { mutableStateOf("") }
            var unlocked by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<String?>(null) }
            var videos by remember { mutableStateOf<List<VaultVideo>>(emptyList()) }
            var busy by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf<String?>(null) }
            val scope = rememberCoroutineScope()
            val isFirstSetup = !vault.hasPin()

            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenMultipleDocuments()
            ) { uris: List<Uri> ->
                if (uris.isNotEmpty()) {
                    scope.launch {
                        busy = true
                        message = "Encrypting selected videos…"
                        val result = withContext(Dispatchers.IO) {
                            uris.mapNotNull { uri ->
                                runCatching { vault.importVideo(uri, displayName(uri)) }.getOrNull()
                            }
                        }
                        videos = withContext(Dispatchers.IO) { vault.list() }
                        busy = false
                        message = if (result.isNotEmpty()) "${result.size} video(s) securely imported." else "Import failed. Please try again."
                    }
                }
            }

            LaunchedEffect(unlocked) {
                if (unlocked) videos = withContext(Dispatchers.IO) { vault.list() }
            }
            BackHandler { finish() }

            NexaPage {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SolidAction("‹  Home", onClick = { finish() })
                        Spacer(Modifier.weight(1f))
                        Text("PRIVATE VAULT", color = NexaText, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    }

                    if (!unlocked) {
                        Column(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("◈", color = NexaText, fontSize = 48.sp)
                            Text(if (isFirstSetup) "Create your Vault PIN" else "Unlock your Vault", color = NexaText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("Your videos are encrypted on this device.", color = NexaMuted, modifier = Modifier.padding(top = 8.dp, bottom = 22.dp))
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
                    } else {
                        SectionHeading("Your private videos", "${videos.size} encrypted items")
                        SolidAction("＋  Import videos", onClick = { importLauncher.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth())
                        if (busy) Text(message ?: "Working…", color = NexaMuted)
                        else message?.let { Text(it, color = NexaMuted, fontSize = 12.sp) }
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

    private fun displayName(uri: Uri): String {
        val projection = arrayOf(android.provider.OpenableColumns.DISPLAY_NAME)
        contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0) return cursor.getString(index) ?: "Video"
            }
        }
        return uri.lastPathSegment ?: "Video"
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> "%.0f MB".format(bytes / (1024.0 * 1024.0))
        else -> "%.0f KB".format(bytes / 1024.0)
    }
}