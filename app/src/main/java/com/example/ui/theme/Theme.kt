package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.data.ThemePreference

@Immutable
data class GameColorTokens(
  val xColor: Color,
  val xContainer: Color,
  val oColor: Color,
  val oContainer: Color,
  val activeBoardGlow: Color,
  val freeMoveGlow: Color,
  val masterDivider: Color,
  val drawBadge: Color,
  val lastMoveHighlight: Color,
)

private val LightGameColors =
  GameColorTokens(
    xColor = LightXColor,
    xContainer = LightXContainer,
    oColor = LightOColor,
    oContainer = LightOContainer,
    activeBoardGlow = LightActiveGlow,
    freeMoveGlow = LightFreeMoveGlow,
    masterDivider = LightMasterLine,
    drawBadge = Color(0xFF64748B),
    lastMoveHighlight = Color(0x33F59E0B),
  )

private val DarkGameColors =
  GameColorTokens(
    xColor = DarkXColor,
    xContainer = DarkXContainer,
    oColor = DarkOColor,
    oContainer = DarkOContainer,
    activeBoardGlow = DarkActiveGlow,
    freeMoveGlow = DarkFreeMoveGlow,
    masterDivider = DarkMasterLine,
    drawBadge = Color(0xFF94A3B8),
    lastMoveHighlight = Color(0x38FBBF24),
  )

val LocalGameColors = staticCompositionLocalOf { DarkGameColors }

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
  )

@Composable
fun UltimateTttTheme(
  themePreference: ThemePreference = ThemePreference.SYSTEM,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val isDarkTheme =
    when (themePreference) {
      ThemePreference.SYSTEM -> isSystemInDarkTheme()
      ThemePreference.LIGHT -> false
      ThemePreference.DARK -> true
    }

  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (isDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      isDarkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  val gameColors = if (isDarkTheme) DarkGameColors else LightGameColors

  CompositionLocalProvider(LocalGameColors provides gameColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      content = content,
    )
  }
}
