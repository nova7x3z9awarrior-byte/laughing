package com.nexaplay.video

import androidx.compose.ui.graphics.Color
import com.nexaplay.video.data.media.FileOperations
import com.nexaplay.video.data.media.MediaScanner
import com.nexaplay.video.data.model.FolderItem
import com.nexaplay.video.data.model.HomeCategory
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.prefs.AppearanceMode
import com.nexaplay.video.data.prefs.BuiltInTheme
import com.nexaplay.video.data.prefs.CustomThemeOverrides
import com.nexaplay.video.data.prefs.PlayerStripAction
import com.nexaplay.video.data.prefs.PlayerThemeConfig
import com.nexaplay.video.data.prefs.ThemeResolver
import com.nexaplay.video.playback.NexaPlayerController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexaPlayerLogicTest {

    @Test
    fun `default category order includes Continue in the configured position`() {
        assertEquals(
            listOf(
                HomeCategory.RECENTLY_PLAYED,
                HomeCategory.FAVORITES,
                HomeCategory.PLAYLISTS,
                HomeCategory.CONTINUE_WATCHING,
                HomeCategory.UNPLAYED,
                HomeCategory.RECENTLY_ADDED,
                HomeCategory.PRIVATE_VAULT
            ),
            HomeCategory.DEFAULT_ORDER
        )
        assertEquals("Continue", HomeCategory.CONTINUE_WATCHING.label)
        assertEquals("continue_watching", HomeCategory.fromId("continue_watching")?.id)
    }

    @Test
    fun `theme resolver resolves both solid themes, dark-light modes, and custom hex tokens`() {
        assertEquals(2, BuiltInTheme.entries.size)
        val defaultDark = ThemeResolver.resolve(
            theme = BuiltInTheme.DARK_GRAPHITE_BLUE,
            mode = AppearanceMode.DARK,
            systemIsDark = false,
            custom = CustomThemeOverrides(),
            playerTheme = PlayerThemeConfig()
        )
        assertEquals(Color(0xFF0E1117), defaultDark.mainBackground)
        assertEquals(Color(0xFF3185FF), defaultDark.primaryAccent)
        assertTrue(defaultDark.isDark)

        val arctic = ThemeResolver.resolve(
            theme = BuiltInTheme.ARCTIC_LIGHT,
            mode = AppearanceMode.LIGHT,
            systemIsDark = true,
            custom = CustomThemeOverrides(),
            playerTheme = PlayerThemeConfig()
        )
        assertFalse(arctic.isDark)

        val custom = ThemeResolver.resolve(
            theme = BuiltInTheme.DARK_GRAPHITE_BLUE,
            mode = AppearanceMode.DARK,
            systemIsDark = true,
            custom = CustomThemeOverrides(primaryAccentHex = "#10B981", mainBgHex = "#08090C"),
            playerTheme = PlayerThemeConfig()
        )
        assertEquals(Color(0xFF10B981), custom.primaryAccent)
        assertEquals(Color(0xFF08090C), custom.mainBackground)
    }

    @Test
    fun `video metadata helpers format resolution labels and extensions cleanly`() {
        val uhd = VideoItem(title = "demo.clip.mkv", path = "/a/demo.clip.mkv", folderId = "f1", folderName = "F1", width = 3840, height = 2160)
        assertTrue(uhd.is4K)
        assertEquals("4K", uhd.qualityLabel)
        assertEquals("demo.clip.mkv", uhd.displayTitle(showExtension = true))
        assertEquals("demo.clip", uhd.displayTitle(showExtension = false))

        val qhd = uhd.copy(width = 2560, height = 1440)
        assertFalse(qhd.is4K)
        assertEquals("2K", qhd.qualityLabel)
    }

    @Test
    fun `filename validation rejects illegal chars and preserves extension`() {
        val (okName, err1) = FileOperations.validateFileName("Family Trip", "vid01.mkv")
        assertNull(err1)
        assertEquals("Family Trip.mkv", okName)

        val (badName, err2) = FileOperations.validateFileName("bad/file.mp4", "vid01.mkv")
        assertNull(badName)
        assertNotNull(err2)
    }

    @Test
    fun `media extension recognition covers wide offline codec containers`() {
        listOf("movie.mkv", "clip.mp4", "old.avi", "hd.m2ts", "stream.ts", "dvd.vob", "web.webm", "clip.wmv", "film.divx").forEach {
            assertTrue("Expected $it to be recognized", MediaScanner.isVideoExtension(it))
        }
        assertFalse(MediaScanner.isVideoExtension("song.mp3"))
        assertFalse(MediaScanner.isVideoExtension("subs.srt"))
    }

    @Test
    fun `folder aggregates compute count, size, and duration accurately`() {
        val folder = FolderItem(
            id = "dir:movies",
            name = "Movies",
            path = "/storage/Movies",
            videos = listOf(
                VideoItem(title = "a.mp4", path = "/a.mp4", folderId = "dir:movies", folderName = "Movies", durationMs = 60_000L, sizeBytes = 1000L),
                VideoItem(title = "b.mkv", path = "/b.mkv", folderId = "dir:movies", folderName = "Movies", durationMs = 120_000L, sizeBytes = 2500L)
            )
        )
        assertEquals(2, folder.videoCount)
        assertEquals(180_000L, folder.totalDurationMs)
        assertEquals(3500L, folder.totalSizeBytes)
        assertEquals("03:00", NexaPlayerController.formatMs(folder.totalDurationMs))
    }

    @Test
    fun `player strip actions contain 6 entries without sleep timer or image adjust`() {
        assertEquals(6, PlayerStripAction.entries.size)
        val ids = PlayerStripAction.entries.map { it.id }.toSet()
        assertEquals(setOf("SPEED", "SUBTITLES", "EQUALIZER", "BG_PLAY", "DECODER", "MUTE"), ids)
        assertNull(PlayerStripAction.fromId("SLEEP_TIMER"))
        assertNull(PlayerStripAction.fromId("IMAGE_ADJUST"))
    }
}
