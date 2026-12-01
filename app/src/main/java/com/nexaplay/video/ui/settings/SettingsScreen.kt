package com.nexaplay.video.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nexaplay.video.BuildConfig
import com.nexaplay.video.data.model.AspectRatioMode
import com.nexaplay.video.data.model.BottomTab
import com.nexaplay.video.data.model.FolderSortField
import com.nexaplay.video.data.model.OrientationPref
import com.nexaplay.video.data.model.RepeatMode
import com.nexaplay.video.data.model.SearchScope
import com.nexaplay.video.data.model.VideoSortField
import com.nexaplay.video.data.prefs.PlayerThemeConfig
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.prefs.SettingsSnapshot
import com.nexaplay.video.data.vault.VaultManager
import com.nexaplay.video.ui.components.ColorPickerDialog
import com.nexaplay.video.ui.components.ConfirmationDialog
import com.nexaplay.video.ui.components.NexaCompactBottomBar
import com.nexaplay.video.ui.components.SortOptionsSheet
import com.nexaplay.video.ui.player.PlayerCustomizeControlsContent
import com.nexaplay.video.ui.theme.NexaThemeTokens
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SettingsScreen(
    prefs: PrefsRepository,
    settings: SettingsSnapshot,
    vaultManager: VaultManager,
    onBack: () -> Unit,
    showBottomBar: Boolean = true,
    onSelectLocal: () -> Unit = onBack,
    onSelectMe: () -> Unit = onBack,
    onOpenThemeEditor: () -> Unit,
    onOpenDecoderCodecs: () -> Unit,
    onOpenVault: () -> Unit,
    onAddSafFolder: () -> Unit,
    onScanLibrary: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var searchQuery by remember { mutableStateOf("") }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showHiddenFolders by remember { mutableStateOf(false) }
    var showSafFolders by remember { mutableStateOf(false) }
    var showFolderSortSheet by remember { mutableStateOf(false) }
    var showDefaultVideoSortSheet by remember { mutableStateOf(false) }
    var showStartupPicker by remember { mutableStateOf(false) }
    var showSearchScopePicker by remember { mutableStateOf(false) }
    var showAspectPicker by remember { mutableStateOf(false) }
    var showOrientPicker by remember { mutableStateOf(false) }
    var showRepeatPicker by remember { mutableStateOf(false) }
    var showAudioLangPicker by remember { mutableStateOf(false) }
    var showSubLangPicker by remember { mutableStateOf(false) }
    var showSubEncodingPicker by remember { mutableStateOf(false) }
    var showSubColorPicker by remember { mutableStateOf(false) }
    var showSubBgColorPicker by remember { mutableStateOf(false) }
    var showPlayerCustomizeDialog by remember { mutableStateOf(false) }
    var showResetGesturesConfirm by remember { mutableStateOf(false) }
    var showResetSubsConfirm by remember { mutableStateOf(false) }
    var showResetAudioConfirm by remember { mutableStateOf(false) }
    var showClearPositionsConfirm by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showResetAllConfirm by remember { mutableStateOf(false) }
    var showCrashLogDialog by remember { mutableStateOf(false) }

    val normalizedQuery = remember(searchQuery) { searchQuery.trim().lowercase() }
    fun matches(keywords: String): Boolean {
        return normalizedQuery.isEmpty() || keywords.lowercase().contains(normalizedQuery)
    }

    fun toast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    Scaffold(
        containerColor = colors.mainBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                snackbarHostState,
                modifier = if (showBottomBar) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NexaCompactBottomBar(
                    selectedTab = BottomTab.ME,
                    onSelectLocal = onSelectLocal,
                    onSelectMe = onSelectMe
                )
            }
        },
        topBar = {
            Surface(color = colors.secondaryBackground) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("settings_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                        }
                        Text("Settings", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
                    }
                    // Sleek flat search box
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.cardBackground)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = colors.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Filter settings...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.secondaryText
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.primaryAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear",
                                tint = colors.secondaryText,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { searchQuery = "" }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        // Flattened item-by-item LazyColumn so large settings sections scroll at a steady 60fps
        LazyColumn(
            contentPadding = PaddingValues(top = 4.dp, bottom = if (showBottomBar) 20.dp else 28.dp + navBottom),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 1. Appearance & Themes
            if (matches("appearance theme dark light color corner grid density animation interface")) {
                item(key = "hdr_1") { SettingsSectionHeader("1. Appearance & Themes") }
                item(key = "row_theme_editor") {
                    SettingsClickRow(
                        title = "Theme Studio & Custom Colors",
                        subtitle = "${settings.builtInTheme.displayName} • ${settings.appearanceMode.label}",
                        icon = Icons.Filled.Palette,
                        onClick = onOpenThemeEditor
                    )
                    SettingsDivider()
                }
            }

            // 2. Home Screen & Navigation
            if (matches("home screen navigation category order visibility resume startup view grid columns")) {
                item(key = "hdr_2") { SettingsSectionHeader("2. Home Screen & Navigation") }
                item(key = "row_cat_mgr") {
                    SettingsClickRow(
                        title = "Category Order & Visibility",
                        subtitle = settings.categoryOrder.filter { it.visible }.joinToString(", ") { it.category.label },
                        icon = Icons.Filled.DashboardCustomize,
                        onClick = { showCategoryManager = true }
                    )
                    SettingsDivider()
                }
                item(key = "row_startup") {
                    SettingsClickRow(
                        title = "Default Startup View",
                        valueText = when (settings.defaultStartupView) {
                            1 -> "All Videos"
                            2 -> "Last Category"
                            else -> "Folders"
                        },
                        icon = Icons.Filled.Home,
                        onClick = { showStartupPicker = true }
                    )
                    SettingsDivider()
                }
                item(key = "row_home_resume") {
                    SettingsSwitchRow("Show Home Resume Button", "Quickly open the most recently played video", settings.showHomeResumeButton, Icons.Filled.PlayArrow) {
                        prefs.setBool("show_home_resume", it) { s, v -> s.copy(showHomeResumeButton = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_folder_resume") {
                    SettingsSwitchRow("Show Folder Resume Button", "Quick resume inside each folder", settings.showFolderResumeBar, Icons.Filled.Folder) {
                        prefs.setBool("show_folder_resume", it) { s, v -> s.copy(showFolderResumeBar = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_rem_scroll") {
                    SettingsSwitchRow("Remember Scroll & Filter State", "Preserve navigation state across screens", settings.rememberScrollAndFilter, Icons.Filled.Bookmark) {
                        prefs.setBool("remember_scroll", it) { s, v -> s.copy(rememberScrollAndFilter = v) }
                    }
                }
            }

            // 3. Library & Folders
            if (matches("library folders sort hidden extension badges scan saf clear per folder")) {
                item(key = "hdr_3") { SettingsSectionHeader("3. Library & Folders") }
                item(key = "row_folder_sort") {
                    SettingsClickRow(
                        title = "Default Folder Sort",
                        valueText = "${FolderSortField.entries.firstOrNull { it.name == settings.folderSort.field }?.label ?: "Name"} ${if (settings.folderSort.ascending) "↑" else "↓"}",
                        icon = Icons.AutoMirrored.Filled.Sort,
                        onClick = { showFolderSortSheet = true }
                    )
                    SettingsDivider()
                }
                item(key = "row_video_sort") {
                    SettingsClickRow(
                        title = "Default Video Sort",
                        subtitle = "Used for folders without a custom per-folder sort",
                        valueText = "${VideoSortField.entries.firstOrNull { it.name == settings.defaultVideoSort.field }?.label ?: "Name"} ${if (settings.defaultVideoSort.ascending) "↑" else "↓"}",
                        icon = Icons.AutoMirrored.Filled.Sort,
                        onClick = { showDefaultVideoSortSheet = true }
                    )
                    SettingsDivider()
                }
                item(key = "row_reset_per_folder") {
                    SettingsClickRow(
                        title = "Reset Per-Folder Custom Sorts",
                        subtitle = "${settings.perFolderSort.size} folder(s) customized",
                        icon = Icons.Filled.RestartAlt,
                        onClick = {
                            prefs.clearPerFolderSorts()
                            toast("Cleared per-folder sort overrides")
                        }
                    )
                    SettingsDivider()
                }
                item(key = "row_hidden_mgr") {
                    SettingsClickRow(
                        title = "Hidden Folders Manager",
                        valueText = "${settings.excludedFolders.size}",
                        icon = Icons.Filled.VisibilityOff,
                        onClick = { showHiddenFolders = true }
                    )
                    SettingsDivider()
                }
                item(key = "row_auto_scan") {
                    SettingsSwitchRow("Auto Scan on Launch", "Refresh MediaStore & SAF folders on app open", settings.autoScanOnLaunch, Icons.Filled.Refresh) {
                        prefs.setBool("auto_scan", it) { s, v -> s.copy(autoScanOnLaunch = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_show_ext") {
                    SettingsSwitchRow("Show File Extensions", "Display .mp4, .mkv, etc. on video titles", settings.showFileExtensions, Icons.Filled.TextFields) {
                        prefs.setBool("show_ext", it) { s, v -> s.copy(showFileExtensions = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_show_hidden") {
                    SettingsSwitchRow("Show Hidden Files & Dot-Folders", "Include items starting with '.'", settings.showHiddenFiles, Icons.Filled.Visibility) {
                        prefs.setBool("show_hidden", it) { s, v -> s.copy(showHiddenFiles = v) }
                        onScanLibrary()
                    }
                    SettingsDivider()
                }
                item(key = "row_show_badges") {
                    SettingsSwitchRow("Show Quality & Subtitle Badges", "Display 4K, SUB, and Watched pills on thumbnails", settings.showVideoBadges, Icons.Filled.Label) {
                        prefs.setBool("show_badges", it) { s, v -> s.copy(showVideoBadges = v) }
                    }
                }
            }

            // 4. Search
            if (matches("search scope metadata keyboard instant results")) {
                item(key = "hdr_4") { SettingsSectionHeader("4. Search") }
                item(key = "row_search_scope") {
                    SettingsClickRow("Default Search Scope", valueText = settings.searchScope.label, icon = Icons.Filled.Search) {
                        showSearchScopePicker = true
                    }
                    SettingsDivider()
                }
                item(key = "row_search_meta") {
                    SettingsSwitchRow("Include Metadata & Tags", "Match resolution labels (4K/1080p) and SUB tags", settings.searchIncludeMetadata, Icons.Filled.Label) {
                        prefs.setBool("search_meta", it) { s, v -> s.copy(searchIncludeMetadata = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_search_kbd") {
                    SettingsSwitchRow("Auto-Open Keyboard", "Focus input and show keyboard when opening Search", settings.searchAutoKeyboard, Icons.Filled.Keyboard) {
                        prefs.setBool("search_kbd", it) { s, v -> s.copy(searchAutoKeyboard = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_search_instant") {
                    SettingsSwitchRow("Instant Results While Typing", "Filter library live on every keystroke", settings.searchInstantResults, Icons.Filled.Bolt) {
                        prefs.setBool("search_instant", it) { s, v -> s.copy(searchInstantResults = v) }
                    }
                }
            }

            // 5. Playback
            if (matches("playback speed seek resume auto play next aspect ratio orientation screen on repeat shuffle background pip")) {
                item(key = "hdr_5") { SettingsSectionHeader("5. Playback") }
                item(key = "row_def_speed") {
                    SettingsSliderRow(
                        title = "Default Playback Speed",
                        valueLabel = String.format(Locale.US, "%.2fx", settings.defaultSpeed),
                        value = settings.defaultSpeed,
                        range = 0.25f..3.0f,
                        icon = Icons.Filled.Speed
                    ) {
                        val snapped = (Math.round(it * 4f) / 4f).coerceIn(0.25f, 3.0f)
                        prefs.setFloat("def_speed", snapped) { s, v -> s.copy(defaultSpeed = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_rem_speed") {
                    SettingsSwitchRow("Remember Speed Per Video", "Restore speed independently per video", settings.rememberSpeedPerVideo, Icons.Filled.History) {
                        prefs.setBool("rem_speed_vid", it) { s, v -> s.copy(rememberSpeedPerVideo = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_reset_speed_exit") {
                    SettingsSwitchRow("Reset Speed to 1.0x on Exit", "Restore normal 1.0x speed after closing player", settings.restoreNormalSpeedOnExit, Icons.Filled.RestartAlt) {
                        prefs.setBool("restore_speed_exit", it) { s, v -> s.copy(restoreNormalSpeedOnExit = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_seek_sec") {
                    SettingsSliderRow(
                        title = "Double-Tap Seek Interval",
                        valueLabel = "${settings.defaultSeekSec}s",
                        value = settings.defaultSeekSec.toFloat(),
                        range = 5f..60f,
                        icon = Icons.Filled.FastForward
                    ) {
                        val sec = (Math.round(it / 5f) * 5).coerceIn(5, 60)
                        prefs.setInt("seek_sec", sec) { s, v -> s.copy(defaultSeekSec = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_rem_pos") {
                    SettingsSwitchRow("Remember Playback Position", "Resume videos from last watched timestamp", settings.rememberPlaybackPosition, Icons.Filled.Bookmark) {
                        prefs.setBool("resume_play", it) { s, v -> s.copy(rememberPlaybackPosition = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_auto_next") {
                    SettingsSwitchRow("Auto-Play Next Video", "Advance to next queue video when playback ends", settings.autoPlayNext, Icons.Filled.SkipNext) {
                        prefs.setBool("auto_next", it) { s, v -> s.copy(autoPlayNext = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_complete_pct") {
                    SettingsSliderRow(
                        title = "Mark Watched Threshold",
                        valueLabel = "${settings.markCompletedPercent}%",
                        value = settings.markCompletedPercent.toFloat(),
                        range = 70f..100f,
                        icon = Icons.Filled.CheckCircle
                    ) {
                        prefs.setInt("complete_pct", it.toInt()) { s, v -> s.copy(markCompletedPercent = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_def_aspect") {
                    SettingsClickRow("Default Aspect Ratio", valueText = settings.defaultAspectRatio.label, icon = Icons.Filled.AspectRatio) {
                        showAspectPicker = true
                    }
                    SettingsDivider()
                }
                item(key = "row_def_orient") {
                    SettingsClickRow("Default Orientation", valueText = settings.defaultOrientation.label, icon = Icons.Filled.ScreenRotation) {
                        showOrientPicker = true
                    }
                    SettingsDivider()
                }
                item(key = "row_def_repeat") {
                    SettingsClickRow("Default Repeat Mode", valueText = settings.defaultRepeatMode.label, icon = Icons.Filled.Repeat) {
                        showRepeatPicker = true
                    }
                    SettingsDivider()
                }
                item(key = "row_keep_screen") {
                    SettingsSwitchRow("Keep Screen On During Playback", "Prevent display sleep while playing", settings.keepScreenOn, Icons.Filled.BrightnessHigh) {
                        prefs.setBool("keep_screen_on", it) { s, v -> s.copy(keepScreenOn = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_bg_play") {
                    SettingsSwitchRow("Background Play by Default", "Keep playing audio when leaving player", settings.backgroundPlayDefault, Icons.Filled.Headphones) {
                        prefs.setBool("bg_audio", it) { s, v -> s.copy(backgroundPlayDefault = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_auto_pip") {
                    SettingsSwitchRow("Auto Enter Picture-in-Picture", "Enter PiP when pressing Home during playback", settings.autoPipOnLeave, Icons.Filled.PictureInPictureAlt) {
                        prefs.setBool("auto_pip", it) { s, v -> s.copy(autoPipOnLeave = v) }
                    }
                }
            }

            // 6. Player Controls & System Bars
            if (matches("fullscreen system bars status bar nav clock hide controls tap pause remaining time customize progress bar icon pinned")) {
                item(key = "hdr_6") { SettingsSectionHeader("6. Player Controls & System Bars") }
                item(key = "row_customize_player") {
                    SettingsClickRow(
                        title = "Customize Player Layout & Bar",
                        subtitle = "Pinned icons (${settings.playerTheme.pinnedStripCount}), button sizes, positions, timeout",
                        icon = Icons.Filled.DashboardCustomize,
                        onClick = { showPlayerCustomizeDialog = true }
                    )
                    SettingsDivider()
                }
                item(key = "row_imm_start") {
                    SettingsSwitchRow("Start in Immersive Fullscreen", "Hide status & navigation bars on playback start", settings.immersiveStart, Icons.Filled.Fullscreen) {
                        prefs.setBool("immersive_start", it) { s, v -> s.copy(immersiveStart = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_autohide") {
                    SettingsSwitchRow("Auto-Hide Controls", "Hide player controls after inactivity", settings.autoHideControls, Icons.Filled.Timer) {
                        prefs.setBool("autohide_on", it) { s, v -> s.copy(autoHideControls = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_autohide_ms") {
                    SettingsSliderRow(
                        title = "Controls Auto-Hide Delay",
                        valueLabel = String.format(Locale.US, "%.1fs", settings.autoHideMs / 1000f),
                        value = settings.autoHideMs.toFloat(),
                        range = 1500f..10000f,
                        icon = Icons.Filled.Schedule
                    ) {
                        prefs.setInt("autohide_ms", it.toInt()) { s, v -> s.copy(autoHideMs = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_tap_show") {
                    SettingsSwitchRow("Tap to Show / Hide Controls", "Single tap toggles player overlay", settings.tapToShowControls, Icons.Filled.TouchApp) {
                        prefs.setBool("tap_show", it) { s, v -> s.copy(tapToShowControls = v, tapToHideControls = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_show_paused") {
                    SettingsSwitchRow("Keep Controls Visible When Paused", "Show overlay automatically on pause", settings.showControlsWhenPaused, Icons.Filled.Pause) {
                        prefs.setBool("show_paused", it) { s, v -> s.copy(showControlsWhenPaused = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_hide_resumed") {
                    SettingsSwitchRow("Hide Controls When Resumed", "Immediately return to fullscreen when resuming", settings.hideControlsWhenResumed, Icons.Filled.PlayArrow) {
                        prefs.setBool("hide_resumed", it) { s, v -> s.copy(hideControlsWhenResumed = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_show_clock") {
                    SettingsSwitchRow("Show Status Bar Clock in Overlay", "Reveal status bar when controls are visible", settings.showStatusBarClock, Icons.Filled.Schedule) {
                        prefs.setBool("show_clock", it) { s, v -> s.copy(showStatusBarClock = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_show_navbar") {
                    SettingsSwitchRow("Show Navigation Bar With Controls", "Reveal system navigation bar alongside controls", settings.showNavBarWithControls, Icons.Filled.Fullscreen) {
                        prefs.setBool("show_navbar", it) { s, v -> s.copy(showNavBarWithControls = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_show_rem") {
                    SettingsSwitchRow("Show Remaining Time", "Display -MM:SS remaining instead of total duration", settings.showRemainingTime, Icons.Filled.Timer) {
                        prefs.setBool("show_rem_time", it) { s, v -> s.copy(showRemainingTime = v) }
                    }
                }
            }

            // 7. Gestures & Touch Controls
            if (matches("gestures touch swipe seek brightness volume sensitivity pinch zoom long press speed haptic hud")) {
                item(key = "hdr_7") { SettingsSectionHeader("7. Gestures & Touch Controls") }
                item(key = "row_g_tap") {
                    SettingsSwitchRow("Single Tap Controls", "Toggle controls overlay on tap", settings.gestureTap, Icons.Filled.TouchApp) {
                        prefs.setBool("g_tap", it) { s, v -> s.copy(gestureTap = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_g_dbl") {
                    SettingsSwitchRow("Double-Tap Seek & Play/Pause", "Left/right double-tap seeks, center toggles play", settings.gestureDoubleTap, Icons.Filled.TouchApp) {
                        prefs.setBool("g_dbl", it) { s, v -> s.copy(gestureDoubleTap = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_g_seek") {
                    SettingsSwitchRow("Horizontal Swipe Seek", "Drag horizontally across video to scrub timeline", settings.gestureSwipeSeek, Icons.Filled.SwapHoriz) {
                        prefs.setBool("g_seek", it) { s, v -> s.copy(gestureSwipeSeek = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_g_bright") {
                    SettingsSwitchRow("Brightness Vertical Swipe", "Swipe vertically on ${if (settings.brightnessSide == 0) "left" else "right"} half", settings.gestureBrightness, Icons.Filled.BrightnessHigh) {
                        prefs.setBool("g_bright", it) { s, v -> s.copy(gestureBrightness = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_g_vol") {
                    SettingsSwitchRow("Volume Vertical Swipe", "Swipe vertically on ${if (settings.volumeSide == 1) "right" else "left"} half", settings.gestureVolume, Icons.AutoMirrored.Filled.VolumeUp) {
                        prefs.setBool("g_vol", it) { s, v -> s.copy(gestureVolume = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_swap_sides") {
                    SettingsSwitchRow("Swap Volume & Brightness Sides", "Current: Brightness ${if (settings.brightnessSide == 0) "Left" else "Right"} / Volume ${if (settings.volumeSide == 1) "Right" else "Left"}", settings.brightnessSide == 1, Icons.Filled.SwapHoriz) { swap ->
                        val bSide = if (swap) 1 else 0
                        val vSide = if (swap) 0 else 1
                        prefs.setInt("bright_side", bSide) { s, v -> s.copy(brightnessSide = v) }
                        prefs.setInt("vol_side", vSide) { s, v -> s.copy(volumeSide = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_bright_sens") {
                    SettingsSliderRow(
                        title = "Brightness Swipe Sensitivity",
                        valueLabel = String.format(Locale.US, "%.1fx", settings.brightnessSensitivity),
                        value = settings.brightnessSensitivity,
                        range = 0.5f..3.5f,
                        icon = Icons.Filled.BrightnessHigh
                    ) {
                        prefs.setFloat("bright_sens", it) { s, v -> s.copy(brightnessSensitivity = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_vol_sens") {
                    SettingsSliderRow(
                        title = "Volume Swipe Sensitivity",
                        valueLabel = String.format(Locale.US, "%.1fx", settings.volumeSensitivity),
                        value = settings.volumeSensitivity,
                        range = 0.5f..4.0f,
                        icon = Icons.AutoMirrored.Filled.VolumeUp
                    ) {
                        prefs.setFloat("vol_sens", it) { s, v -> s.copy(volumeSensitivity = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_swipe_span") {
                    SettingsSliderRow(
                        title = "Horizontal Seek Swipe Span",
                        valueLabel = "${settings.swipeSeekSpanSec}s",
                        value = settings.swipeSeekSpanSec.toFloat(),
                        range = 30f..300f,
                        icon = Icons.Filled.FastForward
                    ) {
                        prefs.setInt("swipe_span_sec", it.toInt()) { s, v -> s.copy(swipeSeekSpanSec = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_g_pinch") {
                    SettingsSwitchRow("Pinch-to-Zoom", "Two-finger pinch to zoom video", settings.gesturePinchZoom, Icons.Filled.ZoomIn) {
                        prefs.setBool("g_pinch", it) { s, v -> s.copy(gesturePinchZoom = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_g_long") {
                    SettingsSwitchRow("Long-Press Temporary Speed (${settings.longPressSpeedValue}x)", "Hold video for fast forward speed", settings.gestureLongPressSpeed, Icons.Filled.FastForward) {
                        prefs.setBool("g_long", it) { s, v -> s.copy(gestureLongPressSpeed = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_compact_hud") {
                    SettingsSwitchRow("Compact Gesture HUD (Icon + % Only)", "Minimal compact brightness & volume pill", settings.compactGestureHud, Icons.Filled.Info) {
                        prefs.setBool("compact_hud", it) { s, v -> s.copy(compactGestureHud = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_haptic") {
                    SettingsSwitchRow("Haptic Feedback", "Subtle tactile feedback on gestures & locks", settings.hapticFeedback, Icons.Filled.Vibration) {
                        prefs.setBool("haptic_fb", it) { s, v -> s.copy(hapticFeedback = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_reset_gestures") {
                    SettingsClickRow("Reset Gesture Settings", icon = Icons.Filled.RestartAlt, destructive = true) { showResetGesturesConfirm = true }
                }
            }

            // 8. Audio & Equalizer
            if (matches("audio equalizer eq language fade focus mono downmix delay volume boost")) {
                item(key = "hdr_8") { SettingsSectionHeader("8. Audio & Equalizer") }
                item(key = "row_audio_lang") {
                    SettingsClickRow("Preferred Audio Language", valueText = settings.preferredAudioLanguage, icon = Icons.Filled.Audiotrack) {
                        showAudioLangPicker = true
                    }
                    SettingsDivider()
                }
                item(key = "row_audio_fade") {
                    SettingsSwitchRow("Smooth Audio Fade-In on Start", "Prevents startup clicks or pops when playback begins", settings.audioFadeInOnStart, Icons.Filled.GraphicEq) {
                        prefs.setBool("audio_fade_in", it) { s, v -> s.copy(audioFadeInOnStart = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_audio_focus") {
                    SettingsSwitchRow("Respect Audio Focus", "Pause automatically when calls or other media take focus", settings.audioFocusEnabled, Icons.Filled.Speaker) {
                        prefs.setBool("audio_focus", it) { s, v -> s.copy(audioFocusEnabled = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_mono_audio") {
                    SettingsSwitchRow("Mono Audio Downmix", "Combine stereo channels into mono", settings.stereoDownmixMono, Icons.Filled.Headphones) {
                        prefs.setBool("mono_audio", it) { s, v -> s.copy(stereoDownmixMono = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_vol_boost") {
                    SettingsSliderRow(
                        title = "Default Volume Boost",
                        valueLabel = "${settings.defaultVolumeBoost}%",
                        value = settings.defaultVolumeBoost.toFloat(),
                        range = 100f..200f,
                        icon = Icons.AutoMirrored.Filled.VolumeUp
                    ) {
                        prefs.setInt("vol_boost", it.toInt()) { s, v -> s.copy(defaultVolumeBoost = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_reset_audio") {
                    SettingsClickRow("Reset Audio Defaults", icon = Icons.Filled.RestartAlt, destructive = true) { showResetAudioConfirm = true }
                }
            }

            // 9. Subtitles
            if (matches("subtitles font size color background opacity outline shadow bold delay encoding language")) {
                item(key = "hdr_9") { SettingsSectionHeader("9. Subtitles") }
                item(key = "row_sub_auto") {
                    SettingsSwitchRow("Auto-Load Matching Subtitles", "Detect .srt/.ass/.vtt files beside video", settings.subAutoLoad, Icons.Filled.Subtitles) {
                        prefs.setBool("sub_auto", it) { s, v -> s.copy(subAutoLoad = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_sub_lang") {
                    SettingsClickRow("Preferred Subtitle Language", valueText = settings.preferredSubLanguage, icon = Icons.Filled.Language) {
                        showSubLangPicker = true
                    }
                    SettingsDivider()
                }
                item(key = "row_sub_size") {
                    SettingsSliderRow(
                        title = "Subtitle Font Size",
                        valueLabel = "${settings.subFontSize} pt",
                        value = settings.subFontSize.toFloat(),
                        range = 12f..42f,
                        icon = Icons.Filled.FormatSize
                    ) {
                        prefs.setInt("sub_size", it.toInt()) { s, v -> s.copy(subFontSize = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_sub_fg") {
                    SettingsClickRow("Subtitle Text Color", valueText = settings.subFontColorHex, icon = Icons.Filled.Palette) { showSubColorPicker = true }
                    SettingsDivider()
                }
                item(key = "row_sub_bg") {
                    SettingsClickRow("Subtitle Background Color", valueText = settings.subBgColorHex, icon = Icons.Filled.Palette) { showSubBgColorPicker = true }
                    SettingsDivider()
                }
                item(key = "row_sub_bg_op") {
                    SettingsSliderRow(
                        title = "Background Opacity",
                        valueLabel = "${settings.subBgOpacity}%",
                        value = settings.subBgOpacity.toFloat(),
                        range = 0f..100f,
                        icon = Icons.Filled.Opacity
                    ) {
                        prefs.setInt("sub_bg_op", it.toInt()) { s, v -> s.copy(subBgOpacity = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_sub_outline") {
                    SettingsSwitchRow("Outline Border", "Crisp text stroke for bright scenes", settings.subOutline, Icons.Filled.TextFields) {
                        prefs.setBool("sub_outline", it) { s, v -> s.copy(subOutline = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_sub_shadow") {
                    SettingsSwitchRow("Drop Shadow", "Subtle shadow behind subtitle glyphs", settings.subShadow, Icons.Filled.TextFields) {
                        prefs.setBool("sub_shadow", it) { s, v -> s.copy(subShadow = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_sub_bold") {
                    SettingsSwitchRow("Bold Subtitle Text", "Render subtitles with bold weight", settings.subBold, Icons.Filled.FormatBold) {
                        prefs.setBool("sub_bold", it) { s, v -> s.copy(subBold = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_sub_enc") {
                    SettingsClickRow("Text Encoding", valueText = settings.subEncoding, icon = Icons.Filled.Language) { showSubEncodingPicker = true }
                    SettingsDivider()
                }
                item(key = "row_reset_subs") {
                    SettingsClickRow("Reset Subtitle Defaults", icon = Icons.Filled.RestartAlt, destructive = true) { showResetSubsConfirm = true }
                }
            }

            // 10. Decoder & Codecs
            if (matches("decoder codecs hardware software fallback 10bit hevc eac3 diagnostics")) {
                item(key = "hdr_10") { SettingsSectionHeader("10. Decoder & Codecs") }
                item(key = "row_dec_codecs") {
                    SettingsClickRow(
                        title = "Decoder Mode & Live Codec Inspector",
                        subtitle = "Current: ${settings.defaultDecoderMode.label} • Auto Fallback ${if (settings.autoDecoderFallback) "ON" else "OFF"}",
                        icon = Icons.Filled.Memory,
                        onClick = onOpenDecoderCodecs
                    )
                }
            }

            // 11. Playlists & History
            if (matches("playlists duplicates history clear saved positions")) {
                item(key = "hdr_11") { SettingsSectionHeader("11. Playlists & History") }
                item(key = "row_save_hist") {
                    SettingsSwitchRow("Save Playback History", "Record watched videos in Recently Played & Resume", settings.savePlaybackHistory, Icons.Filled.History) {
                        prefs.setBool("save_history", it) { s, v -> s.copy(savePlaybackHistory = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_pl_dup") {
                    SettingsSwitchRow("Allow Duplicate Playlist Entries", "Permit adding the same video more than once", settings.playlistAllowDuplicates, Icons.AutoMirrored.Filled.PlaylistPlay) {
                        prefs.setBool("pl_allow_dup", it) { s, v -> s.copy(playlistAllowDuplicates = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_clear_pos") {
                    SettingsClickRow("Clear Saved Playback Positions", icon = Icons.Filled.DeleteSweep, destructive = true) { showClearPositionsConfirm = true }
                    SettingsDivider()
                }
                item(key = "row_clear_hist") {
                    SettingsClickRow("Clear Playback History", icon = Icons.Filled.Delete, destructive = true) { showClearHistoryConfirm = true }
                }
            }

            // 12. Private Vault & Security
            if (matches("private vault security pin biometric app lock confirm destructive")) {
                item(key = "hdr_12") { SettingsSectionHeader("12. Private Vault & Security") }
                item(key = "row_open_vault") {
                    SettingsClickRow(
                        title = "Open Private Vault",
                        subtitle = if (vaultManager.hasPin()) "PIN configured • AES-256-GCM encryption active" else "Not yet configured",
                        icon = Icons.Filled.Lock,
                        onClick = onOpenVault
                    )
                    SettingsDivider()
                }
                item(key = "row_vault_bio") {
                    SettingsSwitchRow("Biometric Unlock for Vault", "Allow fingerprint/face authentication", settings.vaultBiometricEnabled, Icons.Filled.Fingerprint) {
                        prefs.setBool("vault_biometric", it) { s, v -> s.copy(vaultBiometricEnabled = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_vault_autolock") {
                    SettingsSwitchRow("Auto-Lock Vault in Background", "Require PIN again when leaving vault/app", settings.vaultAutoLockOnBackground, Icons.Filled.Security) {
                        prefs.setBool("vault_autolock", it) { s, v -> s.copy(vaultAutoLockOnBackground = v) }
                    }
                    SettingsDivider()
                }
                item(key = "row_app_lock") {
                    SettingsSwitchRow("App Lock on Launch", "Require Vault PIN / Biometrics to open Nexa Player", settings.appLockEnabled, Icons.Filled.Lock) { enabled ->
                        if (enabled && !vaultManager.hasPin()) {
                            toast("Set a Private Vault PIN first before enabling App Lock")
                        } else {
                            prefs.setBool("app_lock", enabled) { s, v -> s.copy(appLockEnabled = v) }
                        }
                    }
                    SettingsDivider()
                }
                item(key = "row_confirm_destr") {
                    SettingsSwitchRow("Confirm Destructive Actions", "Ask confirmation before deleting files or resetting", settings.confirmDestructiveActions, Icons.Filled.Warning) {
                        prefs.setBool("confirm_destructive", it) { s, v -> s.copy(confirmDestructiveActions = v) }
                    }
                }
            }

            // 13. Notifications & Feedback
            if (matches("notifications background playback media controls feedback")) {
                item(key = "hdr_13") { SettingsSectionHeader("13. Notifications & Feedback") }
                item(key = "row_bg_notif") {
                    SettingsSwitchRow("Background Playback Notification", "Show persistent media controls during background play", settings.bgPlaybackNotification, Icons.Filled.Notifications) {
                        prefs.setBool("bg_notif", it) { s, v -> s.copy(bgPlaybackNotification = v) }
                    }
                }
            }

            // 14. Storage & Permissions
            if (matches("storage permissions saf external folders rescan system settings")) {
                item(key = "hdr_14") { SettingsSectionHeader("14. Storage & Permissions") }
                item(key = "row_saf_folders") {
                    SettingsClickRow(
                        title = "External Folders (SAF)",
                        valueText = "${settings.safFolderUris.size}",
                        icon = Icons.Filled.CreateNewFolder,
                        onClick = { showSafFolders = true }
                    )
                    SettingsDivider()
                }
                item(key = "row_rescan") {
                    SettingsClickRow("Rescan Video Library Now", icon = Icons.Filled.Refresh) {
                        onScanLibrary()
                        toast("Library rescan started")
                    }
                    SettingsDivider()
                }
                item(key = "row_app_perms") {
                    SettingsClickRow("Open Android App Permissions", icon = Icons.Filled.Settings) {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        context.startActivity(intent)
                    }
                }
            }

            // 15. About & Diagnostics
            if (matches("about version diagnostics crash log reset all settings offline")) {
                item(key = "hdr_15") { SettingsSectionHeader("15. About & Diagnostics") }
                item(key = "row_crash_log") {
                    SettingsClickRow("Last Error / Crash Log", valueText = "View", icon = Icons.Filled.BugReport) { showCrashLogDialog = true }
                    SettingsDivider()
                }
                item(key = "row_version") {
                    SettingsClickRow(
                        title = "Nexa Player v${BuildConfig.VERSION_NAME}",
                        subtitle = "100% Offline • LibVLC 3.5.1 + Jetpack Compose",
                        icon = Icons.Filled.Info,
                        onClick = {}
                    )
                    SettingsDivider()
                }
                item(key = "row_reset_all") {
                    SettingsClickRow("Reset All App Settings", icon = Icons.Filled.RestartAlt, destructive = true) { showResetAllConfirm = true }
                }
            }
        }
    }

    // ---------- Supporting Dialogs ----------
    if (showPlayerCustomizeDialog) {
        AlertDialog(
            onDismissRequest = { showPlayerCustomizeDialog = false },
            containerColor = colors.elevatedSurface,
            titleContentColor = colors.primaryText,
            title = { Text("Customize Player Layout", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    PlayerCustomizeControlsContent(
                        playerTheme = settings.playerTheme,
                        accentColor = colors.primaryAccent,
                        autoHideMs = settings.autoHideMs,
                        onUpdateAutoHideMs = { ms -> prefs.setInt("autohide_ms", ms) { s, v -> s.copy(autoHideMs = v) } },
                        onUpdateTheme = { prefs.setPlayerTheme(it) }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlayerCustomizeDialog = false }) {
                    Text("Done", color = colors.primaryAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { prefs.setPlayerTheme(PlayerThemeConfig()) }) {
                    Text("Reset", color = colors.secondaryText)
                }
            }
        )
    }

    if (showCategoryManager) {
        CategoryManagerDialog(settings.categoryOrder, prefs) { showCategoryManager = false }
    }
    if (showHiddenFolders) {
        HiddenFoldersDialog(
            excluded = settings.excludedFolders,
            onUnhide = { prefs.unhideFolder(it); onScanLibrary() },
            onUnhideAll = { prefs.clearExcludedFolders(); onScanLibrary() },
            onDismiss = { showHiddenFolders = false }
        )
    }
    if (showSafFolders) {
        SafFoldersDialog(
            uris = settings.safFolderUris,
            onAddFolder = onAddSafFolder,
            onRemove = { prefs.removeSafFolderUri(it); onScanLibrary() },
            onDismiss = { showSafFolders = false }
        )
    }
    if (showFolderSortSheet) {
        SortOptionsSheet("Default Folder Sort", true, settings.folderSort, onApplyFolderSort = { f, a -> prefs.setFolderSort(f, a) }) {
            showFolderSortSheet = false
        }
    }
    if (showDefaultVideoSortSheet) {
        SortOptionsSheet("Default Video Sort", false, settings.defaultVideoSort, onApplyVideoSort = { f, a -> prefs.setDefaultVideoSort(f, a) }) {
            showDefaultVideoSortSheet = false
        }
    }
    if (showStartupPicker) {
        SingleChoiceDialog(
            title = "Default Startup View",
            options = listOf(0 to "Folders (Recommended)", 1 to "All Videos", 2 to "Last Selected Category"),
            selected = settings.defaultStartupView,
            onSelect = { prefs.setDefaultStartupView(it) },
            onDismiss = { showStartupPicker = false }
        )
    }
    if (showSearchScopePicker) {
        SingleChoiceDialog(
            title = "Default Search Scope",
            options = SearchScope.entries.map { it to it.label },
            selected = settings.searchScope,
            onSelect = { v -> prefs.setString("search_scope", v.name) { s, x -> s.copy(searchScope = SearchScope.valueOf(x)) } },
            onDismiss = { showSearchScopePicker = false }
        )
    }
    if (showAspectPicker) {
        SingleChoiceDialog(
            title = "Default Aspect Ratio",
            options = AspectRatioMode.entries.map { it to it.label },
            selected = settings.defaultAspectRatio,
            onSelect = { v -> prefs.setString("def_aspect", v.name) { s, x -> s.copy(defaultAspectRatio = AspectRatioMode.valueOf(x)) } },
            onDismiss = { showAspectPicker = false }
        )
    }
    if (showOrientPicker) {
        SingleChoiceDialog(
            title = "Default Orientation",
            options = OrientationPref.entries.map { it to it.label },
            selected = settings.defaultOrientation,
            onSelect = { v -> prefs.setInt("orient_mode", v.code) { s, x -> s.copy(defaultOrientation = OrientationPref.fromCode(x)) } },
            onDismiss = { showOrientPicker = false }
        )
    }
    if (showRepeatPicker) {
        SingleChoiceDialog(
            title = "Default Repeat Mode",
            options = RepeatMode.entries.map { it to it.label },
            selected = settings.defaultRepeatMode,
            onSelect = { v -> prefs.setInt("def_repeat", v.code) { s, x -> s.copy(defaultRepeatMode = RepeatMode.fromCode(x)) } },
            onDismiss = { showRepeatPicker = false }
        )
    }
    if (showAudioLangPicker) {
        val langs = listOf("Auto", "English", "Hindi", "Spanish", "French", "Japanese", "Korean", "Arabic")
        SingleChoiceDialog("Preferred Audio Language", langs.map { it to it }, settings.preferredAudioLanguage, {
            prefs.setString("audio_lang", it) { s, v -> s.copy(preferredAudioLanguage = v) }
        }) { showAudioLangPicker = false }
    }
    if (showSubLangPicker) {
        val langs = listOf("Auto", "English", "Hindi", "Spanish", "French", "Japanese", "Arabic")
        SingleChoiceDialog("Preferred Subtitle Language", langs.map { it to it }, settings.preferredSubLanguage, {
            prefs.setString("sub_lang", it) { s, v -> s.copy(preferredSubLanguage = v) }
        }) { showSubLangPicker = false }
    }
    if (showSubEncodingPicker) {
        val encs = listOf("UTF-8", "UTF-16", "ISO-8859-1", "Windows-1252", "Windows-1256")
        SingleChoiceDialog("Subtitle Character Encoding", encs.map { it to it }, settings.subEncoding, {
            prefs.setString("sub_enc", it) { s, v -> s.copy(subEncoding = v) }
        }) { showSubEncodingPicker = false }
    }
    if (showSubColorPicker) {
        ColorPickerDialog("Subtitle Text Color", settings.subFontColorHex, { hex ->
            prefs.setString("sub_fg", hex) { s, v -> s.copy(subFontColorHex = v) }
        }, null) { showSubColorPicker = false }
    }
    if (showSubBgColorPicker) {
        ColorPickerDialog("Subtitle Background Color", settings.subBgColorHex, { hex ->
            prefs.setString("sub_bg", hex) { s, v -> s.copy(subBgColorHex = v) }
        }, null) { showSubBgColorPicker = false }
    }
    if (showResetGesturesConfirm) {
        ConfirmationDialog("Reset Gesture Settings?", "Restore all gesture toggles and sensitivities to defaults?", "Reset", true, {
            prefs.resetGestureSettings()
            toast("Gesture settings reset")
        }) { showResetGesturesConfirm = false }
    }
    if (showResetAudioConfirm) {
        ConfirmationDialog("Reset Audio Defaults?", "Restore equalizer, volume boost, and audio options to defaults?", "Reset", true, {
            prefs.resetAudioSettings()
            toast("Audio settings reset")
        }) { showResetAudioConfirm = false }
    }
    if (showResetSubsConfirm) {
        ConfirmationDialog("Reset Subtitle Defaults?", "Restore subtitle size, colors, and encoding to defaults?", "Reset", true, {
            prefs.resetSubtitleSettings()
            toast("Subtitle settings reset")
        }) { showResetSubsConfirm = false }
    }
    if (showClearPositionsConfirm) {
        ConfirmationDialog("Clear Saved Positions?", "Reset all resume timestamps across your video library?", "Clear", true, {
            prefs.clearAllPositions()
            toast("Cleared all saved positions")
        }) { showClearPositionsConfirm = false }
    }
    if (showClearHistoryConfirm) {
        ConfirmationDialog("Clear Playback History?", "Clear Recently Played, Home Resume, and per-folder resume entries?", "Clear", true, {
            prefs.clearHistory()
            toast("Cleared playback history")
        }) { showClearHistoryConfirm = false }
    }
    if (showResetAllConfirm) {
        ConfirmationDialog("Reset All App Settings?", "Reset all themes, layout, playback, gesture, audio, subtitle, and security preferences? Playlists and favorites are kept.", "Reset All", true, {
            prefs.resetAllSettings()
            toast("All settings reset to defaults")
        }) { showResetAllConfirm = false }
    }
    if (showCrashLogDialog) {
        AlertDialog(
            onDismissRequest = { showCrashLogDialog = false },
            containerColor = colors.elevatedSurface,
            titleContentColor = colors.primaryText,
            title = { Text("Diagnostics & Crash Log", style = MaterialTheme.typography.titleLarge) },
            text = { Text(prefs.getLastCrashLog(), style = MaterialTheme.typography.bodySmall, color = colors.secondaryText) },
            confirmButton = {
                TextButton(onClick = { showCrashLogDialog = false }) { Text("Close", color = colors.primaryAccent) }
            }
        )
    }
}
