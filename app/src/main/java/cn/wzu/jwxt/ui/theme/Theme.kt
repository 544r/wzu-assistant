package cn.wzu.jwxt.ui.theme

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

// Brand — 深蓝 + 青绿点缀
val BrandBlue = Color(0xFF0B57D0)
val BrandBlueDark = Color(0xFF1B6EF3)
val BrandTeal = Color(0xFF0F9B8E)
val BrandSurface = Color(0xFFF4F6FB)
val BrandCard = Color(0xFFFFFFFF)
val BrandInk = Color(0xFF12151C)
val BrandMuted = Color(0xFF5F6B7A)

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E3FF),
    onPrimaryContainer = Color(0xFF001B3F),
    secondary = BrandTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2F0E8),
    onSecondaryContainer = Color(0xFF00201C),
    tertiary = Color(0xFF7B4DFF),
    background = BrandSurface,
    onBackground = BrandInk,
    surface = BrandCard,
    onSurface = BrandInk,
    surfaceVariant = Color(0xFFE8EDF5),
    onSurfaceVariant = BrandMuted,
    outline = Color(0xFFC5CDD8),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF002E6B),
    primaryContainer = Color(0xFF004493),
    onPrimaryContainer = Color(0xFFD7E3FF),
    secondary = Color(0xFF6FD8CC),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF005048),
    onSecondaryContainer = Color(0xFFB2F0E8),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE4E7ED),
    surface = Color(0xFF171B22),
    onSurface = Color(0xFFE4E7ED),
    surfaceVariant = Color(0xFF2A303A),
    onSurfaceVariant = Color(0xFFB0B8C4),
    outline = Color(0xFF4A5260),
    error = Color(0xFFFFB4AB),
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** 课表色块（浅色、饱和适中） */
val SchedulePalette = listOf(
    Color(0xFFBBDEFB),
    Color(0xFFC8E6C9),
    Color(0xFFFFE0B2),
    Color(0xFFF8BBD0),
    Color(0xFFD1C4E9),
    Color(0xFFB2EBF2),
    Color(0xFFFFF9C4),
    Color(0xFFDCEDC8),
    Color(0xFFFFCCBC),
    Color(0xFFB3E5FC),
)

@Composable
fun WzuJwxtTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
