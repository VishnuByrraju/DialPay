package com.dialpay.shell.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dialpay.shell.TransactionState
import com.dialpay.shell.bills.BillPlanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MonthlySpend(
    val monthLabel: String,
    val totalPaise: Long,
)

data class AnalyticsUiState(
    val totalTransactions: Int = 0,
    val confirmedVolumePaise: Long = 0,
    val stateCounts: Map<TransactionState, Int> = emptyMap(),
    val monthlySpend: List<MonthlySpend> = emptyList(),
    val activeBills: Int = 0,
    val overdueBills: Int = 0,
    val dueThisWeekBills: Int = 0,
    val dueThisWeekAmountPaise: Long = 0,
)

class AnalyticsViewModel(
    private val repository: AnalyticsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState

    init {
        refresh()
    }

    fun refresh(nowMs: Long = System.currentTimeMillis()) {
        val history = repository.history()
        val bills = repository.activeBills()

        val stateCounts = mutableMapOf<TransactionState, Int>()
        history.forEach { entry ->
            stateCounts[entry.state] = (stateCounts[entry.state] ?: 0) + 1
        }

        val confirmedVolume = history
            .filter { it.state == TransactionState.Confirmed }
            .sumOf { it.amountPaise }

        val byMonth = history
            .groupBy {
                monthLabel(it.completedAtMs)
            }
            .map { (month, items) ->
                MonthlySpend(
                    monthLabel = month,
                    totalPaise = items.sumOf { it.amountPaise },
                )
            }
            .sortedByDescending { monthSortKey(it.monthLabel) }
            .take(6)

        val overdue = bills.count {
            BillPlanner.dueBucketLabel(it.dueAtMs, nowMs) == "Overdue"
        }
        val dueWeek = bills.filter {
            BillPlanner.dueBucketLabel(it.dueAtMs, nowMs) == "Due this week" ||
                BillPlanner.dueBucketLabel(it.dueAtMs, nowMs) == "Due today"
        }

        _uiState.update {
            it.copy(
                totalTransactions = history.size,
                confirmedVolumePaise = confirmedVolume,
                stateCounts = stateCounts,
                monthlySpend = byMonth,
                activeBills = bills.size,
                overdueBills = overdue,
                dueThisWeekBills = dueWeek.size,
                dueThisWeekAmountPaise = dueWeek.sumOf { b -> b.amountPaise },
            )
        }
    }

    private fun monthLabel(ts: Long): String {
        val formatter = SimpleDateFormat("MMM yyyy", Locale.getDefault())
        return formatter.format(Date(ts))
    }

    private fun monthSortKey(label: String): Long {
        return runCatching {
            val parser = SimpleDateFormat("MMM yyyy", Locale.getDefault())
            parser.parse(label)?.time ?: 0L
        }.getOrDefault(0L)
    }

    class Factory(
        private val repository: AnalyticsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AnalyticsViewModel::class.java)) {
                return AnalyticsViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

