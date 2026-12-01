package com.nexaplay.video.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.nexaplay.video.data.model.AspectRatioMode
import com.nexaplay.video.data.model.BookmarkItem
import com.nexaplay.video.data.model.CategoryPref
import com.nexaplay.video.data.model.DecoderMode
import com.nexaplay.video.data.model.FolderSortField
import com.nexaplay.video.data.model.HistoryEntry
import com.nexaplay.video.data.model.HomeCategory
import com.nexaplay.video.data.model.OrientationPref
import com.nexaplay.video.data.model.PlaylistItem
import com.nexaplay.video.data.model.RepeatMode
import com.nexaplay.video.data.model.SearchScope
import com.nexaplay.video.data.model.SortSpec
import com.nexaplay.video.data.model.VideoImageAdjustments
import com.nexaplay.video.data.model.VideoSortField
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class SettingsSnapshot(
    val builtInTheme: BuiltInTheme = BuiltInTheme.DARK_GRAPHITE_BLUE,
    val appearanceMode: AppearanceMode = AppearanceMode.DARK,
    val customTheme: CustomThemeOverrides = CustomThemeOverrides(),
    val playerTheme: PlayerThemeConfig = PlayerThemeConfig(),
    val interfaceConfig: InterfaceAppearanceConfig = InterfaceAppearanceConfig(),
    val categoryOrder: List<CategoryPref> = HomeCategory.DEFAULT_ORDER.map { CategoryPref(it, true) },
    val isGridView: Boolean = false,
    val folderSort: SortSpec = SortSpec(FolderSortField.NAME.name, true),
    val defaultVideoSort: SortSpec = SortSpec(VideoSortField.NAME.name, true),
    val perFolderSort: Map<String, SortSpec> = emptyMap(),
    val showFileExtensions: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val showVideoBadges: Boolean = true,
    val showHomeResumeButton: Boolean = true,
    val showFolderResumeBar: Boolean = true,
    val autoScanOnLaunch: Boolean = false,
    val rememberScrollAndFilter: Boolean = true,
    val defaultStartupView: Int = 0, // 0=Folders, 1=All Videos, 2=Last Category
    val lastSelectedCategoryId: String? = null,
    val searchScope: SearchScope = SearchScope.ALL,
    val searchIncludeMetadata: Boolean = true,
    val searchAutoKeyboard: Boolean = true,
    val searchInstantResults: Boolean = true,
    // Playback
    val defaultSpeed: Float = 1.0f,
    val speedStep: Float = 0.25f,
    val rememberSpeedPerVideo: Boolean = false,
    val restoreNormalSpeedOnExit: Boolean = false,
    val defaultSeekSec: Int = 10,
    val autoPlayNext: Boolean = true,
    val rememberPlaybackPosition: Boolean = true,
    val savePlaybackHistory: Boolean = true,
    val markCompletedPercent: Int = 90,
    val defaultAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val defaultOrientation: OrientationPref = OrientationPref.AUTO_VIDEO,
    val keepScreenOn: Boolean = true,
    val defaultRepeatMode: RepeatMode = RepeatMode.OFF,
    val defaultShuffle: Boolean = false,
    val backgroundPlayDefault: Boolean = false,
    val autoPipOnLeave: Boolean = false,
    // Fullscreen & System Bars
    val immersiveStart: Boolean = true,
    val autoHideControls: Boolean = true,
    val autoHideMs: Int = 4000,
    val tapToShowControls: Boolean = true,
    val tapToHideControls: Boolean = true,
    val showControlsWhenPaused: Boolean = true,
    val hideControlsWhenResumed: Boolean = true,
    val showControlsOnStart: Boolean = false,
    val showStatusBarClock: Boolean = true,
    val showNavBarWithControls: Boolean = true,
    val showRemainingTime: Boolean = true,
    // Gestures
    val gestureTap: Boolean = true,
    val gestureDoubleTap: Boolean = true,
    val gestureSwipeSeek: Boolean = true,
    val gestureBrightness: Boolean = true,
    val gestureVolume: Boolean = true,
    val gesturePinchZoom: Boolean = true,
    val gestureLongPressSpeed: Boolean = true,
    val longPressSpeedValue: Float = 2.0f,
    val volumeSide: Int = 1, // 0=Left, 1=Right
    val brightnessSide: Int = 0, // 0=Left, 1=Right
    val volumeSensitivity: Float = 2.4f,
    val brightnessSensitivity: Float = 1.6f,
    val swipeSeekSpanSec: Int = 150,
    val pinchSensitivity: Float = 1.0f,
    val gestureThresholdDp: Int = 12,
    val compactGestureHud: Boolean = true,
    val hapticFeedback: Boolean = true,
    // Audio & EQ
    val preferredAudioLanguage: String = "Auto",
    val audioFadeInOnStart: Boolean = false,
    val audioFocusEnabled: Boolean = true,
    val stereoDownmixMono: Boolean = false,
    val defaultAudioDelayMs: Long = 0L,
    val defaultEqPreset: Int = 0,
    val defaultVolumeBoost: Int = 100,
    // Subtitles
    val subAutoLoad: Boolean = true,
    val preferredSubLanguage: String = "Auto",
    val subFontSize: Int = 22,
    val subFontColorHex: String = "#FFFFFF",
    val subBgColorHex: String = "#000000",
    val subBgOpacity: Int = 0,
    val subOutline: Boolean = true,
    val subShadow: Boolean = true,
    val subBold: Boolean = true,
    val subVerticalOffset: Int = 8,
    val subDefaultDelayMs: Long = 0L,
    val subEncoding: String = "UTF-8",
    // Decoder
    val defaultDecoderMode: DecoderMode = DecoderMode.AUTO,
    val autoDecoderFallback: Boolean = true,
    val prefer10BitHardware: Boolean = true,
    // Playlists & Privacy & Notifications
    val playlistAllowDuplicates: Boolean = false,
    val vaultAutoLockOnBackground: Boolean = true,
    val vaultBiometricEnabled: Boolean = true,
    val appLockEnabled: Boolean = false,
    val confirmDestructiveActions: Boolean = true,
    val bgPlaybackNotification: Boolean = true,
    val excludedFolders: Set<String> = emptySet(),
    val safFolderUris: List<String> = emptyList()
)

private data class FolderLastPlayedRecord(
    val videoKey: String,
    val title: String,
    val playedAtMs: Long
)

class PrefsRepository private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("nexa_cfg_v4", Context.MODE_PRIVATE)

    // In-memory O(1) caches so Compose scrolling never parses JSON or copies HashSets
    private val cacheLock = Any()
    private val positionsCache = ConcurrentHashMap<String, Long>()
    private val folderLastPlayedCache = ConcurrentHashMap<String, FolderLastPlayedRecord>()

    @Volatile
    private var completedCache: Set<String> = emptySet()

    @Volatile
    private var favoritesCache: Set<String> = emptySet()

    @Volatile
    private var newVideoKeysCache: Set<String> = emptySet()

    @Volatile
    private var seenMediaKeysCache: Set<String> = emptySet()

    @Volatile
    private var historyCache: List<HistoryEntry> = emptyList()

    @Volatile
    private var playlistsCache: List<PlaylistItem> = emptyList()

    @Volatile
    private var globalLastPlayedCache: Pair<String, String>? = null

    init {
        warmupMemoryCaches()
    }

    private val _settings = MutableStateFlow(loadSettingsSnapshot())
    val settings: StateFlow<SettingsSnapshot> = _settings.asStateFlow()

    private val _libraryVersion = MutableStateFlow(0L)
    val libraryVersion: StateFlow<Long> = _libraryVersion.asStateFlow()

    private fun warmupMemoryCaches() {
        synchronized(cacheLock) {
            positionsCache.clear()
            val posObj = getJsonObject("positions_json")
            posObj.keys().forEach { k ->
                val v = posObj.optLong(k, 0L)
                if (v > 0L) positionsCache[k] = v
            }

            folderLastPlayedCache.clear()
            val flpObj = getJsonObject("folder_last_played_json")
            flpObj.keys().forEach { fid ->
                val o = flpObj.optJSONObject(fid)
                if (o != null) {
                    val key = o.optString("k", "")
                    if (key.isNotEmpty()) {
                        folderLastPlayedCache[fid] = FolderLastPlayedRecord(
                            videoKey = key,
                            title = o.optString("t", "Resume"),
                            playedAtMs = o.optLong("ts", 0L)
                        )
                    }
                }
            }

            completedCache = HashSet(prefs.getStringSet("completed_set", emptySet()) ?: emptySet())
            favoritesCache = HashSet(prefs.getStringSet("favorites_set", emptySet()) ?: emptySet())
            newVideoKeysCache = HashSet(prefs.getStringSet("new_video_keys", emptySet()) ?: emptySet())
            seenMediaKeysCache = HashSet(prefs.getStringSet("seen_media_keys", emptySet()) ?: emptySet())

            val gKey = prefs.getString("global_last_video", null)
            globalLastPlayedCache = if (gKey != null) {
                gKey to (prefs.getString("global_last_title", "Resume") ?: "Resume")
            } else null

            historyCache = loadHistoryFromPrefs()
            playlistsCache = loadPlaylistsFromPrefs()
        }
    }

    private fun bumpLibraryVersion() {
        _libraryVersion.value = _libraryVersion.value + 1L
    }

    private fun updateSnapshot(block: (SettingsSnapshot) -> SettingsSnapshot) {
        val next = block(_settings.value)
        _settings.value = next
    }

    // ---------- Theme & Appearance ----------
    fun setBuiltInTheme(theme: BuiltInTheme) {
        prefs.edit().putString("theme_id", theme.id).apply()
        updateSnapshot { it.copy(builtInTheme = theme) }
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        prefs.edit().putInt("appearance_mode", mode.code).apply()
        updateSnapshot { it.copy(appearanceMode = mode) }
    }

    fun setCustomTheme(custom: CustomThemeOverrides) {
        val o = JSONObject().apply {
            putOpt("pa", custom.primaryAccentHex)
            putOpt("sa", custom.secondaryAccentHex)
            putOpt("mb", custom.mainBgHex)
            putOpt("sb", custom.secondaryBgHex)
            putOpt("cb", custom.cardBgHex)
            putOpt("pt", custom.primaryTextHex)
            putOpt("st", custom.secondaryTextHex)
            putOpt("bd", custom.borderHex)
            putOpt("pl", custom.playbackAccentHex)
            putOpt("nv", custom.selectedNavHex)
        }
        prefs.edit().putString("custom_theme_json", o.toString()).apply()
        updateSnapshot { it.copy(customTheme = custom) }
    }

    fun resetCustomTheme() {
        prefs.edit().remove("custom_theme_json").apply()
        updateSnapshot { it.copy(customTheme = CustomThemeOverrides()) }
    }

    fun setPlayerTheme(cfg: PlayerThemeConfig) {
        val o = JSONObject().apply {
            putOpt("ac", cfg.accentHex)
            putOpt("pb", cfg.progressBarHex)
            putOpt("sk", cfg.seekIndicatorHex)
            put("bi", cfg.buttonIconHex)
            put("ch", cfg.compactHud)
            put("op", cfg.panelOpacity.toDouble())
            put("ss", cfg.selectedStyle.name)
            put("cc", cfg.compactControls)
            put("pbh", cfg.progressBarHeightDp.toDouble())
            put("ptr", cfg.progressThumbRadiusDp.toDouble())
            put("pbw", cfg.progressBarWidthPercent)
            put("ics", cfg.controlIconSizeDp)
            put("pbs", cfg.playButtonSizeDp)
            put("lbs", cfg.lockButtonSizeDp)
            put("bsp", cfg.bottomControlsSpacingDp)
            put("bvp", cfg.bottomControlsVerticalPaddingDp)
            put("bal", cfg.bottomControlsAlignment)
            put("psc", cfg.pinnedStripCount)
            put("psa", JSONArray(cfg.pinnedStripActions))
            put("swp", cfg.swapBottomSideTools)
        }
        prefs.edit().putString("player_theme_json", o.toString()).apply()
        updateSnapshot { it.copy(playerTheme = cfg) }
    }

    fun setInterfaceConfig(cfg: InterfaceAppearanceConfig) {
        val o = JSONObject().apply {
            put("ccr", cfg.cardCornerDp)
            put("bcr", cfg.buttonCornerDp)
            put("gc", cfg.gridColumns)
            put("ts", cfg.thumbnailSize.name)
            put("gs", cfg.gridSpacingDp)
            put("ld", cfg.listDensity.name)
            put("ci", cfg.categoryIndicatorStyle.name)
            put("nl", cfg.navLabelMode.name)
            put("an", cfg.animationPreference.name)
            put("gm", cfg.showGridMetadata)
        }
        prefs.edit().putString("interface_cfg_json", o.toString()).apply()
        updateSnapshot { it.copy(interfaceConfig = cfg) }
    }

    fun resetAllAppearance() {
        prefs.edit()
            .remove("theme_id")
            .remove("appearance_mode")
            .remove("custom_theme_json")
            .remove("player_theme_json")
            .remove("interface_cfg_json")
            .apply()
        updateSnapshot {
            it.copy(
                builtInTheme = BuiltInTheme.DARK_GRAPHITE_BLUE,
                appearanceMode = AppearanceMode.DARK,
                customTheme = CustomThemeOverrides(),
                playerTheme = PlayerThemeConfig(),
                interfaceConfig = InterfaceAppearanceConfig()
            )
        }
    }

    // ---------- Navigation & Home ----------
    fun setCategoryOrder(list: List<CategoryPref>) {
        val arr = JSONArray()
        list.forEach { cp ->
            arr.put(JSONObject().apply {
                put("id", cp.category.id)
                put("v", cp.visible)
            })
        }
        prefs.edit().putString("category_order_json", arr.toString()).apply()
        updateSnapshot { it.copy(categoryOrder = list) }
    }

    fun resetCategoryOrder() {
        val def = HomeCategory.DEFAULT_ORDER.map { CategoryPref(it, true) }
        setCategoryOrder(def)
    }

    fun setGridView(grid: Boolean) {
        prefs.edit().putBoolean("grid_view", grid).apply()
        updateSnapshot { it.copy(isGridView = grid) }
    }

    fun setDefaultStartupView(mode: Int) {
        prefs.edit().putInt("startup_view", mode).apply()
        updateSnapshot { it.copy(defaultStartupView = mode) }
    }

    fun setLastSelectedCategoryId(catId: String?) {
        if (catId == null) prefs.edit().remove("last_cat_id").apply()
        else prefs.edit().putString("last_cat_id", catId).apply()
        updateSnapshot { it.copy(lastSelectedCategoryId = catId) }
    }

    // ---------- Independent Sorting (Folder vs Per-Folder Videos) ----------
    fun setFolderSort(field: FolderSortField, ascending: Boolean) {
        val spec = SortSpec(field.name, ascending)
        prefs.edit()
            .putString("folder_sort_field", spec.field)
            .putBoolean("folder_sort_asc", spec.ascending)
            .apply()
        updateSnapshot { it.copy(folderSort = spec) }
    }

    fun setDefaultVideoSort(field: VideoSortField, ascending: Boolean) {
        val spec = SortSpec(field.name, ascending)
        prefs.edit()
            .putString("def_video_sort_field", spec.field)
            .putBoolean("def_video_sort_asc", spec.ascending)
            .apply()
        updateSnapshot { it.copy(defaultVideoSort = spec) }
    }

    fun getVideoSortForFolder(folderId: String): SortSpec {
        return _settings.value.perFolderSort[folderId] ?: _settings.value.defaultVideoSort
    }

    fun setVideoSortForFolder(folderId: String, field: VideoSortField, ascending: Boolean) {
        val map = _settings.value.perFolderSort.toMutableMap()
        map[folderId] = SortSpec(field.name, ascending)
        savePerFolderSortMap(map)
        updateSnapshot { it.copy(perFolderSort = map) }
    }

    fun clearPerFolderSorts() {
        prefs.edit().remove("per_folder_sort_json").apply()
        updateSnapshot { it.copy(perFolderSort = emptyMap()) }
    }

    private fun savePerFolderSortMap(map: Map<String, SortSpec>) {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            obj.put(k, JSONObject().apply {
                put("f", v.field)
                put("a", v.ascending)
            })
        }
        prefs.edit().putString("per_folder_sort_json", obj.toString()).apply()
    }

    // ---------- Generic Boolean/Int/Float/String Pref Helpers ----------
    fun setBool(key: String, value: Boolean, mapper: (SettingsSnapshot, Boolean) -> SettingsSnapshot) {
        prefs.edit().putBoolean(key, value).apply()
        updateSnapshot { mapper(it, value) }
    }

    fun setInt(key: String, value: Int, mapper: (SettingsSnapshot, Int) -> SettingsSnapshot) {
        prefs.edit().putInt(key, value).apply()
        updateSnapshot { mapper(it, value) }
    }

    fun setLong(key: String, value: Long, mapper: (SettingsSnapshot, Long) -> SettingsSnapshot) {
        prefs.edit().putLong(key, value).apply()
        updateSnapshot { mapper(it, value) }
    }

    fun setFloat(key: String, value: Float, mapper: (SettingsSnapshot, Float) -> SettingsSnapshot) {
        prefs.edit().putFloat(key, value).apply()
        updateSnapshot { mapper(it, value) }
    }

    fun setString(key: String, value: String, mapper: (SettingsSnapshot, String) -> SettingsSnapshot) {
        prefs.edit().putString(key, value).apply()
        updateSnapshot { mapper(it, value) }
    }

    fun resetGestureSettings() {
        prefs.edit()
            .remove("g_tap").remove("g_dbl").remove("g_seek").remove("g_bright").remove("g_vol")
            .remove("g_pinch").remove("g_long").remove("long_speed").remove("vol_side").remove("bright_side")
            .remove("vol_sens").remove("bright_sens").remove("swipe_span_sec").remove("pinch_sens")
            .remove("g_thresh_dp").remove("compact_hud").remove("haptic_fb")
            .apply()
        updateSnapshot {
            it.copy(
                gestureTap = true, gestureDoubleTap = true, gestureSwipeSeek = true,
                gestureBrightness = true, gestureVolume = true, gesturePinchZoom = true,
                gestureLongPressSpeed = true, longPressSpeedValue = 2.0f,
                volumeSide = 1, brightnessSide = 0,
                volumeSensitivity = 2.4f, brightnessSensitivity = 1.6f,
                swipeSeekSpanSec = 150, pinchSensitivity = 1.0f,
                gestureThresholdDp = 12, compactGestureHud = true, hapticFeedback = true
            )
        }
    }

    fun resetSubtitleSettings() {
        prefs.edit()
            .remove("sub_auto").remove("sub_lang").remove("sub_size").remove("sub_fg")
            .remove("sub_bg").remove("sub_bg_op").remove("sub_outline").remove("sub_shadow")
            .remove("sub_bold").remove("sub_voff").remove("sub_delay").remove("sub_enc")
            .apply()
        updateSnapshot {
            it.copy(
                subAutoLoad = true, preferredSubLanguage = "Auto", subFontSize = 22,
                subFontColorHex = "#FFFFFF", subBgColorHex = "#000000", subBgOpacity = 0,
                subOutline = true, subShadow = true, subBold = true,
                subVerticalOffset = 8, subDefaultDelayMs = 0L, subEncoding = "UTF-8"
            )
        }
    }

    fun resetAudioSettings() {
        prefs.edit()
            .remove("audio_lang").remove("audio_fade_in").remove("audio_focus")
            .remove("mono_audio").remove("audio_delay").remove("eq_preset").remove("vol_boost")
            .apply()
        updateSnapshot {
            it.copy(
                preferredAudioLanguage = "Auto", audioFadeInOnStart = false,
                audioFocusEnabled = true, stereoDownmixMono = false,
                defaultAudioDelayMs = 0L, defaultEqPreset = 0, defaultVolumeBoost = 100
            )
        }
    }

    // ---------- Positions, Completed, Resume (Global + Per-Folder) ----------
    fun savePosition(videoKey: String, posMs: Long) {
        synchronized(cacheLock) {
            if (posMs <= 0L) positionsCache.remove(videoKey) else positionsCache[videoKey] = posMs
            val obj = JSONObject()
            positionsCache.forEach { (k, v) -> obj.put(k, v) }
            prefs.edit().putString("positions_json", obj.toString()).apply()
        }
        bumpLibraryVersion()
    }

    fun getPosition(videoKey: String): Long = positionsCache[videoKey] ?: 0L

    fun clearAllPositions() {
        synchronized(cacheLock) {
            positionsCache.clear()
            prefs.edit().remove("positions_json").apply()
        }
        bumpLibraryVersion()
    }

    fun markCompleted(videoKey: String, completed: Boolean) {
        val already = completedCache.contains(videoKey)
        if (already == completed) return
        synchronized(cacheLock) {
            val next = completedCache.toMutableSet()
            if (completed) next.add(videoKey) else next.remove(videoKey)
            completedCache = next
            prefs.edit().putStringSet("completed_set", next).apply()
        }
        bumpLibraryVersion()
    }

    fun isCompleted(videoKey: String): Boolean = completedCache.contains(videoKey)

    fun recordPlayback(videoKey: String, title: String, folderId: String) {
        if (!_settings.value.savePlaybackHistory) return
        val now = System.currentTimeMillis()
        synchronized(cacheLock) {
            globalLastPlayedCache = videoKey to title
            val editor = prefs.edit()
                .putString("global_last_video", videoKey)
                .putString("global_last_title", title)

            if (folderId.isNotEmpty()) {
                folderLastPlayedCache[folderId] = FolderLastPlayedRecord(videoKey, title, now)
                val fObj = JSONObject()
                folderLastPlayedCache.forEach { (fid, rec) ->
                    fObj.put(fid, JSONObject().apply {
                        put("k", rec.videoKey)
                        put("t", rec.title)
                        put("ts", rec.playedAtMs)
                    })
                }
                editor.putString("folder_last_played_json", fObj.toString())
            }

            val arr = historyCache.filterNot { it.videoKey == videoKey }.toMutableList()
            arr.add(0, HistoryEntry(videoKey, title, folderId, now))
            val trimmed = arr.take(100)
            historyCache = trimmed
            saveHistoryEntriesInternal(trimmed, editor)
            editor.apply()
        }
        bumpLibraryVersion()
    }

    fun getGlobalLastPlayed(): Pair<String, String>? = globalLastPlayedCache

    fun getFolderLastPlayed(folderId: String): Pair<String, String>? {
        val rec = folderLastPlayedCache[folderId] ?: return null
        return rec.videoKey to rec.title
    }

    fun getFolderLastPlayedTime(folderId: String): Long =
        folderLastPlayedCache[folderId]?.playedAtMs ?: 0L

    fun getHistoryEntries(): List<HistoryEntry> = historyCache

    private fun loadHistoryFromPrefs(): List<HistoryEntry> {
        val out = mutableListOf<HistoryEntry>()
        try {
            val arr = JSONArray(prefs.getString("history_json", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    HistoryEntry(
                        videoKey = o.optString("k"),
                        title = o.optString("t"),
                        folderId = o.optString("f"),
                        playedAtMs = o.optLong("ts")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun removeHistoryItem(videoKey: String) {
        synchronized(cacheLock) {
            val remaining = historyCache.filterNot { it.videoKey == videoKey }
            historyCache = remaining
            val editor = prefs.edit()
            saveHistoryEntriesInternal(remaining, editor)
            if (globalLastPlayedCache?.first == videoKey) {
                val next = remaining.firstOrNull()
                if (next != null) {
                    globalLastPlayedCache = next.videoKey to next.title
                    editor.putString("global_last_video", next.videoKey).putString("global_last_title", next.title)
                } else {
                    globalLastPlayedCache = null
                    editor.remove("global_last_video").remove("global_last_title")
                }
            }
            editor.apply()
        }
        bumpLibraryVersion()
    }

    fun clearHistory() {
        synchronized(cacheLock) {
            historyCache = emptyList()
            globalLastPlayedCache = null
            folderLastPlayedCache.clear()
            prefs.edit()
                .remove("history_json")
                .remove("global_last_video")
                .remove("global_last_title")
                .remove("folder_last_played_json")
                .apply()
        }
        bumpLibraryVersion()
    }

    private fun saveHistoryEntriesInternal(list: List<HistoryEntry>, editor: SharedPreferences.Editor) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("k", it.videoKey)
                put("t", it.title)
                put("f", it.folderId)
                put("ts", it.playedAtMs)
            })
        }
        editor.putString("history_json", arr.toString())
    }

    // ---------- Favorites ----------
    fun getFavorites(): Set<String> = favoritesCache

    fun isFavorite(videoKey: String): Boolean = favoritesCache.contains(videoKey)

    fun setFavorite(videoKey: String, fav: Boolean) {
        synchronized(cacheLock) {
            val s = favoritesCache.toMutableSet()
            if (fav) s.add(videoKey) else s.remove(videoKey)
            favoritesCache = s
            prefs.edit().putStringSet("favorites_set", s).apply()
        }
        bumpLibraryVersion()
    }

    fun toggleFavorite(videoKey: String): Boolean {
        val next = !isFavorite(videoKey)
        setFavorite(videoKey, next)
        return next
    }

    // ---------- Playlists ----------
    fun getPlaylists(): List<PlaylistItem> = playlistsCache

    private fun loadPlaylistsFromPrefs(): List<PlaylistItem> {
        val out = mutableListOf<PlaylistItem>()
        try {
            val arr = JSONArray(prefs.getString("playlists_v4", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pathsArr = o.optJSONArray("paths") ?: JSONArray()
                val paths = mutableListOf<String>()
                for (j in 0 until pathsArr.length()) paths.add(pathsArr.getString(j))
                out.add(
                    PlaylistItem(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        videoPaths = paths,
                        createdAtMs = o.optLong("created"),
                        updatedAtMs = o.optLong("updated")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun createPlaylist(name: String, initialPaths: List<String> = emptyList()): PlaylistItem {
        val now = System.currentTimeMillis()
        val deduped = if (_settings.value.playlistAllowDuplicates) initialPaths else initialPaths.distinct()
        val item = PlaylistItem(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            videoPaths = deduped,
            createdAtMs = now,
            updatedAtMs = now
        )
        synchronized(cacheLock) {
            savePlaylists(playlistsCache + item)
        }
        bumpLibraryVersion()
        return item
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        synchronized(cacheLock) {
            val next = playlistsCache.map {
                if (it.id == playlistId) it.copy(name = trimmed, updatedAtMs = System.currentTimeMillis()) else it
            }
            savePlaylists(next)
        }
        bumpLibraryVersion()
    }

    fun deletePlaylist(playlistId: String) {
        synchronized(cacheLock) {
            savePlaylists(playlistsCache.filterNot { it.id == playlistId })
        }
        bumpLibraryVersion()
    }

    fun addToPlaylist(playlistId: String, paths: List<String>) {
        val allowDup = _settings.value.playlistAllowDuplicates
        synchronized(cacheLock) {
            val next = playlistsCache.map { pl ->
                if (pl.id == playlistId) {
                    val merged = pl.videoPaths.toMutableList()
                    for (p in paths) {
                        if (allowDup || !merged.contains(p)) merged.add(p)
                    }
                    pl.copy(videoPaths = merged, updatedAtMs = System.currentTimeMillis())
                } else pl
            }
            savePlaylists(next)
        }
        bumpLibraryVersion()
    }

    fun removeFromPlaylist(playlistId: String, indexOrPath: String, atIndex: Int = -1) {
        synchronized(cacheLock) {
            val next = playlistsCache.map { pl ->
                if (pl.id == playlistId) {
                    val mutable = pl.videoPaths.toMutableList()
                    if (atIndex in mutable.indices) mutable.removeAt(atIndex)
                    else mutable.removeAll { it == indexOrPath }
                    pl.copy(videoPaths = mutable, updatedAtMs = System.currentTimeMillis())
                } else pl
            }
            savePlaylists(next)
        }
        bumpLibraryVersion()
    }

    fun reorderPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        synchronized(cacheLock) {
            val next = playlistsCache.map { pl ->
                if (pl.id == playlistId && fromIndex in pl.videoPaths.indices && toIndex in pl.videoPaths.indices) {
                    val mutable = pl.videoPaths.toMutableList()
                    val item = mutable.removeAt(fromIndex)
                    mutable.add(toIndex, item)
                    pl.copy(videoPaths = mutable, updatedAtMs = System.currentTimeMillis())
                } else pl
            }
            savePlaylists(next)
        }
        bumpLibraryVersion()
    }

    private fun savePlaylists(list: List<PlaylistItem>) {
        playlistsCache = list
        val arr = JSONArray()
        list.forEach { pl ->
            arr.put(JSONObject().apply {
                put("id", pl.id)
                put("name", pl.name)
                put("created", pl.createdAtMs)
                put("updated", pl.updatedAtMs)
                put("paths", JSONArray(pl.videoPaths))
            })
        }
        prefs.edit().putString("playlists_v4", arr.toString()).apply()
    }

    // ---------- Recently Added / New Media Tracking & Initial Scan Flag ----------
    fun hasCompletedInitialScan(): Boolean = prefs.getBoolean("has_completed_initial_scan", false)

    fun markInitialScanCompleted() {
        if (!hasCompletedInitialScan()) {
            prefs.edit().putBoolean("has_completed_initial_scan", true).apply()
        }
    }

    fun hasInitialBaseline(): Boolean = prefs.getBoolean("has_scan_baseline", false)

    fun markInitialBaseline(allCurrentKeys: Collection<String>) {
        val seenSet = allCurrentKeys.toSet()
        seenMediaKeysCache = seenSet
        prefs.edit()
            .putBoolean("has_scan_baseline", true)
            .putStringSet("seen_media_keys", seenSet)
            .putLong("new_media_cutoff_sec", System.currentTimeMillis() / 1000L - 604800L)
            .apply()
    }

    fun getNewVideoKeys(): Set<String> = newVideoKeysCache

    fun updateDiscoveredVideos(allCurrentKeys: Collection<String>, newlyAddedByTime: Collection<String>) {
        synchronized(cacheLock) {
            if (!hasInitialBaseline()) {
                markInitialBaseline(allCurrentKeys)
                val initialNew = newlyAddedByTime.toSet()
                newVideoKeysCache = initialNew
                prefs.edit().putStringSet("new_video_keys", initialNew).apply()
                return
            }
            val known = seenMediaKeysCache.toMutableSet()
            val currentNew = newVideoKeysCache.toMutableSet()
            val cutoff = prefs.getLong("new_media_cleared_at_sec", 0L)
            for (k in allCurrentKeys) {
                if (!known.contains(k)) {
                    known.add(k)
                    currentNew.add(k)
                }
            }
            val currentSet = allCurrentKeys.toSet()
            currentNew.retainAll(currentSet)
            if (cutoff == 0L) {
                currentNew.addAll(newlyAddedByTime.filter { currentSet.contains(it) })
            }
            seenMediaKeysCache = known
            newVideoKeysCache = currentNew
            prefs.edit()
                .putStringSet("seen_media_keys", known)
                .putStringSet("new_video_keys", currentNew)
                .apply()
        }
    }

    fun clearNewMediaIndicators() {
        synchronized(cacheLock) {
            newVideoKeysCache = emptySet()
            prefs.edit()
                .putStringSet("new_video_keys", emptySet())
                .putLong("new_media_cleared_at_sec", System.currentTimeMillis() / 1000L)
                .apply()
        }
        bumpLibraryVersion()
    }

    // ---------- Excluded / Hidden & SAF Folders ----------
    fun excludeFolder(folderIdOrName: String) {
        val next = _settings.value.excludedFolders.toMutableSet().apply { add(folderIdOrName) }
        prefs.edit().putStringSet("excluded_folders", next).apply()
        updateSnapshot { it.copy(excludedFolders = next) }
        bumpLibraryVersion()
    }

    fun unhideFolder(folderIdOrName: String) {
        val next = _settings.value.excludedFolders.toMutableSet().apply { remove(folderIdOrName) }
        prefs.edit().putStringSet("excluded_folders", next).apply()
        updateSnapshot { it.copy(excludedFolders = next) }
        bumpLibraryVersion()
    }

    fun clearExcludedFolders() {
        prefs.edit().remove("excluded_folders").apply()
        updateSnapshot { it.copy(excludedFolders = emptySet()) }
        bumpLibraryVersion()
    }

    fun addSafFolderUri(uriString: String) {
        val next = (_settings.value.safFolderUris + uriString).distinct()
        prefs.edit().putString("saf_folders_json", JSONArray(next).toString()).apply()
        updateSnapshot { it.copy(safFolderUris = next) }
        bumpLibraryVersion()
    }

    fun removeSafFolderUri(uriString: String) {
        val next = _settings.value.safFolderUris.filterNot { it == uriString }
        prefs.edit().putString("saf_folders_json", JSONArray(next).toString()).apply()
        updateSnapshot { it.copy(safFolderUris = next) }
        bumpLibraryVersion()
    }

    // ---------- Per-Video Overrides (Decoder, Speed, Image Adjustments, Bookmarks) ----------
    fun getPerVideoDecoder(videoKey: String): DecoderMode? {
        val obj = getJsonObject("per_video_decoder_json")
        if (!obj.has(videoKey)) return null
        return DecoderMode.fromCode(obj.optInt(videoKey, 0))
    }

    fun setPerVideoDecoder(videoKey: String, mode: DecoderMode?) {
        val obj = getJsonObject("per_video_decoder_json")
        if (mode == null) obj.remove(videoKey) else obj.put(videoKey, mode.code)
        prefs.edit().putString("per_video_decoder_json", obj.toString()).apply()
    }

    fun clearPerVideoDecoders() {
        prefs.edit().remove("per_video_decoder_json").apply()
    }

    fun getPerVideoSpeed(videoKey: String): Float? {
        val obj = getJsonObject("per_video_speed_json")
        return if (obj.has(videoKey)) obj.optDouble(videoKey, 1.0).toFloat() else null
    }

    fun setPerVideoSpeed(videoKey: String, speed: Float) {
        val obj = getJsonObject("per_video_speed_json")
        obj.put(videoKey, speed.toDouble())
        prefs.edit().putString("per_video_speed_json", obj.toString()).apply()
    }

    fun getVideoImageAdjustments(videoKey: String): VideoImageAdjustments {
        val obj = getJsonObject("per_video_img_json").optJSONObject(videoKey)
            ?: getJsonObject("global_img_json")
        return VideoImageAdjustments(
            brightness = obj.optDouble("b", 1.0).toFloat(),
            contrast = obj.optDouble("c", 1.0).toFloat(),
            saturation = obj.optDouble("s", 1.0).toFloat(),
            hue = obj.optDouble("h", 0.0).toFloat(),
            gamma = obj.optDouble("g", 1.0).toFloat(),
            deinterlace = obj.optBoolean("d", false)
        )
    }

    fun saveVideoImageAdjustments(videoKey: String?, adj: VideoImageAdjustments) {
        val j = JSONObject().apply {
            put("b", adj.brightness.toDouble())
            put("c", adj.contrast.toDouble())
            put("s", adj.saturation.toDouble())
            put("h", adj.hue.toDouble())
            put("g", adj.gamma.toDouble())
            put("d", adj.deinterlace)
        }
        if (videoKey != null) {
            val map = getJsonObject("per_video_img_json")
            map.put(videoKey, j)
            prefs.edit().putString("per_video_img_json", map.toString()).apply()
        } else {
            prefs.edit().putString("global_img_json", j.toString()).apply()
        }
    }

    fun getBookmarks(videoKey: String): List<BookmarkItem> {
        val out = mutableListOf<BookmarkItem>()
        try {
            val arr = JSONArray(prefs.getString("bookmarks_json", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("k") == videoKey) {
                    out.add(
                        BookmarkItem(
                            id = o.optString("id"),
                            videoKey = o.optString("k"),
                            positionMs = o.optLong("pos"),
                            label = o.optString("lbl"),
                            createdAtMs = o.optLong("ts")
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out.sortedBy { it.positionMs }
    }

    fun addBookmark(videoKey: String, positionMs: Long, label: String): BookmarkItem {
        val bm = BookmarkItem(UUID.randomUUID().toString(), videoKey, positionMs, label, System.currentTimeMillis())
        val arr = try { JSONArray(prefs.getString("bookmarks_json", "[]")) } catch (_: Exception) { JSONArray() }
        arr.put(JSONObject().apply {
            put("id", bm.id); put("k", bm.videoKey); put("pos", bm.positionMs)
            put("lbl", bm.label); put("ts", bm.createdAtMs)
        })
        prefs.edit().putString("bookmarks_json", arr.toString()).apply()
        return bm
    }

    fun renameBookmark(id: String, newLabel: String) {
        val arr = try { JSONArray(prefs.getString("bookmarks_json", "[]")) } catch (_: Exception) { return }
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("id") == id) o.put("lbl", newLabel)
        }
        prefs.edit().putString("bookmarks_json", arr.toString()).apply()
    }

    fun deleteBookmark(id: String) {
        val arr = try { JSONArray(prefs.getString("bookmarks_json", "[]")) } catch (_: Exception) { return }
        val next = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("id") != id) next.put(o)
        }
        prefs.edit().putString("bookmarks_json", next.toString()).apply()
    }

    fun clearAllBookmarks() {
        prefs.edit().remove("bookmarks_json").apply()
    }

    // ---------- File Rename Migration ----------
    fun migrateRenamedVideo(oldPath: String, newPath: String, newTitle: String) {
        val pos = getPosition(oldPath)
        if (pos > 0L) {
            savePosition(oldPath, 0L)
            savePosition(newPath, pos)
        }
        if (isFavorite(oldPath)) {
            setFavorite(oldPath, false)
            setFavorite(newPath, true)
        }
        if (isCompleted(oldPath)) {
            markCompleted(oldPath, false)
            markCompleted(newPath, true)
        }
        synchronized(cacheLock) {
            val pls = playlistsCache.map { pl ->
                if (pl.videoPaths.contains(oldPath)) {
                    pl.copy(videoPaths = pl.videoPaths.map { if (it == oldPath) newPath else it })
                } else pl
            }
            savePlaylists(pls)
            val hist = historyCache.map { h ->
                if (h.videoKey == oldPath) h.copy(videoKey = newPath, title = newTitle) else h
            }
            historyCache = hist
            val editor = prefs.edit()
            saveHistoryEntriesInternal(hist, editor)
            editor.apply()
        }
        bumpLibraryVersion()
    }

    // ---------- Crash & Diagnostics ----------
    fun recordCrashLog(trace: String) {
        prefs.edit().putString("last_crash_log", trace).commit()
    }

    fun getLastCrashLog(): String = prefs.getString("last_crash_log", "No crashes or fatal errors recorded.") ?: ""

    fun resetAllSettings() {
        val keepHistory = prefs.getString("history_json", null)
        val keepPlaylists = prefs.getString("playlists_v4", null)
        val keepFavs = prefs.getStringSet("favorites_set", null)
        val keepCompleted = prefs.getStringSet("completed_set", null)
        val keepPositions = prefs.getString("positions_json", null)
        prefs.edit().clear().apply()
        val ed = prefs.edit()
        if (keepHistory != null) ed.putString("history_json", keepHistory)
        if (keepPlaylists != null) ed.putString("playlists_v4", keepPlaylists)
        if (keepFavs != null) ed.putStringSet("favorites_set", keepFavs)
        if (keepCompleted != null) ed.putStringSet("completed_set", keepCompleted)
        if (keepPositions != null) ed.putString("positions_json", keepPositions)
        ed.apply()
        warmupMemoryCaches()
        _settings.value = loadSettingsSnapshot()
        bumpLibraryVersion()
    }

    // ---------- Internal Loaders ----------
    private fun getStringSet(key: String): Set<String> =
        HashSet(prefs.getStringSet(key, emptySet()) ?: emptySet())

    private fun getJsonObject(key: String): JSONObject =
        try { JSONObject(prefs.getString(key, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }

    private fun loadSettingsSnapshot(): SettingsSnapshot {
        val customObj = getJsonObject("custom_theme_json")
        val custom = CustomThemeOverrides(
            primaryAccentHex = customObj.optString("pa").takeIf { it.isNotEmpty() },
            secondaryAccentHex = customObj.optString("sa").takeIf { it.isNotEmpty() },
            mainBgHex = customObj.optString("mb").takeIf { it.isNotEmpty() },
            secondaryBgHex = customObj.optString("sb").takeIf { it.isNotEmpty() },
            cardBgHex = customObj.optString("cb").takeIf { it.isNotEmpty() },
            primaryTextHex = customObj.optString("pt").takeIf { it.isNotEmpty() },
            secondaryTextHex = customObj.optString("st").takeIf { it.isNotEmpty() },
            borderHex = customObj.optString("bd").takeIf { it.isNotEmpty() },
            playbackAccentHex = customObj.optString("pl").takeIf { it.isNotEmpty() },
            selectedNavHex = customObj.optString("nv").takeIf { it.isNotEmpty() }
        )

        val ptObj = getJsonObject("player_theme_json")
        val pinnedList = mutableListOf<String>()
        val psaArr = ptObj.optJSONArray("psa")
        if (psaArr != null) {
            for (i in 0 until psaArr.length()) {
                val id = psaArr.optString(i)
                if (PlayerStripAction.fromId(id) != null && id !in pinnedList) pinnedList.add(id)
            }
        }
        if (pinnedList.isEmpty()) pinnedList.addAll(PlayerStripAction.DEFAULT_PINNED)

        val playerTheme = PlayerThemeConfig(
            accentHex = ptObj.optString("ac").takeIf { it.isNotEmpty() },
            progressBarHex = ptObj.optString("pb").takeIf { it.isNotEmpty() },
            seekIndicatorHex = ptObj.optString("sk").takeIf { it.isNotEmpty() },
            buttonIconHex = ptObj.optString("bi", "#F3F5F8"),
            compactHud = ptObj.optBoolean("ch", true),
            panelOpacity = ptObj.optDouble("op", 0.78).toFloat().coerceIn(0.35f, 0.98f),
            selectedStyle = SelectedControlStyle.entries.firstOrNull { it.name == ptObj.optString("ss") }
                ?: SelectedControlStyle.PILL,
            compactControls = ptObj.optBoolean("cc", false),
            progressBarHeightDp = ptObj.optDouble("pbh", 3.0).toFloat().coerceIn(2f, 8f),
            progressThumbRadiusDp = ptObj.optDouble("ptr", 5.5).toFloat().coerceIn(3f, 10f),
            progressBarWidthPercent = ptObj.optInt("pbw", 100).coerceIn(70, 100),
            controlIconSizeDp = ptObj.optInt("ics", 24).coerceIn(18, 38),
            playButtonSizeDp = ptObj.optInt("pbs", 34).coerceIn(24, 48),
            lockButtonSizeDp = ptObj.optInt("lbs", 22).coerceIn(18, 36),
            bottomControlsSpacingDp = ptObj.optInt("bsp", 14).coerceIn(4, 32),
            bottomControlsVerticalPaddingDp = ptObj.optInt("bvp", 8).coerceIn(2, 28),
            bottomControlsAlignment = ptObj.optInt("bal", 0).coerceIn(0, 2),
            pinnedStripCount = ptObj.optInt("psc", 4).coerceIn(3, 4),
            pinnedStripActions = pinnedList,
            swapBottomSideTools = ptObj.optBoolean("swp", false)
        )

        val icObj = getJsonObject("interface_cfg_json")
        val iface = InterfaceAppearanceConfig(
            cardCornerDp = icObj.optInt("ccr", 12).coerceIn(4, 24),
            buttonCornerDp = icObj.optInt("bcr", 10).coerceIn(4, 28),
            gridColumns = icObj.optInt("gc", 2).coerceIn(2, 4),
            thumbnailSize = ThumbnailSizeMode.entries.firstOrNull { it.name == icObj.optString("ts") }
                ?: ThumbnailSizeMode.MEDIUM,
            gridSpacingDp = icObj.optInt("gs", 10).coerceIn(4, 20),
            listDensity = DensityMode.entries.firstOrNull { it.name == icObj.optString("ld") }
                ?: DensityMode.STANDARD,
            categoryIndicatorStyle = CategoryIndicatorStyle.entries.firstOrNull { it.name == icObj.optString("ci") }
                ?: CategoryIndicatorStyle.FILLED_PILL,
            navLabelMode = NavLabelMode.entries.firstOrNull { it.name == icObj.optString("nl") }
                ?: NavLabelMode.ALWAYS,
            animationPreference = AnimationPreference.entries.firstOrNull { it.name == icObj.optString("an") }
                ?: AnimationPreference.OFF,
            showGridMetadata = icObj.optBoolean("gm", true)
        )

        val catPrefs = mutableListOf<CategoryPref>()
        try {
            val arr = JSONArray(prefs.getString("category_order_json", "[]"))
            val seen = mutableSetOf<HomeCategory>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val cat = HomeCategory.fromId(o.optString("id")) ?: continue
                if (seen.add(cat)) catPrefs.add(CategoryPref(cat, o.optBoolean("v", true)))
            }
            HomeCategory.DEFAULT_ORDER.forEach { if (seen.add(it)) catPrefs.add(CategoryPref(it, true)) }
        } catch (_: Exception) {
            catPrefs.clear()
            HomeCategory.DEFAULT_ORDER.forEach { catPrefs.add(CategoryPref(it, true)) }
        }

        val perFolder = mutableMapOf<String, SortSpec>()
        val pfObj = getJsonObject("per_folder_sort_json")
        pfObj.keys().forEach { k ->
            val o = pfObj.optJSONObject(k)
            if (o != null) {
                perFolder[k] = SortSpec(o.optString("f", VideoSortField.NAME.name), o.optBoolean("a", true))
            }
        }

        val safList = mutableListOf<String>()
        try {
            val arr = JSONArray(prefs.getString("saf_folders_json", "[]"))
            for (i in 0 until arr.length()) safList.add(arr.getString(i))
        } catch (_: Exception) {
        }

        return SettingsSnapshot(
            builtInTheme = BuiltInTheme.fromId(prefs.getString("theme_id", BuiltInTheme.DARK_GRAPHITE_BLUE.id)!!),
            appearanceMode = AppearanceMode.fromCode(prefs.getInt("appearance_mode", AppearanceMode.DARK.code)),
            customTheme = custom,
            playerTheme = playerTheme,
            interfaceConfig = iface,
            categoryOrder = catPrefs,
            isGridView = prefs.getBoolean("grid_view", false),
            folderSort = SortSpec(
                prefs.getString("folder_sort_field", FolderSortField.NAME.name)!!,
                prefs.getBoolean("folder_sort_asc", true)
            ),
            defaultVideoSort = SortSpec(
                prefs.getString("def_video_sort_field", VideoSortField.NAME.name)!!,
                prefs.getBoolean("def_video_sort_asc", true)
            ),
            perFolderSort = perFolder,
            showFileExtensions = prefs.getBoolean("show_ext", true),
            showHiddenFiles = prefs.getBoolean("show_hidden", false),
            showVideoBadges = prefs.getBoolean("show_badges", true),
            showHomeResumeButton = prefs.getBoolean("show_home_resume", true),
            showFolderResumeBar = prefs.getBoolean("show_folder_resume", true),
            autoScanOnLaunch = prefs.getBoolean("auto_scan", false),
            rememberScrollAndFilter = prefs.getBoolean("remember_scroll", true),
            defaultStartupView = prefs.getInt("startup_view", 0),
            lastSelectedCategoryId = prefs.getString("last_cat_id", null),
            searchScope = SearchScope.entries.firstOrNull { it.name == prefs.getString("search_scope", "ALL") }
                ?: SearchScope.ALL,
            searchIncludeMetadata = prefs.getBoolean("search_meta", true),
            searchAutoKeyboard = prefs.getBoolean("search_kbd", true),
            searchInstantResults = prefs.getBoolean("search_instant", true),
            defaultSpeed = prefs.getFloat("def_speed", 1.0f),
            speedStep = prefs.getFloat("speed_step", 0.25f),
            rememberSpeedPerVideo = prefs.getBoolean("rem_speed_vid", false),
            restoreNormalSpeedOnExit = prefs.getBoolean("restore_speed_exit", false),
            defaultSeekSec = prefs.getInt("seek_sec", 10),
            autoPlayNext = prefs.getBoolean("auto_next", true),
            rememberPlaybackPosition = prefs.getBoolean("resume_play", true),
            savePlaybackHistory = prefs.getBoolean("save_history", true),
            markCompletedPercent = prefs.getInt("complete_pct", 90),
            defaultAspectRatio = AspectRatioMode.entries.firstOrNull { it.name == prefs.getString("def_aspect", "FIT") }
                ?: AspectRatioMode.FIT,
            defaultOrientation = OrientationPref.fromCode(prefs.getInt("orient_mode", 0)),
            keepScreenOn = prefs.getBoolean("keep_screen_on", true),
            defaultRepeatMode = RepeatMode.fromCode(prefs.getInt("def_repeat", 0)),
            defaultShuffle = prefs.getBoolean("def_shuffle", false),
            backgroundPlayDefault = prefs.getBoolean("bg_audio", false),
            autoPipOnLeave = prefs.getBoolean("auto_pip", false),
            immersiveStart = prefs.getBoolean("immersive_start", true),
            autoHideControls = prefs.getBoolean("autohide_on", true),
            autoHideMs = prefs.getInt("autohide_ms", 4000),
            tapToShowControls = prefs.getBoolean("tap_show", true),
            tapToHideControls = prefs.getBoolean("tap_hide", true),
            showControlsWhenPaused = prefs.getBoolean("show_paused", true),
            hideControlsWhenResumed = prefs.getBoolean("hide_resumed", true),
            showControlsOnStart = prefs.getBoolean("show_on_start", false),
            showStatusBarClock = prefs.getBoolean("show_clock", true),
            showNavBarWithControls = prefs.getBoolean("show_navbar", true),
            showRemainingTime = prefs.getBoolean("show_rem_time", true),
            gestureTap = prefs.getBoolean("g_tap", true),
            gestureDoubleTap = prefs.getBoolean("g_dbl", true),
            gestureSwipeSeek = prefs.getBoolean("g_seek", true),
            gestureBrightness = prefs.getBoolean("g_bright", true),
            gestureVolume = prefs.getBoolean("g_vol", true),
            gesturePinchZoom = prefs.getBoolean("g_pinch", true),
            gestureLongPressSpeed = prefs.getBoolean("g_long", true),
            longPressSpeedValue = prefs.getFloat("long_speed", 2.0f),
            volumeSide = prefs.getInt("vol_side", 1),
            brightnessSide = prefs.getInt("bright_side", 0),
            volumeSensitivity = prefs.getFloat("vol_sens", 2.4f),
            brightnessSensitivity = prefs.getFloat("bright_sens", 1.6f),
            swipeSeekSpanSec = prefs.getInt("swipe_span_sec", 150),
            pinchSensitivity = prefs.getFloat("pinch_sens", 1.0f),
            gestureThresholdDp = prefs.getInt("g_thresh_dp", 12),
            compactGestureHud = prefs.getBoolean("compact_hud", true),
            hapticFeedback = prefs.getBoolean("haptic_fb", true),
            preferredAudioLanguage = prefs.getString("audio_lang", "Auto") ?: "Auto",
            audioFadeInOnStart = prefs.getBoolean("audio_fade_in", false),
            audioFocusEnabled = prefs.getBoolean("audio_focus", true),
            stereoDownmixMono = prefs.getBoolean("mono_audio", false),
            defaultAudioDelayMs = prefs.getLong("audio_delay", 0L),
            defaultEqPreset = prefs.getInt("eq_preset", 0),
            defaultVolumeBoost = prefs.getInt("vol_boost", 100),
            subAutoLoad = prefs.getBoolean("sub_auto", true),
            preferredSubLanguage = prefs.getString("sub_lang", "Auto") ?: "Auto",
            subFontSize = prefs.getInt("sub_size", 22),
            subFontColorHex = prefs.getString("sub_fg", "#FFFFFF") ?: "#FFFFFF",
            subBgColorHex = prefs.getString("sub_bg", "#000000") ?: "#000000",
            subBgOpacity = prefs.getInt("sub_bg_op", 0),
            subOutline = prefs.getBoolean("sub_outline", true),
            subShadow = prefs.getBoolean("sub_shadow", true),
            subBold = prefs.getBoolean("sub_bold", true),
            subVerticalOffset = prefs.getInt("sub_voff", 8),
            subDefaultDelayMs = prefs.getLong("sub_delay", 0L),
            subEncoding = prefs.getString("sub_enc", "UTF-8") ?: "UTF-8",
            defaultDecoderMode = DecoderMode.fromCode(prefs.getInt("decoder_mode", 0)),
            autoDecoderFallback = prefs.getBoolean("auto_dec_fallback", true),
            prefer10BitHardware = prefs.getBoolean("prefer_10bit_hw", true),
            playlistAllowDuplicates = prefs.getBoolean("pl_allow_dup", false),
            vaultAutoLockOnBackground = prefs.getBoolean("vault_autolock", true),
            vaultBiometricEnabled = prefs.getBoolean("vault_biometric", true),
            appLockEnabled = prefs.getBoolean("app_lock", false),
            confirmDestructiveActions = prefs.getBoolean("confirm_destructive", true),
            bgPlaybackNotification = prefs.getBoolean("bg_notif", true),
            excludedFolders = getStringSet("excluded_folders"),
            safFolderUris = safList
        )
    }

    companion object {
        @Volatile
        private var instance: PrefsRepository? = null

        fun getInstance(context: Context): PrefsRepository {
            return instance ?: synchronized(this) {
                instance ?: PrefsRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
