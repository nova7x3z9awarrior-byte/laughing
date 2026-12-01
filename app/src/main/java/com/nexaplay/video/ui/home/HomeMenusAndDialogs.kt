package com.nexaplay.video.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.nexaplay.video.data.model.FolderItem
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.playback.NexaPlayerController
import com.nexaplay.video.ui.components.formatBytesShort
import com.nexaplay.video.ui.theme.NexaThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoActionsSheet(
    video: VideoItem,
    prefs: PrefsRepository,
    isRecentTab: Boolean,
    isInPlaylist: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onPlayBackground: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleCompleted: () -> Unit,
    onClearPosition: () -> Unit,
    onMoveToVault: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onShowDetails: () -> Unit,
    onDelete: () -> Unit,
    onRemoveFromHistory: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val colors = NexaThemeTokens.colors
    val isFav = prefs.isFavorite(video.stableKey)
    val isCompleted = prefs.isCompleted(video.stableKey)
    val hasPos = prefs.getPosition(video.stableKey) > 1000L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryText,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            HorizontalDivider(color = colors.borderDivider)
            Spacer(modifier = Modifier.height(6.dp))

            SheetActionRow(Icons.Filled.PlayArrow, "Play Video", colors.primaryAccent) { onDismiss(); onPlay() }
            SheetActionRow(Icons.Filled.Headphones, "Play in Background", colors.primaryText) { onDismiss(); onPlayBackground() }
            SheetActionRow(
                if (isFav) Icons.Filled.Star else Icons.Filled.StarBorder,
                if (isFav) "Remove from Favorites" else "Add to Favorites",
                if (isFav) colors.warning else colors.primaryText
            ) { onDismiss(); onToggleFavorite() }
            SheetActionRow(Icons.AutoMirrored.Filled.PlaylistAdd, "Add to Playlist", colors.primaryText) { onDismiss(); onAddToPlaylist() }
            SheetActionRow(
                Icons.Filled.CheckCircle,
                if (isCompleted) "Mark as Unplayed" else "Mark as Watched",
                if (isCompleted) colors.successPlaying else colors.primaryText
            ) { onDismiss(); onToggleCompleted() }
            if (hasPos) {
                SheetActionRow(Icons.Filled.Restore, "Clear Saved Position", colors.primaryText) { onDismiss(); onClearPosition() }
            }
            if (isRecentTab && onRemoveFromHistory != null) {
                SheetActionRow(Icons.Filled.History, "Remove from Recently Played", colors.primaryText) { onDismiss(); onRemoveFromHistory() }
            }
            if (isInPlaylist && onRemoveFromPlaylist != null) {
                SheetActionRow(Icons.Filled.Delete, "Remove from Playlist", colors.warning) { onDismiss(); onRemoveFromPlaylist() }
            }
            SheetActionRow(Icons.Filled.Lock, "Move to Private Vault", colors.primaryText) { onDismiss(); onMoveToVault() }
            SheetActionRow(Icons.Filled.Share, "Share Video", colors.primaryText) { onDismiss(); onShare() }
            SheetActionRow(Icons.Filled.DriveFileRenameOutline, "Rename", colors.primaryText) { onDismiss(); onRename() }
            SheetActionRow(Icons.Filled.Info, "Properties & Media Info", colors.primaryText) { onDismiss(); onShowDetails() }
            SheetActionRow(Icons.Filled.Delete, "Delete Video", colors.errorDelete) { onDismiss(); onDelete() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderActionsSheet(
    folder: FolderItem,
    hasLastPlayed: Boolean,
    onDismiss: () -> Unit,
    onPlayAll: () -> Unit,
    onResumeFolder: () -> Unit,
    onHideFolder: () -> Unit,
    onShowProperties: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp)
        ) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryText,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            HorizontalDivider(color = colors.borderDivider)
            Spacer(modifier = Modifier.height(6.dp))

            SheetActionRow(Icons.Filled.PlayArrow, "Play All (${folder.videoCount})", colors.primaryAccent) { onDismiss(); onPlayAll() }
            if (hasLastPlayed) {
                SheetActionRow(Icons.Filled.History, "Resume Folder Playback", colors.primaryText) { onDismiss(); onResumeFolder() }
            }
            SheetActionRow(Icons.Filled.FolderOff, "Hide Folder from Library", colors.warning) { onDismiss(); onHideFolder() }
            SheetActionRow(Icons.Filled.Info, "Folder Properties", colors.primaryText) { onDismiss(); onShowProperties() }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
fun VideoPropertiesDialog(video: VideoItem, onDismiss: () -> Unit) {
    val colors = NexaThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text("Video Properties", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PropRow("File", video.title)
                PropRow("Folder", video.folderName)
                PropRow("Duration", NexaPlayerController.formatMs(video.durationMs))
                PropRow("Size", formatBytesShort(video.sizeBytes).ifEmpty { "Unknown" })
                PropRow("Resolution", if (video.width > 0) "${video.width} × ${video.height}" else "Unknown")
                PropRow("Subtitles", if (video.hasSubtitle) "External subtitle detected" else "Embedded / None")
                PropRow("Path", video.path)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = colors.primaryAccent) }
        }
    )
}

@Composable
fun FolderPropertiesDialog(folder: FolderItem, onDismiss: () -> Unit) {
    val colors = NexaThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text("Folder Properties", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PropRow("Name", folder.name)
                PropRow("Videos", "${folder.videoCount}")
                PropRow("Total Size", formatBytesShort(folder.totalSizeBytes).ifEmpty { "0 MB" })
                PropRow("Total Duration", NexaPlayerController.formatMs(folder.totalDurationMs))
                PropRow("Location", folder.path)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = colors.primaryAccent) }
        }
    )
}

@Composable
private fun PropRow(label: String, value: String) {
    val colors = NexaThemeTokens.colors
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        Text(value, style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
    }
}
