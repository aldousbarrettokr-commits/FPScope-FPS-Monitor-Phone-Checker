package com.example.ui.theme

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemePreference {
  AMOLED_DARK,
  LIGHT,
  SYSTEM,
}

data class SemanticStatusColors(
  val pass: Color,
  val warn: Color,
  val fail: Color,
  val muted: Color,
  val cardBorder: Color,
  val elevatedCard: Color,
)

val LocalSemanticColors =
  staticCompositionLocalOf {
    SemanticStatusColors(
      pass = StatusPass,
      warn = StatusWarn,
      fail = StatusFail,
      muted = StatusMuted,
      cardBorder = DarkOutline,
      elevatedCard = DarkSurfaceElevated,
    )
  }

private val AmoledDarkColorScheme =
  darkColorScheme(
    primary = UtilityGreen,
    onPrimary = Color(0xFF04210F),
    primaryContainer = UtilityGreenDarkContainer,
    onPrimaryContainer = UtilityGreen,
    secondary = IndicatorCyan,
    onSecondary = Color(0xFF052026),
    secondaryContainer = IndicatorCyanContainer,
    onSecondaryContainer = IndicatorCyan,
    tertiary = StatusWarn,
    onTertiary = Color(0xFF291800),
    background = AmoledBlack,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkCardSurface,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1C1C20),
    error = StatusFail,
    onError = Color.White,
  )

private val CleanLightColorScheme =
  lightColorScheme(
    primary = UtilityGreenDark,
    onPrimary = Color.White,
    primaryContainer = UtilityGreenLightContainer,
    onPrimaryContainer = Color(0xFF14532D),
    secondary = IndicatorCyanDark,
    onSecondary = Color.White,
    secondaryContainer = IndicatorCyanLightContainer,
    onSecondaryContainer = Color(0xFF164E63),
    tertiary = StatusWarnDark,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightCardSurface,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFF1F5F9),
    error = StatusFailDark,
    onError = Color.White,
  )

private val AppShapes =
  Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp),
  )

@Composable
fun FPScopeTheme(
  themePreference: ThemePreference = ThemePreference.AMOLED_DARK,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themePreference) {
      ThemePreference.AMOLED_DARK -> true
      ThemePreference.LIGHT -> false
      ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

  val colorScheme = if (useDark) AmoledDarkColorScheme else CleanLightColorScheme
  val semanticColors =
    if (useDark) {
      SemanticStatusColors(
        pass = StatusPass,
        warn = StatusWarn,
        fail = StatusFail,
        muted = StatusMuted,
        cardBorder = DarkOutline,
        elevatedCard = DarkSurfaceElevated,
      )
    } else {
      SemanticStatusColors(
        pass = StatusPassDark,
        warn = StatusWarnDark,
        fail = StatusFailDark,
        muted = StatusMuted,
        cardBorder = LightOutline,
        elevatedCard = Color(0xFFF1F5F9),
      )
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).apply {
          isAppearanceLightStatusBars = !useDark
          isAppearanceLightNavigationBars = !useDark
        }
      }
    }
  }

  CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      shapes = AppShapes,
      content = content,
    )
  }
}
