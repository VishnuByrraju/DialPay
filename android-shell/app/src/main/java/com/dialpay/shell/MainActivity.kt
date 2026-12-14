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
import com.dialpay.shell.analytics.AnalyticsViewModel
import com.dialpay.shell.analytics.LocalAnalyticsRepository
import com.dialpay.shell.bills.BillReminderScheduler
import com.dialpay.shell.bills.BillRepository
import com.dialpay.shell.bills.BillStore
import com.dialpay.shell.bills.BillViewModel
import com.dialpay.shell.bills.LocalBillRepository
import com.dialpay.shell.console.UssdConsoleViewModel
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
import com.dialpay.shell.screens.AnalyticsScreen
import com.dialpay.shell.screens.BillsScreen
import com.dialpay.shell.screens.ConfirmScreen
import com.dialpay.shell.screens.HomeScreen
import com.dialpay.shell.screens.HistoryDetailMissingScreen
import com.dialpay.shell.screens.HistoryDetailScreen
import com.dialpay.shell.screens.HistoryScreen
import com.dialpay.shell.screens.ProcessingScreen
import com.dialpay.shell.screens.QrScanScreen
import com.dialpay.shell.screens.RecipientsScreen
import com.dialpay.shell.screens.ResultScreen
import com.dialpay.shell.screens.SendScreen
import com.dialpay.shell.screens.SettingsScreen
import com.dialpay.shell.screens.UssdConsoleScreen
import kotlinx.coroutines.launch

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
    UssdConsole,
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
    var manualCodeForResult by rememberSaveable { mutableStateOf<String?>(null) }
    var lastResultCameFromSend by rememberSaveable { mutableStateOf(false) }
    var sendResultFailed by rememberSaveable { mutableStateOf(false) }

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
    val ussdConsoleViewModel: UssdConsoleViewModel = viewModel(
        factory = UssdConsoleViewModel.Factory { request, subscriptionId ->
            ussdRepository.sendUssd(request, subscriptionId)
        }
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
    val ussdConsoleUiState by ussdConsoleViewModel.uiState.collectAsState()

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
        manualCodeForResult = runResult.manualCode
        lastResultCameFromSend = true
        sendResultFailed = !runResult.success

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
        manualCodeForResult = result.manualCode
        lastResultCameFromSend = false
        sendResultFailed = !result.success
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
        statusMessage = "Local history, recipients, bills and bill payments were cleared"
        navigationViewModel.navigate(DialPayScreen.Result)
    }

    fun exportHistoryCsv() {
        trace.clear()
        trace += historyViewModel.exportPreviewLines(limit = 40)
        statusMessage = "History CSV generated in-app preview"
        navigationViewModel.navigate(DialPayScreen.Result)
    }

    fun exportBillPaymentCsvPreview() {
        trace.clear()
        trace += billViewModel.exportPaymentPreviewLines(limit = 80)
        statusMessage = "Bill payments CSV generated in-app preview"
        navigationViewModel.navigate(DialPayScreen.Result)
    }

    fun exportHistoryReceiptPreview() {
        trace.clear()
        trace += historyDetailViewModel.receiptPreviewLines()
        statusMessage = "Receipt preview generated"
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
                },
                onUssdConsole = { navigationViewModel.navigate(DialPayScreen.UssdConsole) }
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
                recipients = recipientViewModel.filteredRecipients(),
                activeReminders = recipientUiState.activeReminders,
                nicknameInput = recipientUiState.nicknameInput,
                categoryInput = recipientUiState.categoryInput,
                tagsInput = recipientUiState.tagsInput,
                categoryFilter = recipientUiState.categoryFilter,
                tagFilter = recipientUiState.tagFilter,
                availableCategories = recipientViewModel.availableCategories(),
                reminderNoteInput = recipientUiState.reminderNoteInput,
                recipientInput = sendDraftUiState.recipient,
                onNicknameChange = { recipientViewModel.setNicknameInput(it) },
                onCategoryChange = { recipientViewModel.setCategoryInput(it) },
                onTagsChange = { recipientViewModel.setTagsInput(it) },
                onCategoryFilterChange = { recipientViewModel.setCategoryFilter(it) },
                onTagFilterChange = { recipientViewModel.setTagFilter(it) },
                onClearFilters = { recipientViewModel.clearRecipientFilters() },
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
                monthSections = billViewModel.monthSections(),
                paymentInsights = billViewModel.paymentInsights(),
                paymentMonths = billViewModel.paymentMonthSections(),
                recentPayments = billViewModel.paymentHistory(),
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
                onExportPayments = { exportBillPaymentCsvPreview() },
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
                manualCode = manualCodeForResult,
                showTroubleshooting = sendResultFailed && manualCodeForResult != null,
                onRetryInApp = if (lastResultCameFromSend && sendResultFailed) {
                    {
                        navigationViewModel.navigate(DialPayScreen.Processing)
                        scope.launch { executePaymentFlow() }
                    }
                } else {
                    null
                },
                onManual = { code -> ussdBridge.launchDialerFallback(code) },
                onDone = {
                    manualCodeForResult = null
                    sendResultFailed = false
                    navigationViewModel.navigate(DialPayScreen.Home)
                }
            )

            DialPayScreen.UssdConsole -> UssdConsoleScreen(
                paddingValues = paddingValues,
                state = ussdConsoleUiState,
                onRequestChange = { ussdConsoleViewModel.setRequestInput(it) },
                onSend = {
                    scope.launch {
                        ussdConsoleViewModel.send(
                            subscriptionId = resolveSubscriptionForRequest(
                                preferredSubscriptionId,
                                simSubscriptions,
                            )
                        )
                    }
                },
                onClear = { ussdConsoleViewModel.clearHistory() },
                onOpenDialer = { code ->
                    if (code.isNotBlank()) {
                        ussdBridge.launchDialerFallback(code)
                    }
                },
                onBack = { navigationViewModel.navigate(DialPayScreen.Home) }
            )

            DialPayScreen.History -> HistoryScreen(
                paddingValues = paddingValues,
                entries = historyViewModel.filteredEntries(historyEntries.toList()),
                query = historyUiState.query,
                filterState = historyUiState.filterState,
                minAmountInput = historyUiState.minAmountInput,
                maxAmountInput = historyUiState.maxAmountInput,
                lookbackDays = historyUiState.lookbackDays,
                selectedHistoryId = historyUiState.selectedHistoryId,
                onQueryChange = { historyViewModel.setQuery(it) },
                onFilterStateChange = { historyViewModel.setFilterState(it) },
                onMinAmountChange = { historyViewModel.setMinAmountInput(it) },
                onMaxAmountChange = { historyViewModel.setMaxAmountInput(it) },
                onLookbackDaysChange = { historyViewModel.setLookbackDays(it) },
                onClearFilters = { historyViewModel.clearFilters() },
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
                        onExportReceipt = { exportHistoryReceiptPreview() },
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
                onOpenUssdConsole = { navigationViewModel.navigate(DialPayScreen.UssdConsole) },
                onBack = { navigationViewModel.navigate(DialPayScreen.Home) },
            )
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


