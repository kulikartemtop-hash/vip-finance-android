package com.example.vipfinance.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.vipfinance.VipStyles

@Immutable
internal data class VipFinish(
    val key: String, val accent: Color, val highlight: Color, val deep: Color,
    val shellTop: Color, val shellMid: Color, val shellBottom: Color,
    val inner: Color, val field: Color, val text: Color, val muted: Color,
    val heroStops: List<Color>, val cardStops: List<Color>, val buttonStops: List<Color>,
    val buttonText: Color
)

private val gold = VipFinish(
    VipStyles.GOLD, Color(0xFFD9B86C), Color(0xFFF3DC9B), Color(0xFF9F7A32),
    Color(0xFF242326), Color(0xFF16161B), Color(0xFF1E1A15),
    Color(0xFF26242A), Color(0xFF1B1A20), Color(0xFFF4EFE6), Color(0xFFBDB5A6),
    listOf(Color(0xFF101014), Color(0xFF323035), Color(0xFF30271B), Color(0xFF141418)),
    listOf(Color(0xFF2C2A2D), Color(0xFF17171A), Color(0xFF332B20)),
    listOf(Color(0xFFF3DC9B), Color(0xFFD9B86C), Color(0xFFAA8645)), Color(0xFF181204)
)
private val sapphire = VipFinish(
    VipStyles.SAPPHIRE, Color(0xFF69CFFF), Color(0xFFD6EEFF), Color(0xFF3494E5),
    Color(0xFF17365D), Color(0xFF0D203C), Color(0xFF080F24),
    Color(0xFF142D4F), Color(0xFF0D1D33), Color(0xFFF0F5FF), Color(0xFFB0C7E4),
    listOf(Color(0xFF080F2A), Color(0xFF103A78), Color(0xFF0D254D), Color(0xFF07152E)),
    listOf(Color(0xFF173764), Color(0xFF0E2240), Color(0xFF193D70)),
    listOf(Color(0xFFD6EEFF), Color(0xFF69CFFF), Color(0xFF3494E5)), Color(0xFF06223E)
)
private val carbon = VipFinish(
    VipStyles.CARBON, Color(0xFF79DFFF), Color(0xFFD6E5F0), Color(0xFF66A9C6),
    Color(0xFF29343D), Color(0xFF171F26), Color(0xFF10171C),
    Color(0xFF252F38), Color(0xFF131C22), Color(0xFFF1F5F7), Color(0xFFB7C4CF),
    listOf(Color(0xFF202830), Color(0xFF394550), Color(0xFF151D24), Color(0xFF0C1115)),
    listOf(Color(0xFF303A43), Color(0xFF161E25), Color(0xFF25333D)),
    listOf(Color(0xFFD6E5F0), Color(0xFFA8B9C9), Color(0xFF66A9C6)), Color(0xFF07232D)
)

internal fun vipFinishFor(key: String): VipFinish = when (VipStyles.normalize(key)) {
    VipStyles.SAPPHIRE -> sapphire
    VipStyles.CARBON -> carbon
    else -> gold
}

internal val LocalVipFinish = staticCompositionLocalOf { gold }
