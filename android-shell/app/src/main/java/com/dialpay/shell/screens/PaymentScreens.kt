package com.dialpay.shell.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.dialpay.shell.UssdFailureReason
import com.dialpay.shell.payment.RecipientMethod

@Composable
fun SendScreen(
    paddingValues: PaddingValues,
    method: RecipientMethod,
    recipient: String,
    amount: String,
    note: String,
    pin: String,
    onMethodChange: (RecipientMethod) -> Unit,
    onRecipientChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Send Money")

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onMethodChange(RecipientMethod.UpiId) },
                enabled = method != RecipientMethod.UpiId,
            ) {
                Text("UPI ID")
            }
            Button(
                onClick = { onMethodChange(RecipientMethod.MobileNumber) },
                enabled = method != RecipientMethod.MobileNumber,
            ) {
                Text("Mobile")
            }
        }

        OutlinedTextField(
            value = recipient,
            onValueChange = onRecipientChange,
            label = {
                Text(
                    when (method) {
                        RecipientMethod.UpiId -> "Recipient UPI ID"
                        RecipientMethod.MobileNumber -> "Recipient mobile"
                    }
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = amount,
            onValueChange = onAmountChange,
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = note,
            onValueChange = onNoteChange,
            label = { Text("Note (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = pin,
            onValueChange = onPinChange,
            label = { Text("UPI PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onBack) { Text("Back") }
            Button(onClick = onContinue) { Text("Continue") }
        }
    }
}

@Composable
fun ConfirmScreen(
    paddingValues: PaddingValues,
    method: RecipientMethod,
    recipient: String,
    amount: String,
    note: String,
    onEdit: () -> Unit,
    onPayNow: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Confirm payment")
                Text(
                    when (method) {
                        RecipientMethod.UpiId -> "Method: UPI ID"
                        RecipientMethod.MobileNumber -> "Method: Mobile Number"
                    }
                )
                Text("Recipient: ${recipient.trim()}")
                Text("Amount: ₹${amount.trim()}")
                if (note.trim().isNotEmpty()) {
                    Text("Note: ${note.trim()}")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onEdit) { Text("Edit") }
            Button(onClick = onPayNow) { Text("Pay via *99#") }
        }
    }
}

@Composable
fun ProcessingScreen(paddingValues: PaddingValues) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(12.dp))
            Text("Processing USSD flow...")
            Text("Do not close the app")
        }
    }
}

@Composable
fun ResultScreen(
    paddingValues: PaddingValues,
    message: String,
    trace: List<String>,
    manualCode: String?,
    showTroubleshooting: Boolean,
    onRetryInApp: (() -> Unit)?,
    onManual: (String) -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Status")
                Text(message)
            }
        }

        if (trace.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(trace) { item ->
                        Text(item)
                    }
                }
            }
        }

        if (showTroubleshooting) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("USSD stays inside DialPay")
                    UssdFailureReason.inAppHints().forEach { hint ->
                        Text(hint)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onRetryInApp != null) {
                Button(onClick = onRetryInApp) { Text("Retry in-app") }
            }
            TextButton(onClick = onDone) { Text("Done") }
        }

        if (manualCode != null) {
            TextButton(onClick = { onManual(manualCode) }, modifier = Modifier.fillMaxWidth()) {
                Text("Dial $manualCode manually")
            }
        }
    }
}

