package com.example.vipfinance.ui.dialogs

import android.app.Activity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.vipfinance.AppUpdater
import com.example.vipfinance.UpdateUiState
import java.util.Locale

private val GoldChampagne = Color(0xFFD9B86C)
private val GoldDeep = Color(0xFF9F7A32)
private val GoldLight = Color(0xFFF3DC9B)
private val MintGlow = Color(0xFF7CE6D5)
private val ObsidianGlass = Color(0xFF171622)
private val ObsidianInner = Color(0xFF21202F)
private val WarmWhite = Color(0xFFF4EFE6)
private val MutedBeige = Color(0xFFB3ACA0)

private fun formatMb(bytes: Long): String = "%.1f МБ".format(Locale.US, bytes / (1024.0 * 1024.0))

@Composable
internal fun BackgroundUpdatePill(
    state: UpdateUiState.Downloading,
    onExpand: () -> Unit
) {
    val fraction = if (state.totalBytes > 0L) (state.downloadedBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val pct = (fraction * 100f).toInt()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onExpand),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianGlass,
        contentColor = WarmWhite,
        border = BorderStroke(1.dp, GoldChampagne.copy(alpha = 0.45f))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = GoldChampagne, modifier = Modifier.size(16.dp))
                    Text("Обновление ${state.version}…", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = WarmWhite)
                }
                Text(if (state.totalBytes > 0L) "$pct%" else formatMb(state.downloadedBytes), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = GoldChampagne)
            }
            ObsidianGlowProgressBar(progress = fraction)
        }
    }
}

@Composable
internal fun AppUpdateDialogHost(activity: Activity?) {
    val state = AppUpdater.uiState
    if (state is UpdateUiState.Hidden) return
    if (state is UpdateUiState.Downloading && state.inBackground) return

    Dialog(
        onDismissRequest = { AppUpdater.dismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = ObsidianGlass,
            contentColor = WarmWhite,
            border = BorderStroke(1.2.dp, GoldChampagne.copy(alpha = 0.48f)),
            tonalElevation = 16.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF1D1B2A),
                                Color(0xFF14131E),
                                Color(0xFF1A171C)
                            )
                        )
                    )
            ) {
                // Subtle golden halo at top
                Canvas(Modifier.matchParentSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(GoldChampagne.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = size.width * 0.72f
                        ),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 0.72f
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Gold VIP UPDATE Pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GoldChampagne.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, GoldChampagne.copy(alpha = 0.55f))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when (state) {
                                    is UpdateUiState.UpToDate -> Icons.Rounded.Verified
                                    is UpdateUiState.Error -> Icons.Rounded.ErrorOutline
                                    else -> Icons.Rounded.Download
                                },
                                contentDescription = null,
                                tint = GoldChampagne,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "VIP UPDATE",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldChampagne,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.4.sp
                            )
                        }
                    }

                    Text(
                        "СИСТЕМНОЕ ОБНОВЛЕНИЕ • VIP PRIVATE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedBeige,
                        letterSpacing = 1.3.sp,
                        textAlign = TextAlign.Center
                    )

                    when (state) {
                        is UpdateUiState.Checking -> {
                            Text("Проверка обновлений…", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = WarmWhite, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(4.dp))
                            CircularProgressIndicator(color = GoldChampagne, strokeWidth = 3.dp, modifier = Modifier.size(38.dp))
                            Text("Сверяем вашу сборку с последним релизом", style = MaterialTheme.typography.bodySmall, color = MutedBeige, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(4.dp))
                            GlassSecondaryButton("Закрыть", Modifier.fillMaxWidth()) { AppUpdater.dismiss() }
                        }

                        is UpdateUiState.UpToDate -> {
                            Text("Установлена актуальная версия", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = WarmWhite, textAlign = TextAlign.Center)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = ObsidianInner,
                                border = BorderStroke(1.dp, MintGlow.copy(alpha = 0.30f))
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        Modifier.size(40.dp).clip(CircleShape).background(MintGlow.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintGlow, modifier = Modifier.size(22.dp))
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("VIP Finance ${state.currentVersion}", fontWeight = FontWeight.ExtraBold, color = WarmWhite)
                                        Text("Все последние улучшения и патчи уже активны", style = MaterialTheme.typography.bodySmall, color = MutedBeige)
                                    }
                                }
                            }
                            GoldPrimaryButton("Отлично", Icons.Rounded.Check, Modifier.fillMaxWidth()) { AppUpdater.dismiss() }
                        }

                        is UpdateUiState.Available -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Доступна новая версия ${state.version}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = WarmWhite, textAlign = TextAlign.Center)
                                val sizeStr = if (state.sizeBytes > 0L) "Atelier Private Edition — ${formatMb(state.sizeBytes)}" else "Atelier Private Edition"
                                Text(sizeStr, style = MaterialTheme.typography.bodySmall, color = MutedBeige)
                            }
                            if (state.releaseNotes.isNotBlank()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = ObsidianInner,
                                    border = BorderStroke(1.dp, GoldChampagne.copy(alpha = 0.22f))
                                ) {
                                    Text(
                                        state.releaseNotes.take(360),
                                        modifier = Modifier.padding(14.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarmWhite.copy(alpha = 0.88f)
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassSecondaryButton("Позже", Modifier.weight(1f)) { AppUpdater.dismiss() }
                                GoldPrimaryButton("Обновить", Icons.Rounded.Download, Modifier.weight(1.25f)) {
                                    activity?.let {
                                        AppUpdater.startDownload(it, state.version, state.downloadUrl, state.sizeBytes, state.releaseNotes)
                                    }
                                }
                            }
                        }

                        is UpdateUiState.Downloading -> {
                            val fraction = if (state.totalBytes > 0L) (state.downloadedBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                            val pct = (fraction * 100f).toInt()
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Загрузка версии ${state.version}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = WarmWhite, textAlign = TextAlign.Center)
                                if (state.totalBytes > 0L) {
                                    Text("Atelier Private Edition — ${formatMb(state.totalBytes)}", style = MaterialTheme.typography.bodySmall, color = MutedBeige)
                                }
                            }

                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
                                    Text("Скачивание обновления…", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = WarmWhite)
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(if (state.totalBytes > 0L) "$pct%" else "…", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = GoldChampagne)
                                        Text(
                                            if (state.totalBytes > 0L) "${formatMb(state.downloadedBytes)} из ${formatMb(state.totalBytes)}"
                                            else formatMb(state.downloadedBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedBeige
                                        )
                                    }
                                }
                                ObsidianGlowProgressBar(progress = fraction)
                                val speedMb = state.speedBytesPerSec / (1024.0 * 1024.0)
                                val statusLine = buildString {
                                    if (speedMb > 0.05) append("Скорость: %.1f МБ/с".format(Locale.US, speedMb))
                                    if (state.etaSeconds > 0L) {
                                        if (isNotEmpty()) append(" • ")
                                        append("Осталось ~${state.etaSeconds} сек")
                                    }
                                }
                                if (statusLine.isNotBlank()) {
                                    Text(statusLine, style = MaterialTheme.typography.labelSmall, color = MutedBeige)
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassSecondaryButton("В фоне", Modifier.weight(1f)) { AppUpdater.dismiss() }
                                GlassSecondaryButton("Отмена", Modifier.weight(1f)) { AppUpdater.cancelDownload() }
                            }
                        }

                        is UpdateUiState.ReadyToInstall -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Версия ${state.version} готова", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = WarmWhite, textAlign = TextAlign.Center)
                                Text("Загрузка завершена на 100%", style = MaterialTheme.typography.bodySmall, color = MintGlow, fontWeight = FontWeight.SemiBold)
                            }
                            ObsidianGlowProgressBar(progress = 1f)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassSecondaryButton("Позже", Modifier.weight(1f)) { AppUpdater.dismiss() }
                                GoldPrimaryButton("Установить", Icons.Rounded.DownloadDone, Modifier.weight(1.3f)) {
                                    activity?.let { AppUpdater.installApk(it, state.apkFile) }
                                }
                            }
                        }

                        is UpdateUiState.Error -> {
                            Text("Не удалось обновить", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = WarmWhite, textAlign = TextAlign.Center)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF2B181E),
                                border = BorderStroke(1.dp, Color(0xFFFF7A7A).copy(alpha = 0.35f))
                            ) {
                                Text(state.message, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFD8D8), textAlign = TextAlign.Center)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassSecondaryButton("Закрыть", Modifier.weight(1f)) { AppUpdater.dismiss() }
                                GoldPrimaryButton("Повторить", Icons.Rounded.Refresh, Modifier.weight(1.2f)) {
                                    activity?.let { AppUpdater.checkNow(it) }
                                }
                            }
                        }

                        UpdateUiState.Hidden -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ObsidianGlowProgressBar(progress: Float) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "updateGlowProgress"
    )
    Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
        val barH = 8.dp.toPx()
        val y = (size.height - barH) / 2f
        val corner = CornerRadius(barH, barH)

        // Track
        drawRoundRect(
            color = Color(0xFF2B2A3A),
            topLeft = Offset(0f, y),
            size = Size(size.width, barH),
            cornerRadius = corner
        )

        val fillW = (size.width * animated).coerceAtLeast(if (animated > 0f) barH else 0f)
        if (fillW > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(GoldDeep, GoldChampagne, MintGlow)),
                topLeft = Offset(0f, y),
                size = Size(fillW, barH),
                cornerRadius = corner
            )
            // Glowing tip orb
            val tipCenter = Offset(fillW.coerceAtMost(size.width - 6.dp.toPx()), size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(listOf(MintGlow.copy(alpha = 0.65f), Color.Transparent), center = tipCenter, radius = 12.dp.toPx()),
                center = tipCenter,
                radius = 12.dp.toPx()
            )
            drawCircle(color = Color.White, radius = 4.dp.toPx(), center = tipCenter)
        }
    }
}

@Composable
private fun GoldPrimaryButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(GoldLight, GoldChampagne, GoldDeep)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = Color(0xFF1A1304), modifier = Modifier.size(18.dp))
            Text(text, color = Color(0xFF1A1304), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun GlassSecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianInner,
        contentColor = WarmWhite,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, color = WarmWhite, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        }
    }
}
