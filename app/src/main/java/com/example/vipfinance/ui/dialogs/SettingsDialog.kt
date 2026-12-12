package com.example.vipfinance.ui.dialogs

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsDialog(
    c: String,
    auto: Boolean,
    theme: String,
    style: String,
    menu: List<String>,
    time: Long,
    currentPin: String,
    save: (String, Boolean, String, String, List<String>) -> Unit,
    savePin: (String) -> Unit,
    backup: () -> String,
    importBackup: (String) -> Boolean,
    resetData: () -> Unit,
    close: () -> Unit
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var pinText by remember { mutableStateOf(currentPin) }
    var pinVisible by remember { mutableStateOf(false) }
    var smsImportEnabled by remember { mutableStateOf(context.getSharedPreferences("vip_finance", android.content.Context.MODE_PRIVATE).getBoolean("sms_import_enabled", false)) }
    val smsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        smsImportEnabled = granted
        context.getSharedPreferences("vip_finance", android.content.Context.MODE_PRIVATE).edit().putBoolean("sms_import_enabled", granted).apply()
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { uri0 ->
            runCatching { context.contentResolver.openInputStream(uri0)?.bufferedReader()?.use { it.readText() } }
                .getOrNull()?.let { json -> if (importBackup(json)) (context as? Activity)?.recreate() }
        }
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 12.dp
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.95f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.82f)
                                    )
                                )
                            )
                            .padding(horizontal = 22.dp, vertical = 22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Настройки",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Персонализируйте VIP Finance под себя",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                item {
                    SettingsSection(
                        "Основная валюта",
                        "Нажмите, чтобы выбрать валюту баланса и аналитики"
                    ) {
                        SettingsChoiceDropdown(
                            label = "Валюта",
                            value = c,
                            options = currencies.map { it to it },
                            onSelected = { save(it, auto, theme, style, menu) }
                        )
                    }
                }

                item {
                    SettingsToggleRow(
                        title = "Автоконвертация",
                        subtitle = "Автоматически пересчитывать суммы между валютами",
                        checked = auto,
                        onCheckedChange = { save(c, it, theme, style, menu) }
                    )
                }

                item {
                    SettingsToggleRow(
                        title = "Импорт банковских SMS",
                        subtitle = "Добавлять операцию только при однозначной сумме и одном подходящем счёте",
                        checked = smsImportEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                smsImportEnabled = false
                                context.getSharedPreferences("vip_finance", android.content.Context.MODE_PRIVATE).edit().putBoolean("sms_import_enabled", false).apply()
                            } else {
                                smsPermissionLauncher.launch(android.Manifest.permission.RECEIVE_SMS)
                            }
                        }
                    )
                }

                item {
                    SettingsSection(
                        "Внешний вид",
                        "Варианты появляются только после нажатия"
                    ) {
                        SettingsChoiceDropdown(
                            label = "Тема",
                            value = when (theme) {
                                "light" -> "Светлая"
                                "dark" -> "Тёмная"
                                else -> "Системная"
                            },
                            options = listOf(
                                "system" to "Системная",
                                "light" to "Светлая",
                                "dark" to "Тёмная"
                            ),
                            onSelected = { save(c, auto, it, style, menu) }
                        )

                        SettingsChoiceDropdown(
                            label = "Стиль",
                            value = when (style) {
                                "midnight" -> "Midnight"
                                "platinum" -> "Platinum"
                                "emerald" -> "Emerald"
                                "royal" -> "Royal"
                                "rose" -> "Rose"
                                else -> style.replaceFirstChar { it.uppercase() }
                            },
                            options = listOf(
                                "midnight" to "Midnight",
                                "platinum" to "Platinum",
                                "emerald" to "Emerald",
                                "royal" to "Royal",
                                "rose" to "Rose"
                            ),
                            onSelected = { save(c, auto, theme, it, menu) }
                        )
                    }
                }

                item {
                    SettingsSection(
                        "Резервная копия",
                        "Сохраните данные перед переносом или переустановкой"
                    ) {
                        Button(
                            onClick = {
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_TEXT, backup())
                                        },
                                        "Сохранить резервную копию"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Экспортировать JSON", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    SettingsSection(
                        "Безопасность",
                        "Защитите приложение PIN-кодом"
                    ) {
                        var pinTextLocal by remember { mutableStateOf(currentPin) }
                        var pinVisible by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            pinTextLocal,
                            { pinTextLocal = it.filter(Char::isDigit).take(6) },
                            label = { Text("PIN-код (4–6 цифр)") },
                            visualTransformation = if (pinVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(Modifier.fillMaxWidth(), Arrangement.End) {
                            TextButton(onClick = { pinTextLocal = ""; savePin("") }) { Text("Отключить") }
                            Button(onClick = { savePin(pinTextLocal) }, enabled = pinTextLocal.length >= 4) { Text("Сохранить PIN") }
                        }
                    }
                }

                item {
                    SettingsSection(
                        "Импорт резервной копии",
                        "Восстановление данных из JSON"
                    ) {
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) { Text("Импортировать JSON") }
                    }
                }

                item {
                    SettingsSection(
                        "Сброс данных",
                        "Удалит финансовые записи и настройки приложения без возможности отмены"
                    ) {
                        OutlinedButton(
                            onClick = { confirmReset = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Сбросить все данные", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    SettingsSection(
                        "Функции в меню",
                        if (menuExpanded) "Нажмите ещё раз, чтобы свернуть список"
                        else "Нажмите, чтобы показать разделы"
                    ) {
                        OutlinedButton(
                            onClick = { menuExpanded = !menuExpanded },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(if (menuExpanded) "Скрыть разделы" else "Показать разделы")
                        }

                        if (menuExpanded) {
                            (menu + pages.filter { it !in menu }).forEach { pageName ->
                                val visibleInMenu = pageName in menu
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(pageName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            if (visibleInMenu) "Пункт меню • позиция ${menu.indexOf(pageName) + 1} • удерживайте и перетащите"
                                            else "Скрыт из меню",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (visibleInMenu) {
                                        var dragDistance by remember(pageName) { mutableFloatStateOf(0f) }
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .pointerInput(pageName, menu) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragEnd = {
                                                            val step = 48.dp.toPx()
                                                            val moves = (dragDistance / step).toInt()
                                                            if (moves != 0) {
                                                                val updated = menu.toMutableList()
                                                                val from = updated.indexOf(pageName)
                                                                if (from >= 0) {
                                                                    val to = (from + moves).coerceIn(0, updated.lastIndex)
                                                                    if (from != to) {
                                                                        val moving = updated.removeAt(from)
                                                                        updated.add(to, moving)
                                                                        save(c, auto, theme, style, updated)
                                                                    }
                                                                }
                                                            }
                                                            dragDistance = 0f
                                                        },
                                                        onDragCancel = { dragDistance = 0f }
                                                    ) { change, dragAmount ->
                                                        change.consume()
                                                        dragDistance += dragAmount.y
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("☷", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            enabled = menu.indexOf(pageName) > 0,
                                            onClick = {
                                                val updated = menu.toMutableList()
                                                val i = updated.indexOf(pageName)
                                                if (i > 0) {
                                                    val previous = updated[i - 1]
                                                    updated[i - 1] = updated[i]
                                                    updated[i] = previous
                                                    save(c, auto, theme, style, updated)
                                                }
                                            }
                                        ) { Text("↑", fontWeight = FontWeight.Bold) }
                                        IconButton(
                                            enabled = menu.indexOf(pageName) < menu.lastIndex,
                                            onClick = {
                                                val updated = menu.toMutableList()
                                                val i = updated.indexOf(pageName)
                                                if (i >= 0 && i < updated.lastIndex) {
                                                    val next = updated[i + 1]
                                                    updated[i + 1] = updated[i]
                                                    updated[i] = next
                                                    save(c, auto, theme, style, updated)
                                                }
                                            }
                                        ) { Text("↓", fontWeight = FontWeight.Bold) }
                                    }
                                    Switch(
                                        checked = visibleInMenu,
                                        onCheckedChange = { enabled ->
                                            val updated = menu.toMutableList()
                                            if (enabled && pageName !in updated) {
                                                val defaultIndex = pages.indexOf(pageName)
                                                val insertAt = (defaultIndex.coerceAtMost(updated.size))
                                                updated.add(insertAt, pageName)
                                            }
                                            if (!enabled) updated.remove(pageName)
                                            save(c, auto, theme, style, updated)
                                        }
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                            }
                        }
                    }
                }

                if (time > 0) {
                    item {
                        Text(
                            "Курсы обновлены: " +
                                SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(time)),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 22.dp)
                        )
                    }
                }

                item {
                    TextButton(
                        onClick = close,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Закрыть", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Сбросить все данные?") },
            text = {
                Text("Будут удалены счета, операции, категории, бюджеты, долги, цели, напоминания, PIN-код и настройки. Это действие нельзя отменить. Перед сбросом сохраните резервную копию, если данные нужны.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    resetData()
                }) { Text("Сбросить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun SettingsChoiceDropdown(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(value, fontWeight = FontWeight.SemiBold)
                    Text(if (expanded) "⌃" else "⌄")
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.fillMaxWidth(0.82f)
            ) {
                options.forEach { (key, title) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                title,
                                fontWeight = if (title == value) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelected(key)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
