package com.studentpay.manager.ui.components

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.studentpay.manager.R
import com.studentpay.manager.domain.PaymentDates
import com.studentpay.manager.ui.formatDate
import java.time.LocalDate
import java.time.ZoneId

/**
 * A button showing a date (dd/MM/yyyy) that opens the system-style date picker. Whether a date is acceptable
 * (for example "not in the future") is decided by the caller, which owns the error message.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = modifier) {
        Text(formatDate(date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()))
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = PaymentDates.toPicker(date))
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDateChange(PaymentDates.fromPicker(it)) }
                    open = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) {
            DatePicker(state = state)
        }
    }
}
