package com.example.vipfinance.ui.theme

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

data class VipThemeMeta(
    val key: String,
    val title: String,
    val subtitle: String,
    val swatchPrimary: Color,
    val swatchSecondary: Color,
    val swatchBg: Color
)

val vipThemeCatalog = listOf(
    VipThemeMeta("obsidian", "Чёрное золото", "Обсидиан и шампань", Color(0xFFD9B85B), Color(0xFF8C7335), Color(0xFF0A0C12)),
    VipThemeMeta("sapphire", "Сапфир", "Приват синий", Color(0xFF5B8CFF), Color(0xFF4CC9F0), Color(0xFF09101E)),
    VipThemeMeta("emerald", "Изумруд", "Швейцарский банк", Color(0xFF34C796), Color(0xFFD4AF37), Color(0xFF081410)),
    VipThemeMeta("platinum", "Платина", "Титан и графит", Color(0xFF88A9C8), Color(0xFF6B7B8C), Color(0xFF0D1117)),
    VipThemeMeta("midnight", "Midnight", "Глубокий аметист", Color(0xFF9C84FF), Color(0xFF4DD0E1), Color(0xFF0C0A18)),
    VipThemeMeta("royal", "Королевский", "Фиолет и золото", Color(0xFFB594FF), Color(0xFFE5BE5A), Color(0xFF0E0A16)),
    VipThemeMeta("rose", "Розовое золото", "Бордо и жемчуг", Color(0xFFE07A9F), Color(0xFF5ABCB6), Color(0xFF140C10))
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
    primary = Color(0xFF7CA7FF),
    onPrimary = Color(0xFF061B4A),
    primaryContainer = Color(0xFF172D5E),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFF64CEF5),
    onSecondary = Color(0xFF032838),
    secondaryContainer = Color(0xFF12364A),
    onSecondaryContainer = Color(0xFFCFEFFF),
    tertiary = Color(0xFFB5A3FF),
    onTertiary = Color(0xFF22135E),
    tertiaryContainer = Color(0xFF2F2366),
    onTertiaryContainer = Color(0xFFE8E2FF),
    background = Color(0xFF070C16),
    onBackground = Color(0xFFECF1FA),
    surface = Color(0xFF101829),
    onSurface = Color(0xFFECF1FA),
    surfaceVariant = Color(0xFF1A253D),
    onSurfaceVariant = Color(0xFFA4B4CC),
    outline = Color(0xFF334361),
    outlineVariant = Color(0xFF23304A),
    error = Color(0xFFFF7575),
    onError = Color(0xFF2B0505),
    errorContainer = Color(0xFF3D171B),
    onErrorContainer = Color(0xFFFFD6D6)
)

private val EmeraldLight = lightColorScheme(
    primary = Color(0xFF0F7A5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF2E5),
    onPrimaryContainer = Color(0xFF022419),
    secondary = Color(0xFF46695B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7EAE1),
    onSecondaryContainer = Color(0xFF112119),
    tertiary = Color(0xFF9C7820),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF7E8BD),
    onTertiaryContainer = Color(0xFF2B1F00),
    background = Color(0xFFF2F8F5),
    onBackground = Color(0xFF111C17),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111C17),
    surfaceVariant = Color(0xFFE1ECE6),
    onSurfaceVariant = Color(0xFF45544C),
    outline = Color(0xFFAABCB2),
    outlineVariant = Color(0xFFD0DFD7),
    error = Color(0xFFC43B3B),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF590D0D)
)

private val EmeraldDark = darkColorScheme(
    primary = Color(0xFF4FD9A7),
    onPrimary = Color(0xFF022B1D),
    primaryContainer = Color(0xFF0E3D2E),
    onPrimaryContainer = Color(0xFFB5F7DF),
    secondary = Color(0xFF9BC7B4),
    onSecondary = Color(0xFF122B21),
    secondaryContainer = Color(0xFF1F382E),
    onSecondaryContainer = Color(0xFFD4ECE1),
    tertiary = Color(0xFFE5C466),
    onTertiary = Color(0xFF2B2002),
    tertiaryContainer = Color(0xFF3D300C),
    onTertiaryContainer = Color(0xFFFCE8AC),
    background = Color(0xFF06100C),
    onBackground = Color(0xFFE8F3EE),
    surface = Color(0xFF0E1C16),
    onSurface = Color(0xFFE8F3EE),
    surfaceVariant = Color(0xFF182B23),
    onSurfaceVariant = Color(0xFFA2BDB0),
    outline = Color(0xFF2E4A3E),
    outlineVariant = Color(0xFF20362C),
    error = Color(0xFFFF7575),
    onError = Color(0xFF2B0505),
    errorContainer = Color(0xFF3D171B),
    onErrorContainer = Color(0xFFFFD6D6)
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
    primary = Color(0xFF9AC0E3),
    onPrimary = Color(0xFF0E2940),
    primaryContainer = Color(0xFF1E3952),
    onPrimaryContainer = Color(0xFFD8E9F8),
    secondary = Color(0xFFB4C0CC),
    onSecondary = Color(0xFF212930),
    secondaryContainer = Color(0xFF2C353E),
    onSecondaryContainer = Color(0xFFE0E6EC),
    tertiary = Color(0xFFC9B6F0),
    onTertiary = Color(0xFF2E1E4A),
    tertiaryContainer = Color(0xFF3B2C57),
    onTertiaryContainer = Color(0xFFEAE2FA),
    background = Color(0xFF0B0E13),
    onBackground = Color(0xFFECEFF3),
    surface = Color(0xFF141921),
    onSurface = Color(0xFFECEFF3),
    surfaceVariant = Color(0xFF1F2631),
    onSurfaceVariant = Color(0xFFA7B2BF),
    outline = Color(0xFF394452),
    outlineVariant = Color(0xFF27303B),
    error = Color(0xFFFF7575),
    onError = Color(0xFF2B0505),
    errorContainer = Color(0xFF3D171B),
    onErrorContainer = Color(0xFFFFD6D6)
)

private val MidnightLight = lightColorScheme(
    primary = Color(0xFF5B3CE6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E0FF),
    onPrimaryContainer = Color(0xFF1F0A5C),
    secondary = Color(0xFF148A96),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0F0F3),
    onSecondaryContainer = Color(0xFF032D33),
    tertiary = Color(0xFFC7467C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCDCE9),
    onTertiaryContainer = Color(0xFF3B061D),
    background = Color(0xFFF6F4FC),
    onBackground = Color(0xFF19162B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF19162B),
    surfaceVariant = Color(0xFFEAE4F5),
    onSurfaceVariant = Color(0xFF4E4861),
    outline = Color(0xFFB4ACC7),
    outlineVariant = Color(0xFFDCD5EB),
    error = Color(0xFFC43B3B),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF590D0D)
)

private val MidnightDark = darkColorScheme(
    primary = Color(0xFFB29CFF),
    onPrimary = Color(0xFF220B5E),
    primaryContainer = Color(0xFF33206B),
    onPrimaryContainer = Color(0xFFEAE0FF),
    secondary = Color(0xFF63D4DE),
    onSecondary = Color(0xFF032D33),
    secondaryContainer = Color(0xFF113F45),
    onSecondaryContainer = Color(0xFFC9F2F5),
    tertiary = Color(0xFFF58FB8),
    onTertiary = Color(0xFF450723),
    tertiaryContainer = Color(0xFF591B37),
    onTertiaryContainer = Color(0xFFFFDCE9),
    background = Color(0xFF090812),
    onBackground = Color(0xFFF0ECF7),
    surface = Color(0xFF131122),
    onSurface = Color(0xFFF0ECF7),
    surfaceVariant = Color(0xFF201C36),
    onSurfaceVariant = Color(0xFFB1A9C7),
    outline = Color(0xFF3D3659),
    outlineVariant = Color(0xFF2A2540),
    error = Color(0xFFFF7575),
    onError = Color(0xFF2B0505),
    errorContainer = Color(0xFF3D171B),
    onErrorContainer = Color(0xFFFFD6D6)
)

private val RoyalLight = lightColorScheme(
    primary = Color(0xFF6842D6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE1FF),
    onPrimaryContainer = Color(0xFF220A5A),
    secondary = Color(0xFFA67C1A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF7E8BD),
    onSecondaryContainer = Color(0xFF2B1F00),
    tertiary = Color(0xFFA83868),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFADBE8),
    onTertiaryContainer = Color(0xFF3B061C),
    background = Color(0xFFF9F7FC),
    onBackground = Color(0xFF1C1726),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1726),
    surfaceVariant = Color(0xFFEDE6F5),
    onSurfaceVariant = Color(0xFF52495E),
    outline = Color(0xFFB7AEC4),
    outlineVariant = Color(0xFFDDD5E8),
    error = Color(0xFFC43B3B),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF590D0D)
)

private val RoyalDark = darkColorScheme(
    primary = Color(0xFFC5ACFF),
    onPrimary = Color(0xFF2C0D66),
    primaryContainer = Color(0xFF3C2273),
    onPrimaryContainer = Color(0xFFEDE3FF),
    secondary = Color(0xFFEBC563),
    onSecondary = Color(0xFF2E2202),
    secondaryContainer = Color(0xFF42330D),
    onSecondaryContainer = Color(0xFFFCE9B0),
    tertiary = Color(0xFFF29BC0),
    onTertiary = Color(0xFF470924),
    tertiaryContainer = Color(0xFF591D38),
    onTertiaryContainer = Color(0xFFFCDCE9),
    background = Color(0xFF0B0814),
    onBackground = Color(0xFFF2ECF8),
    surface = Color(0xFF151022),
    onSurface = Color(0xFFF2ECF8),
    surfaceVariant = Color(0xFF221B36),
    onSurfaceVariant = Color(0xFFB5AAC7),
    outline = Color(0xFF41375C),
    outlineVariant = Color(0xFF2D2542),
    error = Color(0xFFFF7575),
    onError = Color(0xFF2B0505),
    errorContainer = Color(0xFF3D171B),
    onErrorContainer = Color(0xFFFFD6D6)
)

private val RoseLight = lightColorScheme(
    primary = Color(0xFFA83666),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFADCE8),
    onPrimaryContainer = Color(0xFF3B061C),
    secondary = Color(0xFF665885),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAE3F7),
    onSecondaryContainer = Color(0xFF22163B),
    tertiary = Color(0xFF147570),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDEEEB),
    onTertiaryContainer = Color(0xFF022624),
    background = Color(0xFFFCF7F9),
    onBackground = Color(0xFF20171B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF20171B),
    surfaceVariant = Color(0xFFF2E6EA),
    onSurfaceVariant = Color(0xFF57494E),
    outline = Color(0xFFC2AFB6),
    outlineVariant = Color(0xFFE3D5DA),
    error = Color(0xFFC43B3B),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF590D0D)
)

private val RoseDark = darkColorScheme(
    primary = Color(0xFFF09BBC),
    onPrimary = Color(0xFF4A0823),
    primaryContainer = Color(0xFF5E1B37),
    onPrimaryContainer = Color(0xFFFCE0EC),
    secondary = Color(0xFFCBB9F0),
    onSecondary = Color(0xFF2E1E4A),
    secondaryContainer = Color(0xFF3D2E57),
    onSecondaryContainer = Color(0xFFEDE4FA),
    tertiary = Color(0xFF6CD4CE),
    onTertiary = Color(0xFF022E2C),
    tertiaryContainer = Color(0xFF0F3F3D),
    onTertiaryContainer = Color(0xFFC9F2F0),
    background = Color(0xFF110A0E),
    onBackground = Color(0xFFF5ECEF),
    surface = Color(0xFF1B1217),
    onSurface = Color(0xFFF5ECEF),
    surfaceVariant = Color(0xFF2B1D24),
    onSurfaceVariant = Color(0xFFC2AEB5),
    outline = Color(0xFF523B45),
    outlineVariant = Color(0xFF38272F),
    error = Color(0xFFFF7575),
    onError = Color(0xFF2B0505),
    errorContainer = Color(0xFF3D171B),
    onErrorContainer = Color(0xFFFFD6D6)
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
    style: String = "obsidian",
    content: @Composable () -> Unit
) {
    val dark = when (theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    val colors = when (style) {
        "obsidian" -> if (dark) ObsidianDark else ObsidianLight
        "sapphire" -> if (dark) SapphireDark else SapphireLight
        "midnight", "classic" -> if (dark) MidnightDark else MidnightLight
        "emerald", "ocean" -> if (dark) EmeraldDark else EmeraldLight
        "royal" -> if (dark) RoyalDark else RoyalLight
        "rose" -> if (dark) RoseDark else RoseLight
        "platinum", "graphite" -> if (dark) PlatinumDark else PlatinumLight
        else -> if (dark) ObsidianDark else ObsidianLight
    }

    MaterialTheme(
        colorScheme = colors,
        typography = VipTypography,
        shapes = VipShapes,
        content = content
    )
}
