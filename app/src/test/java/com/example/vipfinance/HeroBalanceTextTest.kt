package com.example.vipfinance

import androidx.compose.ui.text.font.FontFamily
import com.example.vipfinance.ui.components.heroBalanceText
import org.junit.Assert.*
import org.junit.Test

class HeroBalanceTextTest {
    @Test fun symbolsAndMinusNeverUseSerif() {
        for (currency in listOf("RUB","USD","EUR","GBP","JPY","CNY","CHF","CAD","AUD","PLN","BYN")) {
            for (value in listOf(1008.0, -208.0, 0.0, 1234567.89)) {
                val result = heroBalanceText(value,currency,false,true)
                assertEquals(money(value,currency),result.text)
                val digits = result.text.indexOfFirst { it.isDigit() }
                assertTrue(digits > 0)
                assertEquals(1,result.spanStyles.size)
                val span=result.spanStyles.single()
                assertEquals(digits,span.start)
                assertEquals(result.length,span.end)
                assertEquals(FontFamily.Serif,span.item.fontFamily)
                if (currency=="RUB") {
                    assertTrue(result.text.contains("₽"))
                    assertTrue(result.text.indexOf("₽") < span.start)
                }
            }
        }
    }
    @Test fun carbonAndHiddenUseDefaultFont() {
        val carbon=heroBalanceText(1008.0,"RUB",false,false)
        assertEquals(money(1008.0,"RUB"),carbon.text)
        assertTrue(carbon.spanStyles.isEmpty())
        val hidden=heroBalanceText(1008.0,"RUB",true,true)
        assertEquals("••••••",hidden.text)
        assertTrue(hidden.spanStyles.isEmpty())
    }
}
