package dev.rafaelpalvador.protonphotosclone.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColors = darkColorScheme(
    primary = ProtonPalette.Primary,
    onPrimary = ProtonPalette.OnPrimary,
    primaryContainer = ProtonPalette.PrimaryContainerDark,
    onPrimaryContainer = ProtonPalette.OnPrimaryContainerDark,
    secondary = ProtonPalette.PrimaryLight,
    onSecondary = ProtonPalette.BackgroundDeep,
    background = ProtonPalette.BackgroundDark,
    onBackground = ProtonPalette.OnBackgroundDark,
    surface = ProtonPalette.SurfaceDark,
    onSurface = ProtonPalette.OnSurfaceDark,
    surfaceVariant = ProtonPalette.SurfaceVariantDark,
    onSurfaceVariant = ProtonPalette.OnSurfaceVariantDark,
    surfaceContainer = ProtonPalette.SurfaceContainerDark,
    surfaceContainerHigh = ProtonPalette.SurfaceDark,
    surfaceContainerHighest = ProtonPalette.SurfaceVariantDark,
    outline = ProtonPalette.OutlineDark,
    outlineVariant = ProtonPalette.OutlineVariantDark,
    error = ProtonPalette.Error,
    onError = ProtonPalette.OnError,
    errorContainer = ProtonPalette.ErrorContainerDark,
    onErrorContainer = ProtonPalette.OnErrorContainerDark,
    scrim = ProtonPalette.Scrim
)

private val LightColors = lightColorScheme(
    primary = ProtonPalette.Primary,
    onPrimary = ProtonPalette.OnPrimary,
    primaryContainer = ProtonPalette.PrimaryContainerLight,
    onPrimaryContainer = ProtonPalette.OnPrimaryContainerLight,
    secondary = ProtonPalette.PrimaryDark,
    onSecondary = ProtonPalette.OnPrimary,
    background = ProtonPalette.BackgroundLight,
    onBackground = ProtonPalette.OnBackgroundLight,
    surface = ProtonPalette.SurfaceLight,
    onSurface = ProtonPalette.OnSurfaceLight,
    surfaceVariant = ProtonPalette.SurfaceVariantLight,
    onSurfaceVariant = ProtonPalette.OnSurfaceVariantLight,
    surfaceContainer = ProtonPalette.SurfaceContainerLight,
    surfaceContainerHigh = ProtonPalette.SurfaceVariantLight,
    surfaceContainerHighest = ProtonPalette.SurfaceVariantLight,
    outline = ProtonPalette.OutlineLight,
    outlineVariant = ProtonPalette.OutlineVariantLight,
    error = ProtonPalette.Error,
    scrim = ProtonPalette.Scrim
)

/**
 * Tema do app. Sem cores dinâmicas de propósito: a identidade Proton
 * é fixa e trocável num lugar só (Color.kt / Type.kt / Shape.kt).
 */
@Composable
fun ProtonPhotosCloneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.background.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = colors,
        typography = ProtonTypography,
        shapes = ProtonShapes,
        content = content
    )
}
