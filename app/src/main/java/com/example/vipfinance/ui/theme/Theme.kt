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
    VipThemeMeta("obsidian", "Чёрное золото", "Обсидиан и шампань", Color(0xFFD4AF37), Color(0xFF9C7A2F), Color(0xFF0A0B0F)),
    VipThemeMeta("midnight", "Midnight", "Люкс неон и фиолет", Color(0xFF6B4EFF), Color(0xFF00C2D1), Color(0xFF0A0814)),
    VipThemeMeta("sapphire", "Сапфир", "Глубокий синий", Color(0xFF3E7BFA), Color(0xFF63C5FF), Color(0xFF08101E)),
    VipThemeMeta("emerald", "Изумруд", "Приват-банкинг", Color(0xFF00A878), Color(0xFFD4AF37), Color(0xFF06130E)),
    VipThemeMeta("platinum", "Платина", "Холодный графит", Color(0xFF4A7396), Color(0xFF8A9BA8), Color(0xFF0E1216)),
    VipThemeMeta("royal", "Королевский", "Аметист и золото", Color(0xFF7B4DFF), Color(0xFFE5B53A), Color(0xFF0E0918)),
    VipThemeMeta("rose", "Розовое золото", "Бордо и жемчуг", Color(0xFFD14B82), Color(0xFF3AAFA9), Color(0xFF140B10))
)

private val ObsidianLight = lightColorScheme(
    primary = Color(0xFF9A7418),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF7E9C4),
    onPrimaryContainer = Color(0xFF2E2000),
    secondary = Color(0xFF3F4554),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E7EE),
    onSecondaryContainer = Color(0xFF141821),
    tertiary = Color(0xFF0E8A6A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC8F5E7),
    onTertiaryContainer = Color(0xFF002117),
    background = Color(0xFFF8F6F1),
    onBackground = Color(0xFF171512),
    surface = Color(0xFFFFFDF9),
    onSurface = Color(0xFF171512),
    surfaceVariant = Color(0xFFEDE8DC),
    onSurfaceVariant = Color(0xFF534D41),
    outline = Color(0xFF8A806E),
    error = Color(0xFFC93434),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val ObsidianDark = darkColorScheme(
    primary = Color(0xFFE5C158),
    onPrimary = Color(0xFF281D00),
    primaryContainer = Color(0xFF453407),
    onPrimaryContainer = Color(0xFFFFE59A),
    secondary = Color(0xFF9AA8C2),
    onSecondary = Color(0xFF141C2B),
    secondaryContainer = Color(0xFF242B3A),
    onSecondaryContainer = Color(0xFFDCE3F2),
    tertiary = Color(0xFF4BE0B0),
    onTertiary = Color(0xFF003828),
    tertiaryContainer = Color(0xFF064D38),
    onTertiaryContainer = Color(0xFFA9F7DC),
    background = Color(0xFF090A0E),
    onBackground = Color(0xFFF3EFE6),
    surface = Color(0xFF13151C),
    onSurface = Color(0xFFF3EFE6),
    surfaceVariant = Color(0xFF1F222D),
    onSurfaceVariant = Color(0xFFC5BEB0),
    outline = Color(0xFF6B6558),
    error = Color(0xFFFF6B6B),
    errorContainer = Color(0xFF5C151B),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val SapphireLight = lightColorScheme(
    primary = Color(0xFF2457D6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF071A4D),
    secondary = Color(0xFF0088B8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8F0FF),
    onSecondaryContainer = Color(0xFF002636),
    tertiary = Color(0xFF8A5CF6),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEBDFFF),
    onTertiaryContainer = Color(0xFF240B5A),
    background = Color(0xFFF3F6FC),
    onBackground = Color(0xFF101828),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101828),
    surfaceVariant = Color(0xFFE3EAF6),
    onSurfaceVariant = Color(0xFF435066),
    outline = Color(0xFF74849E)
)

private val SapphireDark = darkColorScheme(
    primary = Color(0xFF73A2FF),
    onPrimary = Color(0xFF06215E),
    primaryContainer = Color(0xFF163880),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFF63D2FF),
    onSecondary = Color(0xFF003247),
    secondaryContainer = Color(0xFF084B66),
    onSecondaryContainer = Color(0xFFC8F0FF),
    tertiary = Color(0xFFC4A7FF),
    onTertiary = Color(0xFF2E116E),
    tertiaryContainer = Color(0xFF472591),
    onTertiaryContainer = Color(0xFFEBDFFF),
    background = Color(0xFF070E1A),
    onBackground = Color(0xFFE8EFFB),
    surface = Color(0xFF10192B),
    onSurface = Color(0xFFE8EFFB),
    surfaceVariant = Color(0xFF1B2840),
    onSurfaceVariant = Color(0xFFB5C4DB),
    outline = Color(0xFF627594)
)

private val MidnightLight = lightColorScheme(
    primary = Color(0xFF5B35F5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9DEFF),
    onPrimaryContainer = Color(0xFF22005A),
    secondary = Color(0xFF00A7B5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC5F5F8),
    onSecondaryContainer = Color(0xFF00363A),
    tertiary = Color(0xFFE24D8B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E7),
    onTertiaryContainer = Color(0xFF3A001B),
    background = Color(0xFFF6F4FF),
    onBackground = Color(0xFF1A162E),
    surface = Color(0xFFFFFBFF),
    onSurface = Color(0xFF1A162E),
    surfaceVariant = Color(0xFFE9E3F5),
    onSurfaceVariant = Color(0xFF494458),
    outline = Color(0xFF7A7289)
)

private val MidnightDark = darkColorScheme(
    primary = Color(0xFFB9A4FF),
    onPrimary = Color(0xFF2F0B6E),
    primaryContainer = Color(0xFF432088),
    onPrimaryContainer = Color(0xFFEBDDFF),
    secondary = Color(0xFF5DE1EA),
    onSecondary = Color(0xFF00363A),
    secondaryContainer = Color(0xFF005158),
    onSecondaryContainer = Color(0xFF8AF1F6),
    tertiary = Color(0xFFFF8DBA),
    onTertiary = Color(0xFF56002D),
    tertiaryContainer = Color(0xFF761546),
    onTertiaryContainer = Color(0xFFFFD9E7),
    background = Color(0xFF0A0813),
    onBackground = Color(0xFFEEEAF7),
    surface = Color(0xFF141122),
    onSurface = Color(0xFFEEEAF7),
    surfaceVariant = Color(0xFF231E35),
    onSurfaceVariant = Color(0xFFCBC3D9),
    outline = Color(0xFF7D7491)
)

private val PlatinumLight = lightColorScheme(
    primary = Color(0xFF2F5575),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E9FF),
    onPrimaryContainer = Color(0xFF0A1D2D),
    secondary = Color(0xFF5A6570),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E6EC),
    onSecondaryContainer = Color(0xFF182028),
    tertiary = Color(0xFF6D5B91),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEBDDFF),
    onTertiaryContainer = Color(0xFF25133E),
    background = Color(0xFFF2F5F9),
    onBackground = Color(0xFF161C22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF161C22),
    surfaceVariant = Color(0xFFE3E9EF),
    onSurfaceVariant = Color(0xFF444C54),
    outline = Color(0xFF737B85)
)

private val PlatinumDark = darkColorScheme(
    primary = Color(0xFFA9CBEA),
    onPrimary = Color(0xFF10344D),
    primaryContainer = Color(0xFF214A68),
    onPrimaryContainer = Color(0xFFD5E9FF),
    secondary = Color(0xFFC2CBD4),
    onSecondary = Color(0xFF2B333A),
    secondaryContainer = Color(0xFF3E4852),
    onSecondaryContainer = Color(0xFFE0E6EC),
    tertiary = Color(0xFFD8C3FF),
    onTertiary = Color(0xFF38234F),
    tertiaryContainer = Color(0xFF4E3967),
    onTertiaryContainer = Color(0xFFEBDDFF),
    background = Color(0xFF0D1014),
    onBackground = Color(0xFFE8ECF0),
    surface = Color(0xFF161B21),
    onSurface = Color(0xFFE8ECF0),
    surfaceVariant = Color(0xFF242B33),
    onSurfaceVariant = Color(0xFFC0C8D0),
    outline = Color(0xFF7B8590)
)

private val EmeraldLight = lightColorScheme(
    primary = Color(0xFF007A5A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF9DF5D6),
    onPrimaryContainer = Color(0xFF002117),
    secondary = Color(0xFF3A6A57),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC4EBDA),
    onSecondaryContainer = Color(0xFF0D1F16),
    tertiary = Color(0xFF9E7714),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE59E),
    onTertiaryContainer = Color(0xFF291D00),
    background = Color(0xFFF0F9F4),
    onBackground = Color(0xFF111C17),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111C17),
    surfaceVariant = Color(0xFFDCEBE3),
    onSurfaceVariant = Color(0xFF3E4B44),
    outline = Color(0xFF6B7972)
)

private val EmeraldDark = darkColorScheme(
    primary = Color(0xFF53F0B5),
    onPrimary = Color(0xFF003827),
    primaryContainer = Color(0xFF00513C),
    onPrimaryContainer = Color(0xFF89FFD0),
    secondary = Color(0xFFA7D8BF),
    onSecondary = Color(0xFF153529),
    secondaryContainer = Color(0xFF284C3C),
    onSecondaryContainer = Color(0xFFC2E9D6),
    tertiary = Color(0xFFF5CE62),
    onTertiary = Color(0xFF3A2B00),
    tertiaryContainer = Color(0xFF564000),
    onTertiaryContainer = Color(0xFFFFE59E),
    background = Color(0xFF06110C),
    onBackground = Color(0xFFE2F2EA),
    surface = Color(0xFF0D1D16),
    onSurface = Color(0xFFE2F2EA),
    surfaceVariant = Color(0xFF193025),
    onSurfaceVariant = Color(0xFFB5CBC0),
    outline = Color(0xFF698276)
)

private val RoyalLight = lightColorScheme(
    primary = Color(0xFF6A3DE8), onPrimary = Color.White,
    primaryContainer = Color(0xFFE9DDFF), onPrimaryContainer = Color(0xFF24005A),
    secondary = Color(0xFFB88700), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE7A8), onSecondaryContainer = Color(0xFF241A00),
    tertiary = Color(0xFFB52D68), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E7), onTertiaryContainer = Color(0xFF3B001A),
    background = Color(0xFFFAF7FF), onBackground = Color(0xFF1D1728),
    surface = Color(0xFFFFFBFF), onSurface = Color(0xFF1D1728),
    surfaceVariant = Color(0xFFEDE5F4), onSurfaceVariant = Color(0xFF4D4554),
    outline = Color(0xFF7E7487)
)

private val RoyalDark = darkColorScheme(
    primary = Color(0xFFD1B8FF), onPrimary = Color(0xFF3B0878),
    primaryContainer = Color(0xFF51209C), onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Color(0xFFFFD66B), onSecondary = Color(0xFF3B2D00),
    secondaryContainer = Color(0xFF574300), onSecondaryContainer = Color(0xFFFFE7A8),
    tertiary = Color(0xFFFFA9C8), onTertiary = Color(0xFF5A0030),
    tertiaryContainer = Color(0xFF7A1547), onTertiaryContainer = Color(0xFFFFD9E7),
    background = Color(0xFF0C0814), onBackground = Color(0xFFF1EAF8),
    surface = Color(0xFF161020), onSurface = Color(0xFFF1EAF8),
    surfaceVariant = Color(0xFF261D33), onSurfaceVariant = Color(0xFFD0C5D7),
    outline = Color(0xFF8A7D96)
)

private val RoseLight = lightColorScheme(
    primary = Color(0xFFB82E6B), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E7), onPrimaryContainer = Color(0xFF3B001A),
    secondary = Color(0xFF6B5B8C), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE1FF), onSecondaryContainer = Color(0xFF25133E),
    tertiary = Color(0xFF007570), onTertiary = Color.White,
    tertiaryContainer = Color(0xFF9CF1EB), onTertiaryContainer = Color(0xFF00201F),
    background = Color(0xFFFFF8FA), onBackground = Color(0xFF21171B),
    surface = Color(0xFFFFFBFC), onSurface = Color(0xFF21171B),
    surfaceVariant = Color(0xFFF1E3E7), onSurfaceVariant = Color(0xFF514348),
    outline = Color(0xFF817177)
)

private val RoseDark = darkColorScheme(
    primary = Color(0xFFFFB0CC), onPrimary = Color(0xFF65002F),
    primaryContainer = Color(0xFF86164A), onPrimaryContainer = Color(0xFFFFD9E7),
    secondary = Color(0xFFD8C4FF), onSecondary = Color(0xFF38234F),
    secondaryContainer = Color(0xFF4D3766), onSecondaryContainer = Color(0xFFEDE1FF),
    tertiary = Color(0xFF70DED8), onTertiary = Color(0xFF003735),
    tertiaryContainer = Color(0xFF004E4B), onTertiaryContainer = Color(0xFF9CF1EB),
    background = Color(0xFF120A0E), onBackground = Color(0xFFF3E9EC),
    surface = Color(0xFF1C1116), onSurface = Color(0xFFF3E9EC),
    surfaceVariant = Color(0xFF302026), onSurfaceVariant = Color(0xFFD5C4C9),
    outline = Color(0xFF8E777E)
)

private val VipShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

private val VipTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.6).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 31.sp, lineHeight = 37.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.25).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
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
