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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dialpay.shell.SavedRecipient
import com.dialpay.shell.reminders.PaymentReminder
import com.dialpay.shell.reminders.ReminderPlanner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecipientsScreen(
    paddingValues: PaddingValues,
    recipients: List<SavedRecipient>,
    activeReminders: List<PaymentReminder>,
    nicknameInput: String,
    categoryInput: String,
    tagsInput: String,
    categoryFilter: String,
    tagFilter: String,
    availableCategories: List<String>,
    reminderNoteInput: String,
    recipientInput: String,
    onNicknameChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onTagFilterChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onReminderNoteChange: (String) -> Unit,
    onRecipientInputChange: (String) -> Unit,
    onSaveCurrent: () -> Unit,
    onUseRecipient: (SavedRecipient) -> Unit,
    onToggleFavorite: (SavedRecipient) -> Unit,
    onDelete: (SavedRecipient) -> Unit,
    onScheduleReminder: (SavedRecipient, Int, Int) -> Unit,
    onCancelReminder: (SavedRecipient) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Saved Recipients")

        OutlinedTextField(
            value = recipientInput,
            onValueChange = onRecipientInputChange,
            label = { Text("Recipient value") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = nicknameInput,
            onValueChange = onNicknameChange,
            label = { Text("Nickname (optional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = categoryInput,
            onValueChange = onCategoryChange,
            label = { Text("Category (optional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = tagsInput,
            onValueChange = onTagsChange,
            label = { Text("Tags comma-separated") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = reminderNoteInput,
            onValueChange = onReminderNoteChange,
            label = { Text("Reminder note (optional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Button(onClick = onSaveCurrent, modifier = Modifier.fillMaxWidth()) {
            Text("Save Recipient")
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Recipient filters")
                OutlinedTextField(
                    value = categoryFilter,
                    onValueChange = onCategoryFilterChange,
                    label = { Text("Filter category") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = tagFilter,
                    onValueChange = onTagFilterChange,
                    label = { Text("Filter tag") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (availableCategories.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableCategories.take(4).forEach { category ->
                            TextButton(onClick = { onCategoryFilterChange(category) }) {
                                Text(category)
                            }
                        }
                        TextButton(onClick = onClearFilters) { Text("Clear") }
                    }
                }
            }
        }

        if (activeReminders.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Active reminders")
                    activeReminders.forEach { reminder ->
                        Text(
                            "${reminder.recipientLabel}: ${formatTimestamp(reminder.triggerAtMs)} · ${ReminderPlanner.formatRepeatLabel(reminder.repeatIntervalDays)}"
                        )
                    }
                }
            }
        }

        if (recipients.isEmpty()) {
            Text("No recipients saved yet")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(recipients) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(if (item.nickname.isNotBlank()) item.nickname else item.value)
                            if (item.nickname.isNotBlank()) {
                                Text(item.value)
                            }
                            if (item.category.isNotBlank()) {
                                Text("Category: ${item.category}")
                            }
                            if (item.tags.isNotEmpty()) {
                                Text("Tags: ${item.tags.joinToString(", ")}")
                            }
                            Text("Favorite: ${if (item.favorite) "Yes" else "No"}")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onUseRecipient(item) }) { Text("Use") }
                                TextButton(onClick = { onToggleFavorite(item) }) { Text("Favorite") }
                                TextButton(onClick = { onScheduleReminder(item, 1, 0) }) { Text("Remind 1d") }
                                TextButton(onClick = { onScheduleReminder(item, 3, 0) }) { Text("Remind 3d") }
                                TextButton(onClick = { onScheduleReminder(item, 7, 0) }) { Text("Remind 7d") }
                                TextButton(onClick = { onScheduleReminder(item, 1, 7) }) { Text("Weekly") }
                                TextButton(onClick = { onScheduleReminder(item, 1, 30) }) { Text("Monthly") }
                                TextButton(onClick = { onCancelReminder(item) }) { Text("Cancel reminder") }
                                TextButton(onClick = { onDelete(item) }) { Text("Delete") }
                            }
                        }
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

