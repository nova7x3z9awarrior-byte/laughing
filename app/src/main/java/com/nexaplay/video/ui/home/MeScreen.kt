package com.nexaplay.video.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nexaplay.video.ui.theme.NexaThemeTokens

@Composable
fun MeScreen(
    vaultVideoCount: Int,
    hasVaultPin: Boolean,
    onOpenSettings: () -> Unit,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NexaThemeTokens.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.mainBackground)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp)
    ) {
        Text(
            text = "Me",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.primaryText,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Manage customization, playback engine, folders & encrypted Private Vault.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))

        MeEntryRow(
            icon = Icons.Filled.Settings,
            iconTint = colors.primaryAccent,
            title = "Settings",
            subtitle = "Themes, home layout, playback, gestures, audio, subtitles, decoders & security",
            badgeText = null,
            testTag = "me_settings_entry",
            onClick = onOpenSettings
        )
        HorizontalDivider(color = colors.borderDivider.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 18.dp))

        MeEntryRow(
            icon = Icons.Filled.Lock,
            iconTint = colors.successPlaying,
            title = "Private Vault",
            subtitle = if (hasVaultPin) "Encrypted AES-256-GCM storage • PIN & Biometric protected" else "Set a 4-digit PIN to encrypt private videos offline",
            badgeText = if (vaultVideoCount > 0) "$vaultVideoCount" else null,
            testTag = "me_vault_entry",
            onClick = onOpenVault
        )
    }
}

@Composable
private fun MeEntryRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String?,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText
            )
        }
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.primaryAccent.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(badgeText, style = MaterialTheme.typography.labelMedium, color = colors.primaryAccent)
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = colors.secondaryText
        )
    }
}
