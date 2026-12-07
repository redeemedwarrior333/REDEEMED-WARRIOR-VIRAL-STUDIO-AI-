package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ColorMutedLight = Color(0xFF6B5662)

private val WarriorDarkColorScheme = darkColorScheme(
    primary = HotPink,
    onPrimary = WarmIvory,
    primaryContainer = DeepMagenta,
    onPrimaryContainer = SoftChampagne,
    secondary = ChampagneGold,
    onSecondary = ObsidianBlack,
    secondaryContainer = DarkMagenta,
    onSecondaryContainer = WarmIvory,
    tertiary = HotPinkGlow,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = WarmIvory,
    surface = VelvetDark,
    onSurface = WarmIvory,
    surfaceVariant = VelvetCard,
    onSurfaceVariant = MutedMauve,
    surfaceContainer = VelvetCard,
    surfaceContainerHigh = VelvetCardElevated,
    outline = PlumOutline,
    outlineVariant = DeepMagenta.copy(alpha = 0.45f),
    error = ErrorCrimson,
    onError = WarmIvory
)

private val WarriorLightColorScheme = lightColorScheme(
    primary = DeepMagenta,
    onPrimary = WarmIvory,
    primaryContainer = HotPink.copy(alpha = 0.14f),
    onPrimaryContainer = DarkMagenta,
    secondary = ChampagneGold,
    onSecondary = ObsidianBlack,
    secondaryContainer = SoftChampagne,
    onSecondaryContainer = CharcoalText,
    tertiary = HotPink,
    onTertiary = WarmIvory,
    background = WarmIvory,
    onBackground = CharcoalText,
    surface = WarmIvory,
    onSurface = CharcoalText,
    surfaceVariant = SoftIvoryCard,
    onSurfaceVariant = ColorMutedLight,
    surfaceContainer = SoftIvoryCard,
    surfaceContainerHigh = SoftChampagne.copy(alpha = 0.55f),
    outline = IvoryOutline,
    error = ErrorCrimson,
    onError = WarmIvory
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WarriorStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) WarriorDarkColorScheme else WarriorLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
