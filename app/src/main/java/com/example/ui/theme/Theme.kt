package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun ElvoraTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val mode = AlvorazThemeManager.themeMode
  val isDark = when (mode) {
    ThemeModeOption.LIGHT -> false
    ThemeModeOption.DARK -> true
    ThemeModeOption.SYSTEM -> darkTheme
  }

  val colorScheme = if (isDark) {
    darkColorScheme(
      primary = DarkGoldAccent,
      onPrimary = DarkBg,
      secondary = DarkTerracottaAccent,
      onSecondary = DarkPrimaryText,
      background = DarkBg,
      surface = DarkCardBg,
      onBackground = DarkPrimaryText,
      onSurface = DarkPrimaryText,
      outline = DarkBorder,
      primaryContainer = DarkElevatedSurface,
      onPrimaryContainer = DarkPrimaryText
    )
  } else {
    lightColorScheme(
      primary = LightPrimaryButton,
      onPrimary = LightBg,
      secondary = LightFoodCategory,
      onSecondary = LightBg,
      background = LightBg,
      surface = LightContent,
      onBackground = LightPrimaryText,
      onSurface = LightPrimaryText,
      outline = LightBorder,
      primaryContainer = LightSecondaryCard,
      onPrimaryContainer = LightPrimaryText
    )
  }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  ElvoraTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
}
