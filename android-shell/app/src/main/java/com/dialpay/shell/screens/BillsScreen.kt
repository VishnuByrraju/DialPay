package com.dialpay.shell.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dialpay.shell.InputValidation
import com.dialpay.shell.bills.BillItem
import com.dialpay.shell.bills.BillPaymentInsights
import com.dialpay.shell.bills.BillPaymentMonthSection
import com.dialpay.shell.bills.BillPaymentRecord
import com.dialpay.shell.bills.BillMonthSection
import com.dialpay.shell.bills.BillPlanner
import com.dialpay.shell.bills.BillSection
import com.dialpay.shell.bills.BillUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BillsScreen(
    paddingValues: PaddingValues,
    state: BillUiState,
    sections: List<BillSection>,
    monthSections: List<BillMonthSection>,
    paymentInsights: BillPaymentInsights,
    paymentMonths: List<BillPaymentMonthSection>,
    recentPayments: List<BillPaymentRecord>,
    onTitleChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onDueDaysChange: (String) -> Unit,
    onPayeeHintChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onRepeatChange: (Int) -> Unit,
    onLeadDaysChange: (Int) -> Unit,
    onSubmit: () -> Unit,
    onStartEdit: (BillItem) -> Unit,
    onCancelEdit: () -> Unit,
    onMarkPaid: (BillItem) -> Unit,
    onSnooze: (BillItem) -> Unit,
    onDelete: (BillItem) -> Unit,
    onPayNow: (BillItem) -> Unit,
    onExportPayments: () -> Unit,
    onBack: () -> Unit,
) {
    var monthViewEnabled by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Bill Tracker")

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.titleInput,
                    onValueChange = onTitleChange,
                    label = { Text("Bill title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.amountInput,
                    onValueChange = onAmountChange,
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.dueInDaysInput,
                    onValueChange = onDueDaysChange,
                    label = { Text("Due in days") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.payeeHintInput,
                    onValueChange = onPayeeHintChange,
                    label = { Text("Payee hint (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.noteInput,
                    onValueChange = onNoteChange,
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                Text("Recurrence: ${BillPlanner.recurrenceLabel(state.repeatIntervalDays)}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onRepeatChange(0) }) { Text("One-time") }
                    TextButton(onClick = { onRepeatChange(7) }) { Text("Weekly") }
                    TextButton(onClick = { onRepeatChange(30) }) { Text("Monthly") }
                }

                Text("Reminder lead: ${state.reminderLeadDays} day(s)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onLeadDaysChange(0) }) { Text("Same day") }
                    TextButton(onClick = { onLeadDaysChange(1) }) { Text("1 day before") }
                    TextButton(onClick = { onLeadDaysChange(2) }) { Text("2 days before") }
                }

                Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.editingBillId == null) "Add bill" else "Update bill")
                }
                if (state.editingBillId != null) {
                    TextButton(onClick = onCancelEdit, modifier = Modifier.fillMaxWidth()) {
                        Text("Cancel edit")
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { monthViewEnabled = false },
                    enabled = monthViewEnabled,
                ) {
                    Text("Urgency view")
                }
                Button(
                    onClick = { monthViewEnabled = true },
                    enabled = !monthViewEnabled,
                ) {
                    Text("Calendar view")
                }
            }
        }

        val hasBills = if (monthViewEnabled) monthSections.isNotEmpty() else sections.isNotEmpty()
        if (!hasBills) {
            Text("No active bills")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (monthViewEnabled) {
                    monthSections.forEach { section ->
                        item {
                            Text("${section.monthLabel} · ₹${InputValidation.formatRupees(section.totalPaise)}")
                        }
                        items(section.items) { bill ->
                            BillItemCard(
                                bill = bill,
                                onMarkPaid = onMarkPaid,
                                onSnooze = onSnooze,
                                onDelete = onDelete,
                                onPayNow = onPayNow,
                                onStartEdit = onStartEdit,
                            )
                        }
                    }
                } else {
                    sections.forEach { section ->
                        item {
                            Text(section.title)
                        }
                        items(section.items) { bill ->
                            BillItemCard(
                                bill = bill,
                                onMarkPaid = onMarkPaid,
                                onSnooze = onSnooze,
                                onDelete = onDelete,
                                onPayNow = onPayNow,
                                onStartEdit = onStartEdit,
                            )
                        }
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Bill payment analytics")
                Text("Total payments: ${paymentInsights.totalPayments}")
                Text("Paid volume: ₹${InputValidation.formatRupees(paymentInsights.totalPaidPaise)}")
                Text("On-time: ${paymentInsights.onTimePayments}")
                Text("Late: ${paymentInsights.latePayments}")
                Text("This month paid: ₹${InputValidation.formatRupees(paymentInsights.thisMonthPaidPaise)}")
                if (paymentInsights.lastPaymentAtMs != null) {
                    Text("Last payment: ${formatTimestamp(paymentInsights.lastPaymentAtMs)}")
                }
            }
        }

        if (paymentMonths.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Paid by month")
                    paymentMonths.take(4).forEach { month ->
                        Text(
                            "${month.monthLabel}: ₹${InputValidation.formatRupees(month.totalPaise)} · " +
                                "On-time ${month.onTimeCount} · Late ${month.lateCount}"
                        )
                    }
                }
            }
        }

        if (recentPayments.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Recent bill payments")
                    recentPayments.take(6).forEach { payment ->
                        val lateLabel = if (payment.daysLate > 0) {
                            "Late by ${payment.daysLate} day(s)"
                        } else {
                            "On-time"
                        }
                        Text(
                            "${payment.billTitle}: ₹${InputValidation.formatRupees(payment.amountPaise)} · " +
                                "${formatTimestamp(payment.paidAtMs)} · $lateLabel"
                        )
                    }
                }
            }
        }

        Button(onClick = onExportPayments, modifier = Modifier.fillMaxWidth()) {
            Text("Export paid CSV preview")
        }

        TextButton(onClick = onBack) { Text("Back") }
    }
}

@Composable
private fun BillItemCard(
    bill: BillItem,
    onMarkPaid: (BillItem) -> Unit,
    onSnooze: (BillItem) -> Unit,
    onDelete: (BillItem) -> Unit,
    onPayNow: (BillItem) -> Unit,
    onStartEdit: (BillItem) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(bill.title)
            Text("Amount: ₹${InputValidation.formatRupees(bill.amountPaise)}")
            Text("Due: ${formatTimestamp(bill.dueAtMs)}")
            Text("Recurrence: ${BillPlanner.recurrenceLabel(bill.repeatIntervalDays)}")
            if (bill.payeeHint.isNotBlank()) {
                Text("Payee: ${bill.payeeHint}")
            }
            if (bill.note.isNotBlank()) {
                Text("Note: ${bill.note}")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onMarkPaid(bill) }) { Text("Mark paid") }
                TextButton(onClick = { onSnooze(bill) }) { Text("Snooze 1d") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onPayNow(bill) }) { Text("Pay now") }
                TextButton(onClick = { onStartEdit(bill) }) { Text("Edit") }
                TextButton(onClick = { onDelete(bill) }) { Text("Delete") }
            }
        }
    }
}

private fun formatTimestamp(value: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return formatter.format(Date(value))
}

