package com.nexaplay.video.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexaplay.video.data.prefs.PlayerStripAction
import com.nexaplay.video.data.prefs.PlayerThemeConfig
import com.nexaplay.video.ui.components.NexaSlimSlider
import com.nexaplay.video.ui.theme.NexaThemeTokens
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PlayerCustomizeFloatingPanel(
    playerTheme: PlayerThemeConfig,
    accentColor: Color,
    autoHideMs: Int = 4000,
    onUpdateAutoHideMs: ((Int) -> Unit)? = null,
    onUpdateTheme: (PlayerThemeConfig) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Customize Player Layout",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onUpdateTheme(PlayerThemeConfig()) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = "Reset player layout", tint = Color.White.copy(alpha = 0.8f))
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
        PlayerCustomizeControlsContent(
            playerTheme = playerTheme,
            accentColor = accentColor,
            autoHideMs = autoHideMs,
            onUpdateAutoHideMs = onUpdateAutoHideMs,
            textColor = Color.White,
            subTextColor = Color.White.copy(alpha = 0.72f),
            chipSurfaceColor = Color.White.copy(alpha = 0.12f),
            onUpdateTheme = onUpdateTheme
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerCustomizeControlsContent(
    playerTheme: PlayerThemeConfig,
    accentColor: Color,
    autoHideMs: Int = 4000,
    onUpdateAutoHideMs: ((Int) -> Unit)? = null,
    textColor: Color = NexaThemeTokens.colors.primaryText,
    subTextColor: Color = NexaThemeTokens.colors.secondaryText,
    chipSurfaceColor: Color = NexaThemeTokens.colors.cardBackground,
    onUpdateTheme: (PlayerThemeConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Pinned Quick Strip Count (3 vs 4)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Top Strip Pinned Icons", style = MaterialTheme.typography.bodyMedium, color = textColor, fontWeight = FontWeight.Medium)
                Text("Shown next to arrow before expanding", style = MaterialTheme.typography.bodySmall, color = subTextColor)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 4).forEach { cnt ->
                    val active = playerTheme.pinnedStripCount == cnt
                    Surface(
                        color = if (active) accentColor else chipSurfaceColor,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdateTheme(playerTheme.copy(pinnedStripCount = cnt)) }
                    ) {
                        Text(
                            text = "$cnt",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) Color.White else textColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Pinned Quick Actions Selection
        Text(
            text = "Pinned Strip Actions (${playerTheme.pinnedStripActions.size} active, first ${playerTheme.pinnedStripCount} visible)",
            style = MaterialTheme.typography.bodySmall,
            color = subTextColor
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlayerStripAction.entries.forEach { action ->
                val isPinned = action.id in playerTheme.pinnedStripActions
                Surface(
                    color = if (isPinned) accentColor.copy(alpha = 0.24f) else chipSurfaceColor,
                    shape = RoundedCornerShape(18.dp),
                    border = if (isPinned) BorderStroke(1.dp, accentColor) else null,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            val current = playerTheme.pinnedStripActions.toMutableList()
                            if (action.id in current) {
                                if (current.size > 1) current.remove(action.id)
                            } else {
                                current.add(action.id)
                            }
                            onUpdateTheme(playerTheme.copy(pinnedStripActions = current))
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isPinned) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isPinned) accentColor else textColor
                        )
                    }
                }
            }
        }

        // Play/Pause Button Size
        CustomMetricSliderRow(
            label = "Play / Pause Button Size",
            valueLabel = "${playerTheme.playButtonSizeDp} dp",
            value = playerTheme.playButtonSizeDp.toFloat(),
            range = 24f..48f,
            accentColor = accentColor,
            textColor = textColor,
            subTextColor = subTextColor,
            onValueChange = { onUpdateTheme(playerTheme.copy(playButtonSizeDp = it.roundToInt().coerceIn(24, 48))) }
        )

        // Next/Prev & Bottom Icon Size
        CustomMetricSliderRow(
            label = "Next / Prev & Tool Icon Size",
            valueLabel = "${playerTheme.controlIconSizeDp} dp",
            value = playerTheme.controlIconSizeDp.toFloat(),
            range = 18f..38f,
            accentColor = accentColor,
            textColor = textColor,
            subTextColor = subTextColor,
            onValueChange = { onUpdateTheme(playerTheme.copy(controlIconSizeDp = it.roundToInt().coerceIn(18, 38))) }
        )

        // Lock Button Size
        CustomMetricSliderRow(
            label = "Lock Button Size",
            valueLabel = "${playerTheme.lockButtonSizeDp} dp",
            value = playerTheme.lockButtonSizeDp.toFloat(),
            range = 18f..36f,
            accentColor = accentColor,
            textColor = textColor,
            subTextColor = subTextColor,
            onValueChange = { onUpdateTheme(playerTheme.copy(lockButtonSizeDp = it.roundToInt().coerceIn(18, 36))) }
        )

        // Button Spacing
        CustomMetricSliderRow(
            label = "Control Button Spacing",
            valueLabel = "${playerTheme.bottomControlsSpacingDp} dp",
            value = playerTheme.bottomControlsSpacingDp.toFloat(),
            range = 4f..32f,
            accentColor = accentColor,
            textColor = textColor,
            subTextColor = subTextColor,
            onValueChange = { onUpdateTheme(playerTheme.copy(bottomControlsSpacingDp = it.roundToInt().coerceIn(4, 32))) }
        )

        // Bottom Controls Vertical Position
        CustomMetricSliderRow(
            label = "Bottom Bar Position Offset",
            valueLabel = "${playerTheme.bottomControlsVerticalPaddingDp} dp",
            value = playerTheme.bottomControlsVerticalPaddingDp.toFloat(),
            range = 2f..28f,
            accentColor = accentColor,
            textColor = textColor,
            subTextColor = subTextColor,
            onValueChange = { onUpdateTheme(playerTheme.copy(bottomControlsVerticalPaddingDp = it.roundToInt().coerceIn(2, 28))) }
        )

        // Center Controls Alignment (Left / Center / Right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Playback Controls Position", style = MaterialTheme.typography.bodyMedium, color = textColor, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1 to "Left", 0 to "Center", 2 to "Right").forEach { (code, label) ->
                    val active = playerTheme.bottomControlsAlignment == code
                    Surface(
                        color = if (active) accentColor else chipSurfaceColor,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdateTheme(playerTheme.copy(bottomControlsAlignment = code)) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Color.White else textColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Progress Bar Thickness
        CustomMetricSliderRow(
            label = "Progress Bar Thickness",
            valueLabel = String.format(Locale.US, "%.1f dp", playerTheme.progressBarHeightDp),
            value = playerTheme.progressBarHeightDp,
            range = 2f..8f,
            accentColor = accentColor,
            textColor = textColor,
            subTextColor = subTextColor,
            onValueChange = {
                val snapped = ((it * 2f).roundToInt() / 2f).coerceIn(2f, 8f)
                onUpdateTheme(playerTheme.copy(progressBarHeightDp = snapped))
            }
        )

        // Progress Thumb Dot Radius
        CustomMetricSliderRow(
            label = "Progress Dot Size",
            valueLabel = String.format(Locale.US, "%.1f dp", playerTheme.progressThumbRadiusDp),
            value = playerTheme.progressThumbRadiusDp,
            range = 3f..10f,
            accentColor = accentColor,
            textColor = textColor,
            subTextColor = subTextColor,
            onValueChange = {
                val snapped = ((it * 2f).roundToInt() / 2f).coerceIn(3f, 10f)
                onUpdateTheme(playerTheme.copy(progressThumbRadiusDp = snapped))
            }
        )

        // Progress Bar Width %
        CustomMetricSliderRow(
            label = "Progress Bar Width",
            valueLabel = "${playerTheme.progressBarWidthPercent}%",
            value = playerTheme.progressBarWidthPercent.toFloat(),
            range = 70f..100f,
            accentColor = accentColor,
            textColor = textColor,
            subTextColor = subTextColor,
            onValueChange = { onUpdateTheme(playerTheme.copy(progressBarWidthPercent = it.roundToInt().coerceIn(70, 100))) }
        )

        if (onUpdateAutoHideMs != null) {
            CustomMetricSliderRow(
                label = "Controls Auto-Hide Timeout",
                valueLabel = String.format(Locale.US, "%.1fs", autoHideMs / 1000f),
                value = autoHideMs.toFloat(),
                range = 1500f..10000f,
                accentColor = accentColor,
                textColor = textColor,
                subTextColor = subTextColor,
                onValueChange = {
                    val snapped = ((it / 500f).roundToInt() * 500).coerceIn(1500, 10000)
                    onUpdateAutoHideMs(snapped)
                }
            )
        }

        // Swap Bottom Left/Right Tools
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("customize_swap_tools_row")
                .clickable { onUpdateTheme(playerTheme.copy(swapBottomSideTools = !playerTheme.swapBottomSideTools)) }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Swap Bottom Left & Right Tools", style = MaterialTheme.typography.bodyMedium, color = textColor, fontWeight = FontWeight.Medium)
                Text("Move Lock to right and Aspect/PiP to left", style = MaterialTheme.typography.bodySmall, color = subTextColor)
            }
            Switch(
                checked = playerTheme.swapBottomSideTools,
                onCheckedChange = { onUpdateTheme(playerTheme.copy(swapBottomSideTools = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
            )
        }
    }
}

@Composable
private fun CustomMetricSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    textColor: Color,
    subTextColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = textColor)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = accentColor, fontWeight = FontWeight.SemiBold)
        }
        NexaSlimSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            valueRange = range,
            onValueChange = onValueChange,
            activeColor = accentColor,
            inactiveColor = subTextColor.copy(alpha = 0.3f),
            thumbColor = textColor,
            trackHeight = 3.dp,
            thumbRadius = 6.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
