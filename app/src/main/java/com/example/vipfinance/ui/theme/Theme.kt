package com.example.vipfinance.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.VipStyles

data class VipThemeMeta(
    val key: String,
    val title: String,
    val subtitle: String,
    val swatchPrimary: Color,
    val swatchSecondary: Color,
    val swatchBg: Color
)

val vipThemeCatalog = listOf(
    VipThemeMeta(VipStyles.GOLD, "Graphite Gold", "Графит и золото", Color(0xFFD9B86C), Color(0xFFB8A58C), Color(0xFF111116)),
    VipThemeMeta(VipStyles.SAPPHIRE, "Royal Sapphire", "Сапфир и серебро", Color(0xFF65CBFF), Color(0xFFD1DFF2), Color(0xFF07152D)),
    VipThemeMeta(VipStyles.CARBON, "Titanium Carbon", "Титан и карбон", Color(0xFF79DFFF), Color(0xFFB5C4D0), Color(0xFF10161B))
)

private val ObsidianLight = lightColorScheme(
    primary = Color(0xFF9A7520),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF4E7C8),
    onPrimaryContainer = Color(0xFF2A1E04),
    secondary = Color(0xFF6B6559),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAE5DC),
    onSecondaryContainer = Color(0xFF1E1C18),
    tertiary = Color(0xFF1E846B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD4F0E7),
    onTertiaryContainer = Color(0xFF06261D),
    background = Color(0xFFF7F4EE),
    onBackground = Color(0xFF141311),
    surface = Color(0xFFFFFEFA),
    onSurface = Color(0xFF141311),
    surfaceVariant = Color(0xFFEEEAE1),
    onSurfaceVariant = Color(0xFF5D574C),
    outline = Color(0xFFC9C0B0),
    outlineVariant = Color(0xFFE2DBD0),
    error = Color(0xFFC4454A),
    onError = Color.White,
    errorContainer = Color(0xFFFBE5E6),
    onErrorContainer = Color(0xFF520D10)
)

// Strict 4-Color Luxury System:
// 1. Obsidian Carbon (#09090E / #13121B / #1C1B27)
// 2. Champagne Gold (#D9B86C)
// 3. Warm Ivory & Stone (#F4EFE6 / #A09A90)
// 4. Semantic Money Polarity ONLY: Muted Mint (#62D4B8) / Muted Coral (#E56B6F)
private val ObsidianDark = darkColorScheme(
    primary = Color(0xFFD9B86C),
    onPrimary = Color(0xFF181204),
    primaryContainer = Color(0xFF2D2515),
    onPrimaryContainer = Color(0xFFF5E0A8),
    secondary = Color(0xFFC7BCA6),
    onSecondary = Color(0xFF1A1712),
    secondaryContainer = Color(0xFF22202B),
    onSecondaryContainer = Color(0xFFEAE4D8),
    tertiary = Color(0xFF62D4B8),
    onTertiary = Color(0xFF04261E),
    tertiaryContainer = Color(0xFF123029),
    onTertiaryContainer = Color(0xFFBDF5E6),
    background = Color(0xFF09090E),
    onBackground = Color(0xFFF4EFE6),
    surface = Color(0xFF13121B),
    onSurface = Color(0xFFF4EFE6),
    surfaceVariant = Color(0xFF1C1B27),
    onSurfaceVariant = Color(0xFFA09A90),
    outline = Color(0xFF3E3830),
    outlineVariant = Color(0xFF262433),
    error = Color(0xFFE56B6F),
    onError = Color(0xFF2B0708),
    errorContainer = Color(0xFF34181C),
    onErrorContainer = Color(0xFFFFD6D8)
)

private val SapphireLight = lightColorScheme(
    primary = Color(0xFF2B5CD9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF081B4D),
    secondary = Color(0xFF197DA3),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0EEFA),
    onSecondaryContainer = Color(0xFF052633),
    tertiary = Color(0xFF6B5CE6),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE7E2FF),
    onTertiaryContainer = Color(0xFF1E135C),
    background = Color(0xFFF3F6FB),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE5ECF6),
    onSurfaceVariant = Color(0xFF4B586E),
    outline = Color(0xFFADB9CC),
    outlineVariant = Color(0xFFD5DFEE),
    error = Color(0xFFC43B3B),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF590D0D)
)

private val SapphireDark = darkColorScheme(
    primary = Color(0xFF69CFFF), onPrimary = Color(0xFF06223E),
    primaryContainer = Color(0xFF123465), onPrimaryContainer = Color(0xFFD6EEFF),
    secondary = Color(0xFFB6D1F8), onSecondary = Color(0xFF102E4D),
    secondaryContainer = Color(0xFF173458), onSecondaryContainer = Color(0xFFE0EEFF),
    tertiary = Color(0xFF77E7D6), onTertiary = Color(0xFF042C29),
    tertiaryContainer = Color(0xFF153F41), onTertiaryContainer = Color(0xFFC9F9EF),
    background = Color(0xFF050F22), onBackground = Color(0xFFF0F5FF),
    surface = Color(0xFF0D203C), onSurface = Color(0xFFF0F5FF),
    surfaceVariant = Color(0xFF142E50), onSurfaceVariant = Color(0xFFB0C7E4),
    outline = Color(0xFF41628D), outlineVariant = Color(0xFF243E62),
    error = Color(0xFFFF9DA9), onError = Color(0xFF410D19),
    errorContainer = Color(0xFF4A2030), onErrorContainer = Color(0xFFFFDCE1)
)

private val PlatinumLight = lightColorScheme(
    primary = Color(0xFF335878),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E8F7),
    onPrimaryContainer = Color(0xFF0B1E2E),
    secondary = Color(0xFF5A6673),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E7ED),
    onSecondaryContainer = Color(0xFF192129),
    tertiary = Color(0xFF6B5B8E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEAE2F7),
    onTertiaryContainer = Color(0xFF23163B),
    background = Color(0xFFF3F5F8),
    onBackground = Color(0xFF151B22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF151B22),
    surfaceVariant = Color(0xFFE5EAF0),
    onSurfaceVariant = Color(0xFF4B5560),
    outline = Color(0xFFAEB8C2),
    outlineVariant = Color(0xFFD6DDE5),
    error = Color(0xFFC43B3B),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF590D0D)
)

private val PlatinumDark = darkColorScheme(
    primary = Color(0xFF79DFFF), onPrimary = Color(0xFF07232D),
    primaryContainer = Color(0xFF1E3542), onPrimaryContainer = Color(0xFFD5F5FF),
    secondary = Color(0xFFC4CFDA), onSecondary = Color(0xFF1D2831),
    secondaryContainer = Color(0xFF2C3943), onSecondaryContainer = Color(0xFFE6EDF3),
    tertiary = Color(0xFF83E2D3), onTertiary = Color(0xFF062F2B),
    tertiaryContainer = Color(0xFF20423E), onTertiaryContainer = Color(0xFFCBF8EF),
    background = Color(0xFF0A0E12), onBackground = Color(0xFFF1F5F7),
    surface = Color(0xFF171F26), onSurface = Color(0xFFF1F5F7),
    surfaceVariant = Color(0xFF27313A), onSurfaceVariant = Color(0xFFB7C4CF),
    outline = Color(0xFF465761), outlineVariant = Color(0xFF30404A),
    error = Color(0xFFFF9DA9), onError = Color(0xFF410D19),
    errorContainer = Color(0xFF46262F), onErrorContainer = Color(0xFFFFDCE1)
)

private val VipShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

private val VipTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 35.sp, lineHeight = 41.sp, letterSpacing = (-0.6).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.25).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.25.sp)
)

@Composable
fun VIPFinanceTheme(
    theme: String = "system",
    style: String = VipStyles.GOLD,
    content: @Composable () -> Unit
) {
    val dark = when (theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    val key = VipStyles.normalize(style)
    val colors = when (key) {
        VipStyles.SAPPHIRE -> if (dark) SapphireDark else SapphireLight
        VipStyles.CARBON -> if (dark) PlatinumDark else PlatinumLight
        else -> if (dark) ObsidianDark else ObsidianLight
    }
    val typography = if (key == VipStyles.CARBON) VipTypography else VipTypography.copy(
        displaySmall = VipTypography.displaySmall.copy(fontFamily = FontFamily.Serif),
        headlineLarge = VipTypography.headlineLarge.copy(fontFamily = FontFamily.Serif)
    )
    CompositionLocalProvider(LocalVipFinish provides vipFinishFor(key)) {
        MaterialTheme(
            colorScheme = colors,
            typography = typography,
            shapes = VipShapes,
            content = content
        )
    }
}
