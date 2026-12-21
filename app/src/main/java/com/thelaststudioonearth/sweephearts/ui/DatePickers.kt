package com.thelaststudioonearth.sweephearts.ui

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Material's date picker in a dialog, opened in its typed-input mode. Only dates for which
 * [isAllowed] is true can be picked. The picker works in UTC days, so dates convert through UTC.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerDialogFor(
    initial: LocalDate,
    onPicked: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    isAllowed: (LocalDate) -> Boolean = { true },
) {
    val selectableDates = remember(isAllowed) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = isAllowed(utcMillisToDate(utcTimeMillis))
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        initialDisplayMode = DisplayMode.Input,
        selectableDates = selectableDates,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            // The initial date isn't checked by the picker, so OK ignores it when it isn't allowed.
            TextButton(onClick = { pickerState.selectedDateMillis?.let(::utcMillisToDate)?.takeIf(isAllowed)?.let(onPicked) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = pickerState)
    }
}

private fun utcMillisToDate(utcMillis: Long): LocalDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
