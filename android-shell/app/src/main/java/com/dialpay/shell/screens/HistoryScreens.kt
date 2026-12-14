package com.dialpay.shell.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dialpay.shell.HistoryAuditEvent
import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.InputValidation
import com.dialpay.shell.TransactionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    paddingValues: PaddingValues,
    entries: List<HistoryEntry>,
    query: String,
    selectedHistoryId: Long?,
    onQueryChange: (String) -> Unit,
    onSelectEntry: (Long?) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
) {
    val filteredEntries = remember(entries, query) {
        val needle = query.trim().lowercase()
        if (needle.isBlank()) {
            entries
        } else {
            entries.filter {
                it.recipient.lowercase().contains(needle) ||
                    it.statusText.lowercase().contains(needle)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Local history")

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Search history") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        if (filteredEntries.isEmpty()) {
            Text("No transactions yet")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredEntries) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("ID: ${item.id}")
                            Text("Recipient: ${item.recipient}")
                            Text("Amount: ₹${InputValidation.formatRupees(item.amountPaise)}")
                            Text("State: ${item.state.name}")
                            Text("Status: ${item.statusText}")
                            Text("SIM: ${item.simLabel}")
                            Text("When: ${formatTimestamp(item.completedAtMs)}")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    val next = if (selectedHistoryId == item.id) null else item.id
                                    onSelectEntry(next)
                                }) {
                                    Text(if (selectedHistoryId == item.id) "Hide details" else "Details")
                                }
                                Button(onClick = { onOpenDetail(item.id) }) {
                                    Text("Open")
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack) { Text("Back") }
            Button(onClick = onExport) { Text("Export CSV") }
        }
    }
}

@Composable
fun HistoryDetailMissingScreen(
    paddingValues: PaddingValues,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Transaction details unavailable")
        TextButton(onClick = onBack) { Text("Back") }
    }
}

@Composable
fun HistoryDetailScreen(
    paddingValues: PaddingValues,
    entry: HistoryEntry,
    auditEvents: List<HistoryAuditEvent>,
    noteInput: String,
    onNoteChange: (String) -> Unit,
    onAddNote: () -> Unit,
    onRetry: () -> Unit,
    onReconcile: (TransactionState) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Transaction Details")

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ID: ${entry.id}")
                Text("Recipient: ${entry.recipient}")
                Text("Amount: ₹${InputValidation.formatRupees(entry.amountPaise)}")
                Text("Current state: ${entry.state.name}")
                Text("Status: ${entry.statusText}")
                Text("SIM: ${entry.simLabel}")
                Text("When: ${formatTimestamp(entry.completedAtMs)}")
                if (entry.responseSummary.isNotBlank()) {
                    Text("Bank response summary: ${entry.responseSummary}")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Audit timeline")
                if (auditEvents.isEmpty()) {
                    Text("No audit events yet")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(auditEvents) { event ->
                            Text("${formatTimestamp(event.createdAtMs)} · ${event.type.name} · ${event.message}")
                        }
                    }
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = onNoteChange,
                    label = { Text("Add audit note") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Button(onClick = onAddNote, modifier = Modifier.fillMaxWidth()) {
                    Text("Save note")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Retry workflow")
                Text("Use this to prefill a fresh send-money flow with same recipient and amount")
                Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                    Text("Retry this payment")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Reconcile outcome")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onReconcile(TransactionState.Confirmed) }) {
                        Text("Confirm")
                    }
                    Button(onClick = { onReconcile(TransactionState.Failed) }) {
                        Text("Fail")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onReconcile(TransactionState.Pending) }) {
                        Text("Set Pending")
                    }
                    TextButton(onClick = { onReconcile(TransactionState.Unknown) }) {
                        Text("Set Unknown")
                    }
                }
            }
        }

        TextButton(onClick = onBack) { Text("Back") }
    }
}

private fun formatTimestamp(value: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return formatter.format(Date(value))
}

