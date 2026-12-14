package com.dialpay.shell.bills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dialpay.shell.InputValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BillSection(
    val title: String,
    val items: List<BillItem>,
)

data class BillMonthSection(
    val monthLabel: String,
    val items: List<BillItem>,
    val totalPaise: Long,
)

data class BillPaymentMonthSection(
    val monthLabel: String,
    val items: List<BillPaymentRecord>,
    val totalPaise: Long,
    val onTimeCount: Int,
    val lateCount: Int,
)

data class BillPaymentInsights(
    val totalPayments: Int,
    val totalPaidPaise: Long,
    val onTimePayments: Int,
    val latePayments: Int,
    val thisMonthPaidPaise: Long,
    val lastPaymentAtMs: Long?,
)

data class BillUiState(
    val editingBillId: Long? = null,
    val titleInput: String = "",
    val amountInput: String = "",
    val noteInput: String = "",
    val payeeHintInput: String = "",
    val dueInDaysInput: String = "1",
    val repeatIntervalDays: Int = 0,
    val reminderLeadDays: Int = 1,
    val bills: List<BillItem> = emptyList(),
)

class BillViewModel(
    private val repository: BillRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(BillUiState())
    val uiState: StateFlow<BillUiState> = _uiState

    init {
        refresh()
    }

    fun refresh() {
        _uiState.update { it.copy(bills = repository.listActive()) }
    }

    fun setTitleInput(value: String) {
        _uiState.update { it.copy(titleInput = value) }
    }

    fun setAmountInput(value: String) {
        _uiState.update { it.copy(amountInput = value) }
    }

    fun setNoteInput(value: String) {
        _uiState.update { it.copy(noteInput = value) }
    }

    fun setPayeeHintInput(value: String) {
        _uiState.update { it.copy(payeeHintInput = value) }
    }

    fun setDueInDaysInput(value: String) {
        _uiState.update { it.copy(dueInDaysInput = value) }
    }

    fun setRepeatInterval(days: Int) {
        _uiState.update { it.copy(repeatIntervalDays = days.coerceAtLeast(0)) }
    }

    fun setReminderLeadDays(days: Int) {
        _uiState.update { it.copy(reminderLeadDays = days.coerceAtLeast(0)) }
    }

    fun beginEdit(bill: BillItem, nowMs: Long = System.currentTimeMillis()) {
        val dueDays = ((bill.dueAtMs - nowMs) / (24L * 60L * 60L * 1000L)).toInt().coerceAtLeast(0)
        _uiState.update {
            it.copy(
                editingBillId = bill.id,
                titleInput = bill.title,
                amountInput = InputValidation.formatRupees(bill.amountPaise),
                noteInput = bill.note,
                payeeHintInput = bill.payeeHint,
                dueInDaysInput = dueDays.toString(),
                repeatIntervalDays = bill.repeatIntervalDays,
                reminderLeadDays = bill.reminderLeadDays,
            )
        }
    }

    fun cancelEdit() {
        _uiState.update {
            it.copy(
                editingBillId = null,
                titleInput = "",
                amountInput = "",
                noteInput = "",
                payeeHintInput = "",
                dueInDaysInput = "1",
                repeatIntervalDays = 0,
                reminderLeadDays = 1,
            )
        }
    }

    fun submitBill(): String {
        val state = _uiState.value
        val title = state.titleInput.trim()
        if (title.isBlank()) return "Bill title is required"

        val amountPaise = InputValidation.amountToPaise(state.amountInput)
            ?: return "Enter valid amount"

        val dueInDays = state.dueInDaysInput.trim().toIntOrNull()
            ?: return "Enter due days as a number"
        if (dueInDays < 0) return "Due days cannot be negative"

        val edited = state.editingBillId
        if (edited == null) {
            repository.create(
                title = title,
                amountPaise = amountPaise,
                dueInDays = dueInDays,
                repeatIntervalDays = state.repeatIntervalDays,
                reminderLeadDays = state.reminderLeadDays,
                note = state.noteInput,
                payeeHint = state.payeeHintInput,
            )
        } else {
            repository.update(
                id = edited,
                title = title,
                amountPaise = amountPaise,
                dueInDays = dueInDays,
                repeatIntervalDays = state.repeatIntervalDays,
                reminderLeadDays = state.reminderLeadDays,
                note = state.noteInput,
                payeeHint = state.payeeHintInput,
            ) ?: return "Bill not found"
        }
        _uiState.update {
            it.copy(
                editingBillId = null,
                titleInput = "",
                amountInput = "",
                noteInput = "",
                payeeHintInput = "",
                dueInDaysInput = "1",
                repeatIntervalDays = 0,
            )
        }
        refresh()
        return if (edited == null) "Bill tracked locally" else "Bill updated"
    }

    fun markPaid(id: Long): String {
        val updated = repository.markPaid(id) ?: return "Bill not found"
        refresh()
        return if (updated.active) {
            "Marked paid. Next due scheduled"
        } else {
            "Marked paid"
        }
    }

    fun snooze(id: Long, days: Int): String {
        repository.snooze(id, days) ?: return "Bill not found"
        refresh()
        return "Bill snoozed"
    }

    fun delete(id: Long): String {
        repository.delete(id)
        if (_uiState.value.editingBillId == id) {
            cancelEdit()
        }
        refresh()
        return "Bill removed"
    }

    fun clearAll() {
        repository.clear()
        refresh()
    }

    fun sections(nowMs: Long = System.currentTimeMillis()): List<BillSection> {
        val bills = _uiState.value.bills
        if (bills.isEmpty()) return emptyList()
        val grouped = bills.groupBy { BillPlanner.dueBucketLabel(it.dueAtMs, nowMs) }
        val order = listOf("Overdue", "Due today", "Due this week", "Upcoming")
        return order.mapNotNull { label ->
            val items = grouped[label].orEmpty()
            if (items.isEmpty()) null else BillSection(label, items)
        }
    }

    fun monthSections(): List<BillMonthSection> {
        val bills = _uiState.value.bills.sortedBy { it.dueAtMs }
        if (bills.isEmpty()) return emptyList()
        val grouped = linkedMapOf<String, MutableList<BillItem>>()
        bills.forEach { bill ->
            val label = monthLabel(bill.dueAtMs)
            grouped.getOrPut(label) { mutableListOf() }.add(bill)
        }
        return grouped.map { (label, items) ->
            BillMonthSection(
                monthLabel = label,
                items = items,
                totalPaise = items.sumOf { it.amountPaise },
            )
        }
    }

    fun paymentHistory(limit: Int = 40): List<BillPaymentRecord> {
        return repository.listPaymentHistory(limit)
    }

    fun exportPaymentPreviewLines(limit: Int = 60): List<String> {
        val rows = mutableListOf("id,bill_id,bill_title,amount_paise,paid_at_ms,due_at_ms,days_late,was_recurring")
        repository.listPaymentHistory(limit).forEach { payment ->
            rows += listOf(
                payment.id.toString(),
                payment.billId.toString(),
                csvEscape(payment.billTitle),
                payment.amountPaise.toString(),
                payment.paidAtMs.toString(),
                payment.dueAtMs.toString(),
                payment.daysLate.toString(),
                payment.wasRecurring.toString(),
            ).joinToString(",")
        }
        return rows
    }

    fun paymentMonthSections(limit: Int = 200): List<BillPaymentMonthSection> {
        val payments = repository.listPaymentHistory(limit)
            .sortedByDescending { it.paidAtMs }
        if (payments.isEmpty()) return emptyList()
        val grouped = linkedMapOf<String, MutableList<BillPaymentRecord>>()
        payments.forEach { payment ->
            val label = monthLabel(payment.paidAtMs)
            grouped.getOrPut(label) { mutableListOf() }.add(payment)
        }
        return grouped.map { (label, items) ->
            BillPaymentMonthSection(
                monthLabel = label,
                items = items,
                totalPaise = items.sumOf { it.amountPaise },
                onTimeCount = items.count { it.daysLate == 0 },
                lateCount = items.count { it.daysLate > 0 },
            )
        }
    }

    fun paymentInsights(nowMs: Long = System.currentTimeMillis()): BillPaymentInsights {
        val payments = repository.listPaymentHistory(limit = 500)
        if (payments.isEmpty()) {
            return BillPaymentInsights(
                totalPayments = 0,
                totalPaidPaise = 0,
                onTimePayments = 0,
                latePayments = 0,
                thisMonthPaidPaise = 0,
                lastPaymentAtMs = null,
            )
        }

        val currentMonth = monthLabel(nowMs)
        val thisMonthPaid = payments
            .filter { monthLabel(it.paidAtMs) == currentMonth }
            .sumOf { it.amountPaise }

        return BillPaymentInsights(
            totalPayments = payments.size,
            totalPaidPaise = payments.sumOf { it.amountPaise },
            onTimePayments = payments.count { it.daysLate == 0 },
            latePayments = payments.count { it.daysLate > 0 },
            thisMonthPaidPaise = thisMonthPaid,
            lastPaymentAtMs = payments.maxOfOrNull { it.paidAtMs },
        )
    }

    private fun monthLabel(ts: Long): String {
        val formatter = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        return formatter.format(Date(ts))
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    class Factory(
        private val repository: BillRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(BillViewModel::class.java)) {
                return BillViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

