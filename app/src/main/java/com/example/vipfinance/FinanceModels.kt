package com.example.vipfinance

data class Account(
    val name: String,
    val balance: Double,
    val hidden: Boolean = false,
    val type: String = "Счёт",
    val currency: String = "RUB",
    val icon: String = "account_balance",
    val iconColor: String = "#D9B86C"
)

data class Category(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val kind: String = "expense",
    val icon: String = "category",
    val color: String = "#D9B86C"
)

data class Transaction(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val amount: Double,
    val income: Boolean,
    val accountName: String = "",
    val category: String = "Без категории",
    val timestamp: Long = System.currentTimeMillis(),
    val currency: String = "RUB",
    val operationType: String = if (income) "income" else "expense",
    val toAccountName: String = "",
    val note: String = "",
    val repeat: String = "Не повторять",
    val tags: String = "",
    val transferTargetAmount: Double? = null,
    val recurringId: Long? = null,
    val balanceApplied: Boolean = true,
    val receiptUri: String = "",
    // The automatic savings attached to this expense, stored for exact edit/delete/undo.
    val roundUpGoalId: Long? = null,
    val roundUpDebit: Double? = null,
    val roundUpCredit: Double? = null,
    val splitTotal: Double? = null,
    val reimbursementDebtId: Long? = null
)

data class Budget(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val category: String = "",
    val accountName: String = "",
    val limit: Double,
    val currency: String = "RUB",
    val period: String = "Месяц",
    val matchingMode: String = BUDGET_MATCH_LEGACY,
    val rolloverStartMonth: Int = 0,
    val rolloverLimits: String = "",
    val monthlyAllocationChanges: String = ""
)

data class Debt(
    val id: Long = System.currentTimeMillis(),
    val person: String,
    val amount: Double,
    val mine: Boolean,
    val interest: Boolean = false,
    val interestRate: Double = 0.0,
    val dueDate: String = "",
    val note: String = "",
    val paid: Double = 0.0,
    val currency: String = "RUB",
    val splitTransactionId: Long? = null
)

data class Goal(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val target: Double,
    val saved: Double = 0.0,
    val currency: String = "RUB",
    val deadline: String = ""
)

data class Reminder(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val amount: Double = 0.0,
    val date: String,
    val repeat: String = "Один раз",
    val done: Boolean = false
)

data class QuickTemplate(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val amount: Double,
    val category: String = "Продукты",
    val accountName: String = "",
    val income: Boolean = false,
    val currency: String = "RUB"
)

data class CashbackRule(
    val id: Long = System.currentTimeMillis(),
    val accountName: String,
    val category: String,
    val percent: Double,
    val monthlyCap: Double? = null,
    val validFrom: Long = 0L,
    val validUntil: Long = Long.MAX_VALUE
)

data class Subscription(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val amount: Double,
    val currency: String = "RUB",
    val category: String = "Подписки",
    val accountName: String = "",
    val period: String = "Месяц",
    val nextDate: String = "",
    val active: Boolean = true,
    val icon: String = "subscriptions",
    val color: String = "#D9B86C",
    val intervalCount: Int = 1,
    val anchorDay: Int = 0,
    val priceHistory: String = "",
    val priceReviewed: String = "",
    val priceNotified: String = "",
    val priceObservedAfter: Long = 0
)

data class AutoCategoryRule(
    val id: Long = System.currentTimeMillis(),
    val keyword: String,
    val category: String,
    val income: Boolean = false
)

data class ShoppingItem(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val estimatedPrice: Double = 0.0,
    val checked: Boolean = false,
    val category: String = "Продукты"
)

data class FinanceProject(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val budget: Double,
    val currency: String = "RUB",
    val tag: String,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class PendingPushTx(
    val id: Long = System.currentTimeMillis(),
    val bankName: String,
    val title: String,
    val amount: Double,
    val income: Boolean,
    val accountName: String,
    val category: String,
    val currency: String = "RUB",
    val timestamp: Long = System.currentTimeMillis(),
    val rawText: String = ""
)

data class EnvelopeConfig(
    val needsPct: Int = 50,
    val wantsPct: Int = 30,
    val savingsPct: Int = 20,
    val needsCategories: Set<String> = setOf("Продукты", "Жильё", "Транспорт", "Топливо", "Здоровье", "Связь", "Кредиты", "Налоги и комиссии", "Автомобиль"),
    val wantsCategories: Set<String> = setOf("Рестораны и кафе", "Развлечения", "Покупки", "Одежда и обувь", "Подписки", "Путешествия", "Спорт", "Домашние животные", "Другое")
)


