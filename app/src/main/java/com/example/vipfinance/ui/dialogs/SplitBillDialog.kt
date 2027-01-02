package com.example.vipfinance.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vipfinance.*
import com.example.vipfinance.ui.components.*

@Composable
internal fun SplitBillDialog(
    accounts: List<Account>,
    categories: List<Category>,
    defaultCurrency: String,
    transactions: List<Transaction>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Double, List<String>, Long?) -> Unit
) {
    var title by remember { mutableStateOf("Ужин с друзьями") }
    var totalText by remember { mutableStateOf("") }
    var acc by remember { mutableStateOf(accounts.firstOrNull { !it.hidden }?.name ?: accounts.firstOrNull()?.name.orEmpty()) }
    var cat by remember { mutableStateOf(categories.firstOrNull { it.name.contains("Ресторан", true) }?.name ?: categories.firstOrNull { it.kind == "expense" }?.name ?: "Развлечения") }
    var friendInput by remember { mutableStateOf("") }
    var friends by remember { mutableStateOf(listOf<String>()) }

    var existingId by remember { mutableStateOf<Long?>(null) }
    var newConfirmed by remember { mutableStateOf(false) }
    val totalAmount = totalText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val participantsCount = friends.size + 1
    val currency = accounts.firstOrNull { it.name == acc }?.currency ?: defaultCurrency

    val shares = splitShares(totalAmount, currency, participantsCount)
    val eligible = transactions.filter { it.accountName == acc && it.currency == currency && !it.income && it.operationType == "expense" && it.balanceApplied && it.splitTotal == null && it.recurringId == null && it.repeat == "Не повторять" && it.roundUpDebit == null && moneyMinor(it.amount, currency) == moneyMinor(totalAmount, currency) }
    val selectedExisting = eligible.firstOrNull { it.id == existingId }

    VipModalDialog(
        title = "Разделить чек",
        subtitle = "Ваша доля уйдёт в Расходы, доли друзей — в Долги",
        badge = "SPLIT BILL",
        iconVector = Icons.Rounded.Groups,
        onDismiss = onDismiss,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = onDismiss)
            ObsidianGoldButton(
                text = "Разделить",
                icon = Icons.Rounded.Check,
                enabled = title.isNotBlank() && shares != null && friends.isNotEmpty() && acc.isNotBlank() && (eligible.isEmpty() || newConfirmed || selectedExisting != null),
                modifier = Modifier.weight(1.4f)
            ) {
                onConfirm(title, acc, cat, totalAmount, friends, selectedExisting?.id)
            }
        }
    ) {
        DialogGroup("Общий чек") {
            DialogField("Название", "Например: Бар, Ужин, Поездка", title, { title = it })
            DialogField("Общая сумма ($currency)", "", totalText, { totalText = it; existingId = null; newConfirmed = false })
        }

        DialogGroup("Счёт и категория") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(accounts) { a ->
                    ObsidianChip(a.name, selected = acc == a.name, icon = vipIconVector(a.icon), onClick = { acc = a.name; existingId = null; newConfirmed = false })
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(categories.filter { it.kind == "expense" }.take(10)) { c0 ->
                    ObsidianChip(c0.name, selected = cat == c0.name, icon = vipIconVector(c0.icon), onClick = { cat = c0.name })
                }
            }
        }

        if (eligible.isNotEmpty()) DialogGroup("Чек уже записан?") {
            ObsidianChip("Новое списание", selected = newConfirmed, onClick = { existingId = null; newConfirmed = true })
            eligible.sortedByDescending { it.timestamp }.take(30).forEach { purchase ->
                ObsidianChip("${purchase.title} • ${money(purchase.amount, currency)} • ${java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date(purchase.timestamp))}",
                    selected = existingId == purchase.id, onClick = { existingId = purchase.id; newConfirmed = false; title = purchase.title; cat = purchase.category })
            }
            Text("Если оплата уже учтена, выберите её — повторного списания не будет.", style = MaterialTheme.typography.bodySmall)
        }

        DialogGroup("Участники (${participantsCount} чел.)") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ObsidianTextField(
                    value = friendInput,
                    onValueChange = { friendInput = it },
                    label = "Имя друга",
                    placeholder = "Например: Саня",
                    modifier = Modifier.weight(1f)
                )
                ObsidianGoldButton(
                    text = "+",
                    enabled = friendInput.isNotBlank(),
                    modifier = Modifier.width(52.dp)
                ) {
                    val clean = friendInput.trim()
                    if (clean.isNotBlank() && friends.none { it.equals(clean, true) }) {
                        friends = friends + clean
                    }
                    friendInput = ""
                }
            }
            if (friends.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(friends) { name ->
                        ObsidianChip(
                            label = "$name ✕",
                            selected = true,
                            accent = ObsidianTokens.Mint,
                            onClick = { friends = friends.filterNot { it == name } }
                        )
                    }
                }
            } else {
                Text("Добавьте хотя бы одного друга, чтобы разделить счёт.", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
            }
        }

        if (shares != null && friends.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                shape = RoundedCornerShape(18.dp),
                color = ObsidianTokens.FieldBg,
                border = BorderStroke(1.dp, ObsidianTokens.Gold.copy(alpha = 0.45f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("РАСЧЁТ ДОЛЕЙ", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold)
                    Text("Ваша доля: ${money(shares.first(), currency)}", fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                    Text(if (selectedExisting != null) "• Счёт уже списан; остаток не меняется" else "• Списание: ${money(totalAmount, currency)} ($acc)", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
                    Text("• Мне должны: ${friends.mapIndexed { i, name -> "$name — ${money(shares[i + 1], currency)}" }.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.Mint)
                }
            }
        }
    }
}

@Composable
internal fun SplitRepaymentDialog(debt: Debt, accounts: List<Account>, transactions: List<Transaction>, onDismiss: () -> Unit,
                                 onConfirm: (String, Double, Long?) -> Unit) {
    val valid = accounts.filter { it.currency == debt.currency }
    var account by remember { mutableStateOf(valid.firstOrNull { !it.hidden }?.name ?: valid.firstOrNull()?.name.orEmpty()) }
    var amountText by remember { mutableStateOf(fromMinor((moneyMinor(debt.amount, debt.currency) ?: 0L) - (moneyMinor(debt.paid, debt.currency) ?: 0L), debt.currency).toString()) }
    var existingId by remember { mutableStateOf<Long?>(null) }
    var newConfirmed by remember { mutableStateOf(false) }
    val amount = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val minor = moneyMinor(amount, debt.currency)
    val maximum = (moneyMinor(debt.amount, debt.currency) ?: 0L) - (moneyMinor(debt.paid, debt.currency) ?: 0L)
    val eligible = transactions.filter { it.accountName == account && it.currency == debt.currency && it.income && it.operationType == "income" &&
        it.balanceApplied && it.reimbursementDebtId == null && it.recurringId == null && it.repeat == "Не повторять" && moneyMinor(it.amount, debt.currency) == minor }
    VipModalDialog(title = "Возврат долга", subtitle = debt.person, iconVector = Icons.Rounded.AccountBalanceWallet, onDismiss = onDismiss, footer = {
        ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = onDismiss)
        ObsidianGoldButton("Записать", modifier = Modifier.weight(1f),
            enabled = account.isNotBlank() && minor != null && minor in 1L..maximum && (eligible.isEmpty() || newConfirmed || eligible.any { it.id == existingId })) {
            onConfirm(account, amount, existingId)
        }
    }) {
        DialogGroup("Осталось вернуть ${money(debt.outstanding(), debt.currency)}") {
            DialogField("Сумма (${debt.currency})", "", amountText, { amountText = it; existingId = null; newConfirmed = false })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(valid) { a -> ObsidianChip(a.name, selected = account == a.name, onClick = { account = a.name; existingId = null; newConfirmed = false }) }
            }
            if (valid.isEmpty()) Text("Создайте счёт в валюте долга.")
        }
        if (eligible.isNotEmpty()) DialogGroup("Возврат уже записан?") {
            ObsidianChip("Новое поступление", selected = existingId == null, onClick = { existingId = null; newConfirmed = false })
            eligible.sortedByDescending { it.timestamp }.take(30).forEach { receipt ->
                ObsidianChip("${receipt.title} • ${java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date(receipt.timestamp))}",
                    selected = existingId == receipt.id, onClick = { existingId = receipt.id; newConfirmed = false })
            }
        }
        Text("Возврат увеличивает баланс выбранного счёта, но не считается доходом.", modifier = Modifier.padding(horizontal = 18.dp))
    }
}
