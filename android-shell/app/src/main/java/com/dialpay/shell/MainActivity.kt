package com.dialpay.shell

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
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
import androidx.compose.runtime.collectAsState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.fragment.app.FragmentActivity
import com.dialpay.shell.history.HistoryDetailViewModel
import com.dialpay.shell.history.HistoryViewModel
import com.dialpay.shell.history.LocalHistoryRepository
import com.dialpay.shell.payment.BridgeUssdSessionRepository
import com.dialpay.shell.payment.PaymentDraft
import com.dialpay.shell.payment.PaymentFlowRunner
import com.dialpay.shell.payment.PaymentViewModel
import com.dialpay.shell.payment.RecipientMethod
import com.dialpay.shell.recipients.LocalRecipientRepository
import com.dialpay.shell.recipients.RecipientViewModel
import com.dialpay.shell.reminders.ReminderScheduler
import com.dialpay.shell.reminders.ReminderStore
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DialPayScreen {
    Home,
    Send,
    Qr,
    Recipients,
    Confirm,
    Processing,
    Result,
    History,
    HistoryDetail,
    Settings,
}

class MainActivity : FragmentActivity() {

    private lateinit var ussdBridge: UssdBridge
    private lateinit var settingsStore: SettingsStore
    private lateinit var historyStore: TransactionHistoryStore
    private lateinit var recipientStore: RecipientStore
    private lateinit var reminderStore: ReminderStore
    private lateinit var reminderScheduler: ReminderScheduler
    private lateinit var secureSnapshotStore: SecureSnapshotStore
    private val rustEngine: RustBridge by lazy { RustBridge.createDefault() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ussdBridge = UssdBridge(this)
        settingsStore = SettingsStore(this)
        historyStore = TransactionHistoryStore(this, settingsStore)
        recipientStore = RecipientStore(this, settingsStore)
        reminderStore = ReminderStore(this)
        reminderScheduler = ReminderScheduler(this)
        secureSnapshotStore = SecureSnapshotStore(this)

        setContent {
            DialPayRoot(
                ussdBridge = ussdBridge,
                rustEngine = rustEngine,
                historyStore = historyStore,
                recipientStore = recipientStore,
                reminderStore = reminderStore,
                reminderScheduler = reminderScheduler,
                settingsStore = settingsStore,
                secureSnapshotStore = secureSnapshotStore,
            )
        }
    }

    override fun onDestroy() {
        rustEngine.close()
        super.onDestroy()
    }
}

@Composable
private fun DialPayRoot(
    ussdBridge: UssdBridge,
    rustEngine: RustBridge,
    historyStore: TransactionHistoryStore,
    recipientStore: RecipientStore,
    reminderStore: ReminderStore,
    reminderScheduler: ReminderScheduler,
    settingsStore: SettingsStore,
    secureSnapshotStore: SecureSnapshotStore,
) {
    var themeMode by rememberSaveable {
        mutableStateOf(settingsStore.loadThemeMode().name)
    }

    val mode = runCatching { AppThemeMode.valueOf(themeMode) }
        .getOrElse { AppThemeMode.System }

    DialPayTheme(mode = mode) {
        Surface {
            DialPayApp(
                ussdBridge = ussdBridge,
                rustEngine = rustEngine,
                historyStore = historyStore,
                recipientStore = recipientStore,
                reminderStore = reminderStore,
                reminderScheduler = reminderScheduler,
                settingsStore = settingsStore,
                secureSnapshotStore = secureSnapshotStore,
                currentThemeMode = mode,
                onThemeModeChange = {
                    settingsStore.saveThemeMode(it)
                    themeMode = it.name
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialPayApp(
    ussdBridge: UssdBridge,
    rustEngine: RustBridge,
    historyStore: TransactionHistoryStore,
    recipientStore: RecipientStore,
    reminderStore: ReminderStore,
    reminderScheduler: ReminderScheduler,
    settingsStore: SettingsStore,
    secureSnapshotStore: SecureSnapshotStore,
    currentThemeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var screenName by rememberSaveable { mutableStateOf(DialPayScreen.Home.name) }
    var recipient by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var qrPayload by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var methodName by rememberSaveable { mutableStateOf(settingsStore.loadDefaultMethod()) }
    var statusMessage by rememberSaveable { mutableStateOf("Ready") }
    var pendingExecution by rememberSaveable { mutableStateOf(false) }
    var pendingQuickCode by rememberSaveable { mutableStateOf("") }
    var pendingQuickTitle by rememberSaveable { mutableStateOf("") }
    var pendingReminderRecipient by rememberSaveable { mutableStateOf("") }
    var pendingReminderDays by rememberSaveable { mutableStateOf(0) }
    var preferredSubscriptionId by rememberSaveable {
        mutableStateOf(settingsStore.loadPreferredSubscriptionId())
    }
    var appLockEnabled by rememberSaveable { mutableStateOf(settingsStore.isAppLockEnabled()) }
    val appLockCoordinator = remember(appLockEnabled) { AppLockCoordinator(appLockEnabled) }
    var lockNonce by rememberSaveable { mutableStateOf(if (appLockCoordinator.isLocked) 1 else 0) }

    val trace = remember { mutableStateListOf<String>() }
    val historyEntries = remember { mutableStateListOf<HistoryEntry>() }
    val simSubscriptions = remember { mutableStateListOf<SimSubscription>() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val historyRepository = remember { LocalHistoryRepository(historyStore) }
    val recipientRepository = remember {
        LocalRecipientRepository(recipientStore, reminderStore, reminderScheduler)
    }
    val ussdRepository = remember { BridgeUssdSessionRepository(ussdBridge) }
    val paymentFlowRunner = remember { PaymentFlowRunner(rustEngine, ussdRepository) }
    val historyViewModel: HistoryViewModel = viewModel(
        factory = HistoryViewModel.Factory(historyRepository)
    )
    val historyDetailViewModel: HistoryDetailViewModel = viewModel(
        factory = HistoryDetailViewModel.Factory(historyRepository)
    )
    val recipientViewModel: RecipientViewModel = viewModel(
        factory = RecipientViewModel.Factory(recipientRepository)
    )
    val paymentViewModel: PaymentViewModel = viewModel(
        factory = PaymentViewModel.Factory(ussdRepository, paymentFlowRunner)
    )
    val historyUiState by historyViewModel.uiState.collectAsState()
    val historyDetailUiState by historyDetailViewModel.uiState.collectAsState()
    val recipientUiState by recipientViewModel.uiState.collectAsState()
    val paymentUiState by paymentViewModel.uiState.collectAsState()

    LaunchedEffect(appLockEnabled) {
        appLockCoordinator.setEnabled(appLockEnabled)
        if (appLockEnabled) {
            appLockCoordinator.onAppBackgrounded()
            lockNonce += 1
        }
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner, appLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && appLockEnabled) {
                appLockCoordinator.onAppBackgrounded()
                lockNonce += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun refreshHistory() {
        historyEntries.clear()
        historyEntries.addAll(historyRepository.list())
        secureSnapshotStore.saveHistorySnapshot(historyEntries.toList())
    }

    fun refreshRecipients() {
        recipientViewModel.refresh()
    }

    fun refreshSimSubscriptions() {
        if (!hasReadPhoneStatePermission(context)) {
            simSubscriptions.clear()
            return
        }
        simSubscriptions.clear()
        simSubscriptions.addAll(ussdBridge.listActiveSubscriptions())
    }

    LaunchedEffect(Unit) {
        refreshHistory()
        refreshRecipients()
        refreshSimSubscriptions()
    }

    LaunchedEffect(paymentUiState.message, paymentUiState.trace) {
        if (paymentUiState.message != "Ready") {
            statusMessage = paymentUiState.message
        }
        if (paymentUiState.trace.isNotEmpty()) {
            trace.clear()
            trace.addAll(paymentUiState.trace)
        }
    }

    suspend fun executePaymentFlow() {
        val method = runCatching { RecipientMethod.valueOf(methodName) }
            .getOrElse { RecipientMethod.UpiId }

        val runResult = paymentViewModel.runSendMoney(
            PaymentDraft(
                method = method,
                recipient = recipient,
                amount = amount,
                note = note,
                pin = pin,
                subscriptionId = resolveSubscriptionForRequest(
                    preferredSubscriptionId,
                    simSubscriptions,
                ),
            )
        )

        trace.clear()
        trace.addAll(runResult.trace)
        statusMessage = runResult.message

        val insertedHistoryId = historyRepository.add(
            HistoryEntry(
                recipient = recipient.trim(),
                amountPaise = InputValidation.amountToPaise(amount) ?: 0L,
                completedAtMs = System.currentTimeMillis(),
                state = runResult.historyState,
                statusText = runResult.historyStatus,
                simLabel = formatSelectedSimLabel(preferredSubscriptionId, simSubscriptions),
                responseSummary = runResult.responseSummary,
            )
        )
        if (insertedHistoryId > 0) {
            historyRepository.addAuditEvent(
                historyId = insertedHistoryId,
                type = HistoryAuditType.Created,
                message = "Created with state ${runResult.historyState.name}: ${runResult.historyStatus}",
            )
        }
        recipientRepository.touch(recipient.trim())
        refreshHistory()
        refreshRecipients()

        if (runResult.success) {
            pin = ""
        }

        screenName = DialPayScreen.Result.name
    }

    suspend fun executeQuickUssd(title: String, requestCode: String) {
        val selectedSubId = resolveSubscriptionForRequest(preferredSubscriptionId, simSubscriptions)
        val result = paymentViewModel.runQuickAction(title, requestCode, selectedSubId)
        trace.clear()
        trace.addAll(result.trace)
        statusMessage = result.message
        screenName = DialPayScreen.Result.name
    }

    fun unlockApp() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            statusMessage = "Unable to start biometric authentication"
            screenName = DialPayScreen.Result.name
            return
        }

        BiometricUnlocker.unlock(
            activity = activity,
            onSuccess = {
                appLockCoordinator.onUnlockSuccess()
                lockNonce += 1
            },
            onFailure = {
                statusMessage = it
                screenName = DialPayScreen.Result.name
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingExecution) {
            pendingExecution = false
            screenName = DialPayScreen.Processing.name
            scope.launch { executePaymentFlow() }
        } else if (granted && pendingQuickCode.isNotEmpty()) {
            val quickTitle = pendingQuickTitle
            val quickCode = pendingQuickCode
            pendingQuickTitle = ""
            pendingQuickCode = ""
            screenName = DialPayScreen.Processing.name
            scope.launch {
                executeQuickUssd(
                    title = quickTitle,
                    requestCode = quickCode,
                )
            }
        } else if (!granted) {
            pendingExecution = false
            pendingQuickTitle = ""
            pendingQuickCode = ""
            statusMessage = "CALL_PHONE permission is required for USSD mode"
            screenName = DialPayScreen.Result.name
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            statusMessage = "Camera permission is required for QR scanning"
            screenName = DialPayScreen.Result.name
        }
    }

    val phoneStatePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            refreshSimSubscriptions()
        } else {
            statusMessage = "Phone state permission is required to list dual-SIM options"
            screenName = DialPayScreen.Result.name
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingReminderRecipient.isNotBlank() && pendingReminderDays > 0) {
            val recipientToSchedule = recipientUiState.recipients.firstOrNull {
                it.value.equals(pendingReminderRecipient, ignoreCase = true)
            }
            if (recipientToSchedule != null) {
                statusMessage = recipientViewModel.scheduleReminder(recipientToSchedule, pendingReminderDays)
                screenName = DialPayScreen.Result.name
            }
        } else if (!granted && pendingReminderRecipient.isNotBlank()) {
            statusMessage = "Notification permission denied. Reminder was not scheduled"
            screenName = DialPayScreen.Result.name
        }
        pendingReminderRecipient = ""
        pendingReminderDays = 0
    }

    fun scheduleRecipientReminder(recipientItem: SavedRecipient, days: Int) {
        if (!hasNotificationPermission(context)) {
            pendingReminderRecipient = recipientItem.value
            pendingReminderDays = days
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        statusMessage = recipientViewModel.scheduleReminder(recipientItem, days)
        screenName = DialPayScreen.Result.name
    }

    fun cancelRecipientReminder(recipientItem: SavedRecipient) {
        statusMessage = recipientViewModel.cancelReminder(recipientItem)
        screenName = DialPayScreen.Result.name
    }

    fun startQuickUssd(title: String, requestCode: String) {
        if (!paymentViewModel.canAttemptUssd()) {
            statusMessage = "USSD is unavailable on this device"
            screenName = DialPayScreen.Result.name
            return
        }

        if (!hasCallPermission(context)) {
            pendingQuickTitle = title
            pendingQuickCode = requestCode
            permissionLauncher.launch(Manifest.permission.CALL_PHONE)
            return
        }

        screenName = DialPayScreen.Processing.name
        scope.launch {
            executeQuickUssd(
                title = title,
                requestCode = requestCode,
            )
        }
    }

    fun startSendMoney() {
        val method = runCatching { RecipientMethod.valueOf(methodName) }
            .getOrElse { RecipientMethod.UpiId }
        val validationMethod = when (method) {
            RecipientMethod.MobileNumber -> InputValidation.RecipientMethod.MobileNumber
            RecipientMethod.UpiId -> InputValidation.RecipientMethod.UpiId
        }

        val inputError = InputValidation.validateDraft(
            recipient = recipient,
            amount = amount,
            pin = pin,
            method = validationMethod,
            note = note,
        )
        if (inputError != null) {
            statusMessage = inputError
            screenName = DialPayScreen.Result.name
            return
        }

        if (!paymentViewModel.canAttemptUssd()) {
            statusMessage = "USSD is unavailable on this device"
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

    fun applyQrPayload() {
        val parsed = UpiQrParser.parse(qrPayload)
        parsed.onSuccess {
            methodName = RecipientMethod.UpiId.name
            settingsStore.saveDefaultMethod(methodName)
            recipient = it.payeeAddress
            if (it.amount.isNotEmpty()) {
                amount = it.amount
            }
            if (it.note.isNotEmpty()) {
                note = it.note
            }
            statusMessage = if (it.payeeName.isNotEmpty()) {
                "QR parsed for ${it.payeeName}"
            } else {
                "QR parsed"
            }
            screenName = DialPayScreen.Confirm.name
        }.onFailure {
            statusMessage = it.message ?: "Invalid QR payload"
            screenName = DialPayScreen.Result.name
        }
    }

    fun clearLocalData() {
        historyRepository.clear()
        recipientViewModel.clearAll()
        secureSnapshotStore.clear()
        refreshHistory()
        refreshRecipients()
        historyViewModel.selectHistory(null)
        historyDetailViewModel.setNoteInput("")
        historyViewModel.setQuery("")
        statusMessage = "Local history and recipients were cleared"
        screenName = DialPayScreen.Result.name
    }

    fun exportHistoryCsv() {
        trace.clear()
        trace += historyViewModel.exportPreviewLines(limit = 40)
        statusMessage = "History CSV generated in-app preview"
        screenName = DialPayScreen.Result.name
    }

    fun retryFromHistory(entry: HistoryEntry) {
        recipient = entry.recipient
        amount = InputValidation.formatRupees(entry.amountPaise)
        note = ""
        methodName = if (InputValidation.isVpa(entry.recipient)) {
            RecipientMethod.UpiId.name
        } else {
            RecipientMethod.MobileNumber.name
        }
        settingsStore.saveDefaultMethod(methodName)
        screenName = DialPayScreen.Send.name
    }

    val screen = runCatching { DialPayScreen.valueOf(screenName) }
        .getOrElse { DialPayScreen.Home }

    val isLocked = appLockEnabled && appLockCoordinator.isLocked && lockNonce >= 0
    if (isLocked) {
        AppLockScreen(
            onUnlock = { unlockApp() },
            onDisableLock = {
                appLockEnabled = false
                settingsStore.saveAppLockEnabled(false)
                appLockCoordinator.setEnabled(false)
                lockNonce += 1
            }
        )
        return
    }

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
                ussdAvailable = paymentViewModel.canAttemptUssd(),
                callPermissionGranted = hasCallPermission(context),
                selectedSimLabel = formatSelectedSimLabel(
                    preferredSubscriptionId,
                    simSubscriptions,
                ),
                recentRecipients = recipientUiState.recipients.take(3),
                onSendMoney = { screenName = DialPayScreen.Send.name },
                onScanQr = { screenName = DialPayScreen.Qr.name },
                onRecipients = { screenName = DialPayScreen.Recipients.name },
                onHistory = { screenName = DialPayScreen.History.name },
                onSettings = { screenName = DialPayScreen.Settings.name },
                onQuickRecipient = {
                    recipient = it.value
                    methodName = if (InputValidation.isVpa(it.value)) {
                        RecipientMethod.UpiId.name
                    } else {
                        RecipientMethod.MobileNumber.name
                    }
                    settingsStore.saveDefaultMethod(methodName)
                    screenName = DialPayScreen.Send.name
                },
                onCheckBalance = {
                    startQuickUssd(
                        title = "Balance check",
                        requestCode = "*99*3#"
                    )
                },
                onMiniStatement = {
                    startQuickUssd(
                        title = "Mini statement",
                        requestCode = "*99*6#"
                    )
                },
                onUpiPinMenu = {
                    startQuickUssd(
                        title = "UPI PIN",
                        requestCode = "*99*7#"
                    )
                }
            )

            DialPayScreen.Qr -> QrScanScreen(
                paddingValues = paddingValues,
                cameraPermissionGranted = hasCameraPermission(context),
                payload = qrPayload,
                onScanned = { qrPayload = it },
                onPayloadChange = { qrPayload = it },
                onRequestCameraPermission = {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onBack = { screenName = DialPayScreen.Home.name },
                onApply = { applyQrPayload() },
            )

            DialPayScreen.Recipients -> RecipientsScreen(
                paddingValues = paddingValues,
                recipients = recipientUiState.recipients,
                activeReminders = recipientUiState.activeReminders,
                nicknameInput = recipientUiState.nicknameInput,
                reminderNoteInput = recipientUiState.reminderNoteInput,
                recipientInput = recipient,
                onNicknameChange = { recipientViewModel.setNicknameInput(it) },
                onReminderNoteChange = { recipientViewModel.setReminderNoteInput(it) },
                onRecipientInputChange = { recipient = it },
                onSaveCurrent = {
                    statusMessage = recipientViewModel.saveCurrentRecipient(recipient)
                    if (statusMessage == "Recipient saved") {
                        screenName = DialPayScreen.Result.name
                    }
                },
                onUseRecipient = {
                    recipientViewModel.useRecipient(it)
                    recipient = it.value
                    methodName = if (InputValidation.isVpa(it.value)) {
                        RecipientMethod.UpiId.name
                    } else {
                        RecipientMethod.MobileNumber.name
                    }
                    settingsStore.saveDefaultMethod(methodName)
                    screenName = DialPayScreen.Send.name
                },
                onToggleFavorite = {
                    recipientViewModel.toggleFavorite(it)
                },
                onDelete = {
                    recipientViewModel.delete(it)
                },
                onScheduleReminder = { recipientItem, days ->
                    scheduleRecipientReminder(recipientItem, days)
                },
                onCancelReminder = { recipientItem ->
                    cancelRecipientReminder(recipientItem)
                },
                onBack = { screenName = DialPayScreen.Home.name },
            )

            DialPayScreen.Send -> SendScreen(
                paddingValues = paddingValues,
                method = runCatching { RecipientMethod.valueOf(methodName) }
                    .getOrElse { RecipientMethod.UpiId },
                recipient = recipient,
                amount = amount,
                note = note,
                pin = pin,
                onMethodChange = {
                    methodName = it.name
                    settingsStore.saveDefaultMethod(it.name)
                },
                onRecipientChange = { recipient = it },
                onAmountChange = { amount = it },
                onNoteChange = { note = it },
                onPinChange = { pin = it },
                onBack = { screenName = DialPayScreen.Home.name },
                onContinue = { screenName = DialPayScreen.Confirm.name }
            )

            DialPayScreen.Confirm -> ConfirmScreen(
                paddingValues = paddingValues,
                method = runCatching { RecipientMethod.valueOf(methodName) }
                    .getOrElse { RecipientMethod.UpiId },
                recipient = recipient,
                amount = amount,
                note = note,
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
                query = historyUiState.query,
                selectedHistoryId = historyUiState.selectedHistoryId,
                onQueryChange = { historyViewModel.setQuery(it) },
                onSelectEntry = { historyViewModel.selectHistory(it) },
                onOpenDetail = {
                    historyViewModel.selectHistory(it)
                    historyDetailViewModel.open(it)
                    screenName = DialPayScreen.HistoryDetail.name
                },
                onExport = { exportHistoryCsv() },
                onBack = { screenName = DialPayScreen.Home.name }
            )

            DialPayScreen.HistoryDetail -> {
                val detailEntry = historyDetailUiState.entry
                if (detailEntry == null) {
                    HistoryDetailMissingScreen(
                        paddingValues = paddingValues,
                        onBack = { screenName = DialPayScreen.History.name },
                    )
                } else {
                    HistoryDetailScreen(
                        paddingValues = paddingValues,
                        entry = detailEntry,
                        auditEvents = historyDetailUiState.auditEvents,
                        noteInput = historyDetailUiState.noteInput,
                        onNoteChange = { historyDetailViewModel.setNoteInput(it) },
                        onAddNote = {
                            statusMessage = historyDetailViewModel.addNote()
                            refreshHistory()
                        },
                        onRetry = {
                            historyDetailViewModel.recordRetryPrefill()
                            refreshHistory()
                            retryFromHistory(detailEntry)
                        },
                        onReconcile = { state ->
                            statusMessage = historyDetailViewModel.reconcile(state)
                            refreshHistory()
                            screenName = DialPayScreen.History.name
                        },
                        onBack = { screenName = DialPayScreen.History.name },
                    )
                }
            }

            DialPayScreen.Settings -> SettingsScreen(
                paddingValues = paddingValues,
                themeMode = currentThemeMode,
                defaultMethod = runCatching { RecipientMethod.valueOf(methodName) }
                    .getOrElse { RecipientMethod.UpiId },
                appLockEnabled = appLockEnabled,
                selectedSimLabel = formatSelectedSimLabel(
                    preferredSubscriptionId,
                    simSubscriptions,
                ),
                simSubscriptions = simSubscriptions,
                readPhoneStatePermissionGranted = hasReadPhoneStatePermission(context),
                onThemeModeChange = onThemeModeChange,
                onDefaultMethodChange = {
                    methodName = it.name
                    settingsStore.saveDefaultMethod(it.name)
                },
                onRequestPhoneStatePermission = {
                    phoneStatePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                },
                onSelectSubscription = { selection ->
                    preferredSubscriptionId = selection
                    settingsStore.savePreferredSubscriptionId(selection)
                },
                onRefreshSimOptions = { refreshSimSubscriptions() },
                onToggleAppLock = {
                    appLockEnabled = !appLockEnabled
                    settingsStore.saveAppLockEnabled(appLockEnabled)
                    appLockCoordinator.setEnabled(appLockEnabled)
                    if (appLockEnabled) {
                        appLockCoordinator.onAppBackgrounded()
                    }
                    lockNonce += 1
                },
                onClearLocalData = { clearLocalData() },
                onBack = { screenName = DialPayScreen.Home.name },
            )
        }
    }
}

@Composable
private fun HomeScreen(
    paddingValues: PaddingValues,
    ussdAvailable: Boolean,
    callPermissionGranted: Boolean,
    selectedSimLabel: String,
    recentRecipients: List<SavedRecipient>,
    onSendMoney: () -> Unit,
    onScanQr: () -> Unit,
    onRecipients: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    onQuickRecipient: (SavedRecipient) -> Unit,
    onCheckBalance: () -> Unit,
    onMiniStatement: () -> Unit,
    onUpiPinMenu: () -> Unit,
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
        TextButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Settings")
        }
    }
}

@Composable
private fun AppLockScreen(
    onUnlock: () -> Unit,
    onDisableLock: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Card(modifier = Modifier.padding(24.dp)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("DialPay is locked")
                Text("Authenticate with biometrics to continue")
                Button(onClick = onUnlock, modifier = Modifier.fillMaxWidth()) {
                    Text("Unlock")
                }
                TextButton(onClick = onDisableLock) {
                    Text("Disable lock")
                }
            }
        }
    }
}

@Composable
private fun QrScanScreen(
    paddingValues: PaddingValues,
    cameraPermissionGranted: Boolean,
    payload: String,
    onScanned: (String) -> Unit,
    onPayloadChange: (String) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onBack: () -> Unit,
    onApply: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Scan UPI QR")
        Text("Scan a QR with camera, or paste a UPI URI manually")

        if (cameraPermissionGranted) {
            Card(modifier = Modifier.fillMaxWidth()) {
                CameraQrScanner(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    onDetected = onScanned,
                )
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Camera permission is needed for live scanning")
                    Button(onClick = onRequestCameraPermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Grant camera permission")
                    }
                }
            }
        }

        OutlinedTextField(
            value = payload,
            onValueChange = onPayloadChange,
            label = { Text("QR payload") },
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onBack) { Text("Back") }
            Button(onClick = onApply) { Text("Use scanned QR") }
        }
    }
}

@Composable
private fun RecipientsScreen(
    paddingValues: PaddingValues,
    recipients: List<SavedRecipient>,
    activeReminders: List<com.dialpay.shell.reminders.PaymentReminder>,
    nicknameInput: String,
    reminderNoteInput: String,
    recipientInput: String,
    onNicknameChange: (String) -> Unit,
    onReminderNoteChange: (String) -> Unit,
    onRecipientInputChange: (String) -> Unit,
    onSaveCurrent: () -> Unit,
    onUseRecipient: (SavedRecipient) -> Unit,
    onToggleFavorite: (SavedRecipient) -> Unit,
    onDelete: (SavedRecipient) -> Unit,
    onScheduleReminder: (SavedRecipient, Int) -> Unit,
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
            value = reminderNoteInput,
            onValueChange = onReminderNoteChange,
            label = { Text("Reminder note (optional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Button(onClick = onSaveCurrent, modifier = Modifier.fillMaxWidth()) {
            Text("Save Recipient")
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
                            "${reminder.recipientLabel}: ${formatTimestamp(reminder.triggerAtMs)}"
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
                            Text("Favorite: ${if (item.favorite) "Yes" else "No"}")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onUseRecipient(item) }) { Text("Use") }
                                TextButton(onClick = { onToggleFavorite(item) }) { Text("Favorite") }
                                TextButton(onClick = { onScheduleReminder(item, 1) }) { Text("Remind 1d") }
                                TextButton(onClick = { onScheduleReminder(item, 3) }) { Text("Remind 3d") }
                                TextButton(onClick = { onScheduleReminder(item, 7) }) { Text("Remind 7d") }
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

@Composable
private fun SettingsScreen(
    paddingValues: PaddingValues,
    themeMode: AppThemeMode,
    defaultMethod: RecipientMethod,
    appLockEnabled: Boolean,
    selectedSimLabel: String,
    simSubscriptions: List<SimSubscription>,
    readPhoneStatePermissionGranted: Boolean,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDefaultMethodChange: (RecipientMethod) -> Unit,
    onRequestPhoneStatePermission: () -> Unit,
    onSelectSubscription: (Int?) -> Unit,
    onRefreshSimOptions: () -> Unit,
    onToggleAppLock: () -> Unit,
    onClearLocalData: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings")

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onThemeModeChange(AppThemeMode.System) },
                        enabled = themeMode != AppThemeMode.System,
                    ) { Text("System") }
                    Button(
                        onClick = { onThemeModeChange(AppThemeMode.Light) },
                        enabled = themeMode != AppThemeMode.Light,
                    ) { Text("Light") }
                    Button(
                        onClick = { onThemeModeChange(AppThemeMode.Dark) },
                        enabled = themeMode != AppThemeMode.Dark,
                    ) { Text("Dark") }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Default recipient method")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onDefaultMethodChange(RecipientMethod.UpiId) },
                        enabled = defaultMethod != RecipientMethod.UpiId,
                    ) { Text("UPI ID") }
                    Button(
                        onClick = { onDefaultMethodChange(RecipientMethod.MobileNumber) },
                        enabled = defaultMethod != RecipientMethod.MobileNumber,
                    ) { Text("Mobile") }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("App lock")
                Text(if (appLockEnabled) "Biometric lock is enabled" else "Biometric lock is disabled")
                Button(onClick = onToggleAppLock, modifier = Modifier.fillMaxWidth()) {
                    Text(if (appLockEnabled) "Disable app lock" else "Enable app lock")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Preferred SIM for USSD")
                Text("Current: $selectedSimLabel")

                if (!readPhoneStatePermissionGranted) {
                    Button(onClick = onRequestPhoneStatePermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Grant SIM permission")
                    }
                } else {
                    Button(onClick = { onSelectSubscription(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Use Auto SIM")
                    }

                    if (simSubscriptions.isEmpty()) {
                        Text("No active SIMs detected")
                    } else {
                        simSubscriptions.forEach { sim ->
                            Button(
                                onClick = { onSelectSubscription(sim.subscriptionId) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("${sim.label} (SIM ${sim.slotIndex + 1})")
                            }
                        }
                    }

                    TextButton(onClick = onRefreshSimOptions, modifier = Modifier.fillMaxWidth()) {
                        Text("Refresh SIM list")
                    }
                }
            }
        }

        Button(onClick = onClearLocalData, modifier = Modifier.fillMaxWidth()) {
            Text("Clear local data")
        }

        TextButton(onClick = onBack) { Text("Back") }
    }
}

@Composable
private fun SendScreen(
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
private fun ConfirmScreen(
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
private fun HistoryDetailMissingScreen(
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
private fun HistoryDetailScreen(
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

private fun hasCallPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
        PackageManager.PERMISSION_GRANTED
}

private fun hasCameraPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
}

private fun hasReadPhoneStatePermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED
}

private fun hasNotificationPermission(context: Context): Boolean {
    val sdk = android.os.Build.VERSION.SDK_INT
    if (sdk < android.os.Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
}

private fun formatTimestamp(value: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return formatter.format(Date(value))
}

