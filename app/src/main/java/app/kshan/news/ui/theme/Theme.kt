package app.kshan.news.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Kshan's own palette: deep ink background with a saffron accent.
val Ink = Color(0xFF0E1116)
val InkRaised = Color(0xFF161B22)
val InkHigh = Color(0xFF1F2630)
val Saffron = Color(0xFFFF9F1C)
val Paper = Color(0xFFECEFF4)
val PaperDim = Color(0xFFA9B1BD)

private val KshanColors = darkColorScheme(
    primary = Saffron,
    onPrimary = Color(0xFF1A1100),
    secondary = Color(0xFF5CC8B0),
    onSecondary = Color(0xFF00201A),
    background = Ink,
    onBackground = Paper,
    surface = InkRaised,
    onSurface = Paper,
    surfaceVariant = InkHigh,
    onSurfaceVariant = PaperDim,
    surfaceContainer = InkRaised,
    surfaceContainerHigh = InkHigh,
    outline = Color(0xFF3A4350),
)

private val KshanType = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 29.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 25.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun KshanTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KshanColors, typography = KshanType, content = content)
}
