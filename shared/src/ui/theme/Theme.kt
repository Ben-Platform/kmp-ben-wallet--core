package xyz.myben.wallet.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColorScheme = lightColorScheme(
    primary = BenOliveDark,
    onPrimary = Color.White,
    primaryContainer = BenOliveSoftContainer,
    onPrimaryContainer = Color(0xFF132200),
    secondary = BenOliveMedium,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3EAD7),
    onSecondaryContainer = Color(0xFF161E0B),
    tertiary = Color(0xFF735C00),
    onTertiary = Color.White,
    tertiaryContainer = BenYellowContainer,
    onTertiaryContainer = Color(0xFF231B00),
    background = BenLightBackground,
    onBackground = BenTitleInk,
    surface = BenLightSurface,
    onSurface = BenTitleInk,
    surfaceVariant = BenLightSurfaceVariant,
    onSurfaceVariant = BenBodyMuted,
    outline = BenOutlineLight
)

private val DarkColorScheme = darkColorScheme(
    primary = BenOliveLight,
    onPrimary = Color(0xFF1D3300),
    primaryContainer = BenOliveDark,
    onPrimaryContainer = BenOliveSoftContainer,
    secondary = Color(0xFFB5CC95),
    onSecondary = Color(0xFF22340C),
    secondaryContainer = Color(0xFF374B20),
    onSecondaryContainer = Color(0xFFD1E8AF),
    tertiary = BenYellowAccent,
    onTertiary = Color(0xFF3B2F00),
    tertiaryContainer = Color(0xFF554500),
    onTertiaryContainer = BenYellowContainer,
    background = BenDarkBackground,
    onBackground = BenDarkOnSurface,
    surface = BenDarkSurface,
    onSurface = BenDarkOnSurface,
    surfaceVariant = BenDarkSurfaceVariant,
    onSurfaceVariant = BenDarkMuted,
    outline = BenOutlineDark
)

val BenTypography = Typography(
    displayMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
)

@Composable
fun BenTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BenTypography,
        content = content
    )
}