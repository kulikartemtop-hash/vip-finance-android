package com.example.vipfinance.ui.dialogs

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.vipfinance.BankReviewRepository
import com.example.vipfinance.BANK_WINDOWS
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import com.example.vipfinance.ui.theme.vipThemeCatalog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsDialog(
    guestMode: Boolean = false,
    c: String,
    auto: Boolean,
    theme: String,
    style: String,
    bgStyle: String,
    hideBalances: Boolean,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    notificationsEnabled: Boolean,
    onToggleNotifications: (Boolean) -> Unit,
    shakeToHide: Boolean,
    onToggleShakeToHide: (Boolean) -> Unit,
    screenSecurity: Boolean,
    onToggleScreenSecurity: (Boolean) -> Unit,
    hasGuestPin: Boolean,
    saveGuestPin: (String) -> Unit,
    homeBlocks: List<String>,
    onSaveHomeBlocks: (List<String>) -> Unit,
    autoBackupEnabled: Boolean,
    onToggleAutoBackup: (Boolean) -> Unit,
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
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }
    var homeBuilderExpanded by remember { mutableStateOf(false) }
    var guestPinText by remember { mutableStateOf("") }
    var guestPinSaved by remember { mutableStateOf(false) }
    var showEncryptExportDialog by remember { mutableStateOf(false) }
    var pendingEncryptedImport by remember { mutableStateOf<String?>(null) }
    var backupSnapshots by remember { mutableStateOf(if (guestMode) emptyList() else com.example.vipfinance.AutoBackupManager.listSnapshots(context)) }
    var backupNotice by remember { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }
    var pinText by remember { mutableStateOf(currentPin) }
    var pinVisible by remember { mutableStateOf(false) }
    var pinSavedNotice by remember { mutableStateOf(false) }
    var smsImportEnabled by remember {
        mutableStateOf(!guestMode && context.getSharedPreferences("vip_finance", android.content.Context.MODE_PRIVATE).getBoolean("sms_import_enabled", false))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!guestMode) onToggleNotifications(granted)
    }
    var bankHours by remember { mutableIntStateOf(BankReviewRepository.hours(context)) }
    var smsHistoryGranted by remember { mutableStateOf(!guestMode && BankReviewRepository.canReadSms(context)) }
    val smsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        if (!guestMode) {
            smsHistoryGranted = BankReviewRepository.canReadSms(context)
            smsImportEnabled = smsHistoryGranted || BankReviewRepository.canReceiveSms(context)
            BankReviewRepository.setSmsEnabled(context, smsImportEnabled)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { uri0 ->
            runCatching { context.contentResolver.openInputStream(uri0)?.bufferedReader()?.use { it.readText() } }
                .getOrNull()?.let { raw ->
                    if (com.example.vipfinance.EncryptedBackup.isEncrypted(raw)) {
                        pendingEncryptedImport = raw
                    } else if (importBackup(raw)) {
                        (context as? Activity)?.recreate()
                    }
                }
        }
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ObsidianDialogSurface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 810.dp),
            accentGlow = ObsidianTokens.Gold
        ) {
            Column(Modifier.fillMaxWidth()) {
                ObsidianDialogHeader(
                    badge = "VIP STUDIO",
                    title = "Настройки",
                    subtitle = "Темы, фоны, приватность и резервные копии",
                    icon = Icons.Rounded.Tune,
                    onClose = close
                )
                HorizontalDivider(color = ObsidianTokens.Gold.copy(alpha = 0.22f))

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. THEME GALLERY & BRIGHTNESS
                    item {
                        SettingsSection("Цветовой стиль", "Три премиальные темы оформления") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                vipThemeCatalog.forEach { meta ->
                                    val active = style == meta.key
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                save(c, auto, "dark", meta.key, bgStyle, hideBalances, menu)
                                            },
                                        shape = RoundedCornerShape(18.dp),
                                        color = meta.swatchBg,
                                        border = BorderStroke(
                                            width = if (active) 2.dp else 1.dp,
                                            color = if (active) meta.swatchPrimary else Color.White.copy(alpha = 0.14f)
                                        )
                                    ) {
                                        Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Box(Modifier.size(48.dp, 38.dp).clip(RoundedCornerShape(10.dp)).background(
                                                androidx.compose.ui.graphics.Brush.linearGradient(listOf(meta.swatchBg, meta.swatchPrimary.copy(alpha = 0.7f), meta.swatchSecondary))
                                            ).border(1.dp, meta.swatchPrimary.copy(alpha = 0.6f), RoundedCornerShape(10.dp)))
                                            Column(Modifier.weight(1f)) {
                                                Text(meta.title, color = Color(0xFFF4F6F9), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                                Text(meta.subtitle, color = Color(0xFFBFC8D4), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                            }
                                            if (active) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Выбрана: ${meta.title}", tint = meta.swatchPrimary, modifier = Modifier.size(24.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(2.dp))
                            Text("РЕЖИМ ЯРКОСТИ", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianTokens.FieldBg,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                            ) {
                                Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(
                                        Triple("system", "Авто", Icons.Rounded.Contrast),
                                        Triple("light", "Светлая", Icons.Rounded.LightMode),
                                        Triple("dark", "Тёмная", Icons.Rounded.DarkMode)
                                    ).forEach { (key, label, icon) ->
                                        val active = theme == key
                                        val segBg by animateColorAsState(if (active) ObsidianTokens.Gold.copy(alpha = 0.22f) else Color.Transparent, label = "thSegBg")
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(segBg)
                                                .border(1.dp, if (active) ObsidianTokens.Gold.copy(alpha = 0.65f) else Color.Transparent, RoundedCornerShape(11.dp))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    save(c, auto, key, style, bgStyle, hideBalances, menu)
                                                }
                                                .padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(icon, contentDescription = null, tint = if (active) ObsidianTokens.Gold else ObsidianTokens.MutedBeige, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(label, color = if (active) ObsidianTokens.WarmWhite else ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelSmall, fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. AMBIENT BACKGROUND
                    item {
                        SettingsSection("Фон приложения", "Атмосферное свечение и текстура экрана") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(backgroundStyles) { (key, label) ->
                                    ObsidianChip(
                                        label = label,
                                        selected = bgStyle == key,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            save(c, auto, theme, style, key, hideBalances, menu)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 2.5 HOME SCREEN CONSTRUCTOR (v13.0)
                    item {
                        SettingsSection("Конструктор Главной", "Включайте и меняйте порядок блоков Главного экрана") {
                            ObsidianGlassButton(
                                text = if (homeBuilderExpanded) "Скрыть блоки Главной" else "Настроить блоки Главной",
                                icon = if (homeBuilderExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ViewAgenda,
                                modifier = Modifier.fillMaxWidth()
                            ) { homeBuilderExpanded = !homeBuilderExpanded }
                            if (homeBuilderExpanded) {
                                val allBlocks = homeBlocks + com.example.vipfinance.FinanceStore.DEFAULT_HOME_BLOCKS.filter { it !in homeBlocks }
                                allBlocks.forEach { blockKey ->
                                    val enabled = blockKey in homeBlocks
                                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            com.example.vipfinance.FinanceStore.homeBlockLabel(blockKey),
                                            modifier = Modifier.weight(1f),
                                            color = if (enabled) ObsidianTokens.WarmWhite else ObsidianTokens.MutedBeige,
                                            fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                        if (enabled) {
                                            val idx = homeBlocks.indexOf(blockKey)
                                            IconButton(enabled = idx > 0, onClick = {
                                                val list = homeBlocks.toMutableList()
                                                val tmp = list[idx - 1]; list[idx - 1] = list[idx]; list[idx] = tmp
                                                onSaveHomeBlocks(list)
                                            }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, tint = ObsidianTokens.Gold)
                                            }
                                            IconButton(enabled = idx < homeBlocks.lastIndex, onClick = {
                                                val list = homeBlocks.toMutableList()
                                                val tmp = list[idx + 1]; list[idx + 1] = list[idx]; list[idx] = tmp
                                                onSaveHomeBlocks(list)
                                            }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = ObsidianTokens.Gold)
                                            }
                                        }
                                        Switch(
                                            checked = enabled,
                                            enabled = blockKey != "hero",
                                            onCheckedChange = { on ->
                                                val list = homeBlocks.toMutableList()
                                                if (on && blockKey !in list) list.add(blockKey)
                                                if (!on && blockKey != "hero") list.remove(blockKey)
                                                onSaveHomeBlocks(list)
                                            },
                                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF1A1304), checkedTrackColor = ObsidianTokens.Gold)
                                        )
                                    }
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                                }
                            }
                        }
                    }

                    // 3. PRIVACY & CURRENCY
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Vibration,
                            title = "Встряхни, чтобы скрыть баланс",
                            subtitle = "Shake-to-Hide: мгновенно прячет суммы в метро или кафе",
                            checked = shakeToHide,
                            onCheckedChange = onToggleShakeToHide
                        )
                    }
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Security,
                            title = "Защита экрана (FLAG_SECURE)",
                            subtitle = "Скрывает экран в списке недавних и запрещает скриншоты",
                            checked = screenSecurity,
                            onCheckedChange = onToggleScreenSecurity
                        )
                    }
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.VisibilityOff,
                            title = "Режим приватности",
                            subtitle = "Скрывать суммы капитала на главном экране и виджете",
                            checked = hideBalances,
                            onCheckedChange = { save(c, auto, theme, style, bgStyle, it, menu) }
                        )
                    }

                    item {
                        SettingsSection("Основная валюта", "Валюта общего капитала и аналитики") {
                            SettingsChoiceDropdown(
                                label = "Валюта учёта",
                                value = currencyLabel(c),
                                options = currencies.map { it to currencyLabel(it) },
                                onSelected = { save(it, auto, theme, style, bgStyle, hideBalances, menu) }
                            )
                        }
                    }

                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.CurrencyExchange,
                            title = "Автоконвертация",
                            subtitle = "Пересчитывать счета и операции по актуальному курсу",
                            checked = auto,
                            onCheckedChange = { save(c, it, theme, style, bgStyle, hideBalances, menu) }
                        )
                    }

                    if (!guestMode) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Sms,
                            title = "Импорт банковских SMS",
                            subtitle = if (smsHistoryGranted) "История SMS доступна; только подтверждение банковских операций" else "История SMS требует разрешения Android; новые SMS — при доступе",
                            checked = smsImportEnabled,
                            onCheckedChange = { enabled ->
                                if (!enabled) {
                                    smsImportEnabled = false
                                    context.getSharedPreferences("vip_finance", android.content.Context.MODE_PRIVATE).edit().putBoolean("sms_import_enabled", false).apply()
                                } else {
                                    smsPermissionLauncher.launch(arrayOf(android.Manifest.permission.RECEIVE_SMS, android.Manifest.permission.READ_SMS))
                                }
                            }
                        )
                    }

                    item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Период банковской сверки", fontWeight = FontWeight.Bold)
                            Text("При запуске проверяем доступные пуши, SMS и уведомления о чеках. Личные сообщения и коды не сохраняются.", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BANK_WINDOWS.forEach { hours ->
                                    FilterChip(selected = bankHours == hours, onClick = {
                                        bankHours = hours
                                        BankReviewRepository.setHours(context, hours)
                                    }, label = { Text("$hours ч") })
                                }
                            }
                            if (smsImportEnabled && !smsHistoryGranted) TextButton(onClick = {
                                smsPermissionLauncher.launch(arrayOf(android.Manifest.permission.RECEIVE_SMS, android.Manifest.permission.READ_SMS))
                            }) { Text("Запросить доступ к истории SMS") }
                        }
                    }

                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "Push-уведомления",
                            subtitle = "Напоминания о платежах и подписках в 09:00",
                            checked = notificationsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && !com.example.vipfinance.NotificationHelper.hasPermission(context)) {
                                    notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onToggleNotifications(enabled)
                                }
                            }
                        )
                    }

                    // 4. SECURITY
                    if (biometricAvailable) {
                        item {
                            SettingsToggleRow(
                                icon = Icons.Rounded.Fingerprint,
                                title = "Вход по отпечатку / Face ID",
                                subtitle = "Быстрая разблокировка при установленном PIN-коде",
                                checked = biometricEnabled,
                                onCheckedChange = onToggleBiometric
                            )
                        }
                    }

                    item {
                        SettingsSection("Защита PIN-кодом", "Установите 4–6 цифр для защиты входа") {
                            ObsidianTextField(
                                value = pinText,
                                onValueChange = { pinText = it.filter(Char::isDigit).take(6); pinSavedNotice = false },
                                label = "PIN-код (4–6 цифр)",
                                visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { pinVisible = !pinVisible }) {
                                        Icon(
                                            imageVector = if (pinVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = null,
                                            tint = ObsidianTokens.Gold
                                        )
                                    }
                                }
                            )
                            if (pinSavedNotice) {
                                Text("PIN-код обновлён ✓", color = ObsidianTokens.Mint, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ObsidianGlassButton("Отключить", modifier = Modifier.weight(1f)) {
                                    pinText = ""; savePin(""); pinSavedNotice = true
                                }
                                ObsidianGoldButton(
                                    text = "Сохранить PIN",
                                    icon = Icons.Rounded.Lock,
                                    enabled = pinText.length >= 4,
                                    modifier = Modifier.weight(1.25f)
                                ) {
                                    savePin(pinText); pinSavedNotice = true
                                }
                            }
                        }
                    }

                    item {
                        SettingsSection("Ложный PIN (Режим гостя)", if (hasGuestPin) "Гостевой PIN активен — при вводе откроется запасной профиль" else "Запасной PIN для показа чистого профиля при посторонних") {
                            ObsidianTextField(
                                value = guestPinText,
                                onValueChange = { guestPinText = it.filter(Char::isDigit).take(6); guestPinSaved = false },
                                label = "Гостевой PIN (4–6 цифр)",
                                visualTransformation = PasswordVisualTransformation()
                            )
                            if (guestPinSaved) Text("Гостевой PIN обновлён ✓", color = ObsidianTokens.Mint, style = MaterialTheme.typography.labelMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ObsidianGlassButton("Отключить", modifier = Modifier.weight(1f)) {
                                    guestPinText = ""; saveGuestPin(""); guestPinSaved = true
                                }
                                ObsidianGoldButton("Сохранить", icon = Icons.Rounded.Shield, enabled = guestPinText.length >= 4, modifier = Modifier.weight(1.25f)) {
                                    saveGuestPin(guestPinText); guestPinSaved = true
                                }
                            }
                        }
                    }

                    // 5. BACKUP (Plain + AES-256 Encrypted + Weekly Auto-Backup)
                    item {
                        SettingsSection("Резервная копия и AES-256", "Обычный JSON, зашифрованный архив и еженедельные снимки") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ObsidianGoldButton("AES-256 экспорт", icon = Icons.Rounded.EnhancedEncryption, modifier = Modifier.weight(1.15f)) {
                                    showEncryptExportDialog = true
                                }
                                ObsidianGlassButton("Импорт", icon = Icons.Rounded.Download, accent = ObsidianTokens.Gold, modifier = Modifier.weight(0.85f)) {
                                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                                }
                            }
                            ObsidianGlassButton("Обычный JSON экспорт", icon = Icons.Rounded.UploadFile, modifier = Modifier.fillMaxWidth()) {
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_TEXT, backup())
                                        },
                                        "Сохранить резервную копию"
                                    )
                                )
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Автобэкап раз в неделю", fontWeight = FontWeight.Bold, color = ObsidianTokens.WarmWhite)
                                    Text("Хранит до 8 последних снимков локально", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                                }
                                Switch(
                                    checked = autoBackupEnabled,
                                    onCheckedChange = onToggleAutoBackup,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF1A1304), checkedTrackColor = ObsidianTokens.Gold)
                                )
                            }
                            ObsidianGlassButton("Сделать автоснимок сейчас", icon = Icons.Rounded.Backup, accent = ObsidianTokens.Mint, modifier = Modifier.fillMaxWidth()) {
                                val entry = com.example.vipfinance.AutoBackupManager.createSnapshot(context, com.example.vipfinance.FinanceStore(context))
                                backupSnapshots = com.example.vipfinance.AutoBackupManager.listSnapshots(context)
                                backupNotice = if (entry != null) "Снимок создан (${entry.displayName})" else "Не удалось создать снимок"
                            }
                            if (backupNotice.isNotBlank()) {
                                Text(backupNotice, color = ObsidianTokens.Mint, style = MaterialTheme.typography.labelSmall)
                            }
                            backupSnapshots.take(4).forEach { snap ->
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(snap.displayName, style = MaterialTheme.typography.labelMedium, color = ObsidianTokens.WarmWhite, fontWeight = FontWeight.SemiBold)
                                        Text("${snap.sizeKb} КБ", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                                    }
                                    TextButton(onClick = {
                                        val content = runCatching { snap.file.readText(Charsets.UTF_8) }.getOrNull()
                                        if (content != null && importBackup(content)) (context as? Activity)?.recreate()
                                    }) { Text("Восстановить", color = ObsidianTokens.Gold, style = MaterialTheme.typography.labelSmall) }
                                    IconButton(onClick = { com.example.vipfinance.AutoBackupManager.shareSnapshot(context, snap.file) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, tint = ObsidianTokens.MutedBeige, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    }

                    // 6. MENU ORDER
                    item {
                        SettingsSection("Разделы меню", if (menuExpanded) "Настройте видимость и порядок" else "Управляйте списком разделов") {
                            ObsidianGlassButton(
                                text = if (menuExpanded) "Скрыть разделы" else "Настроить разделы",
                                icon = if (menuExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                modifier = Modifier.fillMaxWidth()
                            ) { menuExpanded = !menuExpanded }

                            if (menuExpanded) {
                                (menu + pages.filter { it !in menu }).forEach { pageName ->
                                    val visibleInMenu = pageName in menu
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(pageIconVector(pageName), contentDescription = null, tint = ObsidianTokens.Gold, modifier = Modifier.size(19.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(pageName, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.WarmWhite)
                                            Text(
                                                if (visibleInMenu) "Позиция ${menu.indexOf(pageName) + 1}" else "Скрыт",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ObsidianTokens.MutedBeige
                                            )
                                        }
                                        if (visibleInMenu) {
                                            var dragDistance by remember(pageName) { mutableFloatStateOf(0f) }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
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
                                            ) { Icon(Icons.Rounded.DragIndicator, contentDescription = null, tint = ObsidianTokens.Gold, modifier = Modifier.size(18.dp)) }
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
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color(0xFF1A1304),
                                                checkedTrackColor = ObsidianTokens.Gold,
                                                uncheckedThumbColor = ObsidianTokens.MutedBeige,
                                                uncheckedTrackColor = ObsidianTokens.FieldBg
                                            )
                                        )
                                    }
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
                                }
                            }
                        }
                    }

                    // 7. DANGER ZONE
                    if (!guestMode) item {
                        SettingsSection("Опасная зона", "Полный сброс всех записей и настроек") {
                            ObsidianGlassButton(
                                text = "Сбросить все данные",
                                icon = Icons.Rounded.DeleteForever,
                                accent = ObsidianTokens.Coral,
                                modifier = Modifier.fillMaxWidth()
                            ) { confirmReset = true }
                        }
                    }

                    if (time > 0) {
                        item {
                            Text(
                                "Курсы обновлены: " + SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(time)),
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianTokens.MutedBeige,
                                modifier = Modifier.padding(horizontal = 22.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                    ObsidianGoldButton("Готово", icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth(), onClick = close)
                }
            }
        }
    }

    if (showEncryptExportDialog) {
        var encPass by remember { mutableStateOf("") }
        VipModalDialog(
            title = "Зашифрованный бэкап AES-256",
            subtitle = "Придумайте пароль для шифрования резервной копии",
            badge = "AES-256-GCM",
            iconVector = Icons.Rounded.EnhancedEncryption,
            onDismiss = { showEncryptExportDialog = false },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { showEncryptExportDialog = false }
                ObsidianGoldButton("Зашифровать", icon = Icons.Rounded.Lock, enabled = encPass.length >= 4, modifier = Modifier.weight(1.3f)) {
                    val encrypted = com.example.vipfinance.EncryptedBackup.encrypt(backup(), encPass)
                    showEncryptExportDialog = false
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_TEXT, encrypted)
                            },
                            "Зашифрованный бэкап VIP Finance"
                        )
                    )
                }
            }
        ) {
            DialogGroup("Пароль шифрования (от 4 символов)") {
                ObsidianTextField(encPass, { encPass = it }, label = "Пароль", visualTransformation = PasswordVisualTransformation())
            }
        }
    }

    pendingEncryptedImport?.let { rawEncrypted ->
        var decPass by remember { mutableStateOf("") }
        var decError by remember { mutableStateOf("") }
        VipModalDialog(
            title = "Расшифровка бэкапа",
            subtitle = "Введите пароль от зашифрованного файла AES-256",
            badge = "AES-256-GCM",
            iconVector = Icons.Rounded.LockOpen,
            onDismiss = { pendingEncryptedImport = null },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { pendingEncryptedImport = null }
                ObsidianGoldButton("Восстановить", icon = Icons.Rounded.Check, enabled = decPass.length >= 4, modifier = Modifier.weight(1.3f)) {
                    val plain = com.example.vipfinance.EncryptedBackup.decrypt(rawEncrypted, decPass)
                    if (plain != null && importBackup(plain)) {
                        pendingEncryptedImport = null
                        (context as? Activity)?.recreate()
                    } else {
                        decError = "Неверный пароль или повреждённый файл"
                    }
                }
            }
        ) {
            DialogGroup("Пароль") {
                ObsidianTextField(decPass, { decPass = it; decError = "" }, label = "Введите пароль", visualTransformation = PasswordVisualTransformation())
                if (decError.isNotBlank()) Text(decError, color = ObsidianTokens.Coral, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (confirmReset) {
        VipModalDialog(
            title = "Сбросить все данные?",
            subtitle = "Это действие необратимо",
            badge = "ВНИМАНИЕ",
            iconVector = Icons.Rounded.WarningAmber,
            accentColor = MaterialTheme.colorScheme.error,
            onDismiss = { confirmReset = false },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { confirmReset = false }
                ObsidianGoldButton("Сбросить", icon = Icons.Rounded.DeleteForever, danger = true, modifier = Modifier.weight(1.2f)) {
                    confirmReset = false
                    resetData()
                }
            }
        ) {
            Text(
                "Будут удалены счета, операции, категории, бюджеты, долги, цели, напоминания, кэшбэк, PIN-код и настройки. Перед сбросом сохраните резервную копию.",
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = ObsidianTokens.MutedBeige
            )
        }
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
        Text(label, style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige, fontWeight = FontWeight.SemiBold)
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).clickable { expanded = true },
                shape = RoundedCornerShape(15.dp),
                color = ObsidianTokens.FieldBg,
                contentColor = ObsidianTokens.WarmWhite,
                border = BorderStroke(1.dp, ObsidianTokens.Gold.copy(alpha = 0.35f))
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(value, fontWeight = FontWeight.Bold, color = ObsidianTokens.WarmWhite)
                    Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = ObsidianTokens.Gold)
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.fillMaxWidth(0.78f).background(ObsidianTokens.SurfaceInner)
            ) {
                options.forEach { (key, title) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                title,
                                color = if (title == value) ObsidianTokens.Gold else ObsidianTokens.WarmWhite,
                                fontWeight = if (title == value) FontWeight.ExtraBold else FontWeight.Normal
                            )
                        },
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
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ObsidianTokens.SurfaceInner,
            contentColor = ObsidianTokens.WarmWhite,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianTokens.SurfaceInner,
        contentColor = ObsidianTokens.WarmWhite,
        border = BorderStroke(1.dp, if (checked) ObsidianTokens.Gold.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.10f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (checked) ObsidianTokens.Gold.copy(alpha = 0.18f) else ObsidianTokens.FieldBg)
                    .border(1.dp, if (checked) ObsidianTokens.Gold.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (checked) ObsidianTokens.Gold else ObsidianTokens.MutedBeige, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontWeight = FontWeight.Bold, color = ObsidianTokens.WarmWhite)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF1A1304),
                    checkedTrackColor = ObsidianTokens.Gold,
                    uncheckedThumbColor = ObsidianTokens.MutedBeige,
                    uncheckedTrackColor = ObsidianTokens.FieldBg
                )
            )
        }
    }
}


