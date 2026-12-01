package com.nexaplay.video

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.vault.VaultManager
import com.nexaplay.video.ui.settings.DecoderCodecsScreen
import com.nexaplay.video.ui.settings.SettingsScreen
import com.nexaplay.video.ui.settings.ThemeEditorScreen
import com.nexaplay.video.ui.theme.NexaTheme

private enum class SettingsSubPage { MAIN, THEME, DECODER }

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val prefs = PrefsRepository.getInstance(this)
        val vaultManager = VaultManager.getInstance(this)

        setContent {
            val settings by prefs.settings.collectAsStateWithLifecycle()
            var page by remember { mutableStateOf(SettingsSubPage.MAIN) }

            val safLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree()
            ) { uri ->
                if (uri != null) {
                    try {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: Exception) {}
                    prefs.addSafFolderUri(uri.toString())
                }
            }

            BackHandler {
                if (page != SettingsSubPage.MAIN) page = SettingsSubPage.MAIN else finish()
            }

            NexaTheme(settings = settings) {
                when (page) {
                    SettingsSubPage.THEME -> ThemeEditorScreen(prefs, settings) { page = SettingsSubPage.MAIN }
                    SettingsSubPage.DECODER -> DecoderCodecsScreen(prefs, settings) { page = SettingsSubPage.MAIN }
                    SettingsSubPage.MAIN -> SettingsScreen(
                        prefs = prefs,
                        settings = settings,
                        vaultManager = vaultManager,
                        onBack = { finish() },
                        onSelectLocal = {
                            startActivity(
                                Intent(this@SettingsActivity, MainActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            )
                            finish()
                        },
                        onSelectMe = { finish() },
                        onOpenThemeEditor = { page = SettingsSubPage.THEME },
                        onOpenDecoderCodecs = { page = SettingsSubPage.DECODER },
                        onOpenVault = { startActivity(Intent(this@SettingsActivity, VaultActivity::class.java)) },
                        onAddSafFolder = { safLauncher.launch(null) },
                        onScanLibrary = {}
                    )
                }
            }
        }
    }
}
