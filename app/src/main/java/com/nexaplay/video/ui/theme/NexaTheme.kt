package com.nexaplay.video.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexaplay.video.R
import com.nexaplay.video.data.prefs.InterfaceAppearanceConfig
import com.nexaplay.video.data.prefs.NexaPalette
import com.nexaplay.video.data.prefs.PlayerThemeConfig
import com.nexaplay.video.data.prefs.SettingsSnapshot
import com.nexaplay.video.data.prefs.ThemeResolver

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit, FontWeight.Normal),
    Font(R.font.outfit, FontWeight.Medium),
    Font(R.font.outfit, FontWeight.SemiBold),
    Font(R.font.outfit, FontWeight.Bold)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val NexaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp
    )
)

val LocalNexaColors = staticCompositionLocalOf { ThemeResolver.defaultDarkGraphiteBlue }
val LocalNexaInterface = staticCompositionLocalOf { InterfaceAppearanceConfig() }
val LocalNexaPlayerTheme = staticCompositionLocalOf { PlayerThemeConfig() }

object NexaThemeTokens {
    val colors: NexaPalette
        @Composable get() = LocalNexaColors.current
    val uiConfig: InterfaceAppearanceConfig
        @Composable get() = LocalNexaInterface.current
    val playerTheme: PlayerThemeConfig
        @Composable get() = LocalNexaPlayerTheme.current
}

@Composable
fun NexaTheme(
    settings: SettingsSnapshot,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val palette = ThemeResolver.resolve(
        theme = settings.builtInTheme,
        mode = settings.appearanceMode,
        systemIsDark = systemDark,
        custom = settings.customTheme,
        playerTheme = settings.playerTheme
    )

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primaryAccent,
            onPrimary = Color.White,
            secondary = palette.secondaryAccent,
            onSecondary = Color.White,
            background = palette.mainBackground,
            onBackground = palette.primaryText,
            surface = palette.secondaryBackground,
            onSurface = palette.primaryText,
            surfaceVariant = palette.cardBackground,
            onSurfaceVariant = palette.secondaryText,
            surfaceContainerHigh = palette.elevatedSurface,
            outline = palette.borderDivider,
            error = palette.errorDelete,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.primaryAccent,
            onPrimary = Color.White,
            secondary = palette.secondaryAccent,
            onSecondary = Color.White,
            background = palette.mainBackground,
            onBackground = palette.primaryText,
            surface = palette.secondaryBackground,
            onSurface = palette.primaryText,
            surfaceVariant = palette.cardBackground,
            onSurfaceVariant = palette.secondaryText,
            surfaceContainerHigh = palette.elevatedSurface,
            outline = palette.borderDivider,
            error = palette.errorDelete,
            onError = Color.White
        )
    }

    val iface = settings.interfaceConfig
    val shapes = Shapes(
        small = RoundedCornerShape(iface.buttonCornerDp.dp),
        medium = RoundedCornerShape(iface.cardCornerDp.dp),
        large = RoundedCornerShape((iface.cardCornerDp + 4).dp)
    )

    CompositionLocalProvider(
        LocalNexaColors provides palette,
        LocalNexaInterface provides iface,
        LocalNexaPlayerTheme provides settings.playerTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexaTypography,
            shapes = shapes,
            content = content
        )
    }
}
