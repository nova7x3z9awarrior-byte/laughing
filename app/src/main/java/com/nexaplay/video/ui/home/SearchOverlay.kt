package com.nexaplay.video.ui.home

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.nexaplay.video.data.model.FolderItem
import com.nexaplay.video.data.model.PlaylistItem
import com.nexaplay.video.data.model.SearchScope
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.prefs.SettingsSnapshot
import com.nexaplay.video.ui.components.EmptyStateView
import com.nexaplay.video.ui.components.FolderListRow
import com.nexaplay.video.ui.components.VideoListRow
import com.nexaplay.video.ui.theme.NexaThemeTokens

@Composable
fun SearchOverlay(
    query: String,
    activeScope: SearchScope,
    matchedVideos: List<VideoItem>,
    matchedFolders: List<FolderItem>,
    matchedPlaylists: List<PlaylistItem>,
    settings: SettingsSnapshot,
    prefs: PrefsRepository,
    onQueryChange: (String) -> Unit,
    onScopeChange: (SearchScope) -> Unit,
    onClose: () -> Unit,
    onPlayVideo: (List<VideoItem>, Int) -> Unit,
    onOpenFolder: (FolderItem) -> Unit,
    onOpenPlaylist: (PlaylistItem) -> Unit,
    onOpenVideoMenu: (VideoItem) -> Unit,
    onOpenFolderMenu: (FolderItem) -> Unit
) {
    val colors = NexaThemeTokens.colors
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var submittedQuery by remember { mutableStateOf(query) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        if (settings.searchAutoKeyboard) {
            keyboard?.show()
        }
    }

    val effectiveQuery = if (settings.searchInstantResults) query else submittedQuery

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBackground)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Surface(color = colors.secondaryBackground) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        keyboard?.hide()
                        onClose()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("search_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search", tint = colors.primaryText)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardBackground)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search videos, folders, playlists...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = {
                                onQueryChange(it)
                                if (settings.searchInstantResults) submittedQuery = it
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.primaryText),
                            cursorBrush = SolidColor(colors.primaryAccent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                submittedQuery = query
                                keyboard?.hide()
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("search_input_field")
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onQueryChange("")
                                submittedQuery = ""
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("search_clear_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search query", tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Scope filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchScope.entries.forEach { scope ->
                val selected = scope == activeScope
                Surface(
                    color = if (selected) colors.primaryAccent else colors.cardBackground,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .testTag("search_scope_${scope.name}")
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onScopeChange(scope) }
                ) {
                    Text(
                        text = scope.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else colors.secondaryText,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (effectiveQuery.isBlank()) {
            EmptyStateView(
                icon = Icons.Filled.Search,
                title = "Search Local Library",
                subtitle = "Type a video filename, folder name, playlist, or quality tag (e.g. 4K, SUB).",
                modifier = Modifier.weight(1f)
            )
        } else {
            val showFolders = activeScope == SearchScope.ALL || activeScope == SearchScope.FOLDERS
            val showPlaylists = activeScope == SearchScope.ALL || activeScope == SearchScope.PLAYLISTS
            val showVideos = activeScope == SearchScope.ALL || activeScope == SearchScope.VIDEOS

            val totalMatches = (if (showFolders) matchedFolders.size else 0) +
                (if (showPlaylists) matchedPlaylists.size else 0) +
                (if (showVideos) matchedVideos.size else 0)

            if (totalMatches == 0) {
                EmptyStateView(
                    icon = Icons.Filled.Search,
                    title = "No Matches Found",
                    subtitle = "No results matched \"$effectiveQuery\".",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (showFolders && matchedFolders.isNotEmpty()) {
                        item {
                            Text(
                                text = "Folders (${matchedFolders.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.secondaryText,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        itemsIndexed(matchedFolders, key = { _, f -> "sf_${f.id}" }) { _, folder ->
                            FolderListRow(
                                folder = folder,
                                newCount = 0,
                                onClick = {
                                    keyboard?.hide()
                                    onOpenFolder(folder)
                                },
                                onMoreClick = { onOpenFolderMenu(folder) }
                            )
                        }
                    }

                    if (showPlaylists && matchedPlaylists.isNotEmpty()) {
                        item {
                            Text(
                                text = "Playlists (${matchedPlaylists.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.secondaryText,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        itemsIndexed(matchedPlaylists, key = { _, p -> "sp_${p.id}" }) { _, pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.cardBackground)
                                    .clickable {
                                        keyboard?.hide()
                                        onOpenPlaylist(pl)
                                    }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null, tint = colors.primaryAccent)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(pl.name, style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                                    Text("${pl.videoPaths.size} videos", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                }
                            }
                        }
                    }

                    if (showVideos && matchedVideos.isNotEmpty()) {
                        item {
                            Text(
                                text = "Videos (${matchedVideos.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.secondaryText,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        itemsIndexed(matchedVideos, key = { _, v -> "sv_${v.stableKey}" }) { idx, v ->
                            VideoListRow(
                                video = v,
                                savedPosMs = prefs.getPosition(v.stableKey),
                                isFavorite = prefs.isFavorite(v.stableKey),
                                isCompleted = prefs.isCompleted(v.stableKey),
                                isSelected = false,
                                selectionMode = false,
                                showExtension = settings.showFileExtensions,
                                showBadges = settings.showVideoBadges,
                                onClick = {
                                    keyboard?.hide()
                                    onPlayVideo(matchedVideos, idx)
                                },
                                onLongClick = { onOpenVideoMenu(v) },
                                onMoreClick = { onOpenVideoMenu(v) }
                            )
                        }
                    }
                }
            }
        }
    }
}
