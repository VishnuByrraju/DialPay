package com.dialpay.shell.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dialpay.shell.InputValidation
import com.dialpay.shell.TransactionState
import com.dialpay.shell.analytics.AnalyticsUiState

@Composable
fun AnalyticsScreen(
    paddingValues: PaddingValues,
    state: AnalyticsUiState,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Insights")

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Transactions: ${state.totalTransactions}")
                Text("Confirmed volume: ₹${InputValidation.formatRupees(state.confirmedVolumePaise)}")
                Text("Confirmed: ${state.stateCounts[TransactionState.Confirmed] ?: 0}")
                Text("Pending: ${state.stateCounts[TransactionState.Pending] ?: 0}")
                Text("Failed: ${state.stateCounts[TransactionState.Failed] ?: 0}")
                Text("Unknown: ${state.stateCounts[TransactionState.Unknown] ?: 0}")
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Bills")
                Text("Active: ${state.activeBills}")
                Text("Overdue: ${state.overdueBills}")
                Text("Due this week: ${state.dueThisWeekBills}")
                Text("Due this week amount: ₹${InputValidation.formatRupees(state.dueThisWeekAmountPaise)}")
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Recent monthly spend")
                if (state.monthlySpend.isEmpty()) {
                    Text("No data yet")
                } else {
                    state.monthlySpend.forEach { row ->
                        Text("${row.monthLabel}: ₹${InputValidation.formatRupees(row.totalPaise)}")
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRefresh) { Text("Refresh") }
            TextButton(onClick = onBack) { Text("Back") }
        }
    }
}

