package com.example.vipfinance.ui.dialogs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vipfinance.*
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
        AlertDialog(onDismissRequest = onDismiss, title = { Text("Банковская сверка") },
            text = { Text("Нет новых операций или остатков за выбранный период. Проверьте доступ к уведомлениям и SMS в настройках.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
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
            it.balanceApplied && (it.accountName == account.name || it.toAccountName == account.name) && it.timestamp > a.timestamp + 60_000
        }
        val near = account != null && a.balance != null && abs(account.balance - a.balance) < 0.005
        val date = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(a.timestamp))
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (operation) "Добавить операцию?" else "Сверить баланс?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${a.bank}${if (a.card.isNotBlank()) " •••• ${a.card}" else ""}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("$date • ${a.sources.joinToString(" + ")} • Осталось: ${alerts.size}", style = MaterialTheme.typography.bodySmall)
                    if (operation) {
                        Text(a.title, style = MaterialTheme.typography.titleMedium)
                        Text((if (a.income == true) "+" else "−") + money(a.amount!!, a.currency),
                            style = MaterialTheme.typography.headlineSmall,
                            color = if (a.income == true) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                    }
                    if (available.isEmpty()) Text("Создайте счёт в валюте ${a.currency}, затем вернитесь к сверке.", color = MaterialTheme.colorScheme.error)
                    else {
                        Box {
                            OutlinedButton(onClick = { accountMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(accountName.ifBlank { "Выберите счёт или карту" })
                            }
                            DropdownMenu(expanded = accountMenu, onDismissRequest = { accountMenu = false }) {
                                available.forEach { acc -> DropdownMenuItem(text = { Text(acc.name) }, onClick = { accountName = acc.name; accountMenu = false }) }
                            }
                        }
                        if (BankReview.suggestedAccount(a, available) == null) Text("Карта не сопоставлена однозначно. Выберите правильный счёт самостоятельно.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (operation) {
                        if (options.isNotEmpty()) Box {
                            OutlinedButton(onClick = { categoryMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Категория: $category") }
                            DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                                options.forEach { cat -> DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; categoryMenu = false }) }
                            }
                        }
                        if (matches.isNotEmpty()) {
                            Text("Возможно, уже записано:", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            matches.take(3).forEach { tx ->
                                Text("${tx.title} • ${SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(tx.timestamp))}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("Если это та же покупка, выберите «Уже записано».", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { onAlreadyRecorded(a) }, modifier = Modifier.fillMaxWidth()) { Text("Уже записано") }
                        }
                        if (a.title.contains("перевод", ignoreCase = true))
                            Text("Если это перевод между своими счетами, не добавляйте его как доход/расход: внесите перевод отдельно.", style = MaterialTheme.typography.bodySmall)
                        if (!a.balanceResolved && a.balance != null)
                            Text("После решения по операции можно отдельно сверить остаток.", style = MaterialTheme.typography.bodySmall)
                    } else if (a.balance != null) {
                        Text("По уведомлению банка: ${money(a.balance, a.currency)}", fontWeight = FontWeight.Bold)
                        if (account != null) {
                            Text("В VIP Finance: ${money(account.balance, account.currency)}")
                            Text("Разница: ${money(a.balance - account.balance, account.currency)}")
                            if (later) Text("После этого уведомления есть более новые операции. Старый остаток не следует применять к текущему балансу.", color = MaterialTheme.colorScheme.error)
                            if (near) Text("Остатки совпадают.", color = MaterialTheme.colorScheme.tertiary)
                        }
                        Text("Остаток указан на момент уведомления, это не прямой запрос к банку. Коррекция изменяет только учётный остаток, не переводит деньги и не создаёт доход/расход.", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Проверить позже") }
                }
            },
            confirmButton = {
                if (operation) TextButton(enabled = account != null, onClick = { account?.let { onRecord(a, it, category.ifBlank { "Без категории" }) } }) {
                    Text(if (matches.isNotEmpty()) "Всё равно добавить" else "Добавить")
                } else TextButton(enabled = account != null && !later && !near && a.balance != null, onClick = { account?.let { onBalance(a, it) } }) { Text("Скорректировать") }
            },
            dismissButton = {
                TextButton(onClick = { onResolve(a, operation) }) { Text(if (operation) "Не добавлять" else "Оставить как есть") }
            }
        )
    }
}
