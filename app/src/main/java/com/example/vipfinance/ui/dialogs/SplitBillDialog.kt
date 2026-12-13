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
    onDismiss: () -> Unit,
    onConfirm: (myExpense: Transaction, friendDebts: List<Debt>) -> Unit
) {
    var title by remember { mutableStateOf("Ужин с друзьями") }
    var totalText by remember { mutableStateOf("") }
    var acc by remember { mutableStateOf(accounts.firstOrNull { !it.hidden }?.name ?: accounts.firstOrNull()?.name.orEmpty()) }
    var cat by remember { mutableStateOf(categories.firstOrNull { it.name.contains("Ресторан", true) }?.name ?: categories.firstOrNull { it.kind == "expense" }?.name ?: "Развлечения") }
    var friendInput by remember { mutableStateOf("") }
    var friends by remember { mutableStateOf(listOf<String>()) }

    val totalAmount = totalText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val participantsCount = friends.size + 1
    val shareAmount = if (totalAmount > 0.0) totalAmount / participantsCount.toDouble() else 0.0
    val currency = accounts.firstOrNull { it.name == acc }?.currency ?: defaultCurrency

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
                enabled = title.isNotBlank() && totalAmount > 0.0 && friends.isNotEmpty() && acc.isNotBlank(),
                modifier = Modifier.weight(1.4f)
            ) {
                val now = System.currentTimeMillis()
                val myTx = Transaction(
                    id = now,
                    title = "$title (моя доля)",
                    amount = shareAmount,
                    income = false,
                    accountName = acc,
                    category = cat,
                    timestamp = now,
                    currency = currency,
                    operationType = "expense",
                    note = "Разделённый чек на $participantsCount чел. (всего ${money(totalAmount, currency)})"
                )
                val debts = friends.mapIndexed { idx, name ->
                    Debt(
                        id = now + idx + 1L,
                        person = name,
                        amount = shareAmount,
                        mine = false,
                        note = "Доля за «$title» (${money(totalAmount, currency)} / $participantsCount)"
                    )
                }
                onConfirm(myTx, debts)
            }
        }
    ) {
        DialogGroup("Общий чек") {
            DialogField("Название", "Например: Бар, Ужин, Поездка", title, { title = it })
            DialogField("Общая сумма ($currency)", "", totalText, { totalText = it })
        }

        DialogGroup("Счёт и категория") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(accounts) { a ->
                    ObsidianChip(a.name, selected = acc == a.name, icon = vipIconVector(a.icon), onClick = { acc = a.name })
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(categories.filter { it.kind == "expense" }.take(10)) { c0 ->
                    ObsidianChip(c0.name, selected = cat == c0.name, icon = vipIconVector(c0.icon), onClick = { cat = c0.name })
                }
            }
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
                    if (clean.isNotBlank() && clean !in friends) {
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

        if (totalAmount > 0.0 && friends.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                shape = RoundedCornerShape(18.dp),
                color = ObsidianTokens.FieldBg,
                border = BorderStroke(1.dp, ObsidianTokens.Gold.copy(alpha = 0.45f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("РАСЧЁТ ДОЛЕЙ", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold)
                    Text("По ${money(shareAmount, currency)} с каждого (${participantsCount} чел.)", fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                    Text("• В расходы: ${money(shareAmount, currency)} ($acc)", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
                    Text("• В долги («Мне должны»): ${friends.size} записей по ${money(shareAmount, currency)}", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.Mint)
                }
            }
        }
    }
}
