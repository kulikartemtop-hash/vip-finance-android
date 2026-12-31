package com.example.vipfinance.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** A single themed choice control for settings, review and nested pickers. */
@Composable
internal fun VipChoiceField(value: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianTokens.FieldBg, contentColor = ObsidianTokens.WarmWhite,
        border = BorderStroke(1.dp, ObsidianTokens.Gold.copy(alpha = 0.38f))
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = ObsidianTokens.WarmWhite)
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = ObsidianTokens.Gold)
        }
    }
}

@Composable
internal fun VipChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onDismiss: () -> Unit,
    onSelected: (String) -> Unit
) {
    VipModalDialog(
        title = title, badge = "ВЫБОР", iconVector = Icons.Rounded.Tune,
        onDismiss = onDismiss,
        footer = { ObsidianGlassButton("Отмена", modifier = Modifier.fillMaxWidth(), onClick = onDismiss) }
    ) {
        DialogGroup("Доступные варианты") {
            options.forEach { (key, title) ->
                val active = selected == key
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable { onSelected(key) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) ObsidianTokens.Gold.copy(alpha = 0.15f) else ObsidianTokens.FieldBg,
                    border = BorderStroke(1.dp, if (active) ObsidianTokens.Gold else ObsidianTokens.Hairline),
                    contentColor = ObsidianTokens.WarmWhite
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), color = ObsidianTokens.WarmWhite, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                        if (active) Icon(Icons.Rounded.Check, contentDescription = "Выбрано", tint = ObsidianTokens.Gold, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
