package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TeleVaultDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VaultObsidian,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = IceCyan,
    secondary = CobaltBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF172C4D),
    onSecondaryContainer = Color(0xFFD6E4FF),
    tertiary = EmeraldSync,
    onTertiary = VaultObsidian,
    tertiaryContainer = Color(0xFF0A382B),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = VaultObsidian,
    onBackground = TextPrimaryDark,
    surface = VaultMidnight,
    onSurface = TextPrimaryDark,
    surfaceVariant = VaultDeepSlate,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = VaultObsidian,
    surfaceContainerLow = VaultMidnight,
    surfaceContainer = VaultDeepSlate,
    surfaceContainerHigh = VaultElevatedSlate,
    surfaceContainerHighest = Color(0xFF223C59),
    outline = VaultOutlineDark,
    outlineVariant = Color(0xFF1E344D),
    error = CoralPdf,
    onError = Color.White,
    errorContainer = Color(0xFF4C1120),
    onErrorContainer = Color(0xFFFFD9DF)
)

private val TeleVaultLightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = Color.White,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = CobaltBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDEE9FF),
    onSecondaryContainer = Color(0xFF0F2B66),
    tertiary = EmeraldSync,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    background = VaultIceBg,
    onBackground = TextPrimaryLight,
    surface = VaultIceSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = VaultIceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FBFE),
    surfaceContainer = VaultIceVariant,
    surfaceContainerHigh = Color(0xFFDCE8F4),
    surfaceContainerHighest = Color(0xFFD0E0F0),
    outline = VaultOutlineLight,
    outlineVariant = Color(0xFFDDE7F0),
    error = CoralPdf,
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E8),
    onErrorContainer = Color(0xFF6B0B21)
)

val TeleVaultShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TeleVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TeleVaultDarkColorScheme else TeleVaultLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TeleVaultTypography,
        shapes = TeleVaultShapes,
        content = content
    )
}
