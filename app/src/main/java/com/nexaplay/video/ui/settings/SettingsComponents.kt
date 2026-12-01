package com.nexaplay.video.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexaplay.video.data.model.CategoryPref
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.ui.components.NexaSlimSlider
import com.nexaplay.video.ui.theme.NexaThemeTokens

@Composable
fun SettingsSectionHeader(title: String) {
    val colors = NexaThemeTokens.colors
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = colors.primaryAccent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
    )
}

@Composable
fun SettingsClickRow(
    title: String,
    subtitle: String? = null,
    valueText: String? = null,
    icon: ImageVector? = null,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (destructive) colors.errorDelete else colors.secondaryText,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (destructive) colors.errorDelete else colors.primaryText
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
        }
        if (valueText != null) {
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = colors.primaryAccent)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    icon: ImageVector? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = NexaThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.primaryText)
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.primaryAccent,
                uncheckedThumbColor = colors.secondaryText,
                uncheckedTrackColor = colors.elevatedSurface
            )
        )
    }
}

@Composable
fun SettingsSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    icon: ImageVector? = null,
    @Suppress("UNUSED_PARAMETER") steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    val colors = NexaThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.primaryText)
                Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = colors.primaryAccent)
            }
            Spacer(modifier = Modifier.height(6.dp))
            NexaSlimSlider(
                value = value.coerceIn(range.start, range.endInclusive),
                valueRange = range,
                onValueChange = onValueChange,
                activeColor = colors.primaryAccent,
                inactiveColor = colors.borderDivider,
                thumbColor = colors.primaryAccent,
                trackHeight = 3.dp,
                thumbRadius = 6.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun SettingsDivider() {
    HorizontalDivider(
        color = NexaThemeTokens.colors.borderDivider.copy(alpha = 0.32f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
fun <T> SingleChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    val active = value == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onSelect(value)
                            }
                            .padding(vertical = 11.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyLarge, color = if (active) colors.primaryAccent else colors.primaryText)
                        if (active) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = colors.secondaryText) }
        }
    )
}

@Composable
fun CategoryManagerDialog(
    current: List<CategoryPref>,
    prefs: PrefsRepository,
    onDismiss: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    var list by remember(current) { mutableStateOf(current) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text("Customize Categories", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Reorder or toggle visibility of Home category chips.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                list.forEachIndexed { idx, cp ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            enabled = idx > 0,
                            onClick = {
                                val m = list.toMutableList()
                                val tmp = m.removeAt(idx)
                                m.add(idx - 1, tmp)
                                list = m
                                prefs.setCategoryOrder(m)
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", tint = if (idx > 0) colors.primaryText else colors.disabledText, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            enabled = idx < list.lastIndex,
                            onClick = {
                                val m = list.toMutableList()
                                val tmp = m.removeAt(idx)
                                m.add(idx + 1, tmp)
                                list = m
                                prefs.setCategoryOrder(m)
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", tint = if (idx < list.lastIndex) colors.primaryText else colors.disabledText, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = cp.category.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (cp.visible) colors.primaryText else colors.disabledText,
                            modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                        )
                        IconButton(
                            onClick = {
                                val m = list.toMutableList()
                                m[idx] = cp.copy(visible = !cp.visible)
                                list = m
                                prefs.setCategoryOrder(m)
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (cp.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = "Toggle visibility",
                                tint = if (cp.visible) colors.primaryAccent else colors.secondaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
            ) {
                Text("Done", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                prefs.resetCategoryOrder()
                onDismiss()
            }) {
                Text("Reset Default", color = colors.primaryAccent)
            }
        }
    )
}

@Composable
fun HiddenFoldersDialog(
    excluded: Set<String>,
    onUnhide: (String) -> Unit,
    onUnhideAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text("Hidden Folders", style = MaterialTheme.typography.titleLarge) },
        text = {
            if (excluded.isEmpty()) {
                Text("No folders are currently hidden.", style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    excluded.forEach { folderId ->
                        val display = folderId.removePrefix("dir:").substringAfterLast('/').ifEmpty { folderId }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(display, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText, modifier = Modifier.weight(1f))
                            TextButton(onClick = { onUnhide(folderId) }) {
                                Text("Unhide", color = colors.primaryAccent)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = colors.primaryAccent) }
        },
        dismissButton = {
            if (excluded.isNotEmpty()) {
                TextButton(onClick = { onUnhideAll(); onDismiss() }) {
                    Text("Unhide All", color = colors.primaryAccent)
                }
            }
        }
    )
}

@Composable
fun SafFoldersDialog(
    uris: List<String>,
    onAddFolder: () -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NexaThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        titleContentColor = colors.primaryText,
        title = { Text("SAF External Folders", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (uris.isEmpty()) {
                    Text("No SAF folders added. Use 'Add Folder' to grant access to SD card or custom directories.", style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
                } else {
                    uris.forEach { u ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(u.substringAfterLast("%3A").ifEmpty { u }, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRemove(u) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove SAF folder", tint = colors.errorDelete, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDismiss(); onAddFolder() },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
            ) {
                Text("Add Folder", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = colors.secondaryText) }
        }
    )
}
