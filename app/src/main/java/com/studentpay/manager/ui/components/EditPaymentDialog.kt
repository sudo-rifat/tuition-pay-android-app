package com.studentpay.manager.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.studentpay.manager.R
import com.studentpay.manager.domain.Months
import com.studentpay.manager.domain.Payment
import com.studentpay.manager.domain.PaymentAmount
import com.studentpay.manager.domain.PaymentDates
import java.time.LocalDate
import java.time.ZoneId

/** Fix a recorded payment: its amount and the date it was received. The month it is for does not change. */
@Composable
fun EditPaymentDialog(
    payment: Payment,
    onSave: (Int, LocalDate) -> Unit,
    onDismiss: () -> Unit,
    /** When the dialog is shown outside the student's own page, say whose payment it is. */
    studentName: String? = null,
) {
    var amountText by remember(payment.id) { mutableStateOf(payment.amount.toString()) }
    var date by remember(payment.id) { mutableStateOf(PaymentDates.toDate(payment.paidAtMillis, ZoneId.systemDefault())) }
    val amount = PaymentAmount.parse(amountText)
    val dateOk = PaymentDates.isAllowed(date, LocalDate.now())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            val forMonth = Months.FULL[payment.monthPaidFor] + " " + payment.year
            Text(
                if (studentName == null) stringResource(R.string.edit_payment_title, forMonth)
                else stringResource(R.string.edit_payment_title_named, studentName, forMonth),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { v -> amountText = v.filter { it in '0'..'9' }.take(9) },
                    label = { Text(stringResource(R.string.record_amount)) },
                    prefix = { Text("\u09F3") },
                    singleLine = true,
                    isError = amount == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.record_date), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    DateField(date = date, onDateChange = { date = it })
                }
                if (!dateOk) {
                    Text(stringResource(R.string.date_future), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    stringResource(R.string.edit_payment_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (amount != null) onSave(amount, date) }, enabled = amount != null && dateOk) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
