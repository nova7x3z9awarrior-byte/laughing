package com.nexaplay.video.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class VideoItem(
    val id: String? = null,
    val title: String,
    val path: String,
    val uriString: String? = null,
    val folderId: String,
    val folderName: String,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L,
    val dateModifiedSec: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val hasSubtitle: Boolean = false,
    val matchedSubtitlePaths: List<String> = emptyList(),
    val isVaultItem: Boolean = false,
    val vaultFileName: String? = null,
    val isSafItem: Boolean = false,
    val mimeType: String? = null
) {
    val stableKey: String
        get() = path

    val is4K: Boolean
        get() = width >= 3800 || height >= 2100

    val qualityLabel: String
        get() {
            val minDim = minOf(width, height)
            val maxDim = maxOf(width, height)
            return when {
                maxDim >= 3800 || minDim >= 2100 -> "4K"
                maxDim >= 2500 || minDim >= 1440 -> "2K"
                minDim >= 1080 -> "1080p"
                minDim >= 720 -> "720p"
                minDim >= 480 -> "480p"
                else -> ""
            }
        }

    fun displayTitle(showExtension: Boolean): String {
        if (showExtension) return title
        val dot = title.lastIndexOf('.')
        return if (dot > 0) title.substring(0, dot) else title
    }
}

@Immutable
data class FolderItem(
    val id: String,
    val name: String,
    val path: String,
    val videos: List<VideoItem>,
    val isSafFolder: Boolean = false
) {
    val videoCount: Int get() = videos.size
    val totalDurationMs: Long get() = videos.sumOf { it.durationMs }
    val totalSizeBytes: Long get() = videos.sumOf { it.sizeBytes }
    val newestMediaSec: Long get() = videos.maxOfOrNull { it.dateAddedSec } ?: 0L
    val oldestMediaSec: Long get() = videos.minOfOrNull { it.dateAddedSec } ?: 0L
    val lastModifiedSec: Long get() = videos.maxOfOrNull { it.dateModifiedSec } ?: 0L
}

@Immutable
data class PlaylistItem(
    val id: String,
    val name: String,
    val videoPaths: List<String>,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Immutable
data class BookmarkItem(
    val id: String,
    val videoKey: String,
    val positionMs: Long,
    val label: String,
    val createdAtMs: Long
)

@Immutable
data class HistoryEntry(
    val videoKey: String,
    val title: String,
    val folderId: String,
    val playedAtMs: Long
)

enum class HomeCategory(val id: String, val label: String) {
    RECENTLY_PLAYED("recently_played", "Recent"),
    FAVORITES("favorites", "Favorites"),
    PLAYLISTS("playlists", "Playlists"),
    CONTINUE_WATCHING("continue_watching", "Continue"),
    UNPLAYED("unplayed", "Unplayed"),
    RECENTLY_ADDED("recently_added", "New"),
    PRIVATE_VAULT("private_vault", "Private Vault");

    companion object {
        val DEFAULT_ORDER: List<HomeCategory> = listOf(
            RECENTLY_PLAYED,
            FAVORITES,
            PLAYLISTS,
            CONTINUE_WATCHING,
            UNPLAYED,
            RECENTLY_ADDED,
            PRIVATE_VAULT
        )

        fun fromId(id: String): HomeCategory? = entries.firstOrNull { it.id == id }
    }
}

@Immutable
data class CategoryPref(
    val category: HomeCategory,
    val visible: Boolean = true
)

enum class FolderSortField(val label: String) {
    NAME("Name"),
    NEWEST_MEDIA("Newest media"),
    OLDEST_MEDIA("Oldest media"),
    RECENTLY_MODIFIED("Recently modified"),
    VIDEO_COUNT("Video count"),
    TOTAL_DURATION("Total duration"),
    TOTAL_SIZE("Total size"),
    LAST_PLAYED("Last played")
}

enum class VideoSortField(val label: String) {
    NAME("Name"),
    DATE_ADDED("Date added"),
    DATE_MODIFIED("Date modified"),
    DURATION("Duration"),
    SIZE("File size"),
    LAST_PLAYED("Last played"),
    CUSTOM("Custom order")
}

@Immutable
data class SortSpec(
    val field: String,
    val ascending: Boolean = true
)

enum class DecoderMode(val code: Int, val label: String, val description: String) {
    AUTO(0, "Automatic", "Prefer reliable hardware decoding with automatic software fallback"),
    HARDWARE(1, "Hardware (HW)", "Force hardware acceleration when codec & profile are supported"),
    HARDWARE_PLUS(2, "Hardware+ (HW+)", "Full hardware decode and rendering pipeline"),
    SOFTWARE(3, "Software (SW)", "Use LibVLC FFmpeg software decoders for maximum compatibility");

    companion object {
        fun fromCode(code: Int): DecoderMode = entries.firstOrNull { it.code == code } ?: AUTO
    }
}

enum class AspectRatioMode(val label: String) {
    ORIGINAL("Original"),
    FIT("Fit"),
    FILL("Fill"),
    CROP("Crop"),
    STRETCH("Stretch"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

enum class OrientationPref(val code: Int, val label: String) {
    AUTO_VIDEO(0, "Auto (Match Video)"),
    LANDSCAPE(1, "Landscape"),
    PORTRAIT(2, "Portrait"),
    SYSTEM_SENSOR(3, "System Sensor"),
    ROTATE_90(4, "90°"),
    ROTATE_180(5, "180°"),
    ROTATE_270(6, "270°");

    companion object {
        fun fromCode(code: Int): OrientationPref = entries.firstOrNull { it.code == code } ?: AUTO_VIDEO
    }
}

enum class RepeatMode(val code: Int, val label: String) {
    OFF(0, "Repeat Off"),
    ONE(1, "Repeat One"),
    ALL(2, "Repeat Queue");

    companion object {
        fun fromCode(code: Int): RepeatMode = entries.firstOrNull { it.code == code } ?: OFF
    }
}

enum class SearchScope(val label: String) {
    ALL("All"),
    VIDEOS("Videos Only"),
    FOLDERS("Folders Only"),
    PLAYLISTS("Playlists Only")
}

enum class BottomTab {
    LOCAL,
    ME
}

@Immutable
data class TrackOption(
    val id: Int,
    val name: String,
    val language: String? = null,
    val codec: String? = null,
    val channels: Int = 0,
    val sampleRate: Int = 0
)

@Immutable
data class ChapterOption(
    val index: Int,
    val name: String,
    val timeOffsetMs: Long,
    val durationMs: Long
)

@Immutable
data class PlayerDiagnostics(
    val fileName: String = "",
    val container: String = "Unknown",
    val videoCodec: String = "Unknown",
    val audioCodec: String = "Unknown",
    val resolution: String = "Unknown",
    val bitDepth: String = "Unavailable",
    val frameRate: String = "Unknown",
    val bitrate: String = "Unavailable",
    val audioSampleRate: String = "Unknown",
    val audioChannels: String = "Unknown",
    val selectedAudioTrack: String = "None",
    val selectedSubtitleTrack: String = "None",
    val activeDecoderMode: String = "Automatic",
    val hardwareStatus: String = "Unknown",
    val speed: Float = 1.0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val droppedFrames: String = "Not exposed by LibVLC Java API",
    val fallbackEvents: List<String> = emptyList(),
    val lastError: String? = null,
    val playbackState: String = "Idle"
)

@Immutable
data class VideoImageAdjustments(
    val brightness: Float = 1.0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val hue: Float = 0.0f,
    val gamma: Float = 1.0f,
    val deinterlace: Boolean = false
)

object PlaybackQueueHolder {
    @Volatile
    var queue: MutableList<VideoItem> = mutableListOf()
    @Volatile
    var currentIndex: Int = 0
    @Volatile
    var startInBackground: Boolean = false
    @Volatile
    var sourceFolderId: String? = null
}
