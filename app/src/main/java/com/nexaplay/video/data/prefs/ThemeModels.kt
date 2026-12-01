package com.nexaplay.video.data.prefs

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb

enum class BuiltInTheme(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isNaturallyLight: Boolean = false
) {
    DARK_GRAPHITE_BLUE(
        id = "dark_graphite_blue",
        displayName = "Default Dark (Blue)",
        subtitle = "Clean solid dark surfaces with electric blue accents"
    ),
    ARCTIC_LIGHT(
        id = "arctic_light",
        displayName = "Default Light (Blue)",
        subtitle = "Crisp solid light surfaces with blue accents",
        isNaturallyLight = true
    );

    companion object {
        fun fromId(id: String): BuiltInTheme = entries.firstOrNull { it.id == id } ?: DARK_GRAPHITE_BLUE
    }
}

enum class AppearanceMode(val code: Int, val label: String) {
    FOLLOW_SYSTEM(0, "Follow System Default"),
    LIGHT(1, "Light Mode"),
    DARK(2, "Dark Mode");

    companion object {
        fun fromCode(code: Int): AppearanceMode = entries.firstOrNull { it.code == code } ?: DARK
    }
}

enum class CategoryIndicatorStyle(val label: String) {
    FILLED_PILL("Filled Pill"),
    OUTLINED("Outlined"),
    UNDERLINE("Underline")
}

enum class NavLabelMode(val label: String) {
    ALWAYS("Always Show Labels"),
    SELECTED_ONLY("Selected Only")
}

enum class AnimationPreference(val label: String, val durationScale: Float) {
    STANDARD("Standard", 1.0f),
    REDUCED("Reduced", 0.4f),
    OFF("Off", 0.0f)
}

enum class DensityMode(val label: String) {
    COMPACT("Compact"),
    STANDARD("Standard"),
    SPACIOUS("Spacious")
}

enum class ThumbnailSizeMode(val label: String, val listWidthDp: Int, val listHeightDp: Int) {
    SMALL("Small", 104, 60),
    MEDIUM("Medium", 128, 74),
    LARGE("Large", 152, 88)
}

enum class SelectedControlStyle(val label: String) {
    PILL("Tinted Pill"),
    RING("Accent Ring"),
    TEXT_TINT("Icon Tint Only")
}

enum class PlayerStripAction(val id: String, val label: String) {
    SPEED("SPEED", "Speed"),
    SUBTITLES("SUBTITLES", "Subtitles"),
    EQUALIZER("EQUALIZER", "Equalizer"),
    BG_PLAY("BG_PLAY", "Bg Play"),
    DECODER("DECODER", "Decoder"),
    MUTE("MUTE", "Mute");

    companion object {
        val DEFAULT_PINNED = listOf(EQUALIZER.id, SPEED.id, SUBTITLES.id, BG_PLAY.id)
        fun fromId(id: String): PlayerStripAction? = entries.firstOrNull { it.id == id }
    }
}

@Immutable
data class NexaPalette(
    val mainBackground: Color,
    val secondaryBackground: Color,
    val cardBackground: Color,
    val elevatedSurface: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val successPlaying: Color,
    val warning: Color,
    val errorDelete: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val disabledText: Color,
    val borderDivider: Color,
    val selectedNavColor: Color,
    val playbackAccent: Color,
    val isDark: Boolean
)

@Immutable
data class CustomThemeOverrides(
    val primaryAccentHex: String? = null,
    val secondaryAccentHex: String? = null,
    val mainBgHex: String? = null,
    val secondaryBgHex: String? = null,
    val cardBgHex: String? = null,
    val primaryTextHex: String? = null,
    val secondaryTextHex: String? = null,
    val borderHex: String? = null,
    val playbackAccentHex: String? = null,
    val selectedNavHex: String? = null
)

@Immutable
data class PlayerThemeConfig(
    val accentHex: String? = null,
    val progressBarHex: String? = null,
    val seekIndicatorHex: String? = null,
    val buttonIconHex: String = "#F3F5F8",
    val compactHud: Boolean = true,
    val panelOpacity: Float = 0.78f,
    val selectedStyle: SelectedControlStyle = SelectedControlStyle.PILL,
    val compactControls: Boolean = false,
    val progressBarHeightDp: Float = 3f,
    val progressThumbRadiusDp: Float = 5.5f,
    val progressBarWidthPercent: Int = 100,
    val controlIconSizeDp: Int = 24,
    val playButtonSizeDp: Int = 34,
    val lockButtonSizeDp: Int = 22,
    val bottomControlsSpacingDp: Int = 14,
    val bottomControlsVerticalPaddingDp: Int = 8,
    val bottomControlsAlignment: Int = 0, // 0 = Center, 1 = Left, 2 = Right
    val pinnedStripCount: Int = 4,
    val pinnedStripActions: List<String> = PlayerStripAction.DEFAULT_PINNED,
    val swapBottomSideTools: Boolean = false
)

@Immutable
data class InterfaceAppearanceConfig(
    val cardCornerDp: Int = 12,
    val buttonCornerDp: Int = 10,
    val gridColumns: Int = 2,
    val thumbnailSize: ThumbnailSizeMode = ThumbnailSizeMode.MEDIUM,
    val gridSpacingDp: Int = 10,
    val listDensity: DensityMode = DensityMode.STANDARD,
    val categoryIndicatorStyle: CategoryIndicatorStyle = CategoryIndicatorStyle.FILLED_PILL,
    val navLabelMode: NavLabelMode = NavLabelMode.ALWAYS,
    val animationPreference: AnimationPreference = AnimationPreference.OFF,
    val showGridMetadata: Boolean = true
)

object ThemeResolver {
    val defaultDarkGraphiteBlue = NexaPalette(
        mainBackground = Color(0xFF0E1117),
        secondaryBackground = Color(0xFF141820),
        cardBackground = Color(0xFF191F29),
        elevatedSurface = Color(0xFF212836),
        primaryAccent = Color(0xFF3185FF),
        secondaryAccent = Color(0xFF69A7FF),
        successPlaying = Color(0xFF25C6A0),
        warning = Color(0xFFF4B942),
        errorDelete = Color(0xFFF05265),
        primaryText = Color(0xFFF3F5F8),
        secondaryText = Color(0xFFA5AFBD),
        disabledText = Color(0xFF687384),
        borderDivider = Color(0xFF2A3240),
        selectedNavColor = Color(0xFF3185FF),
        playbackAccent = Color(0xFF3185FF),
        isDark = true
    )

    val defaultArcticLight = NexaPalette(
        mainBackground = Color(0xFFF5F7FA),
        secondaryBackground = Color(0xFFFFFFFF),
        cardBackground = Color(0xFFEDF1F7),
        elevatedSurface = Color(0xFFE3E9F2),
        primaryAccent = Color(0xFF2563EB),
        secondaryAccent = Color(0xFF60A5FA),
        successPlaying = Color(0xFF0D9488),
        warning = Color(0xFFD97706),
        errorDelete = Color(0xFFDC2626),
        primaryText = Color(0xFF111827),
        secondaryText = Color(0xFF4B5563),
        disabledText = Color(0xFF9CA3AF),
        borderDivider = Color(0xFFD1D9E6),
        selectedNavColor = Color(0xFF2563EB),
        playbackAccent = Color(0xFF2563EB),
        isDark = false
    )

    fun basePaletteFor(theme: BuiltInTheme, systemIsDark: Boolean, mode: AppearanceMode): NexaPalette {
        val wantDark = when (mode) {
            AppearanceMode.DARK -> true
            AppearanceMode.LIGHT -> false
            AppearanceMode.FOLLOW_SYSTEM -> if (theme == BuiltInTheme.ARCTIC_LIGHT) false else systemIsDark
        }
        return if (wantDark) defaultDarkGraphiteBlue else defaultArcticLight
    }

    fun resolve(
        theme: BuiltInTheme,
        mode: AppearanceMode,
        systemIsDark: Boolean,
        custom: CustomThemeOverrides,
        playerTheme: PlayerThemeConfig
    ): NexaPalette {
        val base = basePaletteFor(theme, systemIsDark, mode)
        val mainBg = parseHexColor(custom.mainBgHex) ?: base.mainBackground
        val secBg = parseHexColor(custom.secondaryBgHex) ?: base.secondaryBackground
        val cardBg = parseHexColor(custom.cardBgHex) ?: base.cardBackground
        val primaryAccent = parseHexColor(custom.primaryAccentHex) ?: base.primaryAccent
        val secondaryAccent = parseHexColor(custom.secondaryAccentHex) ?: base.secondaryAccent
        val primaryText = parseHexColor(custom.primaryTextHex) ?: base.primaryText
        val secondaryText = parseHexColor(custom.secondaryTextHex) ?: base.secondaryText
        val border = parseHexColor(custom.borderHex) ?: base.borderDivider
        val selectedNav = parseHexColor(custom.selectedNavHex) ?: primaryAccent
        val playbackAccent = parseHexColor(custom.playbackAccentHex)
            ?: parseHexColor(playerTheme.accentHex)
            ?: primaryAccent

        val effectiveDark = mainBg.luminance() < 0.45f
        return base.copy(
            mainBackground = mainBg,
            secondaryBackground = secBg,
            cardBackground = cardBg,
            primaryAccent = primaryAccent,
            secondaryAccent = secondaryAccent,
            primaryText = primaryText,
            secondaryText = secondaryText,
            borderDivider = border,
            selectedNavColor = selectedNav,
            playbackAccent = playbackAccent,
            isDark = effectiveDark
        )
    }

    fun parseHexColor(hex: String?): Color? {
        if (hex.isNullOrBlank()) return null
        val cleaned = hex.trim().removePrefix("#")
        return try {
            when (cleaned.length) {
                6 -> Color(0xFF000000L or cleaned.toLong(16))
                8 -> Color(cleaned.toLong(16))
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun toHex(color: Color): String {
        val argb = color.toArgb()
        return String.format("#%06X", argb and 0xFFFFFF)
    }

    fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = foreground.luminance() + 0.05f
        val l2 = background.luminance() + 0.05f
        return if (l1 > l2) l1 / l2 else l2 / l1
    }
}
