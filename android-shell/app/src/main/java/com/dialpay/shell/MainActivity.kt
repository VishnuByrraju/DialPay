package com.dialpay.shell

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DialPayScreen {
    Home,
    Send,
    Confirm,
    Processing,
    Result,
    History,
}

private data class UssdRunResult(
    val success: Boolean,
    val message: String,
    val trace: List<String>,
)

class MainActivity : ComponentActivity() {

    private lateinit var ussdBridge: UssdBridge
    private lateinit var historyStore: TransactionHistoryStore
    private val rustEngine: RustBridge by lazy { RustBridge.createDefault() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ussdBridge = UssdBridge(this)
        historyStore = TransactionHistoryStore(this)

        setContent {
            DialPayTheme {
                Surface {
                    DialPayApp(
                        ussdBridge = ussdBridge,
                        rustEngine = rustEngine,
                        historyStore = historyStore
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        rustEngine.close()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialPayApp(
    ussdBridge: UssdBridge,
    rustEngine: RustBridge,
    historyStore: TransactionHistoryStore,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var screenName by rememberSaveable { mutableStateOf(DialPayScreen.Home.name) }
    var recipient by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var statusMessage by rememberSaveable { mutableStateOf("Ready") }
    var pendingExecution by rememberSaveable { mutableStateOf(false) }

    val trace = remember { mutableStateListOf<String>() }
    val historyEntries = remember { mutableStateListOf<HistoryEntry>() }

    fun refreshHistory() {
        historyEntries.clear()
        historyEntries.addAll(historyStore.load())
    }

    LaunchedEffect(Unit) {
        refreshHistory()
    }

    suspend fun executePaymentFlow() {
        val runResult = runSendMoneyFlow(
            ussdBridge = ussdBridge,
            rustEngine = rustEngine,
            recipient = recipient,
            amount = amount,
            pin = pin,
        )

        trace.clear()
        trace.addAll(runResult.trace)
        statusMessage = runResult.message

        if (runResult.success) {
            historyStore.prepend(
                HistoryEntry(
                    recipient = recipient.trim(),
                    amountPaise = InputValidation.amountToPaise(amount) ?: 0L,
                    completedAtMs = System.currentTimeMillis(),
                    statusText = "Success"
                )
            )
            refreshHistory()
            pin = ""
        }

        screenName = DialPayScreen.Result.name
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingExecution) {
            pendingExecution = false
            screenName = DialPayScreen.Processing.name
            scope.launch { executePaymentFlow() }
        } else if (!granted) {
            pendingExecution = false
            statusMessage = "CALL_PHONE permission is required for USSD mode"
            screenName = DialPayScreen.Result.name
        }
    }

    fun startSendMoney() {
        val inputError = InputValidation.validateDraft(recipient, amount, pin)
        if (inputError != null) {
            statusMessage = inputError
            screenName = DialPayScreen.Result.name
            return
        }

        if (!hasCallPermission(context)) {
            pendingExecution = true
            permissionLauncher.launch(Manifest.permission.CALL_PHONE)
            return
        }

        screenName = DialPayScreen.Processing.name
        scope.launch { executePaymentFlow() }
    }

    val screen = runCatching { DialPayScreen.valueOf(screenName) }
        .getOrElse { DialPayScreen.Home }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("DialPay") },
                actions = {
                    if (screen != DialPayScreen.Home) {
                        TextButton(onClick = { screenName = DialPayScreen.Home.name }) {
                            Text("Home")
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        when (screen) {
            DialPayScreen.Home -> HomeScreen(
                paddingValues = paddingValues,
                onSendMoney = { screenName = DialPayScreen.Send.name },
                onHistory = { screenName = DialPayScreen.History.name },
                onCheckBalance = {
                    statusMessage = "Balance check is available via your bank's *99# menu"
                    screenName = DialPayScreen.Result.name
                },
            )

            DialPayScreen.Send -> SendScreen(
                paddingValues = paddingValues,
                recipient = recipient,
                amount = amount,
                pin = pin,
                onRecipientChange = { recipient = it },
                onAmountChange = { amount = it },
                onPinChange = { pin = it },
                onBack = { screenName = DialPayScreen.Home.name },
                onContinue = { screenName = DialPayScreen.Confirm.name }
            )

            DialPayScreen.Confirm -> ConfirmScreen(
                paddingValues = paddingValues,
                recipient = recipient,
                amount = amount,
                onEdit = { screenName = DialPayScreen.Send.name },
                onPayNow = { startSendMoney() }
            )

            DialPayScreen.Processing -> ProcessingScreen(paddingValues = paddingValues)

            DialPayScreen.Result -> ResultScreen(
                paddingValues = paddingValues,
                message = statusMessage,
                trace = trace,
                onDone = { screenName = DialPayScreen.Home.name },
                onManual = { ussdBridge.launchDialerFallback("*99#") }
            )

            DialPayScreen.History -> HistoryScreen(
                paddingValues = paddingValues,
                entries = historyEntries,
                onBack = { screenName = DialPayScreen.Home.name }
            )
        }
    }
}

private suspend fun runSendMoneyFlow(
    ussdBridge: UssdBridge,
    rustEngine: RustBridge,
    recipient: String,
    amount: String,
    pin: String,
): UssdRunResult {
    val trace = mutableListOf<String>()

    return try {
        val outboundPayloads = listOf(
            rustEngine.start(),
            rustEngine.submit("1"),
            rustEngine.submit(recipient.trim()),
            rustEngine.submit(amount.trim()),
            rustEngine.submit(pin.trim()),
            rustEngine.submit("1"),
        )

        outboundPayloads.forEachIndexed { index, payload ->
            val isPinPayload = index == 4
            trace += "TX${index + 1}: ${if (isPinPayload) "****" else payload}"

            val response = ussdBridge.sendUssdSuspend(payload)
            response.onSuccess {
                trace += "RX${index + 1}: ${it.take(180)}"
            }.onFailure {
                throw it
            }
        }

        UssdRunResult(
            success = true,
            message = "USSD flow completed. Verify final status with your bank response.",
            trace = trace,
        )
    } catch (error: Throwable) {
        trace += "Auto-flow failed: ${error.message ?: "unknown error"}"
        trace += "Opened dialer fallback for manual completion"
        ussdBridge.launchDialerFallback("*99#")
        UssdRunResult(
            success = false,
            message = "Automatic USSD control failed. Continue manually in dialer.",
            trace = trace,
        )
    }
}

@Composable
private fun HomeScreen(
    paddingValues: PaddingValues,
    onSendMoney: () -> Unit,
    onHistory: () -> Unit,
    onCheckBalance: () -> Unit,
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
            }
        }

        Button(onClick = onSendMoney, modifier = Modifier.fillMaxWidth()) {
            Text("Send Money")
        }
        Button(onClick = onCheckBalance, modifier = Modifier.fillMaxWidth()) {
            Text("Check Balance")
        }
        Button(onClick = onHistory, modifier = Modifier.fillMaxWidth()) {
            Text("Transaction History")
        }
    }
}

@Composable
private fun SendScreen(
    paddingValues: PaddingValues,
    recipient: String,
    amount: String,
    pin: String,
    onRecipientChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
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

        OutlinedTextField(
            value = recipient,
            onValueChange = onRecipientChange,
            label = { Text("Recipient VPA or Mobile") },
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
private fun ConfirmScreen(
    paddingValues: PaddingValues,
    recipient: String,
    amount: String,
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
                Text("Recipient: ${recipient.trim()}")
                Text("Amount: ₹${amount.trim()}")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onEdit) { Text("Edit") }
            Button(onClick = onPayNow) { Text("Pay via *99#") }
        }
    }
}

@Composable
private fun ProcessingScreen(paddingValues: PaddingValues) {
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
private fun ResultScreen(
    paddingValues: PaddingValues,
    message: String,
    trace: List<String>,
    onDone: () -> Unit,
    onManual: () -> Unit,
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

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onManual) { Text("Open Dialer") }
            Button(onClick = onDone) { Text("Done") }
        }
    }
}

@Composable
private fun HistoryScreen(
    paddingValues: PaddingValues,
    entries: List<HistoryEntry>,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Local history")

        if (entries.isEmpty()) {
            Text("No transactions yet")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(entries) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Recipient: ${item.recipient}")
                            Text("Amount: ₹${InputValidation.formatRupees(item.amountPaise)}")
                            Text("Status: ${item.statusText}")
                            Text("When: ${formatTimestamp(item.completedAtMs)}")
                        }
                    }
                }
            }
        }

        TextButton(onClick = onBack) { Text("Back") }
    }
}

private fun hasCallPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
        PackageManager.PERMISSION_GRANTED
}

private fun formatTimestamp(value: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return formatter.format(Date(value))
}

