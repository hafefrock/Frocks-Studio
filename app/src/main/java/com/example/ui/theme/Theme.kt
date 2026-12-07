package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

private val FrocksDarkColorScheme =
  darkColorScheme(
    primary = StudioCyan,
    onPrimary = StudioObsidianBg,
    primaryContainer = StudioCyanDeep,
    onPrimaryContainer = StudioCyan,
    secondary = StudioViolet,
    onSecondary = StudioObsidianBg,
    secondaryContainer = StudioVioletClip,
    onSecondaryContainer = StudioTextPrimary,
    tertiary = StudioMint,
    onTertiary = StudioObsidianBg,
    background = StudioObsidianBg,
    onBackground = StudioTextPrimary,
    surface = StudioPanelSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioPanelElevated,
    onSurfaceVariant = StudioTextSecondary,
    outline = StudioBorderLine,
    outlineVariant = StudioBorderSubtle,
    error = StudioErrorRed,
    onError = StudioObsidianBg,
  )

private val FrocksShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun FrocksStudioTheme(content: @Composable () -> Unit) {
  val config = LocalConfiguration.current
  val baseDensity = LocalDensity.current
  val widthScale = (config.screenWidthDp.toFloat() / 412f).coerceIn(0.84f, 1.0f)
  val cappedFontScale = baseDensity.fontScale.coerceIn(0.88f, 1.02f)
  val normalizedDensity =
    Density(
      density = baseDensity.density * widthScale,
      fontScale = cappedFontScale,
    )

  CompositionLocalProvider(LocalDensity provides normalizedDensity) {
    MaterialTheme(
      colorScheme = FrocksDarkColorScheme,
      typography = StudioTypography,
      shapes = FrocksShapes,
      content = content,
    )
  }
}
