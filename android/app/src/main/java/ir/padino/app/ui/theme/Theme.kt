package ir.padino.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import ir.padino.app.R

val PadinoNavy = Color(0xFF101C32)
val PadinoGreen = Color(0xFF18B981)
val PadinoGold = Color(0xFFF4C95D)
val PadinoBackground = Color(0xFFF5F7FA)
val PadinoMuted = Color(0xFF748094)
val PadinoBorder = Color(0xFFE6EAF0)
val PadinoWhite = Color(0xFFFFFFFF)
val PadinoRed = Color(0xFFD94B58)

private val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn, FontWeight.Normal)
)

private val BaseTypography = Typography()
private val PadinoTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = Vazirmatn),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = Vazirmatn),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = Vazirmatn),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = Vazirmatn),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = Vazirmatn),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = Vazirmatn),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = Vazirmatn),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = Vazirmatn),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = Vazirmatn),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = Vazirmatn),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = Vazirmatn),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = Vazirmatn),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = Vazirmatn),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = Vazirmatn),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = Vazirmatn)
)

@Composable
fun PadinoTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = PadinoGreen,
        onPrimary = PadinoWhite,
        secondary = PadinoGold,
        onSecondary = PadinoNavy,
        background = PadinoBackground,
        onBackground = PadinoNavy,
        surface = PadinoWhite,
        onSurface = PadinoNavy,
        surfaceVariant = Color(0xFFEDF1F5),
        onSurfaceVariant = PadinoMuted,
        error = PadinoRed,
        onError = PadinoWhite
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colors,
            typography = PadinoTypography,
            content = content
        )
    }
}
