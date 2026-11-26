package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppColorPalette

@Immutable
data class BatTrackExtendedColors(
    val scoreboardBackground: Color,
    val scoreboardBackgroundDeep: Color,
    val boundaryAccent: Color,
    val boundaryContainer: Color,
    val wicketDanger: Color,
    val wicketContainer: Color,
    val extraChipBg: Color,
    val mutedText: Color,
    val cardSurface: Color
)

val LocalBatTrackColors = staticCompositionLocalOf {
    BatTrackExtendedColors(
        scoreboardBackground = ScoreboardLight,
        scoreboardBackgroundDeep = ScoreboardHeroBgDeep,
        boundaryAccent = BoundaryAmberLight,
        boundaryContainer = BoundaryAmberContainerLight,
        wicketDanger = WicketRedLight,
        wicketContainer = WicketRedContainerLight,
        extraChipBg = ExtraChipGreenLight,
        mutedText = OnSurfaceMutedLight,
        cardSurface = SurfaceCardLight
    )
}

private fun buildLightScheme(palette: AppColorPalette) = when (palette) {
    AppColorPalette.PITCH_GREEN -> lightColorScheme(
        primary = PitchGreenLight,
        onPrimary = Color.White,
        primaryContainer = PitchGreenContainerLight,
        onPrimaryContainer = OnSurfaceLight,
        secondary = BoundaryAmberLight,
        onSecondary = Color(0xFF1F1600),
        secondaryContainer = BoundaryAmberContainerLight,
        onSecondaryContainer = Color(0xFF3A2700),
        tertiary = PitchGreenLight,
        error = WicketRedLight,
        onError = Color.White,
        errorContainer = WicketRedContainerLight,
        onErrorContainer = Color(0xFF5A1010),
        background = SurfaceLight,
        onBackground = OnSurfaceLight,
        surface = SurfaceLight,
        onSurface = OnSurfaceLight,
        surfaceVariant = SurfaceCardLight,
        onSurfaceVariant = OnSurfaceMutedLight,
        outline = OutlineLight,
        outlineVariant = OutlineLight
    )
    AppColorPalette.STADIUM_BLUE -> lightColorScheme(
        primary = Color(0xFF1565C0),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD7E6FB),
        onPrimaryContainer = Color(0xFF0A2647),
        secondary = Color(0xFFFFB300),
        onSecondary = Color(0xFF261A00),
        secondaryContainer = Color(0xFFFFF0C7),
        onSecondaryContainer = Color(0xFF3B2900),
        tertiary = Color(0xFF1E88E5),
        error = WicketRedLight,
        onError = Color.White,
        errorContainer = WicketRedContainerLight,
        onErrorContainer = Color(0xFF5A1010),
        background = Color(0xFFF3F6FA),
        onBackground = Color(0xFF101D2C),
        surface = Color(0xFFF3F6FA),
        onSurface = Color(0xFF101D2C),
        surfaceVariant = Color.White,
        onSurfaceVariant = Color(0xFF4C5B6E),
        outline = Color(0xFFD2DCE8),
        outlineVariant = Color(0xFFD2DCE8)
    )
    AppColorPalette.FLOODLIGHT_INDIGO -> lightColorScheme(
        primary = Color(0xFF4527A0),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE5DDFC),
        onPrimaryContainer = Color(0xFF1D0E4F),
        secondary = Color(0xFF00ACC1),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD4F4F8),
        onSecondaryContainer = Color(0xFF00363D),
        tertiary = Color(0xFF5E35B1),
        error = WicketRedLight,
        onError = Color.White,
        errorContainer = WicketRedContainerLight,
        onErrorContainer = Color(0xFF5A1010),
        background = Color(0xFFF5F4FA),
        onBackground = Color(0xFF18142B),
        surface = Color(0xFFF5F4FA),
        onSurface = Color(0xFF18142B),
        surfaceVariant = Color.White,
        onSurfaceVariant = Color(0xFF57526E),
        outline = Color(0xFFD9D5EA),
        outlineVariant = Color(0xFFD9D5EA)
    )
    AppColorPalette.CRIMSON_TURF -> lightColorScheme(
        primary = Color(0xFFB71C1C),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFCE0E0),
        onPrimaryContainer = Color(0xFF470808),
        secondary = Color(0xFFFFA000),
        onSecondary = Color(0xFF261700),
        secondaryContainer = Color(0xFFFFEECA),
        onSecondaryContainer = Color(0xFF3E2600),
        tertiary = Color(0xFFD32F2F),
        error = Color(0xFFB00020),
        onError = Color.White,
        errorContainer = WicketRedContainerLight,
        onErrorContainer = Color(0xFF5A1010),
        background = Color(0xFFFAF4F4),
        onBackground = Color(0xFF261212),
        surface = Color(0xFFFAF4F4),
        onSurface = Color(0xFF261212),
        surfaceVariant = Color.White,
        onSurfaceVariant = Color(0xFF6B5252),
        outline = Color(0xFFE7D4D4),
        outlineVariant = Color(0xFFE7D4D4)
    )
    AppColorPalette.EMERALD_TEAL -> lightColorScheme(
        primary = Color(0xFF00695C),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD2EFEA),
        onPrimaryContainer = Color(0xFF002923),
        secondary = Color(0xFFAFB42B),
        onSecondary = Color(0xFF1F2100),
        secondaryContainer = Color(0xFFF5F7C9),
        onSecondaryContainer = Color(0xFF323500),
        tertiary = Color(0xFF00897B),
        error = WicketRedLight,
        onError = Color.White,
        errorContainer = WicketRedContainerLight,
        onErrorContainer = Color(0xFF5A1010),
        background = Color(0xFFF2F8F7),
        onBackground = Color(0xFF0E2421),
        surface = Color(0xFFF2F8F7),
        onSurface = Color(0xFF0E2421),
        surfaceVariant = Color.White,
        onSurfaceVariant = Color(0xFF4A635F),
        outline = Color(0xFFD0E0DD),
        outlineVariant = Color(0xFFD0E0DD)
    )
}

private fun buildDarkScheme(palette: AppColorPalette) = when (palette) {
    AppColorPalette.PITCH_GREEN -> darkColorScheme(
        primary = PitchGreenDark,
        onPrimary = Color(0xFF04261B),
        primaryContainer = PitchGreenContainerDark,
        onPrimaryContainer = OnSurfaceDark,
        secondary = BoundaryAmberDark,
        onSecondary = Color(0xFF2B1C00),
        secondaryContainer = BoundaryAmberContainerDark,
        onSecondaryContainer = Color(0xFFFFE5B8),
        tertiary = PitchGreenDark,
        error = WicketRedDark,
        onError = Color(0xFF3E0A0A),
        errorContainer = WicketRedContainerDark,
        onErrorContainer = Color(0xFFFFDADA),
        background = SurfaceDark,
        onBackground = OnSurfaceDark,
        surface = SurfaceDark,
        onSurface = OnSurfaceDark,
        surfaceVariant = SurfaceCardDark,
        onSurfaceVariant = OnSurfaceMutedDark,
        outline = OutlineDark,
        outlineVariant = OutlineDark
    )
    AppColorPalette.STADIUM_BLUE -> darkColorScheme(
        primary = Color(0xFF7CB4FA),
        onPrimary = Color(0xFF06254A),
        primaryContainer = Color(0xFF143661),
        onPrimaryContainer = Color(0xFFDCEBFF),
        secondary = Color(0xFFFFCA45),
        onSecondary = Color(0xFF2B1E00),
        secondaryContainer = Color(0xFF4C3806),
        onSecondaryContainer = Color(0xFFFFECC2),
        tertiary = Color(0xFF64B5F6),
        error = WicketRedDark,
        onError = Color(0xFF3E0A0A),
        errorContainer = WicketRedContainerDark,
        onErrorContainer = Color(0xFFFFDADA),
        background = Color(0xFF0C121A),
        onBackground = Color(0xFFE1E8F2),
        surface = Color(0xFF0C121A),
        onSurface = Color(0xFFE1E8F2),
        surfaceVariant = Color(0xFF151E2B),
        onSurfaceVariant = Color(0xFF9AA8BC),
        outline = Color(0xFF2F3C4E),
        outlineVariant = Color(0xFF2F3C4E)
    )
    AppColorPalette.FLOODLIGHT_INDIGO -> darkColorScheme(
        primary = Color(0xFFB39DDB),
        onPrimary = Color(0xFF25125A),
        primaryContainer = Color(0xFF311B73),
        onPrimaryContainer = Color(0xFFECE5FF),
        secondary = Color(0xFF4DD0E1),
        onSecondary = Color(0xFF002F36),
        secondaryContainer = Color(0xFF094750),
        onSecondaryContainer = Color(0xFFD0F7FC),
        tertiary = Color(0xFF9575CD),
        error = WicketRedDark,
        onError = Color(0xFF3E0A0A),
        errorContainer = WicketRedContainerDark,
        onErrorContainer = Color(0xFFFFDADA),
        background = Color(0xFF100E1B),
        onBackground = Color(0xFFE7E4F5),
        surface = Color(0xFF100E1B),
        onSurface = Color(0xFFE7E4F5),
        surfaceVariant = Color(0xFF1B172B),
        onSurfaceVariant = Color(0xFFA7A1BE),
        outline = Color(0xFF3A3452),
        outlineVariant = Color(0xFF3A3452)
    )
    AppColorPalette.CRIMSON_TURF -> darkColorScheme(
        primary = Color(0xFFEF9A9A),
        onPrimary = Color(0xFF4A0A0A),
        primaryContainer = Color(0xFF641515),
        onPrimaryContainer = Color(0xFFFFE2E2),
        secondary = Color(0xFFFFCA45),
        onSecondary = Color(0xFF2B1E00),
        secondaryContainer = Color(0xFF4E3705),
        onSecondaryContainer = Color(0xFFFFECC2),
        tertiary = Color(0xFFE57373),
        error = WicketRedDark,
        onError = Color(0xFF3E0A0A),
        errorContainer = WicketRedContainerDark,
        onErrorContainer = Color(0xFFFFDADA),
        background = Color(0xFF190E0E),
        onBackground = Color(0xFFF3E4E4),
        surface = Color(0xFF190E0E),
        onSurface = Color(0xFFF3E4E4),
        surfaceVariant = Color(0xFF261717),
        onSurfaceVariant = Color(0xFFBCA0A0),
        outline = Color(0xFF4B3232),
        outlineVariant = Color(0xFF4B3232)
    )
    AppColorPalette.EMERALD_TEAL -> darkColorScheme(
        primary = Color(0xFF4DB6AC),
        onPrimary = Color(0xFF002923),
        primaryContainer = Color(0xFF0D443D),
        onPrimaryContainer = Color(0xFFD3F3EE),
        secondary = Color(0xFFDCE775),
        onSecondary = Color(0xFF262900),
        secondaryContainer = Color(0xFF42470B),
        onSecondaryContainer = Color(0xFFF6F9CD),
        tertiary = Color(0xFF26A69A),
        error = WicketRedDark,
        onError = Color(0xFF3E0A0A),
        errorContainer = WicketRedContainerDark,
        onErrorContainer = Color(0xFFFFDADA),
        background = Color(0xFF0B1614),
        onBackground = Color(0xFFE0ECEA),
        surface = Color(0xFF0B1614),
        onSurface = Color(0xFFE0ECEA),
        surfaceVariant = Color(0xFF132220),
        onSurfaceVariant = Color(0xFF98B0AC),
        outline = Color(0xFF2D433F),
        outlineVariant = Color(0xFF2D433F)
    )
}

val BatTrackShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun BatTrackTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    colorPalette: AppColorPalette = AppColorPalette.PITCH_GREEN,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> buildDarkScheme(colorPalette)
        else -> buildLightScheme(colorPalette)
    }

    val scoreboardHero = when {
        dynamicColor -> lerp(colorScheme.primary, Color(0xFF080D0B), 0.55f)
        darkTheme -> colorScheme.background
        else -> when (colorPalette) {
            AppColorPalette.PITCH_GREEN -> ScoreboardLight
            AppColorPalette.STADIUM_BLUE -> Color(0xFF0D2342)
            AppColorPalette.FLOODLIGHT_INDIGO -> Color(0xFF1C1042)
            AppColorPalette.CRIMSON_TURF -> Color(0xFF380C0C)
            AppColorPalette.EMERALD_TEAL -> Color(0xFF072B26)
        }
    }

    val extendedColors = if (darkTheme) {
        BatTrackExtendedColors(
            scoreboardBackground = Color(0xFF050A08),
            scoreboardBackgroundDeep = Color(0xFF020504),
            boundaryAccent = colorScheme.secondary,
            boundaryContainer = colorScheme.secondaryContainer,
            wicketDanger = WicketRedDark,
            wicketContainer = WicketRedContainerDark,
            extraChipBg = colorScheme.primaryContainer,
            mutedText = colorScheme.onSurfaceVariant,
            cardSurface = colorScheme.surfaceVariant
        )
    } else {
        BatTrackExtendedColors(
            scoreboardBackground = scoreboardHero,
            scoreboardBackgroundDeep = Color(0xFF060E0B),
            boundaryAccent = colorScheme.secondary,
            boundaryContainer = colorScheme.secondaryContainer,
            wicketDanger = WicketRedLight,
            wicketContainer = WicketRedContainerLight,
            extraChipBg = colorScheme.primaryContainer,
            mutedText = colorScheme.onSurfaceVariant,
            cardSurface = colorScheme.surfaceVariant
        )
    }

    CompositionLocalProvider(LocalBatTrackColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BatTrackTypography,
            shapes = BatTrackShapes,
            content = content
        )
    }
}
