package com.nexaplay.video.ui.home

import android.app.Application
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexaplay.video.data.media.FileOpResult
import com.nexaplay.video.data.media.FileOperations
import com.nexaplay.video.data.media.MediaScanner
import com.nexaplay.video.data.model.BottomTab
import com.nexaplay.video.data.model.FolderItem
import com.nexaplay.video.data.model.FolderSortField
import com.nexaplay.video.data.model.HomeCategory
import com.nexaplay.video.data.model.PlaybackQueueHolder
import com.nexaplay.video.data.model.PlaylistItem
import com.nexaplay.video.data.model.SearchScope
import com.nexaplay.video.data.model.SortSpec
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.model.VideoSortField
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.vault.VaultManager
import com.nexaplay.video.data.vault.VaultResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

enum class ActiveOverlayScreen {
    NONE,
    VAULT,
    SETTINGS,
    THEME_EDITOR,
    DECODER_CODECS
}

data class HomeUiState(
    val allVideos: List<VideoItem> = emptyList(),
    val allFolders: List<FolderItem> = emptyList(),
    val isScanning: Boolean = false,
    val permissionDenied: Boolean = false,
    val bottomTab: BottomTab = BottomTab.LOCAL,
    val selectedCategory: HomeCategory? = null,
    val showAllVideosRoot: Boolean = false,
    val openFolderId: String? = null,
    val activePlaylistId: String? = null,
    val overlayScreen: ActiveOverlayScreen = ActiveOverlayScreen.NONE,
    val searchActive: Boolean = false,
    val searchQuery: String = "",
    val searchScopeOverride: SearchScope? = null,
    val selectedVideoKeys: Set<String> = emptySet(),
    val toastMessage: String? = null,
    val errorMessage: String? = null,
    val pendingDeleteIntentSender: IntentSender? = null,
    val vaultBusyMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    val prefs: PrefsRepository = PrefsRepository.getInstance(appContext)
    val vaultManager: VaultManager = VaultManager.getInstance(appContext)
    private val scanner = MediaScanner(appContext, prefs)

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private val scrollPositions = ConcurrentHashMap<String, Pair<Int, Int>>()

    init {
        val s = prefs.settings.value
        val startAllVideos = s.defaultStartupView == 1
        val startCat = if (s.defaultStartupView == 2) {
            s.lastSelectedCategoryId?.let { HomeCategory.fromId(it) }
                ?.takeIf { cat -> cat != HomeCategory.PRIVATE_VAULT }
        } else null
        _uiState.value = _uiState.value.copy(
            showAllVideosRoot = startAllVideos,
            selectedCategory = startCat
        )
        val shouldInitialScan = !prefs.hasCompletedInitialScan() || s.autoScanOnLaunch
        loadCachedAndScan(forceScan = shouldInitialScan)
    }

    fun getSavedScrollPosition(key: String): Pair<Int, Int> = scrollPositions[key] ?: (0 to 0)

    fun saveScrollPosition(key: String, index: Int, offset: Int) {
        if (!prefs.settings.value.rememberScrollAndFilter) return
        scrollPositions[key] = index to offset
    }

    fun hasMediaPermission(): Boolean = scanner.hasMediaPermission()

    fun loadCachedAndScan(forceScan: Boolean = true) {
        viewModelScope.launch {
            val cached = scanner.loadCached()
            if (cached.videos.isNotEmpty()) {
                _uiState.value = _uiState.value.copy(
                    allVideos = cached.videos,
                    allFolders = cached.folders
                )
            }
            if (forceScan) {
                scanLibraryNow()
            }
        }
    }

    fun scanLibraryNow() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isScanning = true, errorMessage = null)
            try {
                val result = scanner.scanLibrary(
                    onProgress = { partial ->
                        withContext(Dispatchers.Main) {
                            _uiState.value = _uiState.value.copy(
                                allVideos = partial.videos,
                                allFolders = partial.folders,
                                permissionDenied = partial.permissionDenied
                            )
                        }
                    }
                )
                _uiState.value = _uiState.value.copy(
                    allVideos = result.videos,
                    allFolders = result.folders,
                    isScanning = false,
                    permissionDenied = result.permissionDenied
                )
                if (!result.permissionDenied) {
                    prefs.markInitialScanCompleted()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _uiState.value = _uiState.value.copy(isScanning = false)
            }
        }
    }

    fun onPermissionGranted() {
        _uiState.value = _uiState.value.copy(permissionDenied = false)
        if (!prefs.hasCompletedInitialScan() || _uiState.value.allVideos.isEmpty()) {
            scanLibraryNow()
        }
    }

    fun onPermissionDenied() {
        _uiState.value = _uiState.value.copy(permissionDenied = !scanner.hasMediaPermission())
    }

    fun addSafFolder(uri: Uri) {
        prefs.addSafFolderUri(uri.toString())
        scanLibraryNow()
        showToast("Folder added to library")
    }

    fun removeSafFolder(uriStr: String) {
        prefs.removeSafFolderUri(uriStr)
        val remaining = _uiState.value.allVideos.filterNot { it.folderId.startsWith("saf:$uriStr") }
        applyInMemoryLibraryUpdate(remaining)
    }

    // ---------- Navigation ----------
    fun selectBottomTab(tab: BottomTab) {
        _uiState.value = _uiState.value.copy(
            bottomTab = tab,
            overlayScreen = ActiveOverlayScreen.NONE,
            searchActive = false,
            selectedVideoKeys = emptySet()
        )
    }

    fun selectCategory(category: HomeCategory?) {
        if (category == HomeCategory.PRIVATE_VAULT) {
            openVault()
            return
        }
        val next = if (_uiState.value.selectedCategory == category) null else category
        prefs.setLastSelectedCategoryId(next?.id)
        _uiState.value = _uiState.value.copy(
            bottomTab = BottomTab.LOCAL,
            selectedCategory = next,
            openFolderId = null,
            activePlaylistId = null,
            selectedVideoKeys = emptySet()
        )
    }

    fun setShowAllVideosRoot(showAll: Boolean) {
        _uiState.value = _uiState.value.copy(
            showAllVideosRoot = showAll,
            selectedCategory = null,
            openFolderId = null,
            activePlaylistId = null,
            selectedVideoKeys = emptySet()
        )
    }

    fun openFolder(folderId: String) {
        _uiState.value = _uiState.value.copy(
            openFolderId = folderId,
            searchActive = false,
            selectedVideoKeys = emptySet()
        )
    }

    fun closeFolder() {
        _uiState.value = _uiState.value.copy(
            openFolderId = null,
            selectedVideoKeys = emptySet()
        )
    }

    fun openPlaylist(playlistId: String) {
        _uiState.value = _uiState.value.copy(
            selectedCategory = HomeCategory.PLAYLISTS,
            activePlaylistId = playlistId,
            searchActive = false,
            selectedVideoKeys = emptySet()
        )
    }

    fun closePlaylist() {
        _uiState.value = _uiState.value.copy(
            activePlaylistId = null,
            selectedVideoKeys = emptySet()
        )
    }

    fun openVault() {
        _uiState.value = _uiState.value.copy(
            overlayScreen = ActiveOverlayScreen.VAULT,
            searchActive = false,
            selectedVideoKeys = emptySet()
        )
    }

    fun openSettings() {
        _uiState.value = _uiState.value.copy(
            overlayScreen = ActiveOverlayScreen.SETTINGS,
            searchActive = false
        )
    }

    fun openThemeEditor() {
        _uiState.value = _uiState.value.copy(overlayScreen = ActiveOverlayScreen.THEME_EDITOR)
    }

    fun openDecoderCodecs() {
        _uiState.value = _uiState.value.copy(overlayScreen = ActiveOverlayScreen.DECODER_CODECS)
    }

    fun closeOverlay() {
        val cur = _uiState.value.overlayScreen
        val next = when (cur) {
            ActiveOverlayScreen.THEME_EDITOR, ActiveOverlayScreen.DECODER_CODECS -> ActiveOverlayScreen.SETTINGS
            else -> ActiveOverlayScreen.NONE
        }
        _uiState.value = _uiState.value.copy(overlayScreen = next)
    }

    // ---------- Search ----------
    fun openSearch() {
        _uiState.value = _uiState.value.copy(
            searchActive = true,
            searchScopeOverride = null
        )
    }

    fun closeSearch() {
        _uiState.value = _uiState.value.copy(
            searchActive = false,
            searchQuery = "",
            searchScopeOverride = null
        )
    }

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun setSearchScope(scope: SearchScope?) {
        _uiState.value = _uiState.value.copy(searchScopeOverride = scope)
    }

    // ---------- Selection ----------
    fun toggleVideoSelection(video: VideoItem) {
        val key = video.stableKey
        val next = _uiState.value.selectedVideoKeys.toMutableSet()
        if (!next.add(key)) next.remove(key)
        _uiState.value = _uiState.value.copy(selectedVideoKeys = next)
    }

    fun selectAll(videos: List<VideoItem>) {
        _uiState.value = _uiState.value.copy(selectedVideoKeys = videos.map { it.stableKey }.toSet())
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(selectedVideoKeys = emptySet())
    }

    // ---------- Sorting (Strictly Independent Folder vs Per-Folder Video Sort) ----------
    fun sortFolders(folders: List<FolderItem>, spec: SortSpec): List<FolderItem> {
        val field = FolderSortField.entries.firstOrNull { it.name == spec.field } ?: FolderSortField.NAME
        val comparator = when (field) {
            FolderSortField.NAME -> compareBy<FolderItem> { it.name.lowercase() }
            FolderSortField.NEWEST_MEDIA -> compareBy<FolderItem> { it.newestMediaSec }
            FolderSortField.OLDEST_MEDIA -> compareBy<FolderItem> { it.oldestMediaSec }
            FolderSortField.RECENTLY_MODIFIED -> compareBy<FolderItem> { it.lastModifiedSec }
            FolderSortField.VIDEO_COUNT -> compareBy<FolderItem> { it.videoCount }
            FolderSortField.TOTAL_DURATION -> compareBy<FolderItem> { it.totalDurationMs }
            FolderSortField.TOTAL_SIZE -> compareBy<FolderItem> { it.totalSizeBytes }
            FolderSortField.LAST_PLAYED -> compareBy<FolderItem> { prefs.getFolderLastPlayedTime(it.id) }
        }
        val sorted = folders.sortedWith(comparator)
        return if (spec.ascending) sorted else sorted.reversed()
    }

    fun sortVideosForFolder(videos: List<VideoItem>, folderId: String): List<VideoItem> {
        val spec = prefs.getVideoSortForFolder(folderId)
        return sortVideos(videos, spec)
    }

    fun sortVideos(videos: List<VideoItem>, spec: SortSpec): List<VideoItem> {
        val field = VideoSortField.entries.firstOrNull { it.name == spec.field } ?: VideoSortField.NAME
        if (field == VideoSortField.CUSTOM) return if (spec.ascending) videos else videos.reversed()
        val histMap = if (field == VideoSortField.LAST_PLAYED) {
            prefs.getHistoryEntries().associate { it.videoKey to it.playedAtMs }
        } else emptyMap()
        val comparator = when (field) {
            VideoSortField.NAME -> compareBy<VideoItem> { it.title.lowercase() }
            VideoSortField.DATE_ADDED -> compareBy<VideoItem> { it.dateAddedSec }
            VideoSortField.DATE_MODIFIED -> compareBy<VideoItem> { it.dateModifiedSec }
            VideoSortField.DURATION -> compareBy<VideoItem> { it.durationMs }
            VideoSortField.SIZE -> compareBy<VideoItem> { it.sizeBytes }
            VideoSortField.LAST_PLAYED -> compareBy<VideoItem> { histMap[it.stableKey] ?: 0L }
            VideoSortField.CUSTOM -> compareBy<VideoItem> { 0 }
        }
        val sorted = videos.sortedWith(comparator)
        return if (spec.ascending) sorted else sorted.reversed()
    }

    // ---------- Resume Logic ----------
    fun getHomeResumeVideo(): VideoItem? {
        val last = prefs.getGlobalLastPlayed() ?: return null
        return _uiState.value.allVideos.firstOrNull { it.stableKey == last.first }
    }

    fun getFolderResumeVideo(folder: FolderItem): VideoItem? {
        val last = prefs.getFolderLastPlayed(folder.id) ?: return null
        return folder.videos.firstOrNull { it.stableKey == last.first }
    }

    // ---------- Playback Queue Preparation ----------
    fun preparePlayback(queue: List<VideoItem>, startIndex: Int, background: Boolean = false, folderId: String? = null) {
        if (queue.isEmpty()) return
        PlaybackQueueHolder.queue = queue.toMutableList()
        PlaybackQueueHolder.currentIndex = startIndex.coerceIn(0, queue.lastIndex)
        PlaybackQueueHolder.startInBackground = background
        PlaybackQueueHolder.sourceFolderId = folderId
    }

    // ---------- Category Filtered Lists ----------
    fun getRecentlyPlayedVideos(): List<VideoItem> {
        val videoMap = _uiState.value.allVideos.associateBy { it.stableKey }
        return prefs.getHistoryEntries().mapNotNull { videoMap[it.videoKey] }
    }

    fun getContinueWatchingVideos(): List<VideoItem> {
        val videoMap = _uiState.value.allVideos.associateBy { it.stableKey }
        return prefs.getHistoryEntries()
            .asSequence()
            .mapNotNull { videoMap[it.videoKey] }
            .filter { video ->
                val position = prefs.getPosition(video.stableKey)
                position > 1000L &&
                    !prefs.isCompleted(video.stableKey) &&
                    (video.durationMs <= 0L || position < video.durationMs - 1000L)
            }
            .distinctBy { it.stableKey }
            .toList()
    }

    fun getFavoriteVideos(): List<VideoItem> {
        val favs = prefs.getFavorites()
        return sortVideos(_uiState.value.allVideos.filter { it.stableKey in favs }, prefs.settings.value.defaultVideoSort)
    }

    fun getRecentlyAddedVideos(): List<VideoItem> {
        val newKeys = prefs.getNewVideoKeys()
        val list = _uiState.value.allVideos.filter { it.stableKey in newKeys }
        return list.sortedByDescending { it.dateAddedSec }
    }

    fun getUnplayedVideos(): List<VideoItem> {
        val playedKeys = prefs.getHistoryEntries().map { it.videoKey }.toSet()
        val list = _uiState.value.allVideos.filter { v ->
            v.stableKey !in playedKeys &&
                !prefs.isCompleted(v.stableKey) &&
                prefs.getPosition(v.stableKey) <= 1000L
        }
        return sortVideos(list, prefs.settings.value.defaultVideoSort)
    }

    fun resolvePlaylistVideos(playlist: PlaylistItem): List<VideoItem> {
        val videoMap = _uiState.value.allVideos.associateBy { it.stableKey }
        return playlist.videoPaths.mapNotNull { videoMap[it] }
    }

    fun newCountForFolder(folder: FolderItem): Int {
        val newKeys = prefs.getNewVideoKeys()
        return folder.videos.count { it.stableKey in newKeys }
    }

    // ---------- Search Matching ----------
    fun searchVideos(query: String): List<VideoItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val includeMeta = prefs.settings.value.searchIncludeMetadata
        return _uiState.value.allVideos.filter { v ->
            v.title.lowercase().contains(q) ||
                v.folderName.lowercase().contains(q) ||
                (includeMeta && (
                    v.qualityLabel.lowercase().contains(q) ||
                        (v.hasSubtitle && ("sub".contains(q) || "srt".contains(q)))
                    ))
        }
    }

    fun searchFolders(query: String): List<FolderItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return _uiState.value.allFolders.filter { it.name.lowercase().contains(q) }
    }

    fun searchPlaylists(query: String): List<PlaylistItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return prefs.getPlaylists().filter { it.name.lowercase().contains(q) }
    }

    private var pendingDeleteKeys: Set<String> = emptySet()

    private fun applyInMemoryLibraryUpdate(nextVideos: List<VideoItem>) {
        val nextFolders = scanner.buildFoldersPublic(nextVideos)
        _uiState.value = _uiState.value.copy(allVideos = nextVideos, allFolders = nextFolders)
        viewModelScope.launch { scanner.updateCache(nextVideos) }
    }

    // ---------- Library Actions ----------
    fun renameVideo(video: VideoItem, newName: String) {
        viewModelScope.launch {
            when (val res = FileOperations.renameVideo(appContext, prefs, video, newName)) {
                is FileOpResult.Success -> {
                    val (validName, _) = FileOperations.validateFileName(newName, video.title)
                    val targetName = validName ?: newName
                    val updatedList = _uiState.value.allVideos.map { item ->
                        if (item.stableKey == video.stableKey) {
                            val newPath = if (!item.isSafItem && !item.path.startsWith("content://")) {
                                java.io.File(java.io.File(item.path).parentFile, targetName).absolutePath
                            } else item.path
                            item.copy(title = targetName, path = newPath)
                        } else item
                    }
                    applyInMemoryLibraryUpdate(updatedList)
                    showToast(res.message)
                }
                is FileOpResult.Error -> showError(res.message)
                else -> {}
            }
        }
    }

    fun deleteVideos(videos: List<VideoItem>) {
        viewModelScope.launch {
            when (val res = FileOperations.deleteVideos(appContext, videos)) {
                is FileOpResult.Success -> {
                    val removedKeys = videos.map { it.stableKey }.toSet()
                    clearSelection()
                    applyInMemoryLibraryUpdate(_uiState.value.allVideos.filterNot { it.stableKey in removedKeys })
                    showToast(res.message)
                }
                is FileOpResult.NeedsDeleteConfirmation -> {
                    pendingDeleteKeys = res.targets.map { it.stableKey }.toSet()
                    _uiState.value = _uiState.value.copy(pendingDeleteIntentSender = res.intentSender)
                }
                is FileOpResult.Error -> showError(res.message)
            }
        }
    }

    fun moveVideosToVault(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(vaultBusyMessage = "Encrypting ${videos.size} video(s)...")
            val result = withContext(Dispatchers.IO) { vaultManager.lockVideos(videos) }
            _uiState.value = _uiState.value.copy(vaultBusyMessage = null)
            when (result) {
                is VaultResult.Success -> {
                    val movedKeys = videos.map { it.stableKey }.toSet()
                    clearSelection()
                    if (result.pendingDeleteUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        try {
                            pendingDeleteKeys = movedKeys
                            val pi = MediaStore.createDeleteRequest(appContext.contentResolver, result.pendingDeleteUris)
                            _uiState.value = _uiState.value.copy(
                                pendingDeleteIntentSender = pi.intentSender,
                                toastMessage = "Encrypted ${result.count} video(s). Confirm removal of original file(s)."
                            )
                        } catch (_: Exception) {
                            applyInMemoryLibraryUpdate(_uiState.value.allVideos.filterNot { it.stableKey in movedKeys })
                            showToast("Encrypted ${result.count} video(s) into Private Vault")
                        }
                    } else {
                        applyInMemoryLibraryUpdate(_uiState.value.allVideos.filterNot { it.stableKey in movedKeys })
                        showToast("Moved ${result.count} video(s) to Private Vault")
                    }
                }
                is VaultResult.Failure -> showError(result.message)
            }
        }
    }

    fun onPendingDeleteResult(confirmed: Boolean) {
        _uiState.value = _uiState.value.copy(pendingDeleteIntentSender = null)
        if (confirmed) {
            val removed = pendingDeleteKeys
            pendingDeleteKeys = emptySet()
            clearSelection()
            if (removed.isNotEmpty()) {
                applyInMemoryLibraryUpdate(_uiState.value.allVideos.filterNot { it.stableKey in removed })
            }
            showToast("Completed file removal")
        } else {
            pendingDeleteKeys = emptySet()
            showToast("Original file kept")
        }
    }

    fun hideFolder(folder: FolderItem) {
        prefs.excludeFolder(folder.id)
        if (_uiState.value.openFolderId == folder.id) closeFolder()
        applyInMemoryLibraryUpdate(_uiState.value.allVideos.filterNot { it.folderId == folder.id })
        showToast("Hid folder \"${folder.name}\"")
    }

    fun showToast(msg: String) {
        _uiState.value = _uiState.value.copy(toastMessage = msg)
    }

    fun showError(msg: String) {
        _uiState.value = _uiState.value.copy(errorMessage = msg)
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(toastMessage = null, errorMessage = null)
    }
}
