package com.nexaplay.video.ui.vault

import android.content.IntentSender
import android.os.Build
import android.provider.MediaStore
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.SettingsSnapshot
import com.nexaplay.video.data.vault.VaultManager
import com.nexaplay.video.data.vault.VaultResult
import com.nexaplay.video.playback.NexaPlayerController
import com.nexaplay.video.ui.components.ConfirmationDialog
import com.nexaplay.video.ui.components.EmptyStateView
import com.nexaplay.video.ui.components.PinLockPad
import com.nexaplay.video.ui.components.formatBytesShort
import com.nexaplay.video.ui.theme.NexaThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VaultScreen(
    vaultManager: VaultManager,
    availableLibraryVideos: List<VideoItem>,
    settings: SettingsSnapshot,
    onBack: () -> Unit,
    onPlayVaultQueue: (List<VideoItem>, Int) -> Unit,
    onRequestDeleteOriginalSender: ((IntentSender) -> Unit)? = null,
    onLibraryMutated: () -> Unit = {}
) {
    val colors = NexaThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var hasPin by remember { mutableStateOf(vaultManager.hasPin()) }
    var unlocked by remember { mutableStateOf(false) }
    var pinBuffer by remember { mutableStateOf("") }
    var firstSetupPin by remember { mutableStateOf<String?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var vaultVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var isBusy by remember { mutableStateOf(false) }
    var showImportPicker by remember { mutableStateOf(false) }
    var restoreConfirmTarget by remember { mutableStateOf<VideoItem?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<VideoItem?>(null) }
    var showChangePinFlow by remember { mutableStateOf(false) }

    val canUseBiometric = remember(context, settings.vaultBiometricEnabled) {
        if (!settings.vaultBiometricEnabled) false
        else {
            val bm = BiometricManager.from(context)
            bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        }
    }

    fun launchBiometric(onSuccess: () -> Unit) {
        val act = context as? FragmentActivity ?: return
        val executor = ContextCompat.getMainExecutor(act)
        val prompt = BiometricPrompt(
            act,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Private Vault")
            .setSubtitle("Verify your identity to access encrypted videos")
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }

    fun refreshVaultList() {
        vaultVideos = vaultManager.getVaultVideos()
    }

    LaunchedEffect(unlocked) {
        if (unlocked) refreshVaultList()
    }

    if (!unlocked || showChangePinFlow) {
        val isCreating = !hasPin || showChangePinFlow
        val title = when {
            showChangePinFlow && firstSetupPin == null -> "Set New Vault PIN"
            isCreating && firstSetupPin == null -> "Create Vault PIN"
            isCreating && firstSetupPin != null -> "Confirm Vault PIN"
            else -> "Private Vault"
        }
        val subtitle = when {
            isCreating && firstSetupPin == null -> "Enter a 4-digit PIN to protect encrypted videos"
            isCreating && firstSetupPin != null -> "Re-enter your 4-digit PIN to confirm"
            else -> "Enter your 4-digit PIN to unlock"
        }

        // PinLockPad handles statusBars and navigationBars padding directly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.mainBackground)
        ) {
            PinLockPad(
                title = title,
                subtitle = subtitle,
                enteredLength = pinBuffer.length,
                errorText = pinError,
                showBiometricButton = !isCreating && canUseBiometric,
                showForgotPin = !isCreating && canUseBiometric,
                onDigit = { digit ->
                    if (pinBuffer.length < 4) {
                        pinError = null
                        pinBuffer += digit
                        if (pinBuffer.length == 4) {
                            if (isCreating) {
                                if (firstSetupPin == null) {
                                    firstSetupPin = pinBuffer
                                    pinBuffer = ""
                                } else if (firstSetupPin == pinBuffer) {
                                    vaultManager.setPin(pinBuffer)
                                    hasPin = true
                                    firstSetupPin = null
                                    pinBuffer = ""
                                    showChangePinFlow = false
                                    unlocked = true
                                } else {
                                    pinError = "PINs did not match. Try again."
                                    firstSetupPin = null
                                    pinBuffer = ""
                                }
                            } else {
                                if (vaultManager.verifyPin(pinBuffer)) {
                                    pinBuffer = ""
                                    unlocked = true
                                } else {
                                    pinError = "Incorrect PIN"
                                    pinBuffer = ""
                                }
                            }
                        }
                    }
                },
                onBackspace = {
                    if (pinBuffer.isNotEmpty()) pinBuffer = pinBuffer.dropLast(1)
                },
                onClear = {
                    pinBuffer = ""
                    pinError = null
                },
                onBiometricClick = {
                    launchBiometric { unlocked = true }
                },
                onForgotPinClick = {
                    launchBiometric {
                        showChangePinFlow = true
                        firstSetupPin = null
                        pinBuffer = ""
                        pinError = null
                    }
                },
                onBackClick = {
                    if (showChangePinFlow) {
                        showChangePinFlow = false
                        pinBuffer = ""
                        firstSetupPin = null
                    } else {
                        onBack()
                    }
                }
            )
        }
        return
    }

    Scaffold(
        containerColor = colors.mainBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                snackbarHostState,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            )
        },
        topBar = {
            Surface(color = colors.secondaryBackground) {
                Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("vault_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Private Vault", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
                            Text(
                                text = "${vaultVideos.size} encrypted video(s) • AES-256-GCM",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        TextButton(onClick = {
                            firstSetupPin = null
                            pinBuffer = ""
                            showChangePinFlow = true
                        }) {
                            Text("Change PIN", color = colors.primaryAccent)
                        }
                        IconButton(
                            onClick = { showImportPicker = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("vault_import_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Import videos to vault", tint = colors.primaryAccent)
                        }
                    }
                    if (isBusy) {
                        LinearProgressIndicator(
                            color = colors.successPlaying,
                            trackColor = colors.cardBackground,
                            modifier = Modifier.fillMaxWidth().height(3.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (vaultVideos.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.Lock,
                title = "Private Vault is Empty",
                subtitle = "Import videos from your library or move them here via any video's menu. Files are encrypted with AES-256-GCM and hidden from the public library.",
                actionLabel = "Import Videos",
                onAction = { showImportPicker = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(bottom = navBottom)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp + navBottom),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                itemsIndexed(vaultVideos, key = { _, v -> v.vaultFileName ?: v.title }) { idx, v ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayVaultQueue(vaultVideos, idx) }
                            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.successPlaying.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.successPlaying)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = v.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOfNotNull(
                                NexaPlayerController.formatMs(v.durationMs).takeIf { v.durationMs > 0L },
                                formatBytesShort(v.sizeBytes).takeIf { v.sizeBytes > 0L },
                                "Encrypted"
                            ).joinToString(" • ")
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                        IconButton(onClick = { restoreConfirmTarget = v }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.LockOpen, contentDescription = "Restore to library", tint = colors.primaryAccent)
                        }
                        IconButton(onClick = { deleteConfirmTarget = v }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete permanently", tint = colors.errorDelete)
                        }
                    }
                    if (idx < vaultVideos.lastIndex) {
                        HorizontalDivider(
                            color = colors.borderDivider.copy(alpha = 0.3f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    if (showImportPicker) {
        VaultImportPickerDialog(
            videos = availableLibraryVideos,
            onDismiss = { showImportPicker = false },
            onImport = { chosen ->
                showImportPicker = false
                if (chosen.isNotEmpty()) {
                    scope.launch {
                        isBusy = true
                        val res = withContext(Dispatchers.IO) { vaultManager.lockVideos(chosen) }
                        isBusy = false
                        refreshVaultList()
                        when (res) {
                            is VaultResult.Success -> {
                                if (res.pendingDeleteUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && onRequestDeleteOriginalSender != null) {
                                    try {
                                        val pi = MediaStore.createDeleteRequest(context.contentResolver, res.pendingDeleteUris)
                                        onRequestDeleteOriginalSender(pi.intentSender)
                                    } catch (_: Exception) {}
                                }
                                onLibraryMutated()
                                snackbarHostState.showSnackbar("Encrypted ${res.count} video(s)")
                            }
                            is VaultResult.Failure -> snackbarHostState.showSnackbar(res.message)
                        }
                    }
                }
            }
        )
    }

    restoreConfirmTarget?.let { target ->
        ConfirmationDialog(
            title = "Restore from Vault?",
            message = "Decrypt and move \"${target.title}\" back to your public video library?",
            confirmLabel = "Restore",
            onConfirm = {
                scope.launch {
                    isBusy = true
                    val ok = withContext(Dispatchers.IO) { vaultManager.restoreFromVault(target) }
                    isBusy = false
                    refreshVaultList()
                    if (ok) {
                        onLibraryMutated()
                        snackbarHostState.showSnackbar("Restored \"${target.title}\"")
                    } else {
                        snackbarHostState.showSnackbar("Unable to restore video.")
                    }
                }
            },
            onDismiss = { restoreConfirmTarget = null }
        )
    }

    deleteConfirmTarget?.let { target ->
        ConfirmationDialog(
            title = "Delete Encrypted Video?",
            message = "Permanently delete \"${target.title}\" from Private Vault? This cannot be undone.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                scope.launch(Dispatchers.IO) {
                    vaultManager.deleteVaultItem(target)
                    withContext(Dispatchers.Main) {
                        refreshVaultList()
                    }
                }
            },
            onDismiss = { deleteConfirmTarget = null }
        )
    }
}

@Composable
private fun VaultImportPickerDialog(
    videos: List<VideoItem>,
    onDismiss: () -> Unit,
    onImport: (List<VideoItem>) -> Unit
) {
    val colors = NexaThemeTokens.colors
    var selected by remember { mutableStateOf(setOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text("Import Videos to Vault", style = MaterialTheme.typography.titleLarge) },
        text = {
            if (videos.isEmpty()) {
                Text("No unencrypted device videos found to import.", color = colors.secondaryText)
            } else {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    itemsIndexed(videos, key = { _, v -> v.stableKey }) { _, v ->
                        val checked = v.stableKey in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (checked) selected - v.stableKey else selected + v.stableKey
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selected = if (checked) selected - v.stableKey else selected + v.stableKey
                                },
                                colors = CheckboxDefaults.colors(checkedColor = colors.primaryAccent)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(v.title, color = colors.primaryText, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(v.folderName, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selected.isNotEmpty(),
                onClick = { onImport(videos.filter { it.stableKey in selected }) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
            ) {
                Text("Encrypt (${selected.size})", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.secondaryText) }
        }
    )
}
