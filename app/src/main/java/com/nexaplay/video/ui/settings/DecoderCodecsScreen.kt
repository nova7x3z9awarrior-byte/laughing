package com.nexaplay.video.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nexaplay.video.data.model.DecoderMode
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.prefs.SettingsSnapshot
import com.nexaplay.video.playback.CodecCapabilities
import com.nexaplay.video.playback.CodecSupportEntry
import com.nexaplay.video.ui.theme.NexaThemeTokens

@Composable
fun DecoderCodecsScreen(
    prefs: PrefsRepository,
    settings: SettingsSnapshot,
    onBack: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    val context = LocalContext.current
    val caps = remember(context) { CodecCapabilities.inspect(context) }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        containerColor = colors.mainBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(color = colors.secondaryBackground) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("decoder_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                    }
                    Text("Decoder & Codec Diagnostics", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp + navBottom, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            item(key = "dec_mode_header") {
                Text("Default Decoder Mode", style = MaterialTheme.typography.titleMedium, color = colors.primaryAccent)
            }
            items(DecoderMode.entries, key = { "dec_${it.name}" }) { mode ->
                val active = settings.defaultDecoderMode == mode
                Surface(
                    color = if (active) colors.primaryAccent.copy(alpha = 0.14f) else colors.cardBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("decoder_mode_${mode.name}")
                        .clickable {
                            prefs.setInt("decoder_mode", mode.code) { s, v -> s.copy(defaultDecoderMode = DecoderMode.fromCode(v)) }
                        }
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, style = MaterialTheme.typography.titleMedium, color = if (active) colors.primaryAccent else colors.primaryText)
                            Text(mode.description, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                        if (active) Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = colors.primaryAccent)
                    }
                }
            }

            item(key = "dec_options") {
                Surface(
                    color = colors.cardBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Automatic HW → SW Fallback", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text("Seamlessly switches to Software (SW) preserving playback position if hardware fails", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            }
                            Switch(
                                checked = settings.autoDecoderFallback,
                                onCheckedChange = { prefs.setBool("auto_dec_fallback", it) { s, v -> s.copy(autoDecoderFallback = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.primaryAccent)
                            )
                        }
                        HorizontalDivider(color = colors.borderDivider.copy(alpha = 0.35f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Prefer 10-bit Hardware Decode", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text("Use MediaCodec Main10 profile when exposed by device SoC", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            }
                            Switch(
                                checked = settings.prefer10BitHardware,
                                onCheckedChange = { prefs.setBool("prefer_10bit_hw", it) { s, v -> s.copy(prefer10BitHardware = v) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.primaryAccent)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { prefs.clearPerVideoDecoders() },
                                colors = ButtonDefaults.textButtonColors(containerColor = colors.secondaryBackground),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reset Per-Video", color = colors.primaryText)
                            }
                            TextButton(
                                onClick = {
                                    prefs.setInt("decoder_mode", DecoderMode.AUTO.code) { s, v -> s.copy(defaultDecoderMode = DecoderMode.fromCode(v)) }
                                    prefs.setBool("auto_dec_fallback", true) { s, v -> s.copy(autoDecoderFallback = v) }
                                    prefs.setBool("prefer_10bit_hw", true) { s, v -> s.copy(prefer10BitHardware = v) }
                                },
                                colors = ButtonDefaults.textButtonColors(containerColor = colors.secondaryBackground),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reset Defaults", color = colors.primaryAccent)
                            }
                        }
                    }
                }
            }

            item(key = "hw_summary") {
                Surface(
                    color = colors.cardBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Device Audio & Hardware Summary", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                        }
                        Text("Primary ABI: ${caps.deviceAbi}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        Text("Active Outputs: ${caps.audioOutputSummary} (up to ${caps.maxAudioChannels} ch)", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        Text(
                            text = if (caps.eac3PassthroughSupported) "EAC3 Hardware Passthrough: Available on connected sink" else "EAC3 Path: Decoded in software by bundled LibVLC 3.5.1 FFmpeg & downmixed cleanly to stereo",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.successPlaying
                        )
                    }
                }
            }

            item(key = "vcodec_hdr") {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Video Codecs (Device MediaCodec + LibVLC 3.5.1)", style = MaterialTheme.typography.titleMedium, color = colors.primaryAccent)
            }
            items(caps.videoCodecs, key = { "vc_${it.formatName}" }) { entry ->
                CodecRowCard(entry)
            }

            item(key = "acodec_hdr") {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Audio Codecs (EAC3 / AC3 / DTS / TrueHD / AAC / FLAC)", style = MaterialTheme.typography.titleMedium, color = colors.primaryAccent)
            }
            items(caps.audioCodecs, key = { "ac_${it.formatName}" }) { entry ->
                CodecRowCard(entry)
            }

            item(key = "codec_policy") {
                Surface(
                    color = colors.cardBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Built-in Codec Engine Policy: Nexa Player bundles LibVLC 3.5.1 with FFmpeg decoders for H.264, 8-bit/10-bit HEVC, VP8/VP9, AV1, DivX/Xvid, MPEG-1/2, WMV, EAC3, AC3, DTS, TrueHD, AAC, FLAC, Opus, Vorbis, and ALAC offline out of the box. External sideloaded native codec libraries (.so/.apk) are intentionally not loaded to comply with Google Play security & system integrity rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodecRowCard(entry: CodecSupportEntry) {
    val colors = NexaThemeTokens.colors
    Surface(
        color = colors.cardBackground,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(entry.formatName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                val status = when {
                    entry.supports10BitHardware -> "HW 10-bit + SW"
                    entry.hardwareDecoders.isNotEmpty() -> "HW (${entry.hardwareDecoders.size}) + SW"
                    else -> "LibVLC SW"
                }
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (entry.hardwareDecoders.isNotEmpty()) colors.successPlaying else colors.primaryAccent
                )
            }
            if (entry.hardwareDecoders.isNotEmpty()) {
                Text("HW: ${entry.hardwareDecoders.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
            if (entry.notes.isNotEmpty()) {
                Text(entry.notes, style = MaterialTheme.typography.bodySmall, color = colors.disabledText)
            }
        }
    }
}
