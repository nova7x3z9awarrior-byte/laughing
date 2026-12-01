package com.nexaplay.video.ui

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexaplay.video.data.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val NexaBackground = Color(0xFF0B0E13)
val NexaSurface = Color(0xFF151B24)
val NexaSurfaceRaised = Color(0xFF1C2531)
val NexaBlue = Color(0xFF438BFF)
val NexaText = Color(0xFFF3F6FA)
val NexaMuted = Color(0xFF9AA8B8)

@Composable
fun VideoRow(
    title: String,
    subtitle: String,
    durationMs: Long,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    thumbnailUri: Uri? = null
) {
    val context = LocalContext.current
    val thumbnail by produceState<Bitmap?>(initialValue = null, thumbnailUri) {
        value = if (Build.VERSION.SDK_INT >= 29 && thumbnailUri != null) {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.loadThumbnail(thumbnailUri, Size(480, 270), null)
                }
            }.getOrNull()
        } else null
    }

    Surface(
        color = NexaSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(104.dp, 68.dp).clip(RoundedCornerShape(12.dp))
                    .background(NexaSurfaceRaised),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail!!.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("▶", color = NexaBlue, fontSize = 25.sp)
                }
                if (durationMs > 0L) {
                    Text(
                        formatDuration(durationMs),
                        color = NexaText,
                        fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.BottomEnd)
                            .padding(5.dp).background(Color(0xFF080B10), RoundedCornerShape(5.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(title, color = NexaText, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Text(subtitle, color = NexaMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun SectionHeading(title: String, detail: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = NexaText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (detail != null) Text(detail, color = NexaMuted, fontSize = 12.sp)
        }
    }
}

@Composable
fun SolidAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = NexaBlue,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
    }
}

@Composable
fun NexaPage(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = NexaBlue,
        secondary = Color(0xFF75A9FF),
        background = NexaBackground,
        surface = NexaSurface,
        onBackground = NexaText,
        onSurface = NexaText
    )
    MaterialTheme(colorScheme = colors) {
        Surface(color = NexaBackground) { content() }
    }
}
