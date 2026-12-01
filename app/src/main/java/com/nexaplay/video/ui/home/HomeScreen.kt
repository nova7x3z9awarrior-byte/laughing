package com.nexaplay.video.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FiberNew
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexaplay.video.data.model.BottomTab
import com.nexaplay.video.data.model.FolderItem
import com.nexaplay.video.data.model.HomeCategory
import com.nexaplay.video.data.model.PlaylistItem
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.CategoryIndicatorStyle
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.prefs.SettingsSnapshot
import com.nexaplay.video.playback.NexaPlayerController
import com.nexaplay.video.ui.components.ConfirmationDialog
import com.nexaplay.video.ui.components.EmptyStateView
import com.nexaplay.video.ui.components.FolderGridCard
import com.nexaplay.video.ui.components.FolderListRow
import com.nexaplay.video.ui.components.NexaCompactBottomBar
import com.nexaplay.video.ui.components.PlaylistPickerDialog
import com.nexaplay.video.ui.components.SortOptionsSheet
import com.nexaplay.video.ui.components.TextInputDialog
import com.nexaplay.video.ui.components.VideoGridCard
import com.nexaplay.video.ui.components.VideoListRow
import com.nexaplay.video.ui.theme.NexaThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    uiState: HomeUiState,
    settings: SettingsSnapshot,
    libraryVersion: Long,
    onRequestPermission: () -> Unit,
    onLaunchSafFolderPicker: () -> Unit,
    onPlayQueue: (List<VideoItem>, Int, Boolean, String?) -> Unit,
    onShareVideos: (List<VideoItem>) -> Unit
) {
    val colors = NexaThemeTokens.colors
    val ui = NexaThemeTokens.uiConfig
    val prefs = viewModel.prefs
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.toastMessage, uiState.errorMessage) {
        val msg = uiState.errorMessage ?: uiState.toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    // Dialog / BottomSheet states
    var showRootSortSheet by remember { mutableStateOf(false) }
    var activeVideoMenu by remember { mutableStateOf<VideoItem?>(null) }
    var activeFolderMenu by remember { mutableStateOf<FolderItem?>(null) }
    var videoPropertiesTarget by remember { mutableStateOf<VideoItem?>(null) }
    var folderPropertiesTarget by remember { mutableStateOf<FolderItem?>(null) }
    var renameTarget by remember { mutableStateOf<VideoItem?>(null) }
    var deleteConfirmTargets by remember { mutableStateOf<List<VideoItem>?>(null) }
    var playlistPickerTargets by remember { mutableStateOf<List<VideoItem>?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var renamePlaylistTarget by remember { mutableStateOf<PlaylistItem?>(null) }
    var deletePlaylistTarget by remember { mutableStateOf<PlaylistItem?>(null) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    // Derived library state keyed on libraryVersion + uiState
    val sortedFolders = remember(uiState.allFolders, settings.folderSort, libraryVersion) {
        viewModel.sortFolders(uiState.allFolders, settings.folderSort)
    }
    val allVideosSorted = remember(uiState.allVideos, settings.defaultVideoSort, libraryVersion) {
        viewModel.sortVideos(uiState.allVideos, settings.defaultVideoSort)
    }
    val openFolder = remember(uiState.openFolderId, uiState.allFolders) {
        uiState.openFolderId?.let { id -> uiState.allFolders.firstOrNull { it.id == id } }
    }
    val openFolderVideos = remember(openFolder, settings.perFolderSort, settings.defaultVideoSort, libraryVersion) {
        openFolder?.let { viewModel.sortVideosForFolder(it.videos, it.id) } ?: emptyList()
    }
    val homeResumeVideo = remember(uiState.allVideos, libraryVersion) { viewModel.getHomeResumeVideo() }

    val selectionMode = uiState.selectedVideoKeys.isNotEmpty()
    val selectedVideosList = remember(uiState.selectedVideoKeys, uiState.allVideos) {
        uiState.allVideos.filter { it.stableKey in uiState.selectedVideoKeys }
    }

    // Hoisted scroll states for instant preservation across folder navigation and player returns
    val initFolderList = remember { viewModel.getSavedScrollPosition("home:folders:list") }
    val initFolderGrid = remember { viewModel.getSavedScrollPosition("home:folders:grid") }
    val initVideosList = remember { viewModel.getSavedScrollPosition("home:videos:list") }
    val initVideosGrid = remember { viewModel.getSavedScrollPosition("home:videos:grid") }

    val folderListState = rememberLazyListState(initFolderList.first, initFolderList.second)
    val folderGridState = rememberLazyGridState(initFolderGrid.first, initFolderGrid.second)
    val allVideosListState = rememberLazyListState(initVideosList.first, initVideosList.second)
    val allVideosGridState = rememberLazyGridState(initVideosGrid.first, initVideosGrid.second)

    LaunchedEffect(folderListState) {
        snapshotFlow { folderListState.firstVisibleItemIndex to folderListState.firstVisibleItemScrollOffset }
            .collect { (i, o) -> viewModel.saveScrollPosition("home:folders:list", i, o) }
    }
    LaunchedEffect(folderGridState) {
        snapshotFlow { folderGridState.firstVisibleItemIndex to folderGridState.firstVisibleItemScrollOffset }
            .collect { (i, o) -> viewModel.saveScrollPosition("home:folders:grid", i, o) }
    }
    LaunchedEffect(allVideosListState) {
        snapshotFlow { allVideosListState.firstVisibleItemIndex to allVideosListState.firstVisibleItemScrollOffset }
            .collect { (i, o) -> viewModel.saveScrollPosition("home:videos:list", i, o) }
    }
    LaunchedEffect(allVideosGridState) {
        snapshotFlow { allVideosGridState.firstVisibleItemIndex to allVideosGridState.firstVisibleItemScrollOffset }
            .collect { (i, o) -> viewModel.saveScrollPosition("home:videos:grid", i, o) }
    }

    val isHomeScrolled by remember(uiState.showAllVideosRoot, settings.isGridView) {
        derivedStateOf {
            when {
                !uiState.showAllVideosRoot && settings.isGridView ->
                    folderGridState.firstVisibleItemIndex > 0 || folderGridState.firstVisibleItemScrollOffset > 40
                !uiState.showAllVideosRoot ->
                    folderListState.firstVisibleItemIndex > 0 || folderListState.firstVisibleItemScrollOffset > 40
                settings.isGridView ->
                    allVideosGridState.firstVisibleItemIndex > 0 || allVideosGridState.firstVisibleItemScrollOffset > 40
                else ->
                    allVideosListState.firstVisibleItemIndex > 0 || allVideosListState.firstVisibleItemScrollOffset > 40
            }
        }
    }

    if (uiState.searchActive) {
        val activeScope = uiState.searchScopeOverride ?: settings.searchScope
        val matchedVideos = remember(uiState.searchQuery, uiState.allVideos, settings.searchIncludeMetadata) {
            viewModel.searchVideos(uiState.searchQuery)
        }
        val matchedFolders = remember(uiState.searchQuery, uiState.allFolders) {
            viewModel.searchFolders(uiState.searchQuery)
        }
        val matchedPlaylists = remember(uiState.searchQuery, libraryVersion) {
            viewModel.searchPlaylists(uiState.searchQuery)
        }
        SearchOverlay(
            query = uiState.searchQuery,
            activeScope = activeScope,
            matchedVideos = matchedVideos,
            matchedFolders = matchedFolders,
            matchedPlaylists = matchedPlaylists,
            settings = settings,
            prefs = prefs,
            onQueryChange = viewModel::updateSearchQuery,
            onScopeChange = viewModel::setSearchScope,
            onClose = viewModel::closeSearch,
            onPlayVideo = { list, idx -> onPlayQueue(list, idx, false, null) },
            onOpenFolder = { viewModel.openFolder(it.id) },
            onOpenPlaylist = { viewModel.openPlaylist(it.id) },
            onOpenVideoMenu = { activeVideoMenu = it },
            onOpenFolderMenu = { activeFolderMenu = it }
        )
        return
    }

    val showFolderDetailScreen = uiState.bottomTab == BottomTab.LOCAL &&
        openFolder != null &&
        !(uiState.permissionDenied && uiState.allVideos.isEmpty())

    Box(modifier = Modifier.fillMaxSize()) {
        if (showFolderDetailScreen && openFolder != null) {
            val savedFolderScroll = remember(openFolder.id) {
                viewModel.getSavedScrollPosition("folder:${openFolder.id}")
            }
            FolderDetailView(
                folder = openFolder,
                videos = openFolderVideos,
                resumeVideo = viewModel.getFolderResumeVideo(openFolder),
                selectedKeys = uiState.selectedVideoKeys,
                isScanning = uiState.isScanning,
                settings = settings,
                prefs = prefs,
                initialScrollIndex = savedFolderScroll.first,
                initialScrollOffset = savedFolderScroll.second,
                onSaveScroll = { idx, off -> viewModel.saveScrollPosition("folder:${openFolder.id}", idx, off) },
                onBack = viewModel::closeFolder,
                onSelectLocal = viewModel::closeFolder,
                onSelectMe = { viewModel.selectBottomTab(BottomTab.ME) },
                onPlayVideos = { list, idx -> onPlayQueue(list, idx, false, openFolder.id) },
                onToggleGrid = { prefs.setGridView(!settings.isGridView) },
                onRescan = viewModel::scanLibraryNow,
                onHideFolder = { viewModel.hideFolder(openFolder) },
                onShowProperties = { folderPropertiesTarget = openFolder },
                onToggleSelect = viewModel::toggleVideoSelection,
                onSelectAll = { viewModel.selectAll(openFolder.videos) },
                onClearSelection = viewModel::clearSelection,
                onBatchFavorite = {
                    selectedVideosList.forEach { prefs.setFavorite(it.stableKey, true) }
                    viewModel.clearSelection()
                    viewModel.showToast("Added to Favorites")
                },
                onBatchPlaylist = { playlistPickerTargets = selectedVideosList },
                onBatchVault = { viewModel.moveVideosToVault(selectedVideosList) },
                onBatchShare = {
                    onShareVideos(selectedVideosList)
                    viewModel.clearSelection()
                },
                onBatchDelete = {
                    if (settings.confirmDestructiveActions) deleteConfirmTargets = selectedVideosList
                    else viewModel.deleteVideos(selectedVideosList)
                },
                onOpenVideoMenu = { activeVideoMenu = it }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            )
        } else {
            Scaffold(
                containerColor = colors.mainBackground,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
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
                                IconButton(onClick = viewModel::clearSelection, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = "Exit selection", tint = colors.primaryText)
                                }
                                Text(
                                    text = "${uiState.selectedVideoKeys.size} selected",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.primaryText,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.selectAll(uiState.allVideos) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.SelectAll, contentDescription = "Select all", tint = colors.primaryAccent)
                                }
                            }
                        } else {
                            // Main Top Toolbar: "Nexa Player" on left; Files/Folders + Search + Sort + Grid/List on right
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Nexa Player",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (uiState.bottomTab == BottomTab.LOCAL) {
                                    IconButton(
                                        onClick = { viewModel.setShowAllVideosRoot(!uiState.showAllVideosRoot) },
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("toolbar_view_mode_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.showAllVideosRoot) Icons.Filled.Folder else Icons.Filled.VideoLibrary,
                                            contentDescription = if (uiState.showAllVideosRoot) "Show folders" else "Show all videos",
                                            tint = if (uiState.showAllVideosRoot && uiState.selectedCategory == null) colors.primaryAccent else colors.primaryText
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = viewModel::openSearch,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("toolbar_search_button")
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = "Search", tint = colors.primaryText)
                                }
                                if (uiState.bottomTab == BottomTab.LOCAL) {
                                    IconButton(
                                        onClick = { showRootSortSheet = true },
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("toolbar_sort_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort", tint = colors.primaryText)
                                    }
                                    IconButton(
                                        onClick = { prefs.setGridView(!settings.isGridView) },
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("toolbar_layout_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (settings.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                                            contentDescription = "Toggle grid or list view",
                                            tint = colors.primaryText
                                        )
                                    }
                                }
                            }

                            // Horizontal Scrollable Category Bar on Local Tab
                            if (uiState.bottomTab == BottomTab.LOCAL) {
                                val visibleCategories = settings.categoryOrder.filter { it.visible }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    visibleCategories.forEach { cp ->
                                        val selected = uiState.selectedCategory == cp.category
                                        CategoryChip(
                                            category = cp.category,
                                            selected = selected,
                                            style = ui.categoryIndicatorStyle,
                                            testTag = "category_chip_${cp.category.id}",
                                            onClick = { viewModel.selectCategory(cp.category) }
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.isScanning) {
                            LinearProgressIndicator(
                                color = colors.primaryAccent,
                                trackColor = colors.cardBackground,
                                modifier = Modifier.fillMaxWidth().height(2.dp)
                            )
                        }
                        if (uiState.vaultBusyMessage != null) {
                            LinearProgressIndicator(
                                color = colors.successPlaying,
                                trackColor = colors.cardBackground,
                                modifier = Modifier.fillMaxWidth().height(3.dp)
                            )
                        }
                    }
                },
                floatingActionButton = {
                    if (!selectionMode &&
                        uiState.bottomTab == BottomTab.LOCAL &&
                        uiState.openFolderId == null &&
                        uiState.selectedCategory == null &&
                        settings.showHomeResumeButton &&
                        homeResumeVideo != null
                    ) {
                        val pos = prefs.getPosition(homeResumeVideo.stableKey)
                        val onResumeClick = {
                            val idx = allVideosSorted.indexOfFirst { it.stableKey == homeResumeVideo.stableKey }.coerceAtLeast(0)
                            val queue = if (allVideosSorted.isNotEmpty()) allVideosSorted else listOf(homeResumeVideo)
                            onPlayQueue(queue, idx, false, null)
                        }
                        if (isHomeScrolled) {
                            FloatingActionButton(
                                onClick = onResumeClick,
                                shape = CircleShape,
                                containerColor = colors.primaryAccent,
                                contentColor = Color.White,
                                modifier = Modifier.testTag("home_resume_fab")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Resume")
                            }
                        } else {
                            ExtendedFloatingActionButton(
                                onClick = onResumeClick,
                                containerColor = colors.primaryAccent,
                                contentColor = Color.White,
                                modifier = Modifier.testTag("home_resume_fab")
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
                                TextButton(onClick = {
                                    selectedVideosList.forEach { prefs.setFavorite(it.stableKey, true) }
                                    viewModel.clearSelection()
                                    viewModel.showToast("Added to Favorites")
                                }) {
                                    Icon(Icons.Filled.Star, contentDescription = null, tint = colors.warning, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Favorite", color = colors.primaryText)
                                }
                                TextButton(onClick = { playlistPickerTargets = selectedVideosList }) {
                                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Playlist", color = colors.primaryText)
                                }
                                TextButton(onClick = { viewModel.moveVideosToVault(selectedVideosList) }) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.successPlaying, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Vault", color = colors.primaryText)
                                }
                                TextButton(onClick = {
                                    onShareVideos(selectedVideosList)
                                    viewModel.clearSelection()
                                }) {
                                    Icon(Icons.Filled.Share, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Share", color = colors.primaryText)
                                }
                                TextButton(onClick = {
                                    if (settings.confirmDestructiveActions) deleteConfirmTargets = selectedVideosList
                                    else viewModel.deleteVideos(selectedVideosList)
                                }) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, tint = colors.errorDelete, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Delete", color = colors.errorDelete)
                                }
                            }
                        }
                    } else {
                        NexaCompactBottomBar(
                            selectedTab = uiState.bottomTab,
                            onSelectLocal = { viewModel.selectBottomTab(BottomTab.LOCAL) },
                            onSelectMe = { viewModel.selectBottomTab(BottomTab.ME) }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (uiState.bottomTab == BottomTab.ME) {
                        MeScreen(
                            vaultVideoCount = viewModel.vaultManager.getVaultVideos().size,
                            hasVaultPin = viewModel.vaultManager.hasPin(),
                            onOpenSettings = viewModel::openSettings,
                            onOpenVault = viewModel::openVault
                        )
                    } else if (uiState.permissionDenied && uiState.allVideos.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Filled.VideoLibrary,
                            title = "Video Permission Needed",
                            subtitle = "Grant video access so Nexa Player can display your local folders and offline videos, or add a folder via SAF.",
                            actionLabel = "Grant Video Access",
                            onAction = onRequestPermission,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        when (uiState.selectedCategory) {
                            null -> {
                                PullToRefreshBox(
                                    isRefreshing = uiState.isScanning,
                                    onRefresh = viewModel::scanLibraryNow,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    if (!uiState.showAllVideosRoot) {
                                        if (sortedFolders.isEmpty()) {
                                            EmptyStateView(
                                                icon = Icons.Filled.Folder,
                                                title = "No Video Folders Found",
                                                subtitle = "Add videos to your device or pick an external folder via SAF.",
                                                actionLabel = "Scan Now",
                                                onAction = viewModel::scanLibraryNow,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else if (settings.isGridView) {
                                            LazyVerticalGrid(
                                                state = folderGridState,
                                                columns = GridCells.Fixed(ui.gridColumns),
                                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 88.dp),
                                                verticalArrangement = Arrangement.spacedBy(ui.gridSpacingDp.dp),
                                                horizontalArrangement = Arrangement.spacedBy(ui.gridSpacingDp.dp),
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                itemsIndexed(sortedFolders, key = { _, f -> f.id }) { _, folder ->
                                                    FolderGridCard(
                                                        folder = folder,
                                                        newCount = viewModel.newCountForFolder(folder),
                                                        onClick = { viewModel.openFolder(folder.id) },
                                                        onMoreClick = { activeFolderMenu = folder }
                                                    )
                                                }
                                            }
                                        } else {
                                            LazyColumn(
                                                state = folderListState,
                                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 88.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                itemsIndexed(sortedFolders, key = { _, f -> f.id }) { _, folder ->
                                                    FolderListRow(
                                                        folder = folder,
                                                        newCount = viewModel.newCountForFolder(folder),
                                                        onClick = { viewModel.openFolder(folder.id) },
                                                        onMoreClick = { activeFolderMenu = folder }
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        VideoCollectionContent(
                                            videos = allVideosSorted,
                                            selectedKeys = uiState.selectedVideoKeys,
                                            settings = settings,
                                            prefs = prefs,
                                            listState = allVideosListState,
                                            gridState = allVideosGridState,
                                            emptyIcon = Icons.Filled.VideoLibrary,
                                            emptyTitle = "No Local Videos",
                                            emptySubtitle = "No video files detected on this device.",
                                            onPlay = { list, idx -> onPlayQueue(list, idx, false, null) },
                                            onToggleSelect = viewModel::toggleVideoSelection,
                                            onMore = { activeVideoMenu = it },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }

                            HomeCategory.RECENTLY_PLAYED -> {
                                val recent = remember(uiState.allVideos, libraryVersion) { viewModel.getRecentlyPlayedVideos() }
                                PullToRefreshBox(
                                    isRefreshing = uiState.isScanning,
                                    onRefresh = viewModel::scanLibraryNow,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (recent.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("${recent.size} recently played", style = MaterialTheme.typography.labelLarge, color = colors.secondaryText)
                                                TextButton(onClick = { showClearHistoryDialog = true }) {
                                                    Text("Clear History", color = colors.errorDelete)
                                                }
                                            }
                                        }
                                        VideoCollectionContent(
                                            videos = recent,
                                            selectedKeys = uiState.selectedVideoKeys,
                                            settings = settings,
                                            prefs = prefs,
                                            emptyIcon = Icons.Filled.History,
                                            emptyTitle = "No Recently Played Videos",
                                            emptySubtitle = "Videos you watch will appear here in chronological order.",
                                            onPlay = { list, idx -> onPlayQueue(list, idx, false, null) },
                                            onToggleSelect = viewModel::toggleVideoSelection,
                                            onMore = { activeVideoMenu = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            HomeCategory.CONTINUE_WATCHING -> {
                                val continuing = remember(uiState.allVideos, libraryVersion) {
                                    viewModel.getContinueWatchingVideos()
                                }
                                PullToRefreshBox(
                                    isRefreshing = uiState.isScanning,
                                    onRefresh = viewModel::scanLibraryNow,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    VideoCollectionContent(
                                        videos = continuing,
                                        selectedKeys = uiState.selectedVideoKeys,
                                        settings = settings,
                                        prefs = prefs,
                                        emptyIcon = Icons.Filled.PlayArrow,
                                        emptyTitle = "Nothing to Continue",
                                        emptySubtitle = "Videos with a saved, unfinished playback position will appear here.",
                                        onPlay = { list, idx -> onPlayQueue(list, idx, false, null) },
                                        onToggleSelect = viewModel::toggleVideoSelection,
                                        onMore = { activeVideoMenu = it },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            HomeCategory.FAVORITES -> {
                                val favs = remember(uiState.allVideos, settings.defaultVideoSort, libraryVersion) { viewModel.getFavoriteVideos() }
                                PullToRefreshBox(
                                    isRefreshing = uiState.isScanning,
                                    onRefresh = viewModel::scanLibraryNow,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    VideoCollectionContent(
                                        videos = favs,
                                        selectedKeys = uiState.selectedVideoKeys,
                                        settings = settings,
                                        prefs = prefs,
                                        emptyIcon = Icons.Filled.Star,
                                        emptyTitle = "No Favorite Videos",
                                        emptySubtitle = "Star any video from its menu or the player to keep it handy here.",
                                        onPlay = { list, idx -> onPlayQueue(list, idx, false, null) },
                                        onToggleSelect = viewModel::toggleVideoSelection,
                                        onMore = { activeVideoMenu = it },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            HomeCategory.RECENTLY_ADDED -> {
                                val added = remember(uiState.allVideos, libraryVersion) { viewModel.getRecentlyAddedVideos() }
                                PullToRefreshBox(
                                    isRefreshing = uiState.isScanning,
                                    onRefresh = viewModel::scanLibraryNow,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (added.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("${added.size} new video(s)", style = MaterialTheme.typography.labelLarge, color = colors.secondaryText)
                                                TextButton(onClick = { prefs.clearNewMediaIndicators() }) {
                                                    Text("Mark All Seen", color = colors.primaryAccent)
                                                }
                                            }
                                        }
                                        VideoCollectionContent(
                                            videos = added,
                                            selectedKeys = uiState.selectedVideoKeys,
                                            settings = settings,
                                            prefs = prefs,
                                            emptyIcon = Icons.Filled.FiberNew,
                                            emptyTitle = "No Newly Added Videos",
                                            emptySubtitle = "New videos added to your device will show up here.",
                                            onPlay = { list, idx -> onPlayQueue(list, idx, false, null) },
                                            onToggleSelect = viewModel::toggleVideoSelection,
                                            onMore = { activeVideoMenu = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            HomeCategory.UNPLAYED -> {
                                val unplayed = remember(uiState.allVideos, settings.defaultVideoSort, libraryVersion) { viewModel.getUnplayedVideos() }
                                PullToRefreshBox(
                                    isRefreshing = uiState.isScanning,
                                    onRefresh = viewModel::scanLibraryNow,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    VideoCollectionContent(
                                        videos = unplayed,
                                        selectedKeys = uiState.selectedVideoKeys,
                                        settings = settings,
                                        prefs = prefs,
                                        emptyIcon = Icons.Filled.CheckCircle,
                                        emptyTitle = "All Caught Up",
                                        emptySubtitle = "You have started or watched all videos in your library.",
                                        onPlay = { list, idx -> onPlayQueue(list, idx, false, null) },
                                        onToggleSelect = viewModel::toggleVideoSelection,
                                        onMore = { activeVideoMenu = it },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            HomeCategory.PLAYLISTS -> {
                                val playlists = remember(libraryVersion) { prefs.getPlaylists() }
                                val activePl = uiState.activePlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
                                if (activePl != null) {
                                    val plVideos = remember(activePl, uiState.allVideos) { viewModel.resolvePlaylistVideos(activePl) }
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = viewModel::closePlaylist, modifier = Modifier.size(48.dp)) {
                                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to playlists", tint = colors.primaryText)
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(activePl.name, style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
                                                Text("${plVideos.size} video(s)", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                            }
                                            if (plVideos.isNotEmpty()) {
                                                Button(
                                                    onClick = { onPlayQueue(plVideos, 0, false, null) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
                                                ) {
                                                    Text("Play All", color = Color.White)
                                                }
                                            }
                                        }
                                        if (plVideos.isEmpty()) {
                                            EmptyStateView(
                                                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                                title = "Playlist is Empty",
                                                subtitle = "Add videos to \"${activePl.name}\" from any video's menu.",
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            LazyColumn(
                                                contentPadding = PaddingValues(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                itemsIndexed(plVideos, key = { idx, v -> "${idx}_${v.stableKey}" }) { idx, v ->
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Column {
                                                            IconButton(
                                                                enabled = idx > 0,
                                                                onClick = { prefs.reorderPlaylist(activePl.id, idx, idx - 1) },
                                                                modifier = Modifier.size(32.dp)
                                                            ) {
                                                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", tint = if (idx > 0) colors.primaryText else colors.disabledText, modifier = Modifier.size(16.dp))
                                                            }
                                                            IconButton(
                                                                enabled = idx < plVideos.lastIndex,
                                                                onClick = { prefs.reorderPlaylist(activePl.id, idx, idx + 1) },
                                                                modifier = Modifier.size(32.dp)
                                                            ) {
                                                                Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", tint = if (idx < plVideos.lastIndex) colors.primaryText else colors.disabledText, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                        Box(modifier = Modifier.weight(1f)) {
                                                            VideoListRow(
                                                                video = v,
                                                                savedPosMs = prefs.getPosition(v.stableKey),
                                                                isFavorite = prefs.isFavorite(v.stableKey),
                                                                isCompleted = prefs.isCompleted(v.stableKey),
                                                                isSelected = false,
                                                                selectionMode = false,
                                                                showExtension = settings.showFileExtensions,
                                                                showBadges = settings.showVideoBadges,
                                                                onClick = { onPlayQueue(plVideos, idx, false, null) },
                                                                onLongClick = { activeVideoMenu = v },
                                                                onMoreClick = { activeVideoMenu = v }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("${playlists.size} Playlist(s)", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                                            Button(
                                                onClick = { showCreatePlaylistDialog = true },
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                                                shape = RoundedCornerShape(ui.buttonCornerDp.dp),
                                                modifier = Modifier.testTag("create_playlist_button")
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("New Playlist", color = Color.White)
                                            }
                                        }
                                        if (playlists.isEmpty()) {
                                            EmptyStateView(
                                                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                                title = "No Playlists Yet",
                                                subtitle = "Create a playlist to group your favorite videos together.",
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            LazyColumn(
                                                contentPadding = PaddingValues(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                items(playlists, key = { it.id }) { pl ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(ui.cardCornerDp.dp))
                                                            .background(colors.cardBackground)
                                                            .clickable { viewModel.openPlaylist(pl.id) }
                                                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(28.dp))
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(pl.name, style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                                                            Text("${pl.videoPaths.size} video(s)", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                                        }
                                                        IconButton(onClick = { renamePlaylistTarget = pl }, modifier = Modifier.size(40.dp)) {
                                                            Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename playlist", tint = colors.secondaryText)
                                                        }
                                                        IconButton(onClick = { deletePlaylistTarget = pl }, modifier = Modifier.size(40.dp)) {
                                                            Icon(Icons.Filled.Delete, contentDescription = "Delete playlist", tint = colors.errorDelete)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HomeCategory.PRIVATE_VAULT -> {}
                        }
                    }
                }
            }
        }
    }

    // ---------- Sheets & Dialogs ----------
    if (showRootSortSheet) {
        val isFolder = !uiState.showAllVideosRoot && uiState.selectedCategory == null
        SortOptionsSheet(
            title = if (isFolder) "Sort Folders" else "Sort Videos",
            isFolderSort = isFolder,
            currentSpec = if (isFolder) settings.folderSort else settings.defaultVideoSort,
            onApplyFolderSort = { f, asc -> prefs.setFolderSort(f, asc) },
            onApplyVideoSort = { f, asc -> prefs.setDefaultVideoSort(f, asc) },
            onDismiss = { showRootSortSheet = false }
        )
    }

    activeVideoMenu?.let { v ->
        val plId = uiState.activePlaylistId
        VideoActionsSheet(
            video = v,
            prefs = prefs,
            isRecentTab = uiState.selectedCategory == HomeCategory.RECENTLY_PLAYED,
            isInPlaylist = plId != null,
            onDismiss = { activeVideoMenu = null },
            onPlay = {
                val pool = openFolderVideos.ifEmpty { uiState.allVideos }
                val idx = pool.indexOfFirst { it.stableKey == v.stableKey }.coerceAtLeast(0)
                onPlayQueue(pool, idx, false, openFolder?.id)
            },
            onPlayBackground = {
                val pool = openFolderVideos.ifEmpty { uiState.allVideos }
                val idx = pool.indexOfFirst { it.stableKey == v.stableKey }.coerceAtLeast(0)
                onPlayQueue(pool, idx, true, openFolder?.id)
            },
            onToggleFavorite = {
                val nowFav = prefs.toggleFavorite(v.stableKey)
                viewModel.showToast(if (nowFav) "Added to Favorites" else "Removed from Favorites")
            },
            onAddToPlaylist = { playlistPickerTargets = listOf(v) },
            onToggleCompleted = {
                val next = !prefs.isCompleted(v.stableKey)
                prefs.markCompleted(v.stableKey, next)
                viewModel.showToast(if (next) "Marked as watched" else "Marked as unplayed")
            },
            onClearPosition = {
                prefs.savePosition(v.stableKey, 0L)
                viewModel.showToast("Saved position cleared")
            },
            onMoveToVault = { viewModel.moveVideosToVault(listOf(v)) },
            onShare = { onShareVideos(listOf(v)) },
            onRename = { renameTarget = v },
            onShowDetails = { videoPropertiesTarget = v },
            onDelete = {
                if (settings.confirmDestructiveActions) deleteConfirmTargets = listOf(v)
                else viewModel.deleteVideos(listOf(v))
            },
            onRemoveFromHistory = { prefs.removeHistoryItem(v.stableKey) },
            onRemoveFromPlaylist = if (plId != null) { { prefs.removeFromPlaylist(plId, v.stableKey) } } else null
        )
    }

    activeFolderMenu?.let { f ->
        FolderActionsSheet(
            folder = f,
            hasLastPlayed = viewModel.getFolderResumeVideo(f) != null,
            onDismiss = { activeFolderMenu = null },
            onPlayAll = {
                val sorted = viewModel.sortVideosForFolder(f.videos, f.id)
                onPlayQueue(sorted, 0, false, f.id)
            },
            onResumeFolder = {
                val sorted = viewModel.sortVideosForFolder(f.videos, f.id)
                val res = viewModel.getFolderResumeVideo(f)
                val idx = if (res != null) sorted.indexOfFirst { it.stableKey == res.stableKey }.coerceAtLeast(0) else 0
                onPlayQueue(sorted, idx, false, f.id)
            },
            onHideFolder = { viewModel.hideFolder(f) },
            onShowProperties = { folderPropertiesTarget = f }
        )
    }

    videoPropertiesTarget?.let { VideoPropertiesDialog(it) { videoPropertiesTarget = null } }
    folderPropertiesTarget?.let { FolderPropertiesDialog(it) { folderPropertiesTarget = null } }

    renameTarget?.let { v ->
        TextInputDialog(
            title = "Rename Video",
            label = "New filename",
            initialValue = v.title,
            confirmLabel = "Rename",
            onConfirm = { newName -> viewModel.renameVideo(v, newName) },
            onDismiss = { renameTarget = null }
        )
    }

    deleteConfirmTargets?.let { targets ->
        ConfirmationDialog(
            title = "Delete Video(s)?",
            message = "Permanently delete ${targets.size} selected video(s) from storage?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = { viewModel.deleteVideos(targets) },
            onDismiss = { deleteConfirmTargets = null }
        )
    }

    playlistPickerTargets?.let { targets ->
        PlaylistPickerDialog(
            playlists = prefs.getPlaylists(),
            onSelectPlaylist = { pl ->
                prefs.addToPlaylist(pl.id, targets.map { it.stableKey })
                viewModel.clearSelection()
                viewModel.showToast("Added to \"${pl.name}\"")
            },
            onCreatePlaylist = { name ->
                prefs.createPlaylist(name, targets.map { it.stableKey })
                viewModel.clearSelection()
                viewModel.showToast("Created playlist \"$name\"")
            },
            onDismiss = { playlistPickerTargets = null }
        )
    }

    if (showCreatePlaylistDialog) {
        TextInputDialog(
            title = "New Playlist",
            label = "Playlist name",
            initialValue = "",
            confirmLabel = "Create",
            onConfirm = { name -> prefs.createPlaylist(name) },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    renamePlaylistTarget?.let { pl ->
        TextInputDialog(
            title = "Rename Playlist",
            label = "Playlist name",
            initialValue = pl.name,
            confirmLabel = "Save",
            onConfirm = { name -> prefs.renamePlaylist(pl.id, name) },
            onDismiss = { renamePlaylistTarget = null }
        )
    }

    deletePlaylistTarget?.let { pl ->
        ConfirmationDialog(
            title = "Delete Playlist?",
            message = "Delete playlist \"${pl.name}\"? Videos on your device will not be deleted.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = { prefs.deletePlaylist(pl.id) },
            onDismiss = { deletePlaylistTarget = null }
        )
    }

    if (showClearHistoryDialog) {
        ConfirmationDialog(
            title = "Clear Playback History?",
            message = "Remove all entries from Recently Played?",
            confirmLabel = "Clear",
            isDestructive = true,
            onConfirm = { prefs.clearHistory() },
            onDismiss = { showClearHistoryDialog = false }
        )
    }
}

private fun categoryIconFor(category: HomeCategory): ImageVector = when (category) {
    HomeCategory.RECENTLY_PLAYED -> Icons.Filled.History
    HomeCategory.FAVORITES -> Icons.Filled.Star
    HomeCategory.PLAYLISTS -> Icons.AutoMirrored.Filled.PlaylistPlay
    HomeCategory.CONTINUE_WATCHING -> Icons.Filled.PlayArrow
    HomeCategory.UNPLAYED -> Icons.Filled.CheckCircle
    HomeCategory.RECENTLY_ADDED -> Icons.Filled.FiberNew
    HomeCategory.PRIVATE_VAULT -> Icons.Filled.Lock
}

@Composable
private fun CategoryChip(
    category: HomeCategory,
    selected: Boolean,
    style: CategoryIndicatorStyle,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    val shape = RoundedCornerShape(20.dp)
    val bgColor = when {
        selected && style == CategoryIndicatorStyle.FILLED_PILL -> colors.primaryAccent
        selected && style == CategoryIndicatorStyle.OUTLINED -> colors.primaryAccent.copy(alpha = 0.16f)
        else -> colors.cardBackground
    }
    val border = when {
        selected && style == CategoryIndicatorStyle.OUTLINED -> BorderStroke(1.5.dp, colors.primaryAccent)
        else -> null
    }
    val contentColor = when {
        selected && style == CategoryIndicatorStyle.FILLED_PILL -> Color.White
        selected -> colors.primaryAccent
        else -> colors.secondaryText
    }

    Surface(
        color = bgColor,
        shape = shape,
        border = border,
        modifier = Modifier
            .testTag(testTag)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = categoryIconFor(category),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected && style == CategoryIndicatorStyle.UNDERLINE) {
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.primaryAccent)
                )
            }
        }
    }
}

@Composable
private fun VideoCollectionContent(
    videos: List<VideoItem>,
    selectedKeys: Set<String>,
    settings: SettingsSnapshot,
    prefs: PrefsRepository,
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyGridState = rememberLazyGridState(),
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptySubtitle: String,
    onPlay: (List<VideoItem>, Int) -> Unit,
    onToggleSelect: (VideoItem) -> Unit,
    onMore: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val ui = NexaThemeTokens.uiConfig
    val selectionMode = selectedKeys.isNotEmpty()
    if (videos.isEmpty()) {
        EmptyStateView(
            icon = emptyIcon,
            title = emptyTitle,
            subtitle = emptySubtitle,
            modifier = modifier
        )
    } else if (settings.isGridView) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(ui.gridColumns),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(ui.gridSpacingDp.dp),
            horizontalArrangement = Arrangement.spacedBy(ui.gridSpacingDp.dp),
            modifier = modifier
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
                    onClick = { if (selectionMode) onToggleSelect(v) else onPlay(videos, idx) },
                    onLongClick = { onToggleSelect(v) },
                    onMoreClick = { onMore(v) }
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = modifier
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
                    onClick = { if (selectionMode) onToggleSelect(v) else onPlay(videos, idx) },
                    onLongClick = { onToggleSelect(v) },
                    onMoreClick = { onMore(v) }
                )
            }
        }
    }
}
