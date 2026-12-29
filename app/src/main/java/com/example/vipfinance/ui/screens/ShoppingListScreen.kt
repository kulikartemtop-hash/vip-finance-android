package com.example.vipfinance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.ui.components.*

@Composable
internal fun ShoppingListScreen(
    items: List<ShoppingItem>,
    accounts: List<Account>,
    categories: List<Category>,
    currency: String,
    onAdd: (ShoppingItem) -> Unit,
    onToggle: (ShoppingItem) -> Unit,
    onDelete: (ShoppingItem) -> Unit,
    onCheckout: (checkedItems: List<ShoppingItem>, totalAmount: Double, account: Account, category: String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var nameInput by remember { mutableStateOf("") }
    var priceInput by remember { mutableStateOf("") }
    var showCheckoutDialog by remember { mutableStateOf(false) }

    val checkedItems = remember(items) { items.filter { it.checked } }
    val checkedTotal = remember(checkedItems) { checkedItems.sumOf { it.estimatedPrice } }
    val allTotal = remember(items) { items.sumOf { it.estimatedPrice } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianTokens.ShellMid, contentColor = ObsidianTokens.WarmWhite),
                border = BorderStroke(1.2.dp, ObsidianTokens.Gold.copy(alpha = 0.45f))
            ) {
                Box(
                    Modifier.fillMaxWidth()
                        .background(Brush.linearGradient(listOf(ObsidianTokens.ShellTop, ObsidianTokens.ShellMid, ObsidianTokens.ShellBottom)))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("УМНЫЙ СПИСОК ПОКУПОК", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
                            Column {
                                Text("В корзине (${checkedItems.size}/${items.size})", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                                Text(money(checkedTotal, currency), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                            }
                            ObsidianGoldButton(
                                text = "Закрыть чек",
                                icon = Icons.Rounded.ShoppingCartCheckout,
                                enabled = checkedItems.isNotEmpty(),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showCheckoutDialog = true
                                }
                            )
                        }
                        Text("Весь список ориентировочно: ${money(allTotal, currency)}", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                    }
                }
            }
        }

        // Quick Add Bar
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Что купить") },
                            placeholder = { Text("Молоко, хлеб…") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = priceInput,
                            onValueChange = { priceInput = it },
                            label = { Text("Цена") },
                            placeholder = { Text("150") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    Button(
                        onClick = {
                            val clean = nameInput.trim()
                            if (clean.isNotBlank()) {
                                val price = priceInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAdd(ShoppingItem(name = clean, estimatedPrice = price))
                                nameInput = ""
                                priceInput = ""
                            }
                        },
                        enabled = nameInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Добавить в список", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = "Список покупок пуст",
                    description = "Накидайте позиции перед походом в магазин, отметьте галочками и закройте чек в 1 касание.",
                    iconVector = Icons.Rounded.ShoppingCart
                )
            }
        } else {
            val ordered = items.sortedBy { it.checked }
            items(ordered, key = { it.id }) { item ->
                VipCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    borderColor = if (item.checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggle(item)
                    }
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.checked, onCheckedChange = { onToggle(item) })
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.name,
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            if (item.estimatedPrice > 0.0) {
                                Text(money(item.estimatedPrice, currency), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(onClick = { onDelete(item) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showCheckoutDialog) {
        var finalTotalText by remember(checkedTotal) { mutableStateOf(if (checkedTotal > 0.0) "%.0f".format(checkedTotal) else "") }
        var selectedAcc by remember { mutableStateOf(accounts.firstOrNull { !it.hidden }?.name ?: accounts.firstOrNull()?.name.orEmpty()) }
        var selectedCat by remember { mutableStateOf(categories.firstOrNull { it.name == "Продукты" }?.name ?: categories.firstOrNull { it.kind == "expense" }?.name ?: "Продукты") }
        val finalAmount = finalTotalText.replace(',', '.').toDoubleOrNull() ?: 0.0
        val accObj = accounts.firstOrNull { it.name == selectedAcc }

        VipModalDialog(
            title = "Закрыть чек",
            subtitle = "Отмечено товаров: ${checkedItems.size} — запишем одним расходом",
            badge = "CHECKOUT",
            iconVector = Icons.Rounded.ShoppingCartCheckout,
            onDismiss = { showCheckoutDialog = false },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { showCheckoutDialog = false }
                ObsidianGoldButton(
                    text = "Списать",
                    icon = Icons.Rounded.Check,
                    enabled = finalAmount > 0.0 && accObj != null,
                    modifier = Modifier.weight(1.4f)
                ) {
                    accObj?.let {
                        onCheckout(checkedItems, finalAmount, it, selectedCat)
                        showCheckoutDialog = false
                    }
                }
            }
        ) {
            DialogGroup("Итоговая сумма чека") {
                DialogField("Сумма (${accObj?.currency ?: currency})", "Скорректируйте по реальному чеку", finalTotalText, { finalTotalText = it })
            }
            DialogGroup("Счёт списания") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts) { a -> ObsidianChip(a.name, selected = selectedAcc == a.name, icon = vipIconVector(a.icon), onClick = { selectedAcc = a.name }) }
                }
            }
            DialogGroup("Категория") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories.filter { it.kind == "expense" }.take(10)) { z ->
                        ObsidianChip(z.name, selected = selectedCat == z.name, icon = vipIconVector(z.icon), onClick = { selectedCat = z.name })
                    }
                }
            }
        }
    }
}
