package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Editorial Private-Wealth Palette — Light Mode
val ForestInk = Color(0xFF0E2A23)
val DeepEmerald = Color(0xFF134E3E)
val EmeraldAccent = Color(0xFF0E7C5B)
val WarmAlabaster = Color(0xFFF7F5F0)
val WarmSandSurface = Color(0xFFEEECE5)
val PureIvory = Color(0xFFFFFFFF)
val BrushedGold = Color(0xFFB88735)
val SoftGoldContainer = Color(0xFFF6EBD7)
val SlateMuted = Color(0xFF53635E)
val HairlineLight = Color(0xFFDFDCD3)
val GainGreenLight = Color(0xFF0D7A58)
val GainGreenBgLight = Color(0xFFE3F5EE)
val LossCrimsonLight = Color(0xFFC43E32)
val LossCrimsonBgLight = Color(0xFFFDECEB)

// Editorial Private-Wealth Palette — Dark Mode
val ObsidianCanvas = Color(0xFF0B1210)
val ObsidianCard = Color(0xFF131E1B)
val ObsidianElevated = Color(0xFF1B2B26)
val LuminousMint = Color(0xFF3FD5A7)
val DeepMintContainer = Color(0xFF123C30)
val ChampagneGoldDark = Color(0xFFE3B868)
val GoldContainerDark = Color(0xFF3A2E18)
val IvoryText = Color(0xFFF2F0EA)
val MutedSageText = Color(0xFF9EB0AA)
val HairlineDark = Color(0xFF263833)
val GainGreenDark = Color(0xFF3FD5A7)
val GainGreenBgDark = Color(0xFF113529)
val LossCrimsonDark = Color(0xFFF47266)
val LossCrimsonBgDark = Color(0xFF3E1C1A)

// Asset Class Chart Palette (7 Harmonious Editorial Tones)
val ChartStock = Color(0xFF0E7C5B)      // Emerald
val ChartEtf = Color(0xFFC49342)        // Brushed Gold
val ChartMutualFund = Color(0xFF2E6B8A) // Ocean Slate
val ChartBond = Color(0xFF5C6BC0)       // Deep Indigo
val ChartCash = Color(0xFF4D908E)       // Sage Teal
val ChartRealEstate = Color(0xFFB85D43) // Terracotta
val ChartCommodity = Color(0xFF8C6BB1)  // Muted Plum

@Immutable
data class FolioSemanticColors(
    val gain: Color,
    val gainContainer: Color,
    val loss: Color,
    val lossContainer: Color,
    val gold: Color,
    val goldContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroOnSurface: Color,
    val heroMuted: Color,
    val hairline: Color
)

val LightFolioSemanticColors = FolioSemanticColors(
    gain = GainGreenLight,
    gainContainer = GainGreenBgLight,
    loss = LossCrimsonLight,
    lossContainer = LossCrimsonBgLight,
    gold = BrushedGold,
    goldContainer = SoftGoldContainer,
    heroStart = Color(0xFF0D2B24),
    heroEnd = Color(0xFF174538),
    heroOnSurface = Color(0xFFF7F5F0),
    heroMuted = Color(0xFFB8CEC6),
    hairline = HairlineLight
)

val DarkFolioSemanticColors = FolioSemanticColors(
    gain = GainGreenDark,
    gainContainer = GainGreenBgDark,
    loss = LossCrimsonDark,
    lossContainer = LossCrimsonBgDark,
    gold = ChampagneGoldDark,
    goldContainer = GoldContainerDark,
    heroStart = Color(0xFF102C24),
    heroEnd = Color(0xFF1C473A),
    heroOnSurface = Color(0xFFF5F3ED),
    heroMuted = Color(0xFFB3C9C1),
    hairline = HairlineDark
)

val LocalFolioColors = staticCompositionLocalOf { LightFolioSemanticColors }
