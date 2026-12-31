package com.example.vipfinance.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.vipfinance.subscriptionPickerDate
import com.example.vipfinance.subscriptionPickerMillis
import java.util.Calendar
import java.util.TimeZone

/** Same premium shell and dynamically selected finish as the rest of VIP Finance. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubscriptionDatePicker(currentDate: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    val initial = remember(currentDate) { subscriptionPickerMillis(currentDate) }
    val year = remember(initial) {
        initial?.let { Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = it }.get(Calendar.YEAR) }
    }
    val range = minOf(1900, year ?: 1900)..maxOf(2100, year ?: 2100)
    val state = rememberDatePickerState(initialSelectedDateMillis = initial, yearRange = range)
    VipModalDialog(
        title = "Выбрать дату списания",
        subtitle = "Укажите день в календаре",
        badge = "КАЛЕНДАРЬ",
        iconVector = Icons.Rounded.CalendarMonth,
        onDismiss = onDismiss,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = onDismiss)
            ObsidianGoldButton(
                "Применить дату", icon = Icons.Rounded.Check, modifier = Modifier.weight(1.4f),
                enabled = state.selectedDateMillis != null
            ) { state.selectedDateMillis?.let { onSelect(subscriptionPickerDate(it)) } }
        }
    ) {
        DatePicker(
            state = state, modifier = Modifier.fillMaxWidth(),
            title = null, showModeToggle = false,
            colors = DatePickerDefaults.colors(containerColor = Color.Transparent)
        )
    }
}
