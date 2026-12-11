package com.example.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

// Official ALVORAZ 8-Color Luxury Palette
val AlvorazPineGreen = Color(0xFF173B2F)
val AlvorazAntiqueGold = Color(0xFFB89562)
val AlvorazParchmentCream = Color(0xFFF6F1E7)
val AlvorazEspressoBrown = Color(0xFF3B3028)
val AlvorazWarmStone = Color(0xFFD9CDBB)
val AlvorazTerracotta = Color(0xFFB97858)
val AlvorazMutedSage = Color(0xFF89947B)
val AlvorazSlateGrey = Color(0xFF777F89)

// Light Mode Luxury Palette
val LightBg = Color(0xFFF6F1E7)
val LightContent = Color(0xFFFFFDF9)
val LightPrimaryText = Color(0xFF3B3028)
val LightSidebar = Color(0xFF3B3028)
val LightSelectedNav = Color(0xFF173B2F)
val LightPrimaryButton = Color(0xFF173B2F)
val LightGoldAccent = Color(0xFFB89562)
val LightSecondaryCard = Color(0xFFD9CDBB)
val LightFoodCategory = Color(0xFFB97858)
val LightBorder = Color(0xFFE5DCCE)

// Warm Luxury Dark Mode Palette
val DarkBg = Color(0xFF191A18)
val DarkSecondaryBg = Color(0xFF22231F)
val DarkCardBg = Color(0xFF2B2A25)
val DarkElevatedSurface = Color(0xFF34332D)
val DarkPrimaryText = Color(0xFFF6F1E7)
val DarkSecondaryText = Color(0xFFC5BBAA)
val DarkPrimaryAccent = Color(0xFF91A88D)
val DarkGoldAccent = Color(0xFFD5B47D)
val DarkTerracottaAccent = Color(0xFFCC8B6B)
val DarkSageAccent = Color(0xFFA0AA91)
val DarkBorder = Color(0xFF444139)

enum class ThemeModeOption {
  LIGHT,
  DARK,
  SYSTEM
}

object AlvorazThemeManager {
  var themeMode by mutableStateOf(ThemeModeOption.LIGHT)

  fun changeThemeMode(mode: ThemeModeOption) {
    themeMode = mode
  }
}

// Backward compatibility tokens
val AlvorazPrimaryForest = AlvorazPineGreen
val AlvorazChampagneGold = AlvorazAntiqueGold
val AlvorazWarmIvory = AlvorazParchmentCream
val AlvorazSoftSand = AlvorazWarmStone
val AlvorazOliveGreen = AlvorazMutedSage
val AlvorazCharcoal = AlvorazEspressoBrown

val ElvoraPrimary = AlvorazPineGreen
val ElvoraPrimaryDark = AlvorazTerracotta
val ElvoraCharcoal = AlvorazEspressoBrown
val ElvoraSurfaceLight = AlvorazParchmentCream
val ElvoraBackgroundLight = AlvorazParchmentCream
val ElvoraGrayText = AlvorazSlateGrey
val ElvoraBorderColor = AlvorazWarmStone

val ElvoraGreen = AlvorazMutedSage
val ElvoraBlue = AlvorazSlateGrey
val ElvoraYellow = AlvorazAntiqueGold
val ElvoraPurple = AlvorazTerracotta
val ElvoraCream = AlvorazParchmentCream
val ElvoraForest = AlvorazPineGreen
val ElvoraGold = AlvorazAntiqueGold
val ElvoraTerracotta = AlvorazTerracotta
val ElvoraSage = AlvorazMutedSage
