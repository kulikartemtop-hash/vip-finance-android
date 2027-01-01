package com.example.vipfinance

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.vipfinance.ui.components.PremiumHomeHero
import com.example.vipfinance.ui.theme.VIPFinanceTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HomeChartUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun selectableChartsAreIndependentFromThemeAndPrivacyStillMasksCharts() {
        val mode = mutableStateOf(HomeChartMode.LINE)
        val style = mutableStateOf(VipStyles.GOLD)
        val hidden = mutableStateOf(false)
        val tx = listOf(
            Transaction(title = "Зарплата", amount = 15000.0, income = true, accountName = "Тест", operationType = "income"),
            Transaction(title = "Покупки", amount = 8000.0, income = false, accountName = "Тест", operationType = "expense")
        )
        compose.setContent {
            VIPFinanceTheme(theme = "dark", style = style.value) {
                PremiumHomeHero(
                    balance = 7000.0, currency = "RUB", selected = null, hidden = hidden.value,
                    transactions = tx, auto = false, rates = emptyMap(), chartMode = mode.value,
                    onChartModeChange = { mode.value = it }, toggle = { hidden.value = !hidden.value }
                )
            }
        }
        val descriptions = listOf(
            "График чистого денежного потока",
            "Полосовой график доходов и расходов",
            "Круговой индикатор доходов и расходов"
        )
        compose.onNodeWithText("Линия").assertIsSelected()
        compose.onNodeWithContentDescription(descriptions[0]).assertExists()
        compose.onNodeWithText("Полосы").performClick().assertIsSelected()
        compose.onNodeWithContentDescription(descriptions[1]).assertExists()
        compose.onNodeWithText("Круг").performClick().assertIsSelected()
        compose.onNodeWithContentDescription(descriptions[2]).assertExists()
        VipStyles.all.forEach { key ->
            compose.runOnIdle { style.value = key }
            compose.onNodeWithText("Круг").assertIsSelected()
            compose.onNodeWithContentDescription(descriptions[2]).assertExists()
        }
        compose.runOnIdle { hidden.value = true }
        compose.onNodeWithText("Суммы скрыты").assertExists()
        descriptions.forEach { compose.onNodeWithContentDescription(it).assertDoesNotExist() }
        compose.onNodeWithText("Полосы").performClick().assertIsSelected()
        descriptions.forEach { compose.onNodeWithContentDescription(it).assertDoesNotExist() }
        compose.runOnIdle { hidden.value = false }
        compose.onNodeWithContentDescription(descriptions[1]).assertExists()
    }

    @Test fun availableTodayLivesBesideBalanceAndNeverLeaksInPrivacyMode() {
        val hidden = mutableStateOf(false)
        val selected = mutableStateOf<String?>(null)
        val pulse = FinancialPulse(
            currency = "RUB", days = 1, horizon = System.currentTimeMillis(), incomeTitle = null,
            balance = 9000.0, reserved = 0.0, spentToday = 0.0, variableToday = 0.0, todayAllowance = 1234.56,
            availableToday = 1234.56, projectedBalance = 9000.0, averageDailyExpense = null,
            budgetRisk = null, budgetCount = 0, incomplete = false
        )
        compose.setContent {
            VIPFinanceTheme(theme = "dark", style = VipStyles.GOLD) {
                PremiumHomeHero(
                    balance = if (selected.value == null) 9000.0 else 7000.0, currency = "RUB",
                    selected = selected.value, hidden = hidden.value,
                    transactions = emptyList(), auto = false, rates = emptyMap(),
                    chartMode = HomeChartMode.LINE, onChartModeChange = {}, toggle = { hidden.value = !hidden.value },
                    pulse = pulse, includeFlow = false
                )
            }
        }
        compose.onNodeWithText("ОБЩИЙ БАЛАНС").assertExists()
        compose.onNodeWithText("Доступно сегодня").assertExists()
        compose.onNodeWithText(money(1234.56, "RUB")).assertExists()
        compose.onNodeWithText("Движение денег").assertDoesNotExist()
        compose.runOnIdle { selected.value = "Основная карта" }
        compose.onNodeWithText("Основная карта").assertExists()
        compose.onNodeWithText("Ориентир по всем видимым счетам").assertExists()
        compose.onNodeWithText(money(1234.56, "RUB")).assertExists()
        compose.onNodeWithContentDescription("Скрыть или показать баланс").performClick()
        compose.onNodeWithText("Суммы скрыты").assertExists()
        compose.onNodeWithText(money(1234.56, "RUB")).assertDoesNotExist()
        compose.onNodeWithContentDescription("Скрыть или показать баланс").performClick()
        compose.onNodeWithText(money(1234.56, "RUB")).assertExists()
    }
}
