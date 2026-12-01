package com.nexaplay.video

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexaplay.video.data.media.FileOperations
import com.nexaplay.video.data.model.BottomTab
import com.nexaplay.video.ui.components.PinLockPad
import com.nexaplay.video.ui.home.ActiveOverlayScreen
import com.nexaplay.video.ui.home.HomeScreen
import com.nexaplay.video.ui.home.MainViewModel
import com.nexaplay.video.ui.settings.DecoderCodecsScreen
import com.nexaplay.video.ui.settings.SettingsScreen
import com.nexaplay.video.ui.settings.ThemeEditorScreen
import com.nexaplay.video.ui.theme.NexaTheme
import com.nexaplay.video.ui.theme.NexaThemeTokens
import com.nexaplay.video.ui.vault.VaultScreen

class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val settings by viewModel.prefs.settings.collectAsStateWithLifecycle()
            val libraryVersion by viewModel.prefs.libraryVersion.collectAsStateWithLifecycle()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            var appUnlocked by remember {
                mutableStateOf(!(settings.appLockEnabled && viewModel.vaultManager.hasPin()))
            }
            var appPinBuffer by remember { mutableStateOf("") }
            var appPinError by remember { mutableStateOf<String?>(null) }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { grants ->
                if (grants.values.any { it } || viewModel.hasMediaPermission()) {
                    viewModel.onPermissionGranted()
                } else {
                    viewModel.onPermissionDenied()
                }
            }

            val safLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree()
            ) { uri ->
                if (uri != null) {
                    try {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    } catch (_: Exception) {
                        try {
                            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        } catch (_: Exception) {}
                    }
                    viewModel.addSafFolder(uri)
                }
            }

            val deleteSenderLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartIntentSenderForResult()
            ) { res ->
                viewModel.onPendingDeleteResult(res.resultCode == Activity.RESULT_OK)
            }

            LaunchedEffect(uiState.pendingDeleteIntentSender) {
                uiState.pendingDeleteIntentSender?.let { sender ->
                    try {
                        deleteSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                    } catch (_: Exception) {
                        viewModel.onPendingDeleteResult(false)
                    }
                }
            }

            fun requestVideoPermissions() {
                val perms = when {
                    Build.VERSION.SDK_INT >= 34 -> arrayOf(
                        Manifest.permission.READ_MEDIA_VIDEO,
                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    )
                    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
                    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
                permissionLauncher.launch(perms)
            }

            LaunchedEffect(Unit) {
                if (!viewModel.hasMediaPermission()) {
                    requestVideoPermissions()
                }
            }

            NexaTheme(settings = settings) {
                if (!appUnlocked) {
                    val canBio = remember(settings.vaultBiometricEnabled) {
                        settings.vaultBiometricEnabled &&
                            BiometricManager.from(this@MainActivity).canAuthenticate(
                                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
                            ) == BiometricManager.BIOMETRIC_SUCCESS
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(NexaThemeTokens.colors.mainBackground)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        PinLockPad(
                            title = "Nexa Player Locked",
                            subtitle = "Enter your PIN to access your library",
                            enteredLength = appPinBuffer.length,
                            errorText = appPinError,
                            showBiometricButton = canBio,
                            onDigit = { d ->
                                if (appPinBuffer.length < 4) {
                                    appPinError = null
                                    appPinBuffer += d
                                    if (appPinBuffer.length == 4) {
                                        if (viewModel.vaultManager.verifyPin(appPinBuffer)) {
                                            appPinBuffer = ""
                                            appUnlocked = true
                                        } else {
                                            appPinError = "Incorrect PIN"
                                            appPinBuffer = ""
                                        }
                                    }
                                }
                            },
                            onBackspace = { if (appPinBuffer.isNotEmpty()) appPinBuffer = appPinBuffer.dropLast(1) },
                            onClear = { appPinBuffer = ""; appPinError = null },
                            onBiometricClick = {
                                val prompt = BiometricPrompt(
                                    this@MainActivity,
                                    ContextCompat.getMainExecutor(this@MainActivity),
                                    object : BiometricPrompt.AuthenticationCallback() {
                                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                            appUnlocked = true
                                        }
                                    }
                                )
                                prompt.authenticate(
                                    BiometricPrompt.PromptInfo.Builder()
                                        .setTitle("Unlock Nexa Player")
                                        .setNegativeButtonText("Use PIN")
                                        .build()
                                )
                            }
                        )
                    }
                    return@NexaTheme
                }

                // Contextual Back Navigation Hierarchy
                BackHandler {
                    when {
                        uiState.selectedVideoKeys.isNotEmpty() -> viewModel.clearSelection()
                        uiState.overlayScreen != ActiveOverlayScreen.NONE -> viewModel.closeOverlay()
                        uiState.searchActive -> viewModel.closeSearch()
                        uiState.activePlaylistId != null -> viewModel.closePlaylist()
                        uiState.openFolderId != null -> viewModel.closeFolder()
                        uiState.selectedCategory != null -> viewModel.selectCategory(null)
                        uiState.bottomTab == BottomTab.ME -> viewModel.selectBottomTab(BottomTab.LOCAL)
                        else -> moveTaskToBack(true)
                    }
                }

                when (uiState.overlayScreen) {
                    ActiveOverlayScreen.VAULT -> {
                        VaultScreen(
                            vaultManager = viewModel.vaultManager,
                            availableLibraryVideos = uiState.allVideos,
                            settings = settings,
                            onBack = viewModel::closeOverlay,
                            onPlayVaultQueue = { list, idx ->
                                viewModel.preparePlayback(list, idx, background = false, folderId = "vault")
                                startActivity(Intent(this@MainActivity, PlayerActivity::class.java))
                            },
                            onRequestDeleteOriginalSender = { sender ->
                                try {
                                    deleteSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                } catch (_: Exception) {}
                            },
                            onLibraryMutated = { viewModel.scanLibraryNow() }
                        )
                    }

                    ActiveOverlayScreen.SETTINGS -> {
                        SettingsScreen(
                            prefs = viewModel.prefs,
                            settings = settings,
                            vaultManager = viewModel.vaultManager,
                            onBack = viewModel::closeOverlay,
                            onSelectLocal = {
                                viewModel.closeOverlay()
                                viewModel.selectBottomTab(BottomTab.LOCAL)
                            },
                            onSelectMe = {
                                viewModel.closeOverlay()
                                viewModel.selectBottomTab(BottomTab.ME)
                            },
                            onOpenThemeEditor = viewModel::openThemeEditor,
                            onOpenDecoderCodecs = viewModel::openDecoderCodecs,
                            onOpenVault = viewModel::openVault,
                            onAddSafFolder = { safLauncher.launch(null) },
                            onScanLibrary = viewModel::scanLibraryNow
                        )
                    }

                    ActiveOverlayScreen.THEME_EDITOR -> {
                        ThemeEditorScreen(
                            prefs = viewModel.prefs,
                            settings = settings,
                            onBack = viewModel::closeOverlay
                        )
                    }

                    ActiveOverlayScreen.DECODER_CODECS -> {
                        DecoderCodecsScreen(
                            prefs = viewModel.prefs,
                            settings = settings,
                            onBack = viewModel::closeOverlay
                        )
                    }

                    ActiveOverlayScreen.NONE -> {
                        HomeScreen(
                            viewModel = viewModel,
                            uiState = uiState,
                            settings = settings,
                            libraryVersion = libraryVersion,
                            onRequestPermission = ::requestVideoPermissions,
                            onLaunchSafFolderPicker = { safLauncher.launch(null) },
                            onPlayQueue = { list, idx, bg, folderId ->
                                viewModel.preparePlayback(list, idx, bg, folderId)
                                startActivity(Intent(this@MainActivity, PlayerActivity::class.java))
                            },
                            onShareVideos = { videos ->
                                FileOperations.buildShareIntent(this@MainActivity, videos)?.let { intent ->
                                    startActivity(intent)
                                } ?: viewModel.showError("Unable to share selected file(s)")
                            }
                        )
                    }
                }
            }
        }
    }
}
