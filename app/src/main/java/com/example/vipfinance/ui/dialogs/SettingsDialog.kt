package com.example.vipfinance.ui.dialogs

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.theme.vipThemeCatalog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsDialog(
    c: String,
    auto: Boolean,
    theme: String,
    style: String,
    bgStyle: String,
    hideBalances: Boolean,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    menu: List<String>,
    time: Long,
    currentPin: String,
    save: (String, Boolean, String, String, String, Boolean, List<String>) -> Unit,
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
    var pinSavedNotice by remember { mutableStateOf(false) }
    var smsImportEnabled by remember {
        mutableStateOf(context.getSharedPreferences("vip_finance", android.content.Context.MODE_PRIVATE).getBoolean("sms_import_enabled", false))
    }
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
                .heightIn(max = 790.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF11141E),
                                        Color(0xFF1A1F2E),
                                        Color(0xFF231F18)
                                    )
                                )
                            )
                            .padding(horizontal = 22.dp, vertical = 20.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("VIP FINANCE • STUDIO", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.80f), fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                                Text("Настройки", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                Text("Темы, фоны, приватность и резервные копии", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f))
                            }
                            Surface(
                                modifier = Modifier.size(34.dp).clip(CircleShape).clickable(onClick = close),
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Box(contentAlignment = Alignment.Center) { Text("✕", color = Color.White, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }

                // VISUAL LUXURY THEME GALLERY
                item {
                    SettingsSection("Цветовой стиль", "Выберите премиальную палитру оформления") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(vipThemeCatalog) { meta ->
                                val active = style == meta.key
                                Surface(
                                    modifier = Modifier
                                        .width(136.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { save(c, auto, theme, meta.key, bgStyle, hideBalances, menu) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = meta.swatchBg,
                                    border = BorderStroke(if (active) 2.5.dp else 1.dp, if (active) meta.swatchPrimary else Color.White.copy(alpha = 0.16f))
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Box(Modifier.size(16.dp).clip(CircleShape).background(meta.swatchPrimary))
                                                Box(Modifier.size(16.dp).clip(CircleShape).background(meta.swatchSecondary))
                                            }
                                            if (active) Text("✓", color = meta.swatchPrimary, fontWeight = FontWeight.ExtraBold)
                                        }
                                        Text(meta.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                        Text(meta.subtitle, color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text("Режим яркости", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("system" to "Авто", "light" to "Светлая", "dark" to "Тёмная").forEach { (key, label) ->
                                FilterChip(
                                    selected = theme == key,
                                    onClick = { save(c, auto, key, style, bgStyle, hideBalances, menu) },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // AMBIENT BACKGROUND SELECTOR
                item {
                    SettingsSection("Фон приложения", "Атмосферное свечение и текстура экрана") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(backgroundStyles) { (key, label) ->
                                FilterChip(
                                    selected = bgStyle == key,
                                    onClick = { save(c, auto, theme, style, key, hideBalances, menu) },
                                    label = { Text(label, fontWeight = FontWeight.SemiBold) }
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsToggleRow(
                        title = "Режим приватности (👁)",
                        subtitle = "Скрывать суммы капитала на главном экране",
                        checked = hideBalances,
                        onCheckedChange = { save(c, auto, theme, style, bgStyle, it, menu) }
                    )
                }

                item {
                    SettingsSection("Основная валюта", "Валюта общего капитала и аналитики") {
                        SettingsChoiceDropdown(
                            label = "Валюта",
                            value = currencyLabel(c),
                            options = currencies.map { it to currencyLabel(it) },
                            onSelected = { save(it, auto, theme, style, bgStyle, hideBalances, menu) }
                        )
                    }
                }

                item {
                    SettingsToggleRow(
                        title = "Автоконвертация",
                        subtitle = "Пересчитывать счета и операции по актуальному курсу",
                        checked = auto,
                        onCheckedChange = { save(c, it, theme, style, bgStyle, hideBalances, menu) }
                    )
                }

                item {
                    SettingsToggleRow(
                        title = "Импорт банковских SMS",
                        subtitle = "Добавлять операцию при однозначной сумме и подходящем счёте",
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

                if (biometricAvailable) {
                    item {
                        SettingsToggleRow(
                            title = "Вход по отпечатку / Face ID",
                            subtitle = "Быстрая разблокировка при установленном PIN-коде",
                            checked = biometricEnabled,
                            onCheckedChange = onToggleBiometric
                        )
                    }
                }

                item {
                    SettingsSection("Безопасность", "Защитите доступ в приложение PIN-кодом") {
                        OutlinedTextField(
                            value = pinText,
                            onValueChange = { pinText = it.filter(Char::isDigit).take(6); pinSavedNotice = false },
                            label = { Text("PIN-код (4–6 цифр)") },
                            visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                TextButton(onClick = { pinVisible = !pinVisible }) {
                                    Text(if (pinVisible) "Скрыть" else "Показать")
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (pinSavedNotice) {
                            Text("PIN-код обновлён ✓", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
                            TextButton(onClick = { pinText = ""; savePin(""); pinSavedNotice = true }) { Text("Отключить") }
                            Button(
                                onClick = { savePin(pinText); pinSavedNotice = true },
                                enabled = pinText.length >= 4,
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("Сохранить PIN") }
                        }
                    }
                }

                item {
                    SettingsSection("Резервная копия", "Экспорт и восстановление всех данных в JSON") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("Экспорт", fontWeight = FontWeight.Bold) }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("Импорт", fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                item {
                    SettingsSection("Разделы меню", if (menuExpanded) "Перетащите или настройте порядок" else "Настройте видимость разделов") {
                        OutlinedButton(
                            onClick = { menuExpanded = !menuExpanded },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(if (menuExpanded) "Скрыть разделы" else "Настроить разделы")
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
                                        Text("${pageIcon(pageName)}  $pageName", fontWeight = FontWeight.SemiBold)
                                        Text(
                                            if (visibleInMenu) "Позиция ${menu.indexOf(pageName) + 1}" else "Скрыт",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (visibleInMenu) {
                                        var dragDistance by remember(pageName) { mutableFloatStateOf(0f) }
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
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
                                                                        save(c, auto, theme, style, bgStyle, hideBalances, updated)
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
                                        ) { Text("⋮⋮", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                                        IconButton(
                                            enabled = menu.indexOf(pageName) > 0,
                                            onClick = {
                                                val updated = menu.toMutableList()
                                                val i = updated.indexOf(pageName)
                                                if (i > 0) {
                                                    val previous = updated[i - 1]
                                                    updated[i - 1] = updated[i]
                                                    updated[i] = previous
                                                    save(c, auto, theme, style, bgStyle, hideBalances, updated)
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
                                                    save(c, auto, theme, style, bgStyle, hideBalances, updated)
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
                                                updated.add(defaultIndex.coerceAtMost(updated.size), pageName)
                                            }
                                            if (!enabled) updated.remove(pageName)
                                            save(c, auto, theme, style, bgStyle, hideBalances, updated)
                                        }
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.10f))
                            }
                        }
                    }
                }

                item {
                    SettingsSection("Опасная зона", "Полный сброс всех данных приложения") {
                        OutlinedButton(
                            onClick = { confirmReset = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                        ) { Text("Сбросить все данные", fontWeight = FontWeight.Bold) }
                    }
                }

                if (time > 0) {
                    item {
                        Text(
                            "Курсы обновлены: " + SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(time)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 22.dp)
                        )
                    }
                }

                item {
                    Button(
                        onClick = close,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Готово", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Сбросить все данные?") },
            text = { Text("Будут удалены счета, операции, категории, бюджеты, долги, цели, напоминания, PIN-код и настройки. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; resetData() }) {
                    Text("Сбросить", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Отмена") } }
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
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(value, fontWeight = FontWeight.SemiBold)
                    Text(if (expanded) "⌃" else "⌄")
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.fillMaxWidth(0.82f)) {
                options.forEach { (key, title) ->
                    DropdownMenuItem(
                        text = { Text(title, fontWeight = if (title == value) FontWeight.Bold else FontWeight.Normal) },
                        onClick = { onSelected(key); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
private fun SettingsToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
