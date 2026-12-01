package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private val FolioLightColorScheme = lightColorScheme(
    primary = DeepEmerald,
    onPrimary = PureIvory,
    primaryContainer = ColorTokens.lightPrimaryContainer,
    onPrimaryContainer = ForestInk,
    secondary = BrushedGold,
    onSecondary = PureIvory,
    secondaryContainer = SoftGoldContainer,
    onSecondaryContainer = ForestInk,
    tertiary = EmeraldAccent,
    onTertiary = PureIvory,
    background = WarmAlabaster,
    onBackground = ForestInk,
    surface = PureIvory,
    onSurface = ForestInk,
    surfaceVariant = WarmSandSurface,
    onSurfaceVariant = SlateMuted,
    outline = HairlineLight,
    outlineVariant = HairlineLight,
    error = LossCrimsonLight,
    onError = PureIvory,
    errorContainer = LossCrimsonBgLight,
    onErrorContainer = LossCrimsonLight
)

private val FolioDarkColorScheme = darkColorScheme(
    primary = LuminousMint,
    onPrimary = ObsidianCanvas,
    primaryContainer = DeepMintContainer,
    onPrimaryContainer = IvoryText,
    secondary = ChampagneGoldDark,
    onSecondary = ObsidianCanvas,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = ChampagneGoldDark,
    tertiary = LuminousMint,
    onTertiary = ObsidianCanvas,
    background = ObsidianCanvas,
    onBackground = IvoryText,
    surface = ObsidianCard,
    onSurface = IvoryText,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = MutedSageText,
    outline = HairlineDark,
    outlineVariant = HairlineDark,
    error = LossCrimsonDark,
    onError = ObsidianCanvas,
    errorContainer = LossCrimsonBgDark,
    onErrorContainer = LossCrimsonDark
)

private object ColorTokens {
    val lightPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD6ECE3)
}

val FolioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FolioTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FolioDarkColorScheme else FolioLightColorScheme
    val semanticColors = if (darkTheme) DarkFolioSemanticColors else LightFolioSemanticColors

    CompositionLocalProvider(LocalFolioColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FolioTypography,
            shapes = FolioShapes,
            content = content
        )
    }
}
