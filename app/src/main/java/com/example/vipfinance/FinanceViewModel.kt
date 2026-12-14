package com.example.vipfinance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class FinanceViewModel : ViewModel() {
    var guestMode by mutableStateOf(false)
        private set

    fun activateGuestMode() {
        guestMode = true
    }

    fun exitGuestMode() {
        guestMode = false
    }

    fun guestAccounts(): List<Account> = listOf(
        Account("Основная карта", 14850.0, false, "Карта", "RUB", "credit_card", "#D9B86C"),
        Account("Наличные", 3200.0, false, "Наличные", "RUB", "wallet", "#D9B86C")
    )

    fun guestTransactions(): List<Transaction> {
        val now = System.currentTimeMillis()
        return listOf(
            Transaction(90001L, "Продукты", 1240.0, false, "Основная карта", "Продукты", now - 3_600_000L * 4, "RUB"),
            Transaction(90002L, "Кофе", 260.0, false, "Основная карта", "Рестораны и кафе", now - 3_600_000L * 26, "RUB"),
            Transaction(90003L, "Аванс", 25000.0, true, "Основная карта", "Зарплата", now - 86_400_000L * 3, "RUB")
        )
    }
}
