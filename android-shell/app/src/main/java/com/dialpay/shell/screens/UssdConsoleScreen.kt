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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dialpay.shell.UssdFailureReason
import com.dialpay.shell.console.UssdConsoleUiState

@Composable
fun UssdConsoleScreen(
    paddingValues: PaddingValues,
    state: UssdConsoleUiState,
    onRequestChange: (String) -> Unit,
    onSend: () -> Unit,
    onClear: () -> Unit,
    onOpenDialer: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("USSD console")
        Text("Send a USSD code through your SIM and read the network response here. Nothing leaves the device.")

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.requestInput,
                    onValueChange = onRequestChange,
                    label = { Text("USSD code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(state.statusMessage)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onSend,
                        enabled = !state.isSending,
                    ) {
                        Text(if (state.isSending) "Sending..." else "Send in-app")
                    }
                    TextButton(onClick = { onOpenDialer(state.requestInput.trim()) }) {
                        Text("Open dialer instead")
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("How USSD behaves on Android")
                UssdFailureReason.inAppHints().forEach { hint ->
                    Text(hint)
                }
            }
        }

        if (state.entries.isEmpty()) {
            Text("No responses yet")
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.entries) { entry ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("${entry.request} (${if (entry.success) "ok" else "failed"})")
                            Text(entry.response)
                        }
                    }
                }
            }
            TextButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                Text("Clear console")
            }
        }

        TextButton(onClick = onBack) { Text("Back") }
    }
}
