package com.nexaplay.video.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexaplay.video.data.model.AspectRatioMode
import com.nexaplay.video.data.model.BookmarkItem
import com.nexaplay.video.data.model.DecoderMode
import com.nexaplay.video.data.model.PlaybackQueueHolder
import com.nexaplay.video.data.model.PlayerDiagnostics
import com.nexaplay.video.data.model.VideoImageAdjustments
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.playback.NexaPlayerController
import com.nexaplay.video.playback.PlayerUiState
import com.nexaplay.video.ui.components.NexaSlimSlider
import java.util.Locale

enum class ActivePlayerPanel {
    NONE,
    AUDIO_TRACK,
    QUEUE,
    MORE_MENU,
    SPEED,
    SUBTITLES,
    EQUALIZER,
    DECODER,
    ASPECT_IMAGE,
    BOOKMARKS_CHAPTERS,
    DIAGNOSTICS,
    CUSTOMIZE
}

@Composable
private fun PanelHeader(title: String, onDismiss: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            trailing?.invoke()
            IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Close panel", tint = Color.White)
            }
        }
    }
}

@Composable
fun AudioTrackFloatingPanel(
    state: PlayerUiState,
    controller: NexaPlayerController,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PanelHeader("Audio Track & Sync", onDismiss)
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

        if (state.audioTracks.isEmpty()) {
            Text("No selectable audio tracks detected yet.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
        } else {
            state.audioTracks.forEach { tr ->
                val active = tr.id == state.selectedAudioTrackId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) accentColor.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable { controller.selectAudioTrack(tr.id) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr.name,
                        color = if (active) accentColor else Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (active) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Volume Boost", color = Color.White, style = MaterialTheme.typography.bodyMedium)
            Text("${state.volumeBoost}%", color = accentColor, style = MaterialTheme.typography.labelLarge)
        }
        NexaSlimSlider(
            value = state.volumeBoost.toFloat(),
            valueRange = 50f..200f,
            onValueChange = { controller.setVolumeBoost(it.toInt()) },
            activeColor = accentColor,
            inactiveColor = Color.White.copy(alpha = 0.25f),
            thumbColor = Color.White,
            trackHeight = 3.dp,
            thumbRadius = 6.dp,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Audio Delay: ${state.audioDelayMs} ms", color = Color.White, style = MaterialTheme.typography.bodySmall)
            Row {
                TextButton(onClick = { controller.setAudioDelay(state.audioDelayMs - 100L) }) { Text("-100ms", color = accentColor) }
                TextButton(onClick = { controller.setAudioDelay(0L) }) { Text("0", color = Color.White.copy(alpha = 0.7f)) }
                TextButton(onClick = { controller.setAudioDelay(state.audioDelayMs + 100L) }) { Text("+100ms", color = accentColor) }
            }
        }
    }
}

@Composable
fun QueueFloatingPanel(
    state: PlayerUiState,
    controller: NexaPlayerController,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val queue = PlaybackQueueHolder.queue.toList()
    Column(modifier = Modifier.fillMaxWidth()) {
        PanelHeader(
            title = "Queue (${queue.size})",
            onDismiss = onDismiss,
            trailing = {
                IconButton(onClick = { controller.toggleShuffle() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle", tint = if (state.isShuffle) accentColor else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { controller.cycleRepeatMode() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Repeat, contentDescription = state.repeatMode.label, tint = if (state.repeatMode.code > 0) accentColor else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                }
            }
        )
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        Spacer(modifier = Modifier.height(6.dp))
        LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
            itemsIndexed(queue) { idx, item ->
                val current = idx == state.queueIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (current) accentColor.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable { controller.playQueueIndex(idx) }
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${idx + 1}.", color = if (current) accentColor else Color.White.copy(alpha = 0.6f), modifier = Modifier.width(26.dp), style = MaterialTheme.typography.bodySmall)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = if (current) accentColor else Color.White,
                            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(NexaPlayerController.formatMs(item.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                    }
                    IconButton(enabled = idx > 0, onClick = { controller.moveQueueItem(idx, idx - 1) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", tint = if (idx > 0) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.25f), modifier = Modifier.size(15.dp))
                    }
                    IconButton(enabled = idx < queue.lastIndex, onClick = { controller.moveQueueItem(idx, idx + 1) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", tint = if (idx < queue.lastIndex) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.25f), modifier = Modifier.size(15.dp))
                    }
                    if (queue.size > 1) {
                        IconButton(onClick = { controller.removeFromQueue(idx) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = Color(0xFFF05265), modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MoreMenuFloatingPanel(
    state: PlayerUiState,
    isFavorite: Boolean,
    accentColor: Color,
    onCustomizeControls: () -> Unit,
    onOpenDecoder: () -> Unit,
    onOpenAspectImage: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onToggleAbRepeat: () -> Unit,
    onFrameStep: () -> Unit,
    onToggleMirror: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        PanelHeader("More Options", onDismiss)
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        Spacer(modifier = Modifier.height(4.dp))
        FloatingMenuRow(Icons.Filled.DashboardCustomize, "Customize Controls & Bar", accentColor, onCustomizeControls)
        FloatingMenuRow(Icons.Filled.Memory, "Decoder Mode (${state.decoderMode.label})", Color.White, onOpenDecoder)
        FloatingMenuRow(Icons.Filled.Tune, "Aspect & Picture Adjust", Color.White, onOpenAspectImage)
        FloatingMenuRow(Icons.Filled.Bookmark, "Bookmarks & Chapters", Color.White, onOpenBookmarks)
        FloatingMenuRow(
            Icons.Filled.Repeat,
            if (state.abPointB >= 0L) "A-B Loop Active (Clear)" else if (state.abPointA >= 0L) "Set A-B Point B" else "A-B Loop Repeat",
            if (state.abPointA >= 0L) accentColor else Color.White
        ) { onDismiss(); onToggleAbRepeat() }
        FloatingMenuRow(Icons.Filled.SkipNext, "Frame Step (+1 Frame)", Color.White) { onDismiss(); onFrameStep() }
        FloatingMenuRow(Icons.Filled.Flip, if (state.isMirrored) "Mirror Flip: ON" else "Mirror Flip Video", if (state.isMirrored) accentColor else Color.White) { onDismiss(); onToggleMirror() }
        FloatingMenuRow(Icons.AutoMirrored.Filled.PlaylistAdd, "Add to Playlist", Color.White) { onDismiss(); onAddToPlaylist() }
        FloatingMenuRow(
            if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
            if (isFavorite) "Remove Favorite" else "Add to Favorites",
            if (isFavorite) Color(0xFFF4B942) else Color.White
        ) { onDismiss(); onToggleFavorite() }
        FloatingMenuRow(Icons.Filled.Info, "Stream Diagnostics", Color.White, onOpenDiagnostics)
        FloatingMenuRow(Icons.Filled.Settings, "Player Settings", Color.White) { onDismiss(); onOpenSettings() }
    }
}

@Composable
private fun FloatingMenuRow(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SpeedFloatingPanel(
    currentSpeed: Float,
    accentColor: Color,
    onSelectSpeed: (Float, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 4.0f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PanelHeader(
            title = "Speed: ${String.format(Locale.US, "%.2fx", currentSpeed)}",
            onDismiss = onDismiss
        )
        NexaSlimSlider(
            value = currentSpeed,
            valueRange = 0.25f..4.0f,
            onValueChange = { onSelectSpeed((Math.round(it * 20f) / 20f).coerceIn(0.25f, 4.0f), false) },
            activeColor = accentColor,
            inactiveColor = Color.White.copy(alpha = 0.26f),
            thumbColor = Color.White,
            trackHeight = 3.dp,
            thumbRadius = 6.dp,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { p ->
                val active = kotlin.math.abs(currentSpeed - p) < 0.03f
                Surface(
                    color = if (active) accentColor else Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectSpeed(p, false) }
                ) {
                    Text(
                        text = "${p}x",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
        TextButton(onClick = { onSelectSpeed(currentSpeed, true); onDismiss() }) {
            Text("Save ${String.format(Locale.US, "%.2fx", currentSpeed)} as Default Speed", color = accentColor)
        }
    }
}

@Composable
fun EqualizerFloatingPanel(
    state: PlayerUiState,
    controller: NexaPlayerController,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val presets = listOf("Off", "Flat", "Classical", "Club", "Dance", "Full Bass", "Pop", "Rock", "Soft")
    val freqs = listOf("60Hz", "170Hz", "310Hz", "600Hz", "1k", "3k", "6k", "12k", "14k", "16k")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PanelHeader("Equalizer", onDismiss)
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEachIndexed { idx, name ->
                val active = state.eqPresetIndex == idx
                Surface(
                    color = if (active) accentColor else Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { controller.setEqualizerPreset(idx) }
                ) {
                    Text(
                        text = name,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
                }
            }
        }
        Text("10-Band Custom Equalizer (-20dB to +20dB)", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f))
        freqs.forEachIndexed { idx, label ->
            val v = state.customEqBands.getOrElse(idx) { 0f }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f), modifier = Modifier.width(42.dp))
                NexaSlimSlider(
                    value = v,
                    valueRange = -20f..20f,
                    onValueChange = { controller.setCustomEqualizerBand(idx, it) },
                    activeColor = accentColor,
                    inactiveColor = Color.White.copy(alpha = 0.24f),
                    thumbColor = Color.White,
                    trackHeight = 2.5.dp,
                    thumbRadius = 5.dp,
                    modifier = Modifier.weight(1f)
                )
                Text(String.format(Locale.US, "%+.0f", v), style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(34.dp))
            }
        }
    }
}

@Composable
fun SubtitleFloatingPanel(
    state: PlayerUiState,
    controller: NexaPlayerController,
    accentColor: Color,
    onPickExternalSubtitle: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PanelHeader(
            title = "Subtitles",
            onDismiss = onDismiss,
            trailing = {
                OutlinedButton(
                    onClick = { onDismiss(); onPickExternalSubtitle() },
                    border = BorderStroke(1.dp, accentColor)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Load File", color = accentColor, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
        )
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        if (state.subtitleTracks.isEmpty()) {
            Text("No subtitle tracks detected. Use 'Load File' to attach .srt, .ass, or .vtt.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
        } else {
            state.subtitleTracks.forEach { tr ->
                val active = tr.id == state.selectedSubtitleTrackId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) accentColor.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable { controller.selectSubtitleTrack(tr.id) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr.name, color = if (active) accentColor else Color.White, style = MaterialTheme.typography.bodyMedium)
                    if (active) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                }
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sync: ${state.subDelayMs} ms", color = Color.White, style = MaterialTheme.typography.bodySmall)
            Row {
                TextButton(onClick = { controller.setSubtitleDelay(state.subDelayMs - 250L) }) { Text("-250ms", color = accentColor) }
                TextButton(onClick = { controller.setSubtitleDelay(0L) }) { Text("0", color = Color.White.copy(alpha = 0.7f)) }
                TextButton(onClick = { controller.setSubtitleDelay(state.subDelayMs + 250L) }) { Text("+250ms", color = accentColor) }
            }
        }
    }
}

@Composable
fun DecoderFloatingPanel(
    state: PlayerUiState,
    controller: NexaPlayerController,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    var perVideoOnly by remember { mutableStateOf(true) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PanelHeader("Switch Video Decoder", onDismiss)
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Save for this video only", style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Switch(
                checked = perVideoOnly,
                onCheckedChange = { perVideoOnly = it },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
            )
        }
        DecoderMode.entries.forEach { mode ->
            val active = state.decoderMode == mode
            Surface(
                color = if (active) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = if (active) BorderStroke(1.dp, accentColor) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        controller.switchDecoder(mode, perVideoOnly)
                        onDismiss()
                    }
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.label, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(mode.description, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                    }
                    if (active) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = accentColor)
                }
            }
        }
    }
}

@Composable
fun AspectAndImageFloatingPanel(
    state: PlayerUiState,
    controller: NexaPlayerController,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    var adj by remember(state.imageAdjustments) { mutableStateOf(state.imageAdjustments) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PanelHeader("Aspect & Picture Adjust", onDismiss)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AspectRatioMode.entries.forEach { m ->
                val active = state.aspectRatio == m
                Surface(
                    color = if (active) accentColor else Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { controller.setAspectRatio(m) }
                ) {
                    Text(m.label, color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                }
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        AdjSlimSlider("Brightness", adj.brightness, 0.5f..1.8f, accentColor) { adj = adj.copy(brightness = it) }
        AdjSlimSlider("Contrast", adj.contrast, 0.5f..1.8f, accentColor) { adj = adj.copy(contrast = it) }
        AdjSlimSlider("Saturation", adj.saturation, 0.0f..2.0f, accentColor) { adj = adj.copy(saturation = it) }
        AdjSlimSlider("Gamma", adj.gamma, 0.5f..2.0f, accentColor) { adj = adj.copy(gamma = it) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Deinterlace Filter", color = Color.White, style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = adj.deinterlace,
                onCheckedChange = { adj = adj.copy(deinterlace = it) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    adj = VideoImageAdjustments()
                    controller.updateImageAdjustments(adj, true)
                },
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier.weight(1f)
            ) {
                Text("Reset", color = Color.White.copy(alpha = 0.8f))
            }
            Button(
                onClick = {
                    controller.updateImageAdjustments(adj, true)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier.weight(1f)
            ) {
                Text("Apply", color = Color.White)
            }
        }
    }
}

@Composable
private fun AdjSlimSlider(
    label: String,
    valFloat: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White, modifier = Modifier.width(80.dp))
        NexaSlimSlider(
            value = valFloat,
            valueRange = range,
            onValueChange = onChange,
            activeColor = accentColor,
            inactiveColor = Color.White.copy(alpha = 0.24f),
            thumbColor = Color.White,
            trackHeight = 3.dp,
            thumbRadius = 5.dp,
            modifier = Modifier.weight(1f)
        )
        Text(String.format(Locale.US, "%.2f", valFloat), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f), modifier = Modifier.width(38.dp))
    }
}

@Composable
fun BookmarksChaptersFloatingPanel(
    state: PlayerUiState,
    prefs: PrefsRepository,
    controller: NexaPlayerController,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val videoKey = state.currentVideo?.stableKey ?: ""
    var bookmarks by remember(videoKey) { mutableStateOf(if (videoKey.isNotEmpty()) prefs.getBookmarks(videoKey) else emptyList<BookmarkItem>()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PanelHeader(
            title = "Bookmarks & Chapters",
            onDismiss = onDismiss,
            trailing = {
                if (videoKey.isNotEmpty()) {
                    TextButton(onClick = {
                        val pos = state.positionMs
                        prefs.addBookmark(videoKey, pos, "Bookmark ${NexaPlayerController.formatMs(pos)}")
                        bookmarks = prefs.getBookmarks(videoKey)
                    }) {
                        Text("+ ${NexaPlayerController.formatMs(state.positionMs)}", color = accentColor)
                    }
                }
            }
        )
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        if (state.chapters.isNotEmpty()) {
            Text("Embedded Chapters", style = MaterialTheme.typography.labelLarge, color = accentColor)
            state.chapters.forEach { ch ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { controller.jumpToChapter(ch.index); onDismiss() }
                        .padding(vertical = 7.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(ch.name, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Text(NexaPlayerController.formatMs(ch.timeOffsetMs), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        }
        Text("Saved Bookmarks", style = MaterialTheme.typography.labelLarge, color = accentColor)
        if (bookmarks.isEmpty()) {
            Text("No bookmarks saved for this video.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
        } else {
            bookmarks.forEach { bm ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            controller.seekCoordinator.requestSeekImmediate(bm.positionMs, state.durationMs, true)
                            onDismiss()
                        }
                        .padding(vertical = 6.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bm.label, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        Text(NexaPlayerController.formatMs(bm.positionMs), color = accentColor, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = {
                        prefs.deleteBookmark(bm.id)
                        bookmarks = prefs.getBookmarks(videoKey)
                    }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete bookmark", tint = Color(0xFFF05265), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticsFloatingPanel(diag: PlayerDiagnostics, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PanelHeader("Playback Diagnostics", onDismiss)
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        DiagRow("File", diag.fileName)
        DiagRow("State", diag.playbackState)
        DiagRow("Container", diag.container)
        DiagRow("Video Codec", diag.videoCodec)
        DiagRow("Resolution", diag.resolution)
        DiagRow("Bit Depth", diag.bitDepth)
        DiagRow("Frame Rate", diag.frameRate)
        DiagRow("Bitrate", diag.bitrate)
        DiagRow("Audio Codec", diag.audioCodec)
        DiagRow("Sample Rate", diag.audioSampleRate)
        DiagRow("Channels", diag.audioChannels)
        DiagRow("Audio Track", diag.selectedAudioTrack)
        DiagRow("Subtitle", diag.selectedSubtitleTrack)
        DiagRow("Decoder", diag.activeDecoderMode)
        DiagRow("Status", diag.hardwareStatus)
        DiagRow("Speed", "${diag.speed}x")
        if (diag.fallbackEvents.isNotEmpty()) {
            DiagRow("Fallback", diag.fallbackEvents.joinToString("\n"))
        }
        if (!diag.lastError.isNullOrBlank()) {
            DiagRow("Last Error", diag.lastError)
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.65f))
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
