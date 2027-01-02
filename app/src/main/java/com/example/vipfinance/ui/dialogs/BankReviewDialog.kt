package com.example.vipfinance.ui.dialogs

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vipfinance.*
import com.example.vipfinance.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun BankReviewDialog(
    alerts: List<BankAlert>,
    accounts: List<Account>,
    transactions: List<Transaction>,
    categories: List<Category>,
    suggestCategory: (BankAlert) -> String,
    onRecord: (BankAlert, Account, String) -> Unit,
    onResolve: (BankAlert, Boolean) -> Unit,
    onBalance: (BankAlert, Account) -> Unit,
    onDismiss: () -> Unit,
    onAlreadyRecorded: (BankAlert) -> Unit = { a -> onResolve(a, true) }
) {
    val a = alerts.firstOrNull()
    if (a == null) {
        VipModalDialog(
            title = "Банковская сверка", badge = "ЦЕНТР КОНТРОЛЯ",
            iconVector = Icons.Rounded.AccountBalance, onDismiss = onDismiss,
            footer = { ObsidianGoldButton("Закрыть", modifier = Modifier.fillMaxWidth(), onClick = onDismiss) }
        ) {
            DialogGroup("Статус проверки") {
                Text("Нет новых операций или остатков за выбранный период. Проверьте доступ к уведомлениям и SMS в настройках.",
                    style = MaterialTheme.typography.bodyMedium, color = ObsidianTokens.MutedBeige)
            }
        }
        return
    }
    key(a.id, a.operationResolved, a.balanceResolved) {
        val available = accounts.filter { !it.hidden && it.currency == a.currency }
        var accountName by remember(a.id) { mutableStateOf(BankReview.suggestedAccount(a, available)?.name.orEmpty()) }
        var accountMenu by remember { mutableStateOf(false) }
        val account = available.singleOrNull { it.name == accountName }
        val operation = !a.operationResolved && a.amount != null && a.income != null
        val options = categories.filter { it.kind == if (a.income == true) "income" else "expense" }.map { it.name }.distinct()
        var category by remember(a.id) { mutableStateOf(suggestCategory(a).takeIf { it in options } ?: options.firstOrNull().orEmpty()) }
        var categoryMenu by remember { mutableStateOf(false) }
        val matches = if (account != null && operation) BankReview.similarTransactions(a, account, transactions) else emptyList()
        val later = account != null && transactions.any {
            it.balanceApplied && (it.accountName == account.name || it.toAccountName == account.name) && it.timestamp > a.balanceTime
        }
        val near = account != null && a.balance != null && abs(account.balance - a.balance) < 0.005
        val date = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(if (operation) a.timestamp else a.balanceTime))
        VipModalDialog(
            title = if (operation) "Добавить операцию?" else "Сверить баланс?",
            subtitle = "$date • ${a.sources.joinToString(" + ")} • Осталось: ${alerts.size}",
            badge = "БАНКОВСКАЯ СВЕРКА",
            iconVector = Icons.Rounded.AccountBalance,
            onDismiss = onDismiss,
            footer = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ObsidianGoldButton(
                        text = if (operation) { if (matches.isNotEmpty()) "Всё равно добавить" else "Добавить" } else "Скорректировать",
                        icon = Icons.Rounded.Check,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = if (operation) account != null else account != null && !later && !near && a.balance != null,
                        onClick = {
                            account?.let {
                                if (operation) onRecord(a, it, category.ifBlank { "Без категории" })
                                else if (!later && !near && a.balance != null) onBalance(a, it)
                            }
                        }
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ObsidianGlassButton(if (operation) "Не добавлять" else "Оставить как есть",
                            modifier = Modifier.weight(1f), onClick = { onResolve(a, operation) })
                        ObsidianGlassButton("Проверить позже", modifier = Modifier.weight(1f), onClick = onDismiss)
                    }
                }
            }
        ) {
            DialogGroup(if (operation) "Операция из банка" else "Остаток из банка") {
                Text("${a.bank}${if (a.card.isNotBlank()) " •••• ${a.card}" else ""}",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (operation) {
                    Text(a.title, color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.bodyMedium)
                    Text((if (a.income == true) "+" else "−") + money(a.amount!!, a.currency),
                        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold,
                        color = if (a.income == true) ObsidianTokens.Mint else ObsidianTokens.Coral)
                    } else if (a.balance != null) {
                    Text("По уведомлению банка", style = MaterialTheme.typography.labelMedium, color = ObsidianTokens.MutedBeige)
                    Text(money(a.balance, a.currency), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.Gold)
                }
            }
            DialogGroup(if (operation) "Счёт и категория" else "Счёт") {
                if (available.isEmpty()) Text("Создайте счёт в валюте ${a.currency}, затем вернитесь к сверке.", color = ObsidianTokens.Coral)
                else {
                    VipChoiceField(accountName.ifBlank { "Выберите счёт или карту" }, onClick = { accountMenu = true })
                    if (BankReview.suggestedAccount(a, available) == null)
                        Text("Карта не сопоставлена однозначно. Выберите правильный счёт самостоятельно.",
                            style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
                }
                if (operation && options.isNotEmpty()) VipChoiceField("Категория: $category", onClick = { categoryMenu = true })
            }
            if (operation) {
                if (matches.isNotEmpty()) DialogGroup("Возможно, уже записано:") {
                    matches.take(3).forEach { tx ->
                        Text("${tx.title} • ${SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(tx.timestamp))}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Если это та же покупка, выберите «Уже записано».", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
                    ObsidianGlassButton("Уже записано", modifier = Modifier.fillMaxWidth(), onClick = { onAlreadyRecorded(a) })
                }
                if (a.title.contains("перевод", ignoreCase = true) || (!a.balanceResolved && a.balance != null))
                    DialogGroup("Важно") {
                        if (a.title.contains("перевод", ignoreCase = true))
                            Text("Если это перевод между своими счетами, не добавляйте его как доход/расход: внесите перевод отдельно.", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
                        if (!a.balanceResolved && a.balance != null)
                            Text("После решения по операции можно отдельно сверить остаток.", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
                    }
            } else if (a.balance != null) {
                if (account != null) DialogGroup("Сравнение остатков") {
                    Text("В VIP Finance: ${money(account.balance, account.currency)}")
                    Text("Разница: ${money(a.balance - account.balance, account.currency)}", fontWeight = FontWeight.Bold, color = ObsidianTokens.Gold)
                    if (later) Text("После этого уведомления есть более новые операции. Старый остаток не следует применять к текущему балансу.", color = ObsidianTokens.Coral)
                    if (near) Text("Остатки совпадают.", color = ObsidianTokens.Mint)
                }
                DialogGroup("Важно") {
                    Text("Остаток указан на момент уведомления, это не прямой запрос к банку. Коррекция изменяет только учётный остаток, не переводит деньги и не создаёт доход/расход.",
                        style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
                }
            }
        }
        if (accountMenu) VipChoiceDialog(
            title = "Счёт или карта", options = available.map { it.name to it.name }, selected = accountName,
            onDismiss = { accountMenu = false }, onSelected = { accountName = it; accountMenu = false }
        )
        if (categoryMenu) VipChoiceDialog(
            title = "Выбрать категорию", options = options.map { it to it }, selected = category,
            onDismiss = { categoryMenu = false }, onSelected = { category = it; categoryMenu = false }
        )
    }
}
