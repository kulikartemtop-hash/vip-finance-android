package com.example.vipfinance.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.vipfinance.*
import kotlinx.coroutines.delay
import kotlin.math.sin

private val voiceExamples = listOf(
    "Получил зарплату 2000",
    "Потратил 2800 на бензин с карты Тинькофф",
    "Перевёл 5000 с Тинькофф на наличку",
    "Пришла зарплата 85 тысяч на Тинькофф",
    "Купил кофе за 250 вчера"
)

@Composable
fun VoiceInputCard(
    accounts: List<Account>,
    categories: List<Category>,
    onVoiceTransaction: (Transaction) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var studioOpen by remember { mutableStateOf(false) }
    var exampleIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(3600L)
            exampleIndex = (exampleIndex + 1) % voiceExamples.size
        }
    }

    val cardAccent = ObsidianTokens.Gold
    val pulseTransition = rememberInfiniteTransition(label = "voiceCardPulse")
    val orbScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orbScale"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                studioOpen = true
            },
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianTokens.ShellMid, contentColor = ObsidianTokens.WarmWhite),
        border = BorderStroke(1.1.dp, ObsidianTokens.Gold.copy(alpha = 0.42f)),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(ObsidianTokens.ShellTop, ObsidianTokens.ShellMid, ObsidianTokens.ShellBottom)
                    )
                )
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(cardAccent.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.5f),
                        radius = size.width * 0.45f * orbScale
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.5f),
                    radius = size.width * 0.45f * orbScale
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Glowing Golden Mic Orb
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ObsidianTokens.GoldLight, ObsidianTokens.Gold, ObsidianTokens.GoldDeep)))
                            .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Голосовой ввод",
                            tint = Color(0xFF181204),
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "VIP VOICE  •  AI АССИСТЕНТ",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianTokens.Gold,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            "Голосовой ввод",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianTokens.WarmWhite
                        )
                        Text(
                            "«${voiceExamples[exampleIndex]}»",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianTokens.MutedBeige,
                            maxLines = 1
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianTokens.Gold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ObsidianTokens.Gold.copy(alpha = 0.45f))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = ObsidianTokens.Gold, modifier = Modifier.size(16.dp))
                            Text("Сказать", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.Gold)
                        }
                    }
                }

                // Compact capability strip
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VoiceCapabilityPill("Расходы и доходы", Modifier.weight(1f))
                    VoiceCapabilityPill("Переводы", Modifier.weight(0.75f))
                    VoiceCapabilityPill("Вчера / числа словами", Modifier.weight(1.1f))
                }
            }
        }
    }

    if (studioOpen) {
        VoiceStudioDialog(
            accounts = accounts,
            categories = categories,
            onDismiss = { studioOpen = false },
            onSaveTransactions = { list ->
                list.forEach { onVoiceTransaction(it) }
                studioOpen = false
            }
        )
    }
}

@Composable
private fun VoiceCapabilityPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = ObsidianTokens.MutedBeige,
            maxLines = 1
        )
    }
}

@Composable
internal fun VoiceStudioDialog(
    accounts: List<Account>,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSaveTransactions: (List<Transaction>) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var isListening by remember { mutableStateOf(false) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("Нажмите на микрофон и продиктуйте операцию") }
    var transcript by remember { mutableStateOf("") }
    var drafts by remember { mutableStateOf<List<VoiceParsedDraft>>(emptyList()) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun updateTranscriptAndParse(newText: String, allCandidates: List<String> = listOf(newText)) {
        val (bestText, parsed) = VoiceTransactionParser.chooseBestCandidate(allCandidates, accounts, categories)
        transcript = bestText.ifBlank { VoiceTransactionParser.normalizeRecognizedAmounts(newText) }
        drafts = parsed
        statusText = when {
            parsed.size > 1 -> "Распознано операций: ${parsed.size}. Проверьте и сохраните."
            parsed.size == 1 -> "Операция распознана. Можно сразу записать или поправить."
            transcript.isNotBlank() -> "Не увидел сумму. Скажите, например: «кофе 250 тинькофф»."
            else -> "Нажмите на микрофон и продиктуйте операцию"
        }
    }

    // Fallback system RecognizerIntent if live SpeechRecognizer is unavailable
    val fallbackLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        isListening = false
        rmsLevel = 0f
        val candidates = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        if (candidates.isNotEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            updateTranscriptAndParse(candidates.first(), candidates)
        } else {
            statusText = "Ничего не услышал. Попробуйте ещё раз."
        }
    }

    fun launchFallbackIntent() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 10)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажите: потратил 2800 на бензин с Тинькофф")
        }
        runCatching {
            isListening = true
            statusText = "Слушаю…"
            fallbackLauncher.launch(intent)
        }.onFailure {
            isListening = false
            statusText = "Голосовой ввод недоступен на этом устройстве. Можно ввести фразу текстом ниже."
        }
    }

    fun stopInlineListening() {
        runCatching { speechRecognizer?.stopListening() }
        isListening = false
        rmsLevel = 0f
    }

    fun startInlineListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            launchFallbackIntent()
            return
        }
        runCatching {
            speechRecognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    statusText = "Слушаю… говорите естественно"
                }
                override fun onBeginningOfSpeech() {
                    statusText = "Распознаю речь…"
                }
                override fun onRmsChanged(rmsdB: Float) {
                    rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                }
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    isListening = false
                    rmsLevel = 0f
                    statusText = "Анализирую фразу…"
                }
                override fun onError(error: Int) {
                    isListening = false
                    rmsLevel = 0f
                    if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        statusText = "Не расслышал. Нажмите на микрофон и повторите."
                    } else {
                        launchFallbackIntent()
                    }
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    rmsLevel = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    if (matches.isNotEmpty()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        updateTranscriptAndParse(matches.first(), matches)
                    } else {
                        statusText = "Не удалось распознать речь."
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) {
                        transcript = VoiceTransactionParser.normalizeRecognizedAmounts(partial)
                        drafts = VoiceTransactionParser.parseAll(transcript, accounts, categories)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 10)
            }
            isListening = true
            statusText = "Подключаю микрофон…"
            sr.startListening(intent)
        }.onFailure {
            launchFallbackIntent()
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startInlineListening()
        else launchFallbackIntent()
    }

    fun triggerVoice() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (isListening) {
            stopInlineListening()
            return
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) startInlineListening()
        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    // Auto-start listening cleanly when opening the studio if permission already granted
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted && SpeechRecognizer.isRecognitionAvailable(context)) {
            delay(200L)
            startInlineListening()
        }
    }

    Dialog(
        onDismissRequest = { stopInlineListening(); onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ObsidianDialogSurface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 820.dp),
            accentGlow = if (isListening) ObsidianTokens.Mint else ObsidianTokens.Gold
        ) {
            Column(Modifier.fillMaxWidth()) {
                ObsidianDialogHeader(
                    badge = if (isListening) "СЛУШАЮ" else "VIP VOICE STUDIO",
                    title = "Голосовой ассистент",
                    subtitle = statusText,
                    icon = Icons.Rounded.Mic,
                    accent = if (isListening) ObsidianTokens.Mint else ObsidianTokens.Gold,
                    onClose = { stopInlineListening(); onDismiss() }
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .animateContentSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Live Pulsing Mic Button + Animated 15-bar Gold Equalizer
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            VoiceOrbAndEqualizer(
                                isListening = isListening,
                                rmsLevel = rmsLevel,
                                onClick = { triggerVoice() }
                            )
                        }
                    }

                    // 2. Editable Live Transcript Field
                    item {
                        DialogGroup("Распознанная фраза (можно поправить)") {
                            ObsidianTextField(
                                value = transcript,
                                onValueChange = { txt ->
                                    transcript = txt
                                    drafts = VoiceTransactionParser.parseAll(txt, accounts, categories)
                                },
                                label = "Ваша команда",
                                placeholder = "Например: потратил 2800 на бензин с Тинькофф",
                                minLines = 2,
                                trailingIcon = {
                                    if (transcript.isNotBlank()) {
                                        IconButton(onClick = { transcript = ""; drafts = emptyList() }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Очистить", tint = ObsidianTokens.MutedBeige)
                                        }
                                    }
                                }
                            )
                        }
                    }

                    // 3. Interactive Parsed Operation Cards (Editable Type / Account / Category!)
                    if (drafts.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    if (drafts.size > 1) "РАСПОЗНАННЫЕ ОПЕРАЦИИ (${drafts.size})" else "РАЗБОР ОПЕРАЦИИ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianTokens.Gold,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.1.sp
                                )
                                drafts.forEachIndexed { idx, draft ->
                                    val t = draft.transaction
                                    val isTransfer = t.operationType == "transfer"
                                    val accent = when {
                                        isTransfer -> ObsidianTokens.Gold
                                        t.income -> ObsidianTokens.Mint
                                        else -> ObsidianTokens.Coral
                                    }
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(20.dp),
                                        color = ObsidianTokens.SurfaceInner,
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                                    ) {
                                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                                Surface(
                                                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                                        if (!isTransfer) {
                                                            val toggled = t.copy(
                                                                income = !t.income,
                                                                operationType = if (!t.income) "income" else "expense"
                                                            )
                                                            drafts = drafts.mapIndexed { i, d -> if (i == idx) d.copy(transaction = toggled) else d }
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = accent.copy(alpha = 0.16f)
                                                ) {
                                                    Text(
                                                        when {
                                                            isTransfer -> "⇄ Перевод"
                                                            t.income -> "↗ Доход (нажмите для смены)"
                                                            else -> "↘ Расход (нажмите для смены)"
                                                        },
                                                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = accent
                                                    )
                                                }
                                                Text(
                                                    draft.dateLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ObsidianTokens.MutedBeige
                                                )
                                            }

                                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                                                    Text(
                                                        if (isTransfer) "${t.accountName} → ${t.toAccountName}" else "${t.category} • ${t.accountName}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = ObsidianTokens.MutedBeige
                                                    )
                                                }
                                                Text(
                                                    (if (isTransfer) "⇄ " else if (t.income) "+ " else "− ") + formatVoiceAmount(t.amount) + " " + sym(t.currency),
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = accent
                                                )
                                            }

                                            // Quick account switcher inside parsed card
                                            if (!isTransfer && accounts.size > 1) {
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    items(accounts.filter { !it.hidden }) { acc ->
                                                        ObsidianChip(
                                                            label = acc.name,
                                                            selected = t.accountName == acc.name,
                                                            icon = vipIconVector(acc.icon),
                                                            onClick = {
                                                                val updated = t.copy(accountName = acc.name, currency = acc.currency)
                                                                drafts = drafts.mapIndexed { i, d -> if (i == idx) d.copy(transaction = updated) else d }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Quick Example Commands (Tap to test immediately!)
                    item {
                        DialogGroup("Примеры голосовых команд (нажмите для теста)") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                voiceExamples.forEach { sample ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(13.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                stopInlineListening()
                                                updateTranscriptAndParse(sample)
                                            },
                                        shape = RoundedCornerShape(13.dp),
                                        color = ObsidianTokens.FieldBg,
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ObsidianTokens.Gold, modifier = Modifier.size(15.dp))
                                            Text(sample, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.WarmWhite)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ObsidianGlassButton(
                        text = if (isListening) "Стоп" else "Заново",
                        icon = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        accent = if (isListening) ObsidianTokens.Coral else ObsidianTokens.Gold,
                        modifier = Modifier.weight(1f),
                        onClick = { triggerVoice() }
                    )
                    ObsidianGoldButton(
                        text = if (drafts.size > 1) "Записать (${drafts.size})" else "Записать",
                        icon = Icons.Rounded.Check,
                        enabled = drafts.isNotEmpty(),
                        modifier = Modifier.weight(1.4f),
                        onClick = {
                            stopInlineListening()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSaveTransactions(drafts.map { it.transaction })
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceOrbAndEqualizer(
    isListening: Boolean,
    rmsLevel: Float,
    onClick: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "voiceWave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "wavePhase"
    )
    val smoothRms by animateFloatAsState(
        targetValue = if (isListening) rmsLevel.coerceIn(0.18f, 1f) else 0.08f,
        animationSpec = tween(110),
        label = "smoothRms"
    )
    val equalizerAccent = ObsidianTokens.Gold
    val equalizerDeep = ObsidianTokens.GoldDeep
    val orbColor by animateColorAsState(
        targetValue = if (isListening) ObsidianTokens.Mint else ObsidianTokens.Gold,
        label = "orbCol"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            modifier = Modifier.size(104.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val pulse = if (isListening) (0.78f + smoothRms * 0.22f) else 0.72f
                drawCircle(
                    brush = Brush.radialGradient(listOf(orbColor.copy(alpha = 0.28f), Color.Transparent), center = c, radius = size.width * 0.50f * pulse),
                    center = c,
                    radius = size.width * 0.50f * pulse
                )
                if (isListening) {
                    drawCircle(
                        color = orbColor.copy(alpha = 0.45f),
                        radius = size.width * (0.36f + smoothRms * 0.12f),
                        center = c,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        if (isListening) Brush.linearGradient(listOf(ObsidianTokens.Mint, Color(0xFF39A890)))
                        else Brush.linearGradient(listOf(ObsidianTokens.GoldLight, ObsidianTokens.Gold, ObsidianTokens.GoldDeep))
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                    contentDescription = "Микрофон",
                    tint = Color(0xFF141206),
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        // 15-bar Gold/Mint live audio equalizer
        Canvas(modifier = Modifier.fillMaxWidth(0.76f).height(34.dp)) {
            val count = 15
            val barW = 4.dp.toPx()
            val gap = (size.width - count * barW) / (count - 1)
            val centerIdx = (count - 1) / 2f
            for (i in 0 until count) {
                val distFactor = 1f - (kotlin.math.abs(i - centerIdx) / (centerIdx + 1f)) * 0.65f
                val wave = if (isListening) {
                    (0.32f + 0.68f * ((sin(phase + i * 0.65f) + 1f) / 2f)) * smoothRms * distFactor
                } else {
                    0.16f * distFactor
                }
                val h = (size.height * wave).coerceAtLeast(5.dp.toPx())
                val x = i * (barW + gap)
                val y = (size.height - h) / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        if (isListening) listOf(ObsidianTokens.Mint, equalizerAccent)
                        else listOf(equalizerAccent.copy(alpha = 0.55f), equalizerDeep.copy(alpha = 0.35f))
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW, barW)
                )
            }
        }
    }
}
