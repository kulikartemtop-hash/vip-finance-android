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
    VipStyles.GOLD, Color(0xFFE3C182), Color(0xFFFFE7B5), Color(0xFF9F7A32),
    Color(0xFF242326), Color(0xFF16161B), Color(0xFF1E1A15),
    Color(0xFF26242A), Color(0xFF1B1A20), Color(0xFFF4EFE6), Color(0xFFCEC7BA),
    listOf(Color(0xFF17181D), Color(0xFF292831), Color(0xFF352E26), Color(0xFF141418)),
    listOf(Color(0xFF2C2A2D), Color(0xFF17171A), Color(0xFF332B20)),
    listOf(Color(0xFFFFE7B5), Color(0xFFE3C182), Color(0xFFF8DAA2), Color(0xFFC79E5C)), Color(0xFF181204)
)
private val sapphire = VipFinish(
    VipStyles.SAPPHIRE, Color(0xFF90D4FF), Color(0xFFE6F4FF), Color(0xFF578FD3),
    Color(0xFF17365D), Color(0xFF0D203C), Color(0xFF080F24),
    Color(0xFF142D4F), Color(0xFF0D1D33), Color(0xFFF0F5FF), Color(0xFFC4D6ED),
    listOf(Color(0xFF080F2A), Color(0xFF123365), Color(0xFF0D254D), Color(0xFF07152E)),
    listOf(Color(0xFF173764), Color(0xFF0E2240), Color(0xFF193D70)),
    listOf(Color(0xFFE6F4FF), Color(0xFF90D4FF), Color(0xFFCDE7FF), Color(0xFF7BB4EB)), Color(0xFF06223E)
)
private val carbon = VipFinish(
    VipStyles.CARBON, Color(0xFFBFD1E2), Color(0xFFF0F5FA), Color(0xFF889FBA),
    Color(0xFF29343D), Color(0xFF171F26), Color(0xFF10171C),
    Color(0xFF252F38), Color(0xFF131C22), Color(0xFFF1F5F7), Color(0xFFC6D2DE),
    listOf(Color(0xFF202830), Color(0xFF303C46), Color(0xFF151D24), Color(0xFF0C1115)),
    listOf(Color(0xFF303A43), Color(0xFF161E25), Color(0xFF25333D)),
    listOf(Color(0xFFF0F5FA), Color(0xFFB5C4D3), Color(0xFFDCE6EF), Color(0xFF98ACBF)), Color(0xFF07232D)
)

internal fun vipFinishFor(key: String): VipFinish = when (VipStyles.normalize(key)) {
    VipStyles.SAPPHIRE -> sapphire
    VipStyles.CARBON -> carbon
    else -> gold
}

internal val LocalVipFinish = staticCompositionLocalOf { gold }
