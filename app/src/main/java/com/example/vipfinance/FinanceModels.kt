package com.example.vipfinance

data class Account(
    val name: String,
    val balance: Double,
    val hidden: Boolean = false,
    val type: String = "Счёт",
    val currency: String = "RUB",
    val icon: String = "account_balance",
    val iconColor: String = "#5B35F5"
)

data class Category(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val kind: String = "expense",
    val icon: String = "category",
    val color: String = "#5B35F5"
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
    // False only for a future-dated operation that has not changed its account balance yet.
    val balanceApplied: Boolean = true
)

data class Budget(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val category: String = "",
    val accountName: String = "",
    val limit: Double,
    val currency: String = "RUB",
    val period: String = "Месяц"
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
    val paid: Double = 0.0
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
    val percent: Double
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
    val color: String = "#7A68B8"
)
