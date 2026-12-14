package com.dialpay.shell.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import com.dialpay.shell.SavedRecipient

@Composable
fun HomeScreen(
    paddingValues: PaddingValues,
    ussdAvailable: Boolean,
    callPermissionGranted: Boolean,
    selectedSimLabel: String,
    recentRecipients: List<SavedRecipient>,
    onSendMoney: () -> Unit,
    onScanQr: () -> Unit,
    onRecipients: () -> Unit,
    onBills: () -> Unit,
    onAnalytics: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    onQuickRecipient: (SavedRecipient) -> Unit,
    onCheckBalance: () -> Unit,
    onMiniStatement: () -> Unit,
    onUpiPinMenu: () -> Unit,
    onUssdConsole: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Offline UPI")
                Text("Cellular network required. Mobile data not required.")
                Text("USSD availability: ${if (ussdAvailable) "Available" else "Unavailable"}")
                Text("Call permission: ${if (callPermissionGranted) "Granted" else "Required"}")
                Text("Active SIM routing: $selectedSimLabel")
            }
        }

        if (recentRecipients.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Recent recipients")
                    recentRecipients.forEach { item ->
                        TextButton(onClick = { onQuickRecipient(item) }) {
                            Text(if (item.nickname.isNotBlank()) item.nickname else item.value)
                        }
                    }
                }
            }
        }

        Button(onClick = onSendMoney, modifier = Modifier.fillMaxWidth()) {
            Text("Send Money")
        }
        Button(onClick = onScanQr, modifier = Modifier.fillMaxWidth()) {
            Text("Scan UPI QR")
        }
        Button(onClick = onRecipients, modifier = Modifier.fillMaxWidth()) {
            Text("Recipients")
        }
        Button(onClick = onBills, modifier = Modifier.fillMaxWidth()) {
            Text("Bills")
        }
        Button(onClick = onAnalytics, modifier = Modifier.fillMaxWidth()) {
            Text("Insights")
        }
        Button(onClick = onCheckBalance, modifier = Modifier.fillMaxWidth()) {
            Text("Check Balance")
        }
        Button(onClick = onMiniStatement, modifier = Modifier.fillMaxWidth()) {
            Text("Mini Statement")
        }
        Button(onClick = onUpiPinMenu, modifier = Modifier.fillMaxWidth()) {
            Text("UPI PIN Menu")
        }
        Button(onClick = onHistory, modifier = Modifier.fillMaxWidth()) {
            Text("Transaction History")
        }
        TextButton(onClick = onUssdConsole, modifier = Modifier.fillMaxWidth()) {
            Text("USSD Console")
        }
        TextButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Settings")
        }
    }
}

