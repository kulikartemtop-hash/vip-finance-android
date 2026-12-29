package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test

class VoiceAmountTest {
    private val accounts = listOf(
        Account("Тинькофф", 10000.0),
        Account("Наличные", 0.0)
    )
    private val categories = listOf(
        Category(name = "Зарплата", kind = "income"),
        Category(name = "Топливо", kind = "expense"),
        Category(name = "Рестораны и кафе", kind = "expense"),
        Category(name = "Другое", kind = "expense")
    )
    private fun parse(text: String) =
        VoiceTransactionParser.parseAll(text, accounts, categories, 1767000000000L)
    private fun amount(text: String, expected: Double) {
        val parsed = parse(text)
        assertEquals("Expected one operation for $text", 1, parsed.size)
        assertEquals(text, expected, parsed.single().transaction.amount, 0.000001)
    }

    @Test fun salaryRecognizesAllThousandsFormats() {
        for (number in listOf("2000", "2.000", "2,000", "2 000", "2\u00a0000", "2\u202f000")) {
            val drafts = parse("Получил зарплату $number")
            assertEquals(number, 1, drafts.size)
            val tx = drafts.single().transaction
            assertEquals(number, 2000.0, tx.amount, 0.000001)
            assertTrue(number, tx.income)
            assertEquals("Зарплата", tx.category)
        }
    }

    @Test fun thousandsAndMillionsDoNotTruncateOrSplit() {
        amount("Потратил 2.800 на бензин", 2800.0)
        amount("Купил кофе за 2,800", 2800.0)
        amount("Получил зарплату 20.000", 20000.0)
        amount("Получил зарплату 100.000", 100000.0)
        amount("Получил зарплату 1.234.567", 1234567.0)
        amount("Получил зарплату 1,234,567", 1234567.0)
    }

    @Test fun preservesRealDecimalsAndGroupedCents() {
        amount("Купил кофе за 2.50", 2.50)
        amount("Купил кофе за 2,50", 2.50)
        amount("Купил кофе за 250,5", 250.5)
        amount("Купил кофе за 2.000,50", 2000.50)
        amount("Купил кофе за 2,000.50", 2000.50)
        amount("Купил кофе за 2 000,50", 2000.50)
        amount("Купил кофе за 2.000 рублей 50 копеек", 2000.50)
    }

    @Test fun preservesSpeechAndExplicitScale() {
        amount("Получил зарплату две тысячи", 2000.0)
        amount("Получил зарплату две тысячи восемьсот", 2800.0)
        amount("Получил зарплату 2 тысячи", 2000.0)
        amount("Получил зарплату 2.5к", 2500.0)
        amount("Получил зарплату 2,5к", 2500.0)
        amount("Получил зарплату 85 тысяч", 85000.0)
    }

    @Test fun decimalCommasDoNotCreatePhantomTransactions() {
        val drafts = parse("Получил зарплату 2,800, купил кофе за 250,50")
        assertEquals(2, drafts.size)
        assertEquals(2800.0, drafts[0].transaction.amount, 0.000001)
        assertTrue(drafts[0].transaction.income)
        assertEquals(250.50, drafts[1].transaction.amount, 0.000001)
        assertFalse(drafts[1].transaction.income)
    }

    @Test fun recognitionCandidatesReturnNormalizedTranscriptAndDraft() {
        val (text, drafts) = VoiceTransactionParser.chooseBestCandidate(
            listOf("Получил зарплату 2.000", "Получил зарплату 2000"), accounts, categories
        )
        assertEquals("Получил зарплату 2000", text)
        assertEquals(2000.0, drafts.single().transaction.amount, 0.000001)
        assertEquals("Купил кофе 2000,50", VoiceTransactionParser.normalizeRecognizedAmounts("Купил кофе 2.000,50"))
        assertEquals("Купил кофе 2,50", VoiceTransactionParser.normalizeRecognizedAmounts("Купил кофе 2,50"))
        assertEquals("2000", formatVoiceAmount(2000.0))
        assertEquals("2000,50", formatVoiceAmount(2000.5))
    }

    @Test fun transferUsesFullGroupedAmount() {
        val tx = parse("Перевел 2.000 с Тинькофф на наличку").single().transaction
        assertEquals(2000.0, tx.amount, 0.000001)
        assertEquals("transfer", tx.operationType)
        assertEquals("Тинькофф", tx.accountName)
        assertEquals("Наличные", tx.toAccountName)
    }
}
