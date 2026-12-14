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
import com.dialpay.shell.analytics.AnalyticsUiState
import com.dialpay.shell.analytics.AnalyticsViewModel
import com.dialpay.shell.analytics.LocalAnalyticsRepository
import com.dialpay.shell.bills.BillPlanner
import com.dialpay.shell.bills.BillSection
import com.dialpay.shell.bills.BillItem
import com.dialpay.shell.bills.BillReminderScheduler
import com.dialpay.shell.bills.BillRepository
import com.dialpay.shell.bills.BillStore
import com.dialpay.shell.bills.BillUiState
import com.dialpay.shell.bills.BillViewModel
import com.dialpay.shell.bills.LocalBillRepository
import com.dialpay.shell.history.HistoryDetailViewModel
import com.dialpay.shell.history.HistoryViewModel
import com.dialpay.shell.history.LocalHistoryRepository
import com.dialpay.shell.navigation.NavigationViewModel
import com.dialpay.shell.payment.BridgeUssdSessionRepository
import com.dialpay.shell.payment.PaymentFlowRunner
import com.dialpay.shell.payment.PaymentViewModel
import com.dialpay.shell.payment.RecipientMethod
import com.dialpay.shell.permissions.PendingCallAction
import com.dialpay.shell.permissions.PermissionViewModel
import com.dialpay.shell.recipients.LocalRecipientRepository
import com.dialpay.shell.recipients.RecipientViewModel
import com.dialpay.shell.reminders.ReminderPlanner
import com.dialpay.shell.reminders.ReminderScheduler
import com.dialpay.shell.reminders.ReminderStore
import com.dialpay.shell.send.LocalSendDraftRepository
import com.dialpay.shell.send.SendDraftViewModel
import com.dialpay.shell.settings.LocalSettingsRepository
import com.dialpay.shell.settings.SettingsViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DialPayScreen {
    Home,
    Send,
    Qr,
    Recipients,
    Bills,
    Analytics,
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
    private lateinit var billStore: BillStore
    private lateinit var billReminderScheduler: BillReminderScheduler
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
        billStore = BillStore(this)
        billReminderScheduler = BillReminderScheduler(this)
        secureSnapshotStore = SecureSnapshotStore(this)

        setContent {
            DialPayRoot(
                ussdBridge = ussdBridge,
                rustEngine = rustEngine,
                historyStore = historyStore,
                recipientStore = recipientStore,
                reminderStore = reminderStore,
                reminderScheduler = reminderScheduler,
                billStore = billStore,
                billReminderScheduler = billReminderScheduler,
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
    billStore: BillStore,
    billReminderScheduler: BillReminderScheduler,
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
                billStore = billStore,
                billReminderScheduler = billReminderScheduler,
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
    billStore: BillStore,
    billReminderScheduler: BillReminderScheduler,
    settingsStore: SettingsStore,
    secureSnapshotStore: SecureSnapshotStore,
    currentThemeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var statusMessage by rememberSaveable { mutableStateOf("Ready") }

    val settingsRepository = remember { LocalSettingsRepository(settingsStore) }
    val sendDraftRepository = remember { LocalSendDraftRepository(settingsStore) }
    val billRepository: BillRepository = remember {
        LocalBillRepository(billStore, billReminderScheduler)
    }
    val navigationViewModel: NavigationViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(settingsRepository)
    )
    val sendDraftViewModel: SendDraftViewModel = viewModel(
        factory = SendDraftViewModel.Factory(sendDraftRepository)
    )
    val permissionViewModel: PermissionViewModel = viewModel()
    val billViewModel: BillViewModel = viewModel(
        factory = BillViewModel.Factory(billRepository)
    )

    val navigationUiState by navigationViewModel.uiState.collectAsState()
    val settingsUiState by settingsViewModel.uiState.collectAsState()
    val sendDraftUiState by sendDraftViewModel.uiState.collectAsState()
    val appLockEnabled = settingsUiState.appLockEnabled
    val preferredSubscriptionId = settingsUiState.preferredSubscriptionId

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
    val analyticsRepository = remember {
        LocalAnalyticsRepository(historyRepository, billRepository)
    }
    val analyticsViewModel: AnalyticsViewModel = viewModel(
        factory = AnalyticsViewModel.Factory(analyticsRepository)
    )
    val historyUiState by historyViewModel.uiState.collectAsState()
    val historyDetailUiState by historyDetailViewModel.uiState.collectAsState()
    val recipientUiState by recipientViewModel.uiState.collectAsState()
    val paymentUiState by paymentViewModel.uiState.collectAsState()
    val billUiState by billViewModel.uiState.collectAsState()
    val analyticsUiState by analyticsViewModel.uiState.collectAsState()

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
        analyticsViewModel.refresh()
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
        val runResult = paymentViewModel.runSendMoney(
            sendDraftViewModel.buildPaymentDraft(
                subscriptionId = resolveSubscriptionForRequest(
                    preferredSubscriptionId,
                    simSubscriptions,
                )
            )
        )

        trace.clear()
        trace.addAll(runResult.trace)
        statusMessage = runResult.message

        val insertedHistoryId = historyRepository.add(
            HistoryEntry(
                recipient = sendDraftUiState.recipient.trim(),
                amountPaise = InputValidation.amountToPaise(sendDraftUiState.amount) ?: 0L,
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
        recipientRepository.touch(sendDraftUiState.recipient.trim())
        refreshHistory()
        refreshRecipients()

        if (runResult.success) {
            sendDraftViewModel.clearPin()
        }

        navigationViewModel.navigate(DialPayScreen.Result)
    }

    suspend fun executeQuickUssd(title: String, requestCode: String) {
        val selectedSubId = resolveSubscriptionForRequest(preferredSubscriptionId, simSubscriptions)
        val result = paymentViewModel.runQuickAction(title, requestCode, selectedSubId)
        trace.clear()
        trace.addAll(result.trace)
        statusMessage = result.message
        navigationViewModel.navigate(DialPayScreen.Result)
    }

    fun unlockApp() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            statusMessage = "Unable to start biometric authentication"
            navigationViewModel.navigate(DialPayScreen.Result)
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
                navigationViewModel.navigate(DialPayScreen.Result)
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (val action = permissionViewModel.consumePendingCallAction()) {
                is PendingCallAction.SendMoney -> {
                    navigationViewModel.navigate(DialPayScreen.Processing)
                    scope.launch { executePaymentFlow() }
                }

                is PendingCallAction.QuickUssd -> {
                    navigationViewModel.navigate(DialPayScreen.Processing)
                    scope.launch {
                        executeQuickUssd(
                            title = action.title,
                            requestCode = action.code,
                        )
                    }
                }

                null -> {
                }
            }
        } else {
            permissionViewModel.consumePendingCallAction()
            statusMessage = "CALL_PHONE permission is required for USSD mode"
            navigationViewModel.navigate(DialPayScreen.Result)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            statusMessage = "Camera permission is required for QR scanning"
            navigationViewModel.navigate(DialPayScreen.Result)
        }
    }

    val phoneStatePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            refreshSimSubscriptions()
        } else {
            statusMessage = "Phone state permission is required to list dual-SIM options"
            navigationViewModel.navigate(DialPayScreen.Result)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pendingReminder = permissionViewModel.consumePendingReminderAction()
        if (granted && pendingReminder != null) {
            val recipientToSchedule = recipientUiState.recipients.firstOrNull {
                it.value.equals(pendingReminder.recipientValue, ignoreCase = true)
            }
            if (recipientToSchedule != null) {
                statusMessage = recipientViewModel.scheduleReminder(
                    recipient = recipientToSchedule,
                    days = pendingReminder.days,
                    repeatDays = pendingReminder.repeatDays,
                )
                navigationViewModel.navigate(DialPayScreen.Result)
            }
        } else if (!granted && pendingReminder != null) {
            statusMessage = "Notification permission denied. Reminder was not scheduled"
            navigationViewModel.navigate(DialPayScreen.Result)
        }
    }

    fun scheduleRecipientReminder(recipientItem: SavedRecipient, days: Int, repeatDays: Int) {
        if (!hasNotificationPermission(context)) {
            permissionViewModel.setPendingReminder(
                recipientValue = recipientItem.value,
                days = days,
                repeatDays = repeatDays,
            )
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        statusMessage = recipientViewModel.scheduleReminder(
            recipient = recipientItem,
            days = days,
            repeatDays = repeatDays,
        )
        navigationViewModel.navigate(DialPayScreen.Result)
    }

    fun cancelRecipientReminder(recipientItem: SavedRecipient) {
        statusMessage = recipientViewModel.cancelReminder(recipientItem)
        navigationViewModel.navigate(DialPayScreen.Result)
    }

    fun startQuickUssd(title: String, requestCode: String) {
        if (!paymentViewModel.canAttemptUssd()) {
            statusMessage = "USSD is unavailable on this device"
            navigationViewModel.navigate(DialPayScreen.Result)
            return
        }

        if (!hasCallPermission(context)) {
            permissionViewModel.setPendingQuickUssd(title, requestCode)
            permissionLauncher.launch(Manifest.permission.CALL_PHONE)
            return
        }

        navigationViewModel.navigate(DialPayScreen.Processing)
        scope.launch {
            executeQuickUssd(
                title = title,
                requestCode = requestCode,
            )
        }
    }

    fun startSendMoney() {
        val inputError = sendDraftViewModel.validateDraft()
        if (inputError != null) {
            statusMessage = inputError
            navigationViewModel.navigate(DialPayScreen.Result)
            return
        }

        if (!paymentViewModel.canAttemptUssd()) {
            statusMessage = "USSD is unavailable on this device"
            navigationViewModel.navigate(DialPayScreen.Result)
            return
        }

        if (!hasCallPermission(context)) {
            permissionViewModel.setPendingSendMoney()
            permissionLauncher.launch(Manifest.permission.CALL_PHONE)
            return
        }

        navigationViewModel.navigate(DialPayScreen.Processing)
        scope.launch { executePaymentFlow() }
    }

    fun applyQrPayload() {
        val parsed = sendDraftViewModel.applyQrPayload()
        parsed.onSuccess {
            statusMessage = it
            navigationViewModel.navigate(DialPayScreen.Confirm)
        }.onFailure {
            statusMessage = it.message ?: "Invalid QR payload"
            navigationViewModel.navigate(DialPayScreen.Result)
        }
    }

    fun clearLocalData() {
        historyRepository.clear()
        recipientViewModel.clearAll()
        billViewModel.clearAll()
        permissionViewModel.clearAll()
        secureSnapshotStore.clear()
        refreshHistory()
        refreshRecipients()
        analyticsViewModel.refresh()
        historyViewModel.selectHistory(null)
        historyDetailViewModel.setNoteInput("")
        historyViewModel.setQuery("")
        statusMessage = "Local history, recipients and bills were cleared"
        navigationViewModel.navigate(DialPayScreen.Result)
    }

    fun exportHistoryCsv() {
        trace.clear()
        trace += historyViewModel.exportPreviewLines(limit = 40)
        statusMessage = "History CSV generated in-app preview"
        navigationViewModel.navigate(DialPayScreen.Result)
    }

    fun retryFromHistory(entry: HistoryEntry) {
        sendDraftViewModel.prefillFromHistory(entry)
        navigationViewModel.navigate(DialPayScreen.Send)
    }

    val screen = navigationUiState.screen

    val isLocked = appLockEnabled && appLockCoordinator.isLocked && lockNonce >= 0
    if (isLocked) {
        AppLockScreen(
            onUnlock = { unlockApp() },
            onDisableLock = {
                settingsViewModel.setAppLockEnabled(false)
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
                        TextButton(onClick = { navigationViewModel.navigate(DialPayScreen.Home) }) {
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
                onSendMoney = { navigationViewModel.navigate(DialPayScreen.Send) },
                onScanQr = { navigationViewModel.navigate(DialPayScreen.Qr) },
                onRecipients = { navigationViewModel.navigate(DialPayScreen.Recipients) },
                onBills = { navigationViewModel.navigate(DialPayScreen.Bills) },
                onAnalytics = { navigationViewModel.navigate(DialPayScreen.Analytics) },
                onHistory = { navigationViewModel.navigate(DialPayScreen.History) },
                onSettings = { navigationViewModel.navigate(DialPayScreen.Settings) },
                onQuickRecipient = {
                    sendDraftViewModel.prefillRecipient(it.value)
                    navigationViewModel.navigate(DialPayScreen.Send)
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
                payload = sendDraftUiState.qrPayload,
                onScanned = { sendDraftViewModel.setQrPayload(it) },
                onPayloadChange = { sendDraftViewModel.setQrPayload(it) },
                onRequestCameraPermission = {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onBack = { navigationViewModel.navigate(DialPayScreen.Home) },
                onApply = { applyQrPayload() },
            )

            DialPayScreen.Recipients -> RecipientsScreen(
                paddingValues = paddingValues,
                recipients = recipientUiState.recipients,
                activeReminders = recipientUiState.activeReminders,
                nicknameInput = recipientUiState.nicknameInput,
                reminderNoteInput = recipientUiState.reminderNoteInput,
                recipientInput = sendDraftUiState.recipient,
                onNicknameChange = { recipientViewModel.setNicknameInput(it) },
                onReminderNoteChange = { recipientViewModel.setReminderNoteInput(it) },
                onRecipientInputChange = { sendDraftViewModel.setRecipient(it) },
                onSaveCurrent = {
                    statusMessage = recipientViewModel.saveCurrentRecipient(sendDraftUiState.recipient)
                    if (statusMessage == "Recipient saved") {
                        navigationViewModel.navigate(DialPayScreen.Result)
                    }
                },
                onUseRecipient = {
                    recipientViewModel.useRecipient(it)
                    sendDraftViewModel.prefillRecipient(it.value)
                    navigationViewModel.navigate(DialPayScreen.Send)
                },
                onToggleFavorite = {
                    recipientViewModel.toggleFavorite(it)
                },
                onDelete = {
                    recipientViewModel.delete(it)
                },
                onScheduleReminder = { recipientItem, days, repeatDays ->
                    scheduleRecipientReminder(recipientItem, days, repeatDays)
                },
                onCancelReminder = { recipientItem ->
                    cancelRecipientReminder(recipientItem)
                },
                onBack = { navigationViewModel.navigate(DialPayScreen.Home) },
            )

            DialPayScreen.Bills -> BillsScreen(
                paddingValues = paddingValues,
                state = billUiState,
                sections = billViewModel.sections(),
                onTitleChange = { billViewModel.setTitleInput(it) },
                onAmountChange = { billViewModel.setAmountInput(it) },
                onDueDaysChange = { billViewModel.setDueInDaysInput(it) },
                onPayeeHintChange = { billViewModel.setPayeeHintInput(it) },
                onNoteChange = { billViewModel.setNoteInput(it) },
                onRepeatChange = { billViewModel.setRepeatInterval(it) },
                onLeadDaysChange = { billViewModel.setReminderLeadDays(it) },
                onSubmit = {
                    statusMessage = billViewModel.submitBill()
                    analyticsViewModel.refresh()
                    navigationViewModel.navigate(DialPayScreen.Result)
                },
                onStartEdit = { billViewModel.beginEdit(it) },
                onCancelEdit = { billViewModel.cancelEdit() },
                onMarkPaid = {
                    statusMessage = billViewModel.markPaid(it.id)
                    analyticsViewModel.refresh()
                    navigationViewModel.navigate(DialPayScreen.Result)
                },
                onSnooze = {
                    statusMessage = billViewModel.snooze(it.id, 1)
                    analyticsViewModel.refresh()
                    navigationViewModel.navigate(DialPayScreen.Result)
                },
                onDelete = {
                    statusMessage = billViewModel.delete(it.id)
                    analyticsViewModel.refresh()
                    navigationViewModel.navigate(DialPayScreen.Result)
                },
                onPayNow = {
                    val payee = it.payeeHint.trim()
                    if (payee.isBlank()) {
                        statusMessage = "No payee hint set for this bill"
                        navigationViewModel.navigate(DialPayScreen.Result)
                    } else {
                        sendDraftViewModel.prefillRecipient(payee)
                        sendDraftViewModel.setAmount(InputValidation.formatRupees(it.amountPaise))
                        navigationViewModel.navigate(DialPayScreen.Send)
                    }
                },
                onBack = { navigationViewModel.navigate(DialPayScreen.Home) },
            )

            DialPayScreen.Analytics -> AnalyticsScreen(
                paddingValues = paddingValues,
                state = analyticsUiState,
                onRefresh = { analyticsViewModel.refresh() },
                onBack = { navigationViewModel.navigate(DialPayScreen.Home) },
            )

            DialPayScreen.Send -> SendScreen(
                paddingValues = paddingValues,
                method = sendDraftUiState.method,
                recipient = sendDraftUiState.recipient,
                amount = sendDraftUiState.amount,
                note = sendDraftUiState.note,
                pin = sendDraftUiState.pin,
                onMethodChange = {
                    sendDraftViewModel.setMethod(it)
                },
                onRecipientChange = { sendDraftViewModel.setRecipient(it) },
                onAmountChange = { sendDraftViewModel.setAmount(it) },
                onNoteChange = { sendDraftViewModel.setNote(it) },
                onPinChange = { sendDraftViewModel.setPin(it) },
                onBack = { navigationViewModel.navigate(DialPayScreen.Home) },
                onContinue = { navigationViewModel.navigate(DialPayScreen.Confirm) }
            )

            DialPayScreen.Confirm -> ConfirmScreen(
                paddingValues = paddingValues,
                method = sendDraftUiState.method,
                recipient = sendDraftUiState.recipient,
                amount = sendDraftUiState.amount,
                note = sendDraftUiState.note,
                onEdit = { navigationViewModel.navigate(DialPayScreen.Send) },
                onPayNow = { startSendMoney() }
            )

            DialPayScreen.Processing -> ProcessingScreen(paddingValues = paddingValues)

            DialPayScreen.Result -> ResultScreen(
                paddingValues = paddingValues,
                message = statusMessage,
                trace = trace,
                onDone = { navigationViewModel.navigate(DialPayScreen.Home) },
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
                    navigationViewModel.navigate(DialPayScreen.HistoryDetail)
                },
                onExport = { exportHistoryCsv() },
                onBack = { navigationViewModel.navigate(DialPayScreen.Home) }
            )

            DialPayScreen.HistoryDetail -> {
                val detailEntry = historyDetailUiState.entry
                if (detailEntry == null) {
                    HistoryDetailMissingScreen(
                        paddingValues = paddingValues,
                        onBack = { navigationViewModel.navigate(DialPayScreen.History) },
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
                            navigationViewModel.navigate(DialPayScreen.History)
                        },
                        onBack = { navigationViewModel.navigate(DialPayScreen.History) },
                    )
                }
            }

            DialPayScreen.Settings -> SettingsScreen(
                paddingValues = paddingValues,
                themeMode = currentThemeMode,
                defaultMethod = sendDraftUiState.method,
                appLockEnabled = appLockEnabled,
                selectedSimLabel = formatSelectedSimLabel(
                    preferredSubscriptionId,
                    simSubscriptions,
                ),
                simSubscriptions = simSubscriptions,
                readPhoneStatePermissionGranted = hasReadPhoneStatePermission(context),
                onThemeModeChange = {
                    settingsViewModel.setThemeMode(it)
                    onThemeModeChange(it)
                },
                onDefaultMethodChange = {
                    sendDraftViewModel.setMethod(it)
                },
                onRequestPhoneStatePermission = {
                    phoneStatePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                },
                onSelectSubscription = { selection ->
                    settingsViewModel.setPreferredSubscription(selection)
                },
                onRefreshSimOptions = { refreshSimSubscriptions() },
                onToggleAppLock = {
                    val nextEnabled = !appLockEnabled
                    settingsViewModel.setAppLockEnabled(nextEnabled)
                    appLockCoordinator.setEnabled(nextEnabled)
                    if (nextEnabled) {
                        appLockCoordinator.onAppBackgrounded()
                    }
                    lockNonce += 1
                },
                onClearLocalData = { clearLocalData() },
                onBack = { navigationViewModel.navigate(DialPayScreen.Home) },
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
    onBills: () -> Unit,
    onAnalytics: () -> Unit,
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

@Composable
private fun BillsScreen(
    paddingValues: PaddingValues,
    state: BillUiState,
    sections: List<BillSection>,
    onTitleChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onDueDaysChange: (String) -> Unit,
    onPayeeHintChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onRepeatChange: (Int) -> Unit,
    onLeadDaysChange: (Int) -> Unit,
    onSubmit: () -> Unit,
    onStartEdit: (BillItem) -> Unit,
    onCancelEdit: () -> Unit,
    onMarkPaid: (BillItem) -> Unit,
    onSnooze: (BillItem) -> Unit,
    onDelete: (BillItem) -> Unit,
    onPayNow: (BillItem) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Bill Tracker")

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.titleInput,
                    onValueChange = onTitleChange,
                    label = { Text("Bill title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.amountInput,
                    onValueChange = onAmountChange,
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.dueInDaysInput,
                    onValueChange = onDueDaysChange,
                    label = { Text("Due in days") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.payeeHintInput,
                    onValueChange = onPayeeHintChange,
                    label = { Text("Payee hint (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.noteInput,
                    onValueChange = onNoteChange,
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                Text("Recurrence: ${BillPlanner.recurrenceLabel(state.repeatIntervalDays)}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onRepeatChange(0) }) { Text("One-time") }
                    TextButton(onClick = { onRepeatChange(7) }) { Text("Weekly") }
                    TextButton(onClick = { onRepeatChange(30) }) { Text("Monthly") }
                }

                Text("Reminder lead: ${state.reminderLeadDays} day(s)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onLeadDaysChange(0) }) { Text("Same day") }
                    TextButton(onClick = { onLeadDaysChange(1) }) { Text("1 day before") }
                    TextButton(onClick = { onLeadDaysChange(2) }) { Text("2 days before") }
                }

                Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.editingBillId == null) "Add bill" else "Update bill")
                }
                if (state.editingBillId != null) {
                    TextButton(onClick = onCancelEdit, modifier = Modifier.fillMaxWidth()) {
                        Text("Cancel edit")
                    }
                }
            }
        }

        if (sections.isEmpty()) {
            Text("No active bills")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                sections.forEach { section ->
                    item {
                        Text(section.title)
                    }
                    items(section.items) { bill ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(bill.title)
                                Text("Amount: ₹${InputValidation.formatRupees(bill.amountPaise)}")
                                Text("Due: ${formatTimestamp(bill.dueAtMs)}")
                                Text("Recurrence: ${BillPlanner.recurrenceLabel(bill.repeatIntervalDays)}")
                                if (bill.payeeHint.isNotBlank()) {
                                    Text("Payee: ${bill.payeeHint}")
                                }
                                if (bill.note.isNotBlank()) {
                                    Text("Note: ${bill.note}")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onMarkPaid(bill) }) { Text("Mark paid") }
                                    TextButton(onClick = { onSnooze(bill) }) { Text("Snooze 1d") }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { onPayNow(bill) }) { Text("Pay now") }
                                    TextButton(onClick = { onStartEdit(bill) }) { Text("Edit") }
                                    TextButton(onClick = { onDelete(bill) }) { Text("Delete") }
                                }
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
private fun AnalyticsScreen(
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

