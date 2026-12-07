package com.jyotirmoyb.loan.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.jyotirmoyb.loan.data.UserPreferences

enum class AppThemeMode { SYSTEM, LIGHT, DARK }

val LocalIsDarkTheme = staticCompositionLocalOf { false }

internal val LightColors = lightColorScheme(
    primary = SageGreenDark,
    onPrimary = Color.White,
    primaryContainer = SageContainerLight,
    onPrimaryContainer = SageGreenDark,
    secondary = TealPrimaryDark,
    onSecondary = Color.White,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = TealPrimaryDark,
    tertiary = InterestAmber,
    onTertiary = Color.White,
    tertiaryContainer = SoftAmberTile,
    onTertiaryContainer = Color(0xFF8A4209),
    background = SurfaceTintLight,
    onBackground = TextPrimaryLight,
    surface = CardLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = WarmIvoryTile,
    onSurfaceVariant = TextSecondaryLight,
    outline = CardBorderLight,
    outlineVariant = Color(0xFFE6E2D6),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedBg,
    onErrorContainer = Color(0xFF7F1D1D)
)

internal val DarkColors = darkColorScheme(
    primary = SageGreenLight,
    onPrimary = Color(0xFF102A11),
    primaryContainer = SageContainerDark,
    onPrimaryContainer = Color(0xFFD2ECD1),
    secondary = TealPrimaryLight,
    onSecondary = Color(0xFF003730),
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = Color(0xFFB5F5EA),
    tertiary = InterestAmberLight,
    onTertiary = Color(0xFF422006),
    tertiaryContainer = Color(0xFF4B3012),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = SurfaceDark,
    onBackground = TextPrimaryDark,
    surface = CardDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateNavySurface,
    onSurfaceVariant = TextSecondaryDark,
    outline = CardBorderDark,
    outlineVariant = Color(0xFF283328),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFECACA)
)

val LoanJBShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LoanJBTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    useDynamicColor: Boolean = false,
    fontScale: Float = UserPreferences.DEFAULT_FONT_SCALE,
    uiScale: Float = UserPreferences.DEFAULT_UI_SCALE,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val resolvedColorScheme = if (useDynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        if (useDark) {
            androidx.compose.material3.dynamicDarkColorScheme(context)
        } else {
            androidx.compose.material3.dynamicLightColorScheme(context)
        }
    } else {
        if (useDark) DarkColors else LightColors
    }

    val safeUiScale = uiScale.coerceIn(UserPreferences.MIN_UI_SCALE, UserPreferences.MAX_UI_SCALE)
    val safeFontScale = fontScale.coerceIn(UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE)
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, safeUiScale, safeFontScale) {
        Density(
            density = baseDensity.density * safeUiScale,
            fontScale = baseDensity.fontScale * (safeFontScale / safeUiScale)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(
        LocalIsDarkTheme provides useDark,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = resolvedColorScheme,
            typography = LoanJBTypography,
            shapes = LoanJBShapes,
            content = content
        )
    }
}
