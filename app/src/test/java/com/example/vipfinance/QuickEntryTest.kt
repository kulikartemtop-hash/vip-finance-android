package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class QuickEntryTest {
    private val now = Calendar.getInstance().apply {
        clear(); set(2027, Calendar.JANUARY, 6, 12, 0)
    }.timeInMillis
    private fun day(offset: Int) = Calendar.getInstance().apply {
        timeInMillis = now; add(Calendar.DAY_OF_YEAR, offset)
    }.timeInMillis
    private fun expense(amount: Double = 50.0, account: String = "A", currency: String = "RUB",
                        timestamp: Long = now - 1000, category: String = "Продукты", id: Long = 1) =
        Transaction(id = id, title = "Продукты", amount = amount, income = false,
            accountName = account, category = category, currency = currency, timestamp = timestamp)
    private fun salary() = Transaction(id = 7, title = "Зарплата", amount = 100.0,
        income = true, accountName = "A", category = "Зарплата", timestamp = day(4),
        currency = "RUB", balanceApplied = false)

    @Test fun rememberedAccountNeverSilentlySelectsHiddenOrMissing() {
        val accounts = listOf(Account("hidden", 9000.0, hidden = true), Account("A", 500.0), Account("B", 50.0))
        assertEquals("B", preferredQuickAccount(accounts, "B"))
        assertEquals("A", preferredQuickAccount(accounts, "deleted"))
        assertEquals("A", preferredQuickAccount(accounts, "hidden"))
        assertEquals("", preferredQuickAccount(accounts.take(1), "hidden"))
        assertEquals("B", preferredQuickAccount(listOf(Account("A", 1.0),Account("A",2.0),Account("B",3.0)), "A"))
    }

    @Test fun frequentCategoriesAreValidRecentActualAndTypeSeparate() {
        val categories = listOf(Category(1,"Продукты"), Category(2,"Транспорт"), Category(3,"Зарплата","income"))
        val history = listOf(expense(id=1,timestamp=day(-1)),
            expense(id=2,timestamp=day(-2)), expense(id=3,timestamp=day(-1),category="Транспорт"),
            expense(id=3,timestamp=day(-1),category="Транспорт"), // duplicated ID does not count twice
            expense(id=4,timestamp=day(1),category="Транспорт"),
            expense(id=5,timestamp=day(-91),category="Транспорт"),
            expense(id=6,category="Удалённая"),
            expense(id=8,category="Транспорт").copy(balanceApplied=false),
            salary().copy(timestamp=day(-1),balanceApplied=true))
        assertEquals(listOf("Продукты","Транспорт"), frequentQuickCategories(categories, history, "expense", now).map { it.name })
        assertEquals(listOf("Зарплата"), frequentQuickCategories(categories, history, "income", now).map { it.name })
        assertTrue(frequentQuickCategories(categories, history, "transfer", now).isEmpty())
        assertEquals("Продукты", quickEntryTitle(" ", "Продукты", "expense"))
        assertEquals("Зарплата", quickEntryTitle(" ", "Зарплата", "income"))
        assertEquals("Доход", quickEntryTitle(" ", "", "income"))
        assertEquals("Кофе", quickEntryTitle(" Кофе ", "Продукты", "expense"))
    }

    @Test fun previewMatchesPulseAfterSimulatedExpenseWithoutMutation() {
        val accounts = listOf(Account("A",1000.0), Account("reserve",5000.0,hidden=true))
        val tx = listOf(salary())
        val result = previewDailyExpense(expense(),accounts,tx,emptyList(),emptyList(),emptyList(),
            emptyList(),"RUB",false,emptyMap(),now=now)
        assertEquals(ExpensePreviewStatus.READY,result.status)
        assertEquals(200.0,result.before!!,0.001)
        assertEquals(150.0,result.after!!,0.001)
        assertEquals(1000.0,accounts.first().balance,0.0)
        assertEquals(1,tx.size)
        val actual = calculateFinancialPulse(listOf(accounts.first().copy(balance=950.0),accounts.last()),
            tx+expense(),emptyList(),emptyList(),emptyList(),emptyList(),"RUB",false,emptyMap(),now)
        assertEquals(actual.availableToday!!,result.after!!,0.001)
    }

    @Test fun previewConvertsCurrencyAndDoesNotInventMissingRates() {
        val accounts = listOf(Account("A",1000.0),Account("B",100.0,currency="USD"))
        val draft = expense(3.0,"B","USD")
        val rates=mapOf("RUB" to 100.0,"USD" to 1.0)
        val result = previewDailyExpense(draft,accounts,listOf(salary()),emptyList(),emptyList(),emptyList(),
            emptyList(),"RUB",true,rates,now=now)
        assertEquals(2200.0,result.before!!,0.001)
        assertEquals(1900.0,result.after!!,0.001)
        assertEquals(ExpensePreviewStatus.UNAVAILABLE,
            previewDailyExpense(draft,accounts,emptyList(),emptyList(),emptyList(),emptyList(),
                emptyList(),"RUB",false,rates,now=now).status)
        assertEquals(ExpensePreviewStatus.UNAVAILABLE,
            previewDailyExpense(draft,accounts,emptyList(),emptyList(),emptyList(),emptyList(),
                emptyList(),"RUB",true,emptyMap(),now=now).status)
    }

    @Test fun previewIncludesAutomaticSavingsAndDoesNotDoubleReserveAPaidObligation() {
        val accounts = listOf(Account("A",1000.0))
        val rounding = previewDailyExpense(expense(60.0),accounts,listOf(salary()),emptyList(),emptyList(),emptyList(),
            emptyList(),"RUB",false,emptyMap(),roundUpStep=100,roundUpGoal=Goal(name="Goal",target=500.0),now=now)
        assertEquals(132.0,rounding.after!!,0.001)
        val simple = java.text.SimpleDateFormat("dd.MM.yyyy",java.util.Locale.ROOT).format(java.util.Date(now))
        val sub = Subscription(name="Подписка",amount=100.0,accountName="A",nextDate=simple,active=true)
        val paid = expense(amount=100.0).copy(title="Подписка",category="Подписки")
        val preview = previewDailyExpense(paid,accounts,listOf(salary()),emptyList(),emptyList(),emptyList(),
            listOf(sub),"RUB",false,emptyMap(),now=now)
        assertEquals(180.0,preview.before!!,0.001)
        assertEquals(180.0,preview.after!!,0.001)
    }

    @Test fun previewClampsExhaustionAndLabelsNonCurrentPurchase() {
        val accounts=listOf(Account("A",1000.0),Account("H",500.0,hidden=true))
        fun preview(t:Transaction) = previewDailyExpense(t,accounts,listOf(salary()),emptyList(),emptyList(),
            emptyList(),emptyList(),"RUB",false,emptyMap(),now=now)
        assertEquals(0.0,preview(expense(amount=300.0)).after!!,0.001)
        assertEquals(ExpensePreviewStatus.OTHER_DATE,preview(expense(timestamp=day(-1))).status)
        assertEquals(ExpensePreviewStatus.OTHER_DATE,preview(expense(timestamp=now+1000)).status)
        assertEquals(ExpensePreviewStatus.HIDDEN_ACCOUNT,preview(expense(account="H")).status)
        assertEquals(ExpensePreviewStatus.UNAVAILABLE,preview(expense(account="missing")).status)
    }
}
