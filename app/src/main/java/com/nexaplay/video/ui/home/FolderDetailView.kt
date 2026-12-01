package com.nexaplay.video.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexaplay.video.data.model.BottomTab
import com.nexaplay.video.data.model.FolderItem
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.prefs.SettingsSnapshot
import com.nexaplay.video.playback.NexaPlayerController
import com.nexaplay.video.ui.components.EmptyStateView
import com.nexaplay.video.ui.components.NexaCompactBottomBar
import com.nexaplay.video.ui.components.SortOptionsSheet
import com.nexaplay.video.ui.components.VideoGridCard
import com.nexaplay.video.ui.components.VideoListRow
import com.nexaplay.video.ui.components.formatBytesShort
import com.nexaplay.video.ui.theme.NexaThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailView(
    folder: FolderItem,
    videos: List<VideoItem>,
    resumeVideo: VideoItem?,
    selectedKeys: Set<String>,
    isScanning: Boolean,
    settings: SettingsSnapshot,
    prefs: PrefsRepository,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScroll: (Int, Int) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onSelectLocal: () -> Unit = onBack,
    onSelectMe: () -> Unit = {},
    onPlayVideos: (List<VideoItem>, Int) -> Unit,
    onToggleGrid: () -> Unit,
    onRescan: () -> Unit,
    onHideFolder: () -> Unit,
    onShowProperties: () -> Unit,
    onToggleSelect: (VideoItem) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchFavorite: () -> Unit,
    onBatchPlaylist: () -> Unit,
    onBatchVault: () -> Unit,
    onBatchShare: () -> Unit,
    onBatchDelete: () -> Unit,
    onOpenVideoMenu: (VideoItem) -> Unit
) {
    val colors = NexaThemeTokens.colors
    val ui = NexaThemeTokens.uiConfig
    var showSortSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    val selectionMode = selectedKeys.isNotEmpty()

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScrollIndex,
        initialFirstVisibleItemScrollOffset = initialScrollOffset
    )
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = initialScrollIndex,
        initialFirstVisibleItemScrollOffset = initialScrollOffset
    )

    LaunchedEffect(folder.id, settings.isGridView) {
        snapshotFlow {
            if (settings.isGridView) {
                gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
            } else {
                listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            }
        }.collect { (idx, off) ->
            onSaveScroll(idx, off)
        }
    }

    val isScrolled by remember(settings.isGridView) {
        derivedStateOf {
            if (settings.isGridView) {
                gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 40
            } else {
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 40
            }
        }
    }

    Scaffold(
        containerColor = colors.mainBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.secondaryBackground)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                if (selectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClearSelection, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Exit selection", tint = colors.primaryText)
                        }
                        Text(
                            text = "${selectedKeys.size} selected",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onSelectAll, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.SelectAll, contentDescription = "Select all", tint = colors.primaryAccent)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("folder_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to folders",
                                tint = colors.primaryText
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${videos.size} video(s)  •  ${formatBytesShort(folder.totalSizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                                maxLines = 1
                            )
                        }
                        IconButton(
                            onClick = { showSortSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("folder_video_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Sort videos in ${folder.name}",
                                tint = colors.primaryText
                            )
                        }
                        IconButton(
                            onClick = onToggleGrid,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("folder_layout_toggle")
                        ) {
                            Icon(
                                imageVector = if (settings.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                                contentDescription = "Toggle grid or list view",
                                tint = colors.primaryText
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("folder_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Folder menu",
                                    tint = colors.primaryText
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = colors.elevatedSurface
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Select Videos", color = colors.primaryText) },
                                    onClick = {
                                        showOverflowMenu = false
                                        videos.firstOrNull()?.let(onToggleSelect)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Rescan Folder", color = colors.primaryText) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onRescan()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hide Folder", color = colors.primaryText) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onHideFolder()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Folder Properties", color = colors.primaryText) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onShowProperties()
                                    }
                                )
                            }
                        }
                    }
                }
                if (isScanning) {
                    LinearProgressIndicator(
                        color = colors.primaryAccent,
                        trackColor = colors.cardBackground,
                        modifier = Modifier.fillMaxWidth().height(2.dp)
                    )
                }
            }
        },
        floatingActionButton = {
            if (!selectionMode && settings.showFolderResumeBar && resumeVideo != null && videos.isNotEmpty()) {
                val pos = prefs.getPosition(resumeVideo.stableKey)
                val onResumeClick = {
                    val idx = videos.indexOfFirst { it.stableKey == resumeVideo.stableKey }.coerceAtLeast(0)
                    onPlayVideos(videos, idx)
                }
                if (isScrolled) {
                    FloatingActionButton(
                        onClick = onResumeClick,
                        shape = CircleShape,
                        containerColor = colors.primaryAccent,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("folder_resume_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Resume")
                    }
                } else {
                    ExtendedFloatingActionButton(
                        onClick = onResumeClick,
                        containerColor = colors.primaryAccent,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("folder_resume_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (pos > 1000L) "Resume ${NexaPlayerController.formatMs(pos)}" else "Resume",
                            maxLines = 1
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (selectionMode) {
                Surface(
                    color = colors.secondaryBackground,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(onClick = onBatchFavorite) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = colors.warning, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Favorite", color = colors.primaryText)
                        }
                        TextButton(onClick = onBatchPlaylist) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Playlist", color = colors.primaryText)
                        }
                        TextButton(onClick = onBatchVault) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.successPlaying, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Vault", color = colors.primaryText)
                        }
                        TextButton(onClick = onBatchShare) {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share", color = colors.primaryText)
                        }
                        TextButton(onClick = onBatchDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = colors.errorDelete, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete", color = colors.errorDelete)
                        }
                    }
                }
            } else {
                NexaCompactBottomBar(
                    selectedTab = BottomTab.LOCAL,
                    onSelectLocal = onSelectLocal,
                    onSelectMe = onSelectMe
                )
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isScanning,
            onRefresh = onRescan,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (videos.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.VideoLibrary,
                    title = "No Videos Found",
                    subtitle = "This folder currently has no playable videos.",
                    modifier = Modifier.fillMaxSize()
                )
            } else if (settings.isGridView) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(ui.gridColumns),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(ui.gridSpacingDp.dp),
                    horizontalArrangement = Arrangement.spacedBy(ui.gridSpacingDp.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(videos, key = { _, v -> v.stableKey }) { idx, v ->
                        VideoGridCard(
                            video = v,
                            savedPosMs = prefs.getPosition(v.stableKey),
                            isFavorite = prefs.isFavorite(v.stableKey),
                            isCompleted = prefs.isCompleted(v.stableKey),
                            isSelected = v.stableKey in selectedKeys,
                            selectionMode = selectionMode,
                            showExtension = settings.showFileExtensions,
                            showBadges = settings.showVideoBadges,
                            onClick = {
                                if (selectionMode) onToggleSelect(v) else onPlayVideos(videos, idx)
                            },
                            onLongClick = { onToggleSelect(v) },
                            onMoreClick = { onOpenVideoMenu(v) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(videos, key = { _, v -> v.stableKey }) { idx, v ->
                        VideoListRow(
                            video = v,
                            savedPosMs = prefs.getPosition(v.stableKey),
                            isFavorite = prefs.isFavorite(v.stableKey),
                            isCompleted = prefs.isCompleted(v.stableKey),
                            isSelected = v.stableKey in selectedKeys,
                            selectionMode = selectionMode,
                            showExtension = settings.showFileExtensions,
                            showBadges = settings.showVideoBadges,
                            onClick = {
                                if (selectionMode) onToggleSelect(v) else onPlayVideos(videos, idx)
                            },
                            onLongClick = { onToggleSelect(v) },
                            onMoreClick = { onOpenVideoMenu(v) }
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        SortOptionsSheet(
            title = "Sort Videos in ${folder.name}",
            isFolderSort = false,
            currentSpec = prefs.getVideoSortForFolder(folder.id),
            onApplyVideoSort = { field, asc ->
                prefs.setVideoSortForFolder(folder.id, field, asc)
            },
            onDismiss = { showSortSheet = false }
        )
    }
}
