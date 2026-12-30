// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Sleek "OpenOdo Mobile" palette — see docs/design/visual-system.md
private val Teal = Color(0xFF2F6870)
private val TealLight = Color(0xFF8FCBD0)
private val OffWhite = Color(0xFFF7F8F7)
private val Charcoal = Color(0xFF1B1D1C)
private val SecondarySurface = Color(0xFFE3ECEC)
private val SecondaryForeground = Color(0xFF23494E)
private val MutedSurface = Color(0xFFE7EAE8)
private val MutedForeground = Color(0xFF687371)
private val AccentSurface = Color(0xFFDCEBED)
private val AccentForeground = Color(0xFF24535A)
private val Destructive = Color(0xFFB3261E)
private val Border = Color(0xFFD8DEDC)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = AccentSurface,
    onPrimaryContainer = AccentForeground,
    secondary = SecondarySurface,
    onSecondary = SecondaryForeground,
    secondaryContainer = SecondarySurface,
    onSecondaryContainer = SecondaryForeground,
    tertiary = Color(0xFF8A5A16),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF6E3C5),
    onTertiaryContainer = Color(0xFF3D2A0B),
    background = OffWhite,
    onBackground = Charcoal,
    surface = Color.White,
    onSurface = Charcoal,
    surfaceVariant = MutedSurface,
    onSurfaceVariant = MutedForeground,
    surfaceDim = Color(0xFFDCE1DF),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF2F5F4),
    surfaceContainer = Color(0xFFEDF1F0),
    surfaceContainerHigh = Color(0xFFE8EDEC),
    surfaceContainerHighest = Color(0xFFE3E8E7),
    outline = Border,
    outlineVariant = Border,
    error = Destructive,
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF2F3131),
    inverseOnSurface = Color(0xFFF0F1F0),
    inversePrimary = TealLight,
    scrim = Color.Black,
)

private val DarkColors = darkColorScheme(
    primary = TealLight,
    onPrimary = Color(0xFF00363D),
    primaryContainer = Color(0xFF23494E),
    onPrimaryContainer = AccentSurface,
    secondary = Color(0xFF2C4A4E),
    onSecondary = Color(0xFFCDE8EA),
    secondaryContainer = Color(0xFF2C4A4E),
    onSecondaryContainer = Color(0xFFCDE8EA),
    tertiary = Color(0xFFE8BE7A),
    onTertiary = Color(0xFF3F2E0F),
    tertiaryContainer = Color(0xFF5A431C),
    onTertiaryContainer = Color(0xFFFFDEA6),
    background = Color(0xFF101313),
    onBackground = Color(0xFFE0E3E2),
    surface = Color(0xFF181C1C),
    onSurface = Color(0xFFE0E3E2),
    surfaceVariant = Color(0xFF3F4948),
    onSurfaceVariant = Color(0xFFBEC9C7),
    surfaceDim = Color(0xFF101313),
    surfaceBright = Color(0xFF353C3B),
    surfaceContainerLowest = Color(0xFF0B0E0E),
    surfaceContainerLow = Color(0xFF1C2222),
    surfaceContainer = Color(0xFF202626),
    surfaceContainerHigh = Color(0xFF262D2D),
    surfaceContainerHighest = Color(0xFF2D3534),
    outline = Color(0xFF899391),
    outlineVariant = Color(0xFF3F4948),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE0E3E2),
    inverseOnSurface = Color(0xFF2F3131),
    inversePrimary = Teal,
    scrim = Color.Black,
)

private val Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val Typography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.4.sp),
)

@Composable
fun OpenodoTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = Shapes,
        typography = Typography,
        content = content,
    )
}
