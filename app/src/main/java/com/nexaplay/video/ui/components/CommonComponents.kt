package com.nexaplay.video.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexaplay.video.data.media.ThumbnailLoader
import com.nexaplay.video.data.model.BottomTab
import com.nexaplay.video.data.model.FolderItem
import com.nexaplay.video.data.model.FolderSortField
import com.nexaplay.video.data.model.PlaylistItem
import com.nexaplay.video.data.model.SortSpec
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.model.VideoSortField
import com.nexaplay.video.data.prefs.DensityMode
import com.nexaplay.video.data.prefs.NavLabelMode
import com.nexaplay.video.data.prefs.ThemeResolver
import com.nexaplay.video.playback.NexaPlayerController
import com.nexaplay.video.ui.theme.NexaThemeTokens
import java.util.Locale

@Composable
fun VideoThumbnailBox(
    video: VideoItem,
    savedPosMs: Long,
    isFavorite: Boolean,
    isCompleted: Boolean,
    showBadges: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = NexaThemeTokens.colors
    val context = LocalContext.current
    var bitmap by remember(video.stableKey) {
        mutableStateOf<Bitmap?>(
            if (video.isVaultItem) null else ThumbnailLoader.getCached(video.stableKey)
        )
    }

    LaunchedEffect(video.stableKey, video.isVaultItem) {
        if (!video.isVaultItem && bitmap == null) {
            bitmap = ThumbnailLoader.loadThumbnail(context, video)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.elevatedSurface)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (video.isVaultItem) Icons.Filled.Lock else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = colors.secondaryText.copy(alpha = 0.65f),
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Top-left badges (4K, SRT, Vault)
        if (showBadges) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (video.is4K) {
                    BadgePill(text = "4K", bgColor = colors.primaryAccent.copy(alpha = 0.9f))
                }
                if (video.hasSubtitle) {
                    BadgePill(text = "SUB", bgColor = colors.successPlaying.copy(alpha = 0.9f))
                }
            }
        }

        // Top-right favorite / completed indicator
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "Favorite",
                    tint = colors.warning,
                    modifier = Modifier.size(15.dp)
                )
            }
            if (showBadges && isCompleted) {
                BadgePill(text = "Watched", bgColor = colors.secondaryBackground.copy(alpha = 0.85f), textColor = colors.successPlaying)
            }
        }

        // Bottom-right duration pill
        if (video.durationMs > 0L) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = if (savedPosMs > 1000L && video.durationMs > 0L) 8.dp else 6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = NexaPlayerController.formatMs(video.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }

        // Resume progress bar at bottom edge
        if (savedPosMs > 1000L && video.durationMs > 0L) {
            val fraction = (savedPosMs.toFloat() / video.durationMs.toFloat()).coerceIn(0.03f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.Black.copy(alpha = 0.5f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(3.dp)
                        .background(colors.primaryAccent)
                )
            }
        }
    }
}

@Composable
fun BadgePill(
    text: String,
    bgColor: Color,
    textColor: Color = Color.White
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontSize = 9.5.sp
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderListRow(
    folder: FolderItem,
    newCount: Int,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NexaThemeTokens.colors
    val ui = NexaThemeTokens.uiConfig
    val vPad = when (ui.listDensity) {
        DensityMode.COMPACT -> 8.dp
        DensityMode.STANDARD -> 10.dp
        DensityMode.SPACIOUS -> 13.dp
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("folder_item_${folder.name}")
            .clip(RoundedCornerShape(ui.cardCornerDp.dp))
            .background(Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMoreClick
            )
            .padding(start = 12.dp, end = 4.dp, top = vPad, bottom = vPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = folder.name,
            tint = colors.primaryAccent,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val meta = remember(folder.videoCount, folder.totalSizeBytes) {
                val sizeMb = folder.totalSizeBytes / (1024L * 1024L)
                val countLabel = if (folder.videoCount == 1) "1 video" else "${folder.videoCount} videos"
                if (sizeMb > 0) "$countLabel  •  ${formatBytesShort(folder.totalSizeBytes)}" else countLabel
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1
            )
        }
        if (newCount > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.primaryAccent)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (newCount > 99) "99+" else "$newCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }
        IconButton(
            onClick = onMoreClick,
            modifier = Modifier
                .size(48.dp)
                .testTag("folder_more_${folder.name}")
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Folder options for ${folder.name}",
                tint = colors.secondaryText
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderGridCard(
    folder: FolderItem,
    newCount: Int,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NexaThemeTokens.colors
    val ui = NexaThemeTokens.uiConfig

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("folder_grid_${folder.name}")
            .clip(RoundedCornerShape(ui.cardCornerDp.dp))
            .background(colors.cardBackground)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMoreClick
            )
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = folder.name,
                tint = colors.primaryAccent,
                modifier = Modifier.size(42.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (newCount > 0) {
                    BadgePill(text = "$newCount", bgColor = colors.primaryAccent)
                }
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Folder options",
                        tint = colors.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = folder.name,
            style = MaterialTheme.typography.titleMedium,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (folder.videoCount == 1) "1 video" else "${folder.videoCount} videos",
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoListRow(
    video: VideoItem,
    savedPosMs: Long,
    isFavorite: Boolean,
    isCompleted: Boolean,
    isSelected: Boolean,
    selectionMode: Boolean,
    showExtension: Boolean,
    showBadges: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NexaThemeTokens.colors
    val ui = NexaThemeTokens.uiConfig
    val vPad = when (ui.listDensity) {
        DensityMode.COMPACT -> 6.dp
        DensityMode.STANDARD -> 8.dp
        DensityMode.SPACIOUS -> 11.dp
    }
    val thumbW = ui.thumbnailSize.listWidthDp.dp
    val thumbH = ui.thumbnailSize.listHeightDp.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_item_${video.title}")
            .clip(RoundedCornerShape(ui.cardCornerDp.dp))
            .background(if (isSelected) colors.primaryAccent.copy(alpha = 0.16f) else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(start = 8.dp, end = 4.dp, top = vPad, bottom = vPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) colors.primaryAccent else colors.secondaryText,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(22.dp)
            )
        }
        VideoThumbnailBox(
            video = video,
            savedPosMs = savedPosMs,
            isFavorite = isFavorite,
            isCompleted = isCompleted,
            showBadges = showBadges,
            modifier = Modifier
                .width(thumbW)
                .height(thumbH)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.displayTitle(showExtension),
                style = MaterialTheme.typography.titleMedium,
                color = if (savedPosMs > 1000L) colors.primaryAccent else colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            val metaText = remember(video.qualityLabel, video.sizeBytes, video.durationMs, video.folderName, savedPosMs) {
                buildList {
                    if (video.qualityLabel.isNotEmpty()) add(video.qualityLabel)
                    if (video.sizeBytes > 0L) add(formatBytesShort(video.sizeBytes))
                    if (savedPosMs > 1000L && video.durationMs > 0L) {
                        add("${NexaPlayerController.formatMs(savedPosMs)} / ${NexaPlayerController.formatMs(video.durationMs)}")
                    } else if (video.folderName.isNotEmpty()) {
                        add(video.folderName)
                    }
                }.joinToString("  •  ")
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!selectionMode) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("video_more_${video.title}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Options for ${video.title}",
                    tint = colors.secondaryText
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoGridCard(
    video: VideoItem,
    savedPosMs: Long,
    isFavorite: Boolean,
    isCompleted: Boolean,
    isSelected: Boolean,
    selectionMode: Boolean,
    showExtension: Boolean,
    showBadges: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NexaThemeTokens.colors
    val ui = NexaThemeTokens.uiConfig

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_grid_${video.title}")
            .clip(RoundedCornerShape(ui.cardCornerDp.dp))
            .background(if (isSelected) colors.primaryAccent.copy(alpha = 0.16f) else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box {
            VideoThumbnailBox(
                video = video,
                savedPosMs = savedPosMs,
                isFavorite = isFavorite,
                isCompleted = isCompleted,
                showBadges = showBadges,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9.5f)
            )
            if (selectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) colors.primaryAccent else Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 0.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.displayTitle(showExtension),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (savedPosMs > 1000L) colors.primaryAccent else colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (ui.showGridMetadata) {
                    Spacer(modifier = Modifier.height(2.dp))
                    val meta = remember(video.qualityLabel, video.sizeBytes) {
                        listOfNotNull(
                            video.qualityLabel.takeIf { it.isNotEmpty() },
                            formatBytesShort(video.sizeBytes).takeIf { video.sizeBytes > 0L }
                        ).joinToString(" • ")
                    }
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (!selectionMode) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Options for ${video.title}",
                        tint = colors.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = NexaThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.primaryAccent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primaryAccent,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.primaryText
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(NexaThemeTokens.uiConfig.buttonCornerDp.dp),
                modifier = Modifier.testTag("empty_action_button")
            ) {
                Text(actionLabel, color = Color.White)
            }
        }
    }
}

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        textContentColor = colors.secondaryText,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) colors.errorDelete else colors.primaryAccent
                ),
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmLabel, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_cancel_button")
            ) {
                Text("Cancel", color = colors.secondaryText)
            }
        }
    )
}

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    var value by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.primaryText,
                    unfocusedTextColor = colors.primaryText,
                    focusedBorderColor = colors.primaryAccent,
                    unfocusedBorderColor = colors.borderDivider,
                    focusedLabelColor = colors.primaryAccent,
                    unfocusedLabelColor = colors.secondaryText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dialog_text_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = value.trim()
                    if (trimmed.isNotEmpty()) {
                        onDismiss()
                        onConfirm(trimmed)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                modifier = Modifier.testTag("dialog_input_confirm")
            ) {
                Text(confirmLabel, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.secondaryText)
            }
        }
    )
}

@Composable
fun PlaylistPickerDialog(
    playlists: List<PlaylistItem>,
    onSelectPlaylist: (PlaylistItem) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    var showCreate by remember { mutableStateOf(playlists.isEmpty()) }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text(if (showCreate) "New Playlist" else "Add to Playlist", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showCreate) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Playlist name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colors.primaryAccent,
                            unfocusedBorderColor = colors.borderDivider
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    playlists.forEach { pl ->
                        Surface(
                            color = colors.cardBackground,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onSelectPlaylist(pl)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(pl.name, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                                Text("${pl.videoPaths.size} videos", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showCreate = true },
                        border = BorderStroke(1.dp, colors.primaryAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create New Playlist", color = colors.primaryAccent)
                    }
                }
            }
        },
        confirmButton = {
            if (showCreate) {
                Button(
                    onClick = {
                        val trimmed = newName.trim()
                        if (trimmed.isNotEmpty()) {
                            onDismiss()
                            onCreatePlaylist(trimmed)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
                ) {
                    Text("Create & Add", color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.secondaryText)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortOptionsSheet(
    title: String,
    isFolderSort: Boolean,
    currentSpec: SortSpec,
    onApplyFolderSort: ((FolderSortField, Boolean) -> Unit)? = null,
    onApplyVideoSort: ((VideoSortField, Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    var selectedField by remember(currentSpec) { mutableStateOf(currentSpec.field) }
    var ascending by remember(currentSpec) { mutableStateOf(currentSpec.ascending) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.primaryText
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Order Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val ascBg = if (ascending) colors.primaryAccent else colors.cardBackground
                val descBg = if (!ascending) colors.primaryAccent else colors.cardBackground
                Surface(
                    color = ascBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { ascending = true }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = null, tint = if (ascending) Color.White else colors.secondaryText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ascending", color = if (ascending) Color.White else colors.primaryText, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Surface(
                    color = descBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { ascending = false }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = if (!ascending) Color.White else colors.secondaryText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Descending", color = if (!ascending) Color.White else colors.primaryText, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = colors.borderDivider)
            Spacer(modifier = Modifier.height(8.dp))

            val fields: List<Pair<String, String>> = if (isFolderSort) {
                FolderSortField.entries.map { it.name to it.label }
            } else {
                VideoSortField.entries.map { it.name to it.label }
            }

            fields.forEach { (enumName, label) ->
                val active = selectedField == enumName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedField = enumName }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (active) colors.primaryAccent else colors.primaryText,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (active) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = colors.primaryAccent, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    if (isFolderSort) {
                        val field = FolderSortField.entries.firstOrNull { it.name == selectedField } ?: FolderSortField.NAME
                        onApplyFolderSort?.invoke(field, ascending)
                    } else {
                        val field = VideoSortField.entries.firstOrNull { it.name == selectedField } ?: VideoSortField.NAME
                        onApplyVideoSort?.invoke(field, ascending)
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sort_apply_button")
            ) {
                Text("Apply Sort", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun PinLockPad(
    title: String,
    subtitle: String,
    enteredLength: Int,
    errorText: String? = null,
    showBiometricButton: Boolean = false,
    showForgotPin: Boolean = false,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onBiometricClick: () -> Unit = {},
    onForgotPinClick: () -> Unit = {},
    onBackClick: (() -> Unit)? = null
) {
    val colors = NexaThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (onBackClick != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                IconButton(onClick = onBackClick, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }
            }
        }
        Spacer(modifier = Modifier.weight(0.6f))
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.primaryAccent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(30.dp))
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
        Spacer(modifier = Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
        Spacer(modifier = Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { idx ->
                val filled = idx < enteredLength
                val active = idx == enteredLength
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (filled) colors.primaryAccent.copy(alpha = 0.16f) else colors.cardBackground)
                        .border(
                            width = if (active || filled) 1.5.dp else 1.dp,
                            color = if (active || filled) colors.primaryAccent else colors.borderDivider,
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (filled) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(colors.primaryAccent)
                        )
                    }
                }
            }
        }

        if (errorText != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(errorText, color = colors.errorDelete, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(modifier = Modifier.weight(0.8f))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("C", "0", "BACK")
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { key ->
                        Surface(
                            color = colors.cardBackground,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("pin_key_$key")
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    when (key) {
                                        "C" -> onClear()
                                        "BACK" -> onBackspace()
                                        else -> onDigit(key)
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (key == "BACK") {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Backspace",
                                        tint = colors.primaryAccent
                                    )
                                } else {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (key == "C") colors.secondaryText else colors.primaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBiometricButton) {
                TextButton(onClick = onBiometricClick) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = colors.primaryAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Use Biometrics", color = colors.primaryAccent)
                }
            }
            if (showForgotPin) {
                TextButton(onClick = onForgotPinClick) {
                    Text("Reset PIN", color = colors.secondaryText)
                }
            }
        }
    }
}

@Composable
fun ColorPickerDialog(
    title: String,
    initialHex: String,
    onApply: (String) -> Unit,
    onResetToken: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    var hexInput by remember(initialHex) { mutableStateOf(initialHex.uppercase(Locale.US)) }
    val parsedColor = ThemeResolver.parseHexColor(hexInput)

    val presets = listOf(
        "#3185FF", "#69A7FF", "#00B8FF", "#25C6A0", "#10B981",
        "#8B5CF6", "#EC4899", "#F05265", "#F4B942", "#F97316",
        "#101318", "#151B23", "#1B222C", "#252E3A", "#F3F5F8",
        "#A5AFBD", "#303A47", "#FFFFFF", "#F5F7FA", "#111827"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(parsedColor ?: Color.Gray)
                            .border(1.dp, colors.borderDivider, RoundedCornerShape(10.dp))
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { hexInput = it.take(9) },
                        label = { Text("HEX (#RRGGBB)") },
                        singleLine = true,
                        isError = parsedColor == null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colors.primaryAccent,
                            unfocusedBorderColor = colors.borderDivider
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Preset grid (5x4)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(5).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            row.forEach { preset ->
                                val c = ThemeResolver.parseHexColor(preset) ?: Color.Black
                                val selected = hexInput.equals(preset, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) Color.White else colors.borderDivider,
                                            shape = CircleShape
                                        )
                                        .clickable { hexInput = preset }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onResetToken != null) {
                    TextButton(onClick = {
                        onDismiss()
                        onResetToken()
                    }) {
                        Text("Default", color = colors.secondaryText)
                    }
                }
                Button(
                    enabled = parsedColor != null,
                    onClick = {
                        parsedColor?.let {
                            onDismiss()
                            onApply(ThemeResolver.toHex(it))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
                ) {
                    Text("Apply", color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.secondaryText)
            }
        }
    )
}

@Composable
fun NexaSlimSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    activeColor: Color = NexaThemeTokens.colors.primaryAccent,
    inactiveColor: Color = Color.White.copy(alpha = 0.25f),
    thumbColor: Color = Color.White,
    trackHeight: Dp = 3.dp,
    thumbRadius: Dp = 5.5.dp,
    modifier: Modifier = Modifier
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    fun mapOffsetToValue(x: Float, widthPx: Float): Float {
        if (widthPx <= 0f) return value
        val norm = (x / widthPx).coerceIn(0f, 1f)
        return (valueRange.start + norm * span).coerceIn(valueRange.start, valueRange.endInclusive)
    }

    Box(
        modifier = modifier
            .height(maxOf(32.dp, thumbRadius * 3))
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    onValueChange(mapOffsetToValue(offset.x, size.width.toFloat()))
                    onValueChangeFinished?.invoke()
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragEnd = { onValueChangeFinished?.invoke() },
                    onDragCancel = { onValueChangeFinished?.invoke() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onValueChange(mapOffsetToValue(change.position.x, size.width.toFloat()))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val thumbR = thumbRadius.toPx()
            val trackH = trackHeight.toPx()
            val usableW = (size.width - thumbR * 2f).coerceAtLeast(1f)
            val startX = thumbR
            val activeEndX = startX + usableW * fraction

            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(startX, cy - trackH / 2f),
                size = Size(usableW, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
            )
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(startX, cy - trackH / 2f),
                size = Size((activeEndX - startX).coerceAtLeast(0f), trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
            )
            drawCircle(
                color = thumbColor,
                radius = thumbR,
                center = Offset(activeEndX, cy)
            )
        }
    }
}

@Composable
fun NexaCompactBottomBar(
    selectedTab: BottomTab,
    onSelectLocal: () -> Unit,
    onSelectMe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NexaThemeTokens.colors
    val ui = NexaThemeTokens.uiConfig
    val alwaysLabel = ui.navLabelMode == NavLabelMode.ALWAYS

    Surface(
        color = colors.secondaryBackground,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            HorizontalDivider(color = colors.borderDivider.copy(alpha = 0.25f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactBottomNavItem(
                    label = "Local",
                    icon = Icons.Filled.Folder,
                    selected = selectedTab == BottomTab.LOCAL,
                    showLabel = alwaysLabel || selectedTab == BottomTab.LOCAL,
                    onClick = onSelectLocal,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bottom_nav_local")
                )
                CompactBottomNavItem(
                    label = "Me",
                    icon = Icons.Filled.Person,
                    selected = selectedTab == BottomTab.ME,
                    showLabel = alwaysLabel || selectedTab == BottomTab.ME,
                    onClick = onSelectMe,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bottom_nav_me")
                )
            }
        }
    }
}

@Composable
private fun CompactBottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NexaThemeTokens.colors
    val tint = if (selected) colors.selectedNavColor else colors.secondaryText
    Column(
        modifier = modifier
            .height(58.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(54.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(if (selected) colors.selectedNavColor.copy(alpha = 0.16f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = tint,
                maxLines = 1
            )
        }
    }
}

fun formatBytesShort(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.1f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%d MB", maxOf(1L, Math.round(mb)))
    }
}
