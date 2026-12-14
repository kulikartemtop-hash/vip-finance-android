package com.example.vipfinance.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun Converter(c: String, r: Map<String, Double>, loading: Boolean, rateTime: Long) {
    var amount by remember { mutableStateOf("1000") }
    var from by remember { mutableStateOf(c) }
    var to by remember { mutableStateOf(if (c == "USD") "RUB" else "USD") }
    val v = amount.replace(',', '.').toDoubleOrNull()
    val out = v?.let { ExchangeRates.convert(it, from, to, r) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF12141E), contentColor = Color(0xFFF4EFE6)),
                border = BorderStroke(1.2.dp, ObsidianTokens.Gold.copy(alpha = 0.45f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF11121B), Color(0xFF1A1B29), Color(0xFF231E16))))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("КОНВЕРТЕР ВАЛЮТ • ЦБ РФ / ECB", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                        Text(
                            out?.let { money(it, to) } ?: "0,00 $to",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianTokens.WarmWhite
                        )
                        val meta = when {
                            loading -> "Обновляем котировки…"
                            rateTime > 0L -> "Курсы обновлены: " + SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(rateTime))
                            else -> "Актуальные курсы валют"
                        }
                        Text(meta, style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                    }
                }
            }
        }

        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Сумма ($from)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Из валюты", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        FilledTonalButton(
                            onClick = { val tmp = from; from = to; to = tmp },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Поменять")
                        }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        currencies.forEach { x -> FilterChip(from == x, { from = x }, label = { Text(currencyLabel(x)) }) }
                    }
                    Text("В валюту", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        currencies.forEach { x -> FilterChip(to == x, { to = x }, label = { Text(currencyLabel(x)) }) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Receipt(
    uri: Uri?,
    text: String,
    setUri: (Uri?) -> Unit,
    setText: (String) -> Unit,
    account: Account?,
    categories: List<Category>,
    prepare: (Transaction) -> Unit,
    onImportTransactions: (List<Transaction>) -> Unit
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) {
            setUri(u)
            runCatching { InputImage.fromFilePath(context, u) }.onSuccess { image ->
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                    .addOnSuccessListener { result -> setText(result.text.ifBlank { "Текст не найден." }) }
                    .addOnFailureListener { setText("Не удалось распознать текст.") }
            }
        }
    }
    var pendingStatementImport by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var importMessage by remember { mutableStateOf("") }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            runCatching {
                val mime = context.contentResolver.getType(u).orEmpty()
                val name = u.lastPathSegment.orEmpty().lowercase(Locale.getDefault())
                val isPdf = mime.contains("pdf", true) || name.endsWith(".pdf")
                val bytes = context.contentResolver.openInputStream(u)?.use { it.readBytes() } ?: ByteArray(0)
                if (isPdf) BankStatementParser.parsePdfBytes(bytes, account)
                else BankStatementParser.parse(String(bytes, Charsets.UTF_8), account)
            }.onSuccess { result ->
                pendingStatementImport = result.transactions
                importMessage = result.message
            }.onFailure {
                pendingStatementImport = emptyList()
                importMessage = "Не удалось прочитать файл. Проверьте формат PDF/CSV/TXT."
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        VipVectorBadge(Icons.Rounded.DocumentScanner, MaterialTheme.colorScheme.primary, size = 46.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Умные чеки (OCR)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text("Автоматическое распознавание суммы и категории по фото", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(onClick = { launcher.launch("image/*") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Выбрать фото чека", fontWeight = FontWeight.Bold)
                    }
                    if (uri != null) Text("Выбран файл: ${uri.lastPathSegment}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    if (text.isNotBlank()) {
                        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                        }
                        val draft = parseReceiptDraft(text, account, categories)
                        if (draft != null) {
                            VipCard(modifier = Modifier.fillMaxWidth(), borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("НАЙДЕНА ОПЕРАЦИЯ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                                    Text(draft.title, fontWeight = FontWeight.Bold)
                                    Text(money(draft.amount, draft.currency), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                    Text("Дата: " + SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(draft.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Button(onClick = { prepare(draft) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                                        Text("Проверить и добавить", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            Text("Сумма в чеке не найдена. Попробуйте более чёткое фото.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        VipVectorBadge(Icons.Rounded.AccountBalance, MaterialTheme.colorScheme.secondary, size = 46.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Выписки из банка", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text("Прямой парсинг PDF, CSV и TXT выписок банков", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/pdf", "text/csv", "text/plain", "text/comma-separated-values")) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Выбрать файл выписки", fontWeight = FontWeight.Bold)
                    }
                    if (importMessage.isNotBlank()) {
                        Text(importMessage, style = MaterialTheme.typography.bodySmall, color = if (pendingStatementImport.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    }
                    if (pendingStatementImport.isNotEmpty()) {
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Предварительный просмотр (${pendingStatementImport.size})", fontWeight = FontWeight.Bold)
                                pendingStatementImport.take(5).forEach { row ->
                                    Text("${SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(row.timestamp))} • ${row.title} • ${if (row.income) "+" else "−"}${money(row.amount, row.currency)}", style = MaterialTheme.typography.bodySmall)
                                }
                                Button(onClick = {
                                    onImportTransactions(pendingStatementImport)
                                    pendingStatementImport = emptyList()
                                    importMessage = "Операции переданы на подтверждение."
                                }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                                    Text("Проверить и импортировать", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
