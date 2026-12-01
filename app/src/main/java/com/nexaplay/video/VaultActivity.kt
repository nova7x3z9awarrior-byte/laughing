package com.nexaplay.video

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexaplay.video.data.media.MediaScanner
import com.nexaplay.video.data.model.PlaybackQueueHolder
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.vault.VaultManager
import com.nexaplay.video.ui.theme.NexaTheme
import com.nexaplay.video.ui.vault.VaultScreen

class VaultActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val prefs = PrefsRepository.getInstance(this)
        val vaultManager = VaultManager.getInstance(this)
        val scanner = MediaScanner(this, prefs)

        setContent {
            val settings by prefs.settings.collectAsStateWithLifecycle()
            var libraryVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }

            LaunchedEffect(Unit) {
                libraryVideos = scanner.loadCached().videos
            }

            val deleteLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartIntentSenderForResult()
            ) { res ->
                if (res.resultCode == Activity.RESULT_OK) {
                    // Refresh cached list after removal
                }
            }

            BackHandler { finish() }

            NexaTheme(settings = settings) {
                VaultScreen(
                    vaultManager = vaultManager,
                    availableLibraryVideos = libraryVideos,
                    settings = settings,
                    onBack = { finish() },
                    onPlayVaultQueue = { list, idx ->
                        PlaybackQueueHolder.queue = list.toMutableList()
                        PlaybackQueueHolder.currentIndex = idx
                        PlaybackQueueHolder.startInBackground = false
                        startActivity(Intent(this@VaultActivity, PlayerActivity::class.java))
                    },
                    onRequestDeleteOriginalSender = { sender ->
                        try {
                            deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        } catch (_: Exception) {}
                    }
                )
            }
        }
    }
}
