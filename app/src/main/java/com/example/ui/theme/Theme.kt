package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.preferences.AppIconStyle
import com.example.data.preferences.ThemeAccentColor

@Immutable
data class TivonPalette(
    val pureBlack: Color = PureBlack,
    val surfaceBlack: Color = SurfaceBlack,
    val surfaceElevated: Color = SurfaceElevated,
    val surfaceCard: Color = SurfaceCard,
    val surfaceBorder: Color = SurfaceBorder,
    val primary: Color = AmberPrimary,
    val dark: Color = AmberDark,
    val muted: Color = AmberMuted,
    val container: Color = AmberContainer,
    val textPrimary: Color = AmberTextPrimary,
    val textSecondary: Color = AmberTextSecondary,
    val textDim: Color = AmberTextDim
)

val LocalTivonPalette = staticCompositionLocalOf { TivonPalette() }
val LocalAppIconStyle = staticCompositionLocalOf { AppIconStyle.FILLED }

object TivonTheme {
    val colors: TivonPalette
        @Composable get() = LocalTivonPalette.current

    val iconStyle: AppIconStyle
        @Composable get() = LocalAppIconStyle.current
}

fun ThemeAccentColor.toTivonPalette(): TivonPalette = TivonPalette(
    pureBlack = PureBlack,
    surfaceBlack = SurfaceBlack,
    surfaceElevated = SurfaceElevated,
    surfaceCard = Color(cardHex),
    surfaceBorder = Color(borderHex),
    primary = Color(primaryHex),
    dark = Color(darkHex),
    muted = Color(mutedHex),
    container = Color(containerHex),
    textPrimary = Color(textPrimaryHex),
    textSecondary = Color(textSecondaryHex),
    textDim = Color(textDimHex)
)

private val IpTvShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun IpTvTheme(
    accentColor: ThemeAccentColor = ThemeAccentColor.DARK_AMBER,
    iconStyle: AppIconStyle = AppIconStyle.FILLED,
    content: @Composable () -> Unit
) {
    val palette = accentColor.toTivonPalette()
    val colorScheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = palette.pureBlack,
        primaryContainer = palette.container,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.dark,
        onSecondary = palette.pureBlack,
        secondaryContainer = palette.surfaceCard,
        onSecondaryContainer = palette.textPrimary,
        tertiary = palette.muted,
        onTertiary = palette.pureBlack,
        background = palette.pureBlack,
        onBackground = palette.textPrimary,
        surface = palette.surfaceBlack,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainerLowest = palette.pureBlack,
        surfaceContainerLow = palette.surfaceBlack,
        surfaceContainer = palette.surfaceElevated,
        surfaceContainerHigh = palette.surfaceCard,
        surfaceContainerHighest = palette.container,
        outline = palette.surfaceBorder,
        outlineVariant = palette.surfaceBorder,
        error = LiveRed,
        onError = Color.White
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    CompositionLocalProvider(
        LocalTivonPalette provides palette,
        LocalAppIconStyle provides iconStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = IpTvTypography,
            shapes = IpTvShapes,
            content = content
        )
    }
}
