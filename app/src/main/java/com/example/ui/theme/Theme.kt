package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DeepBotanicalPrimary,
    onPrimary = OnBotanicalPrimary,
    secondary = LightApricotPillText,
    onSecondary = PureAuraSurface,
    secondaryContainer = LightApricotPillContainer,
    onSecondaryContainer = LightApricotPillText,
    background = MistCanvasBackground,
    onBackground = SoftInkText,
    surface = PureAuraSurface,
    onSurface = SoftInkText,
    surfaceVariant = SoftCloudSurfaceVariant,
    onSurfaceVariant = MutedPewterText,
    outline = WhisperOutline,
    outlineVariant = WhisperOutline,
    error = LightConcernText,
    onError = PureAuraSurface,
    errorContainer = LightConcernContainer,
    onErrorContainer = LightConcernText,
    inverseSurface = SoftInkText,
    inverseOnSurface = MistCanvasBackground
)

private val DarkColorScheme = darkColorScheme(
    primary = NightBotanicalPrimary,
    onPrimary = OnNightBotanicalPrimary,
    secondary = DarkApricotPillText,
    onSecondary = NightMistBackground,
    secondaryContainer = DarkApricotPillContainer,
    onSecondaryContainer = DarkApricotPillText,
    background = NightMistBackground,
    onBackground = WarmCloudInk,
    surface = NightAuraSurface,
    onSurface = WarmCloudInk,
    surfaceVariant = NightCloudSurfaceVariant,
    onSurfaceVariant = NightMutedPewter,
    outline = NightWhisperOutline,
    outlineVariant = NightWhisperOutline,
    error = DarkConcernText,
    onError = NightMistBackground,
    errorContainer = DarkConcernContainer,
    onErrorContainer = DarkConcernText,
    inverseSurface = WarmCloudInk,
    inverseOnSurface = NightMistBackground
)

private val FelineShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

val LocalAuraColors = staticCompositionLocalOf { LightAuraWellnessColors }

object FelineAuraTheme {
    val colors: AuraWellnessColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAuraColors.current
}

@Composable
fun FelineSenseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val auraColors = if (darkTheme) DarkAuraWellnessColors else LightAuraWellnessColors

    CompositionLocalProvider(LocalAuraColors provides auraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FelineTypography,
            shapes = FelineShapes,
            content = content
        )
    }
}
