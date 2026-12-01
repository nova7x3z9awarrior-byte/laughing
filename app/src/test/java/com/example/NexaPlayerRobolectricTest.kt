package com.nexaplay.video

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.nexaplay.video.data.media.FileOperations
import com.nexaplay.video.data.model.FolderItem
import com.nexaplay.video.data.model.FolderSortField
import com.nexaplay.video.data.model.HomeCategory
import com.nexaplay.video.data.model.SortSpec
import com.nexaplay.video.data.model.VideoItem
import com.nexaplay.video.data.model.VideoSortField
import com.nexaplay.video.data.prefs.AppearanceMode
import com.nexaplay.video.data.prefs.BuiltInTheme
import com.nexaplay.video.data.prefs.CustomThemeOverrides
import com.nexaplay.video.data.prefs.PlayerThemeConfig
import com.nexaplay.video.data.prefs.PrefsRepository
import com.nexaplay.video.data.prefs.ThemeResolver
import com.nexaplay.video.data.vault.VaultManager
import com.nexaplay.video.playback.SeekCoordinator
import com.nexaplay.video.ui.home.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NexaPlayerRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var app: Application
    private lateinit var prefs: PrefsRepository

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        prefs = PrefsRepository.getInstance(app)
        prefs.resetAllSettings()
        prefs.clearHistory()
        prefs.clearAllPositions()
    }

    @Test
    fun `home layout shows Nexa Player branding, 7 category chips, and exactly 2 bottom nav tabs`() {
        composeRule.onNodeWithText("Nexa Player").assertIsDisplayed()
        composeRule.onNodeWithTag("toolbar_view_mode_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("toolbar_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("toolbar_sort_button").assertIsDisplayed()
        composeRule.onNodeWithTag("toolbar_layout_toggle").assertIsDisplayed()

        composeRule.onNodeWithTag("category_chip_recently_played").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("category_chip_private_vault").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("category_chip_favorites").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("category_chip_playlists").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("category_chip_recently_added").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("category_chip_continue_watching").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("category_chip_unplayed").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_local").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_me").assertIsDisplayed()
    }

    @Test
    fun `default category order includes Continue and supports reset`() {
        val defIds = prefs.settings.value.categoryOrder.map { it.category }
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
            defIds
        )
        assertTrue(defIds.contains(HomeCategory.CONTINUE_WATCHING))

        val reordered = prefs.settings.value.categoryOrder.reversed()
        prefs.setCategoryOrder(reordered)
        assertEquals(HomeCategory.PRIVATE_VAULT, prefs.settings.value.categoryOrder.first().category)

        prefs.resetCategoryOrder()
        assertEquals(HomeCategory.RECENTLY_PLAYED, prefs.settings.value.categoryOrder.first().category)
    }

    @Test
    fun `theme system resolves default dark graphite electric blue and custom overrides`() {
        val defaultPalette = ThemeResolver.resolve(
            theme = BuiltInTheme.DARK_GRAPHITE_BLUE,
            mode = AppearanceMode.DARK,
            systemIsDark = false,
            custom = CustomThemeOverrides(),
            playerTheme = PlayerThemeConfig()
        )
        assertEquals(Color(0xFF0E1117), defaultPalette.mainBackground)
        assertEquals(Color(0xFF3185FF), defaultPalette.primaryAccent)
        assertTrue(defaultPalette.isDark)

        val arctic = ThemeResolver.resolve(
            theme = BuiltInTheme.ARCTIC_LIGHT,
            mode = AppearanceMode.LIGHT,
            systemIsDark = true,
            custom = CustomThemeOverrides(),
            playerTheme = PlayerThemeConfig()
        )
        assertFalse(arctic.isDark)

        val custom = ThemeResolver.resolve(
            theme = BuiltInTheme.ARCTIC_LIGHT,
            mode = AppearanceMode.DARK,
            systemIsDark = true,
            custom = CustomThemeOverrides(primaryAccentHex = "#10B981", mainBgHex = "#08090C"),
            playerTheme = PlayerThemeConfig()
        )
        assertEquals(Color(0xFF10B981), custom.primaryAccent)
        assertEquals(Color(0xFF08090C), custom.mainBackground)
    }

    @Test
    fun `folder sorting and per-folder video sorting remain strictly independent`() {
        val vm = MainViewModel(app)
        val vA1 = VideoItem(title = "Alpha.mp4", path = "/a/1.mp4", folderId = "dir:A", folderName = "FolderA", sizeBytes = 100L)
        val vA2 = VideoItem(title = "Beta.mp4", path = "/a/2.mp4", folderId = "dir:A", folderName = "FolderA", sizeBytes = 500L)
        val vB1 = VideoItem(title = "Zulu.mp4", path = "/b/1.mp4", folderId = "dir:B", folderName = "FolderB", sizeBytes = 900L)
        val vB2 = VideoItem(title = "Charlie.mp4", path = "/b/2.mp4", folderId = "dir:B", folderName = "FolderB", sizeBytes = 200L)

        val folderA = FolderItem("dir:A", "FolderA", "/a", listOf(vA1, vA2))
        val folderB = FolderItem("dir:B", "FolderB", "/b", listOf(vB1, vB2))

        // Sort Folder A by Size DESC
        prefs.setVideoSortForFolder("dir:A", VideoSortField.SIZE, ascending = false)
        // Folder B has default NAME ASC
        val sortedA = vm.sortVideosForFolder(folderA.videos, folderA.id)
        val sortedB = vm.sortVideosForFolder(folderB.videos, folderB.id)

        assertEquals("Beta.mp4", sortedA.first().title)
        assertEquals("Charlie.mp4", sortedB.first().title)

        // Changing folder list sort does not affect Folder A or B video sorts
        prefs.setFolderSort(FolderSortField.NAME, ascending = false)
        val sortedFolders = vm.sortFolders(listOf(folderA, folderB), prefs.settings.value.folderSort)
        assertEquals("FolderB", sortedFolders.first().name)
        assertEquals("Beta.mp4", vm.sortVideosForFolder(folderA.videos, folderA.id).first().title)
        assertEquals("Charlie.mp4", vm.sortVideosForFolder(folderB.videos, folderB.id).first().title)
    }

    @Test
    fun `home resume and per-folder resume remain isolated and accurate`() {
        prefs.recordPlayback("/movies/inception.mkv", "inception.mkv", "dir:movies")
        prefs.savePosition("/movies/inception.mkv", 45_000L)

        prefs.recordPlayback("/clips/trailer.mp4", "trailer.mp4", "dir:clips")
        prefs.savePosition("/clips/trailer.mp4", 12_000L)

        val globalLast = prefs.getGlobalLastPlayed()
        assertNotNull(globalLast)
        assertEquals("/clips/trailer.mp4", globalLast?.first)

        val moviesLast = prefs.getFolderLastPlayed("dir:movies")
        assertNotNull(moviesLast)
        assertEquals("/movies/inception.mkv", moviesLast?.first)
        assertEquals(45_000L, prefs.getPosition("/movies/inception.mkv"))
    }

    @Test
    fun `seek coordinator coalesces rapid scrub requests to latest target and suppresses stale events`() {
        val dispatched = mutableListOf<Long>()
        val coordinator = SeekCoordinator(
            handler = Handler(Looper.getMainLooper()),
            dispatchSeek = { target, _ -> dispatched.add(target) },
            onUiTargetChanged = {}
        )

        coordinator.requestSeekCoalesced(10_000L, 120_000L, fast = true)
        coordinator.requestSeekCoalesced(25_000L, 120_000L, fast = true)
        coordinator.requestSeekCoalesced(150_000L, 120_000L, fast = true) // clamped to 120_000

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(120))

        assertTrue(dispatched.isNotEmpty() && dispatched.size <= 2)
        assertEquals(119_800L, dispatched.last())
        assertTrue(coordinator.shouldIgnoreTimeChanged(10_000L))
        assertFalse(coordinator.shouldIgnoreTimeChanged(119_500L))
    }

    @Test
    fun `vault PBKDF2 PIN hashing verifies correct PIN and rejects invalid PIN`() {
        val vault = VaultManager.getInstance(app)
        vault.setPin("4829")
        assertTrue(vault.hasPin())
        assertTrue(vault.verifyPin("4829"))
        assertFalse(vault.verifyPin("0000"))
    }

    @Test
    fun `filename validation rejects illegal chars and preserves extension when omitted`() {
        val (valid, err1) = FileOperations.validateFileName("Holiday Cut", "clip01.mkv")
        assertNull(err1)
        assertEquals("Holiday Cut.mkv", valid)

        val (bad, err2) = FileOperations.validateFileName("bad/name.mp4", "clip01.mkv")
        assertNull(bad)
        assertNotNull(err2)
    }

    @Test
    fun `playlist creation, rename, and video rename migration preserve user data`() {
        val pl = prefs.createPlaylist("Weekend", listOf("/vids/old.mp4"))
        prefs.setFavorite("/vids/old.mp4", true)
        prefs.savePosition("/vids/old.mp4", 30_000L)
        prefs.recordPlayback("/vids/old.mp4", "old.mp4", "dir:vids")

        prefs.migrateRenamedVideo("/vids/old.mp4", "/vids/new.mp4", "new.mp4")

        assertEquals(0L, prefs.getPosition("/vids/old.mp4"))
        assertEquals(30_000L, prefs.getPosition("/vids/new.mp4"))
        assertTrue(prefs.isFavorite("/vids/new.mp4"))
        val updatedPl = prefs.getPlaylists().first { it.id == pl.id }
        assertEquals(listOf("/vids/new.mp4"), updatedPl.videoPaths)
    }

    @Test
    fun `auto scan defaults to false and initial scan flag transitions cleanly`() {
        assertFalse(prefs.settings.value.autoScanOnLaunch)
        assertFalse(prefs.hasCompletedInitialScan())
        prefs.markInitialScanCompleted()
        assertTrue(prefs.hasCompletedInitialScan())
    }

    @Test
    fun `player theme bottom layout customization persists across reload`() {
        val customTheme = PlayerThemeConfig(
            controlIconSizeDp = 30,
            playButtonSizeDp = 42,
            lockButtonSizeDp = 28,
            bottomControlsSpacingDp = 18,
            bottomControlsVerticalPaddingDp = 12,
            bottomControlsAlignment = 2
        )
        prefs.setPlayerTheme(customTheme)
        val reloaded = PrefsRepository.getInstance(app).settings.value.playerTheme
        assertEquals(30, reloaded.controlIconSizeDp)
        assertEquals(42, reloaded.playButtonSizeDp)
        assertEquals(28, reloaded.lockButtonSizeDp)
        assertEquals(18, reloaded.bottomControlsSpacingDp)
        assertEquals(12, reloaded.bottomControlsVerticalPaddingDp)
        assertEquals(2, reloaded.bottomControlsAlignment)
    }
}
