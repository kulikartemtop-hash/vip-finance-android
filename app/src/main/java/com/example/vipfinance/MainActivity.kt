package com.example.vipfinance

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import android.view.WindowManager
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import com.example.vipfinance.ui.dialogs.*
import com.example.vipfinance.ui.screens.*
import com.example.vipfinance.ui.theme.VIPFinanceTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.collect

class MainActivity : FragmentActivity() {
    companion object {
        // Only a genuinely new MainActivity needs a cold-start splash. A living
        // activity can be brought forward without constructing a duplicate ledger.
        private var liveInstances = 0
        internal val hasLiveInstance: Boolean get() = liveInstances > 0
    }

    private val pendingActionState = mutableStateOf("")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        liveInstances++
        enableEdgeToEdge()
        val s = FinanceStore(this)
        pendingActionState.value = intent?.getStringExtra(BalanceWidget.EXTRA_QUICK_ACTION).orEmpty()
        setContent {
            FinanceApp(
                authStore = s,
                pendingQuickAction = pendingActionState.value,
                onConsumeQuickAction = { pendingActionState.value = "" }
            )
        }
        AppUpdater.checkAndOffer(this)
    }

    override fun onDestroy() {
        liveInstances = (liveInstances - 1).coerceAtLeast(0)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val act = intent.getStringExtra(BalanceWidget.EXTRA_QUICK_ACTION).orEmpty()
        if (act.isNotBlank()) pendingActionState.value = act
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceApp(authStore: FinanceStore, pendingQuickAction: String = "", onConsumeQuickAction: () -> Unit = {}, vm: FinanceViewModel = viewModel()) {
    val context = LocalContext.current
    val guestMode = vm.guestMode
    // Authentication always uses the private store. All data and settings used by the
    // unlocked guest profile live in an isolated, disposable store instead.
    val s = remember(authStore, guestMode) {
        if (guestMode) FinanceStore(context, guestSession = true).apply {
            saveAccounts(vm.guestAccounts())
            saveTransactions(vm.guestTransactions())
        } else authStore
    }
    DisposableEffect(s) {
        onDispose { if (guestMode) s.closeGuestSession() }
    }
    var theme by remember(s) { mutableStateOf(s.loadTheme()) }
    var style by remember(s) { mutableStateOf(s.loadStyle()) }
    var homeChartMode by remember(s) { mutableStateOf(s.loadHomeChartMode()) }
    var compactHistory by remember(s) { mutableStateOf(s.loadCompactHistory()) }
    var bgStyle by remember(s) { mutableStateOf(s.loadBackgroundStyle()) }
    var hideBalances by remember(s) { mutableStateOf(s.loadHideBalances()) }
    var biometricEnabled by remember(s) { mutableStateOf(s.loadBiometricEnabled()) }
    var roundUpStep by remember(s) { mutableIntStateOf(s.loadRoundUpStep()) }
    var roundUpGoalId by remember(s) { mutableLongStateOf(s.loadRoundUpGoalId()) }
    var notificationsEnabled by remember(s) { mutableStateOf(s.loadNotificationsEnabled()) }
    var shakeToHide by remember(s) { mutableStateOf(s.loadShakeToHide()) }
    var screenSecurity by remember(s) { mutableStateOf(s.loadScreenSecurity()) }
    var autoBackupEnabled by remember(s) { mutableStateOf(s.loadAutoBackupEnabled()) }
    var homeBlocks by remember(s) { mutableStateOf(s.loadHomeBlocks()) }
    var hasGuestPin by remember(s) { mutableStateOf(s.hasGuestPin()) }
    val haptic = LocalHapticFeedback.current
    val biometricAvailable = remember { BiometricHelper.isAvailable(context) }

    val activity = LocalContext.current as? FragmentActivity
    val isDarkNow = when (theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    SideEffect {
        activity?.window?.let { win ->
            val controller = WindowCompat.getInsetsController(win, win.decorView)
            controller.isAppearanceLightStatusBars = !isDarkNow
            controller.isAppearanceLightNavigationBars = !isDarkNow
            if (screenSecurity) win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else win.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // Shake-to-Hide privacy accelerometer listener
    DisposableEffect(shakeToHide, s) {
        if (!shakeToHide) {
            onDispose { }
        } else {
            val detector = ShakeDetector(context) {
                hideBalances = !hideBalances
                s.saveHideBalances(hideBalances)
                if (!guestMode) BalanceWidget.updateAll(context)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            detector.start()
            onDispose { detector.stop() }
        }
    }

    var unlocked by remember { mutableStateOf(!authStore.hasPin()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && authStore.hasPin()) unlocked = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (!unlocked) {
        VIPFinanceTheme(theme = theme, style = style) {
            PinLock(
                biometricEnabled = authStore.loadBiometricEnabled() && biometricAvailable,
                onBiometricRequest = {
                    activity?.let { act ->
                        BiometricHelper.authenticate(act, onSuccess = { vm.exitGuestMode(); unlocked = true })
                    }
                }
            ) { pin ->
                when {
                    authStore.verifyPin(pin) -> {
                        vm.exitGuestMode()
                        unlocked = true
                        true
                    }
                    authStore.verifyGuestPin(pin) -> {
                        vm.activateGuestMode()
                        unlocked = true
                        true
                    }
                    else -> false
                }
            }
        }
        return
    }

    // The full ledger may contain years of records. Read/migrate it off the UI
    // thread only after authentication, and do not render an empty/zero ledger
    // or enable edits until the complete snapshot has been loaded.
    var startup by remember(s) { mutableStateOf<FinanceStartupSnapshot?>(null) }
    var startupFailed by remember(s) { mutableStateOf(false) }
    var startupRetry by remember(s) { mutableIntStateOf(0) }
    LaunchedEffect(s, startupRetry) {
        startupFailed = false
        val started = android.os.SystemClock.elapsedRealtime()
        try {
            // Guest data is tiny and its disposable database is closed on the UI
            // thread; avoid racing that close with a background read.
            startup = if (guestMode) loadFinanceStartup(s, context, false)
            else withContext(Dispatchers.IO) { loadFinanceStartup(s, context.applicationContext, true) }
            if (BuildConfig.DEBUG) android.util.Log.d("VIP_PERF", "startup-data-ready elapsedMs=${android.os.SystemClock.elapsedRealtime() - started}")
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            startupFailed = true
        }
    }
    val initial = startup
    if (initial == null) {
        VIPFinanceTheme(theme = theme, style = style) {
            VipAmbientBackground(backgroundStyle = bgStyle) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    if (startupFailed) {
                        Text("Не удалось открыть данные")
                        TextButton(onClick = { startupRetry++ }) { Text("Повторить") }
                    } else {
                        CircularProgressIndicator(modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(16.dp))
                        Text("Подготовка VIP Finance")
                    }
                }
            }
        }
        return
    }

    var accounts by remember(s) { mutableStateOf(initial.accounts) }
    var tx by remember(s) { mutableStateOf(initial.transactions) }
    var debts by remember(s) { mutableStateOf(initial.debts) }
    var goals by remember(s) { mutableStateOf(initial.goals) }
    var reminders by remember(s) { mutableStateOf(initial.reminders) }
    var budgets by remember(s) { mutableStateOf(initial.budgets) }
    var templates by remember(s) { mutableStateOf(initial.templates) }
    var cashbackRules by remember(s) { mutableStateOf(initial.cashbackRules) }
    var subscriptions by remember(s) { mutableStateOf(initial.subscriptions) }
    val subscriptionPriceAlerts = remember(s, subscriptions, tx) { subscriptionIncreases(subscriptions, tx, System.currentTimeMillis()) }
    LaunchedEffect(s, subscriptionPriceAlerts, notificationsEnabled, guestMode) {
        if (!guestMode && notificationsEnabled && NotificationHelper.hasPermission(context)) {
            val unseen = subscriptionPriceAlerts.filter { alert -> subscriptions.any { it.id == alert.subscriptionId && alert.paymentId !in subscriptionEvidenceIds(it.priceNotified) } }
            if (unseen.isNotEmpty()) {
                subscriptions = subscriptions.map { sub -> unseen.filter { it.subscriptionId == sub.id }.fold(sub) { acc, alert -> acc.copy(priceNotified = subscriptionRememberEvidence(acc.priceNotified,alert.paymentId)) } }
                s.saveSubscriptions(subscriptions)
                NotificationHelper.showNotification(context, -186032, "VIP Finance: возможное подорожание", "Проверьте радар подписок: найден новый платёж по другой цене.")
            }
        }
    }
    var savedReceipts by remember(s) { mutableStateOf(initial.receipts) }
    fun linkedAccount(name: String) = accountHasLinks(name, tx, budgets, templates, subscriptions, cashbackRules)
    var autoRules by remember(s) { mutableStateOf(initial.autoRules) }
    var categoryChanges by remember(s) { mutableStateOf(initial.categoryChanges) }
    var shoppingItems by remember(s) { mutableStateOf(initial.shoppingItems) }
    var projects by remember(s) { mutableStateOf(initial.projects) }
    var bankAlerts by remember(s) { mutableStateOf(emptyList<BankAlert>()) }
    var bankReviewOpen by remember(s) { mutableStateOf(false) }
    var bankRefresh by remember(s) { mutableIntStateOf(0) }
    var bankAutoPrompt by remember(s) { mutableStateOf(true) }
    var bankCheckTrigger by remember(s) { mutableStateOf(BankCheckTrigger.LAUNCH) }
    var bankCheckHistory by remember(s) { mutableStateOf(BankCheckHistory()) }
    var bankAccess by remember(s) { mutableStateOf(BankAccess(false, false, false, false, false)) }
    var bankChecking by remember(s) { mutableStateOf(false) }
    var envelopeConfig by remember(s) { mutableStateOf(initial.envelopeConfig) }
    var splitBillOpen by remember { mutableStateOf(false) }
    var voiceQuickOpen by remember { mutableStateOf(false) }
    var celebrationState by remember { mutableStateOf<Pair<String, String>?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    var categories by remember(s) { mutableStateOf(initial.categories) }

    var newCategoryKind by remember { mutableStateOf("expense") }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var editingGoal by remember { mutableStateOf<Goal?>(null) }
    var editingGoalDetails by remember { mutableStateOf<Goal?>(null) }
    var editingDebt by remember { mutableStateOf<Debt?>(null) }
    var editingBudget by remember { mutableStateOf<Budget?>(null) }
    var page by remember { mutableStateOf("Главная") }
    var operationDrilldown by remember(s) { mutableStateOf<OperationDrilldown?>(null) }
    val chartPageStates = rememberSaveableStateHolder()
    var quickSheetOpen by remember { mutableStateOf(false) }
    var sharedQuickAddSignal by remember { mutableIntStateOf(0) }

    var currency by remember(s) { mutableStateOf(s.loadCurrency()) }
    var auto by remember(s) { mutableStateOf(s.loadAutoConversion()) }
    var menu by remember(s) { mutableStateOf(cleanMenuOrder(s.loadMenu())) }
    var rates by remember(s) { mutableStateOf(s.loadRates()) }
    var rateTime by remember(s) { mutableStateOf(s.loadRatesTime()) }
    var loading by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf("") }
    var repeatSource by remember { mutableStateOf<Transaction?>(null) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var deletingAccount by remember { mutableStateOf<Account?>(null) }
    var managingAccount by remember { mutableStateOf<Account?>(null) }
    var filter by remember { mutableStateOf<String?>(null) }
    var newest by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var tagSearch by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("Все") }
    var categoryFilter by remember { mutableStateOf("Все") }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<String?>(null) }
    var receiptUri by remember { mutableStateOf<Uri?>(null) }
    var receiptText by remember { mutableStateOf("") }
    var receiptDraft by remember { mutableStateOf<Transaction?>(null) }
    var statementImportDraft by remember { mutableStateOf<List<Transaction>?>(null) }

    fun resetOperationFilters() {
        filter = null; search = ""; tagSearch = ""; typeFilter = "Все"; categoryFilter = "Все"; fromDate = ""; toDate = ""
    }
    fun openChartOperations(caption: String, ids: Set<Long>) {
        if (hideBalances || ids.isEmpty()) return
        resetOperationFilters()
        operationDrilldown = OperationDrilldown(caption, ids.toSet(), page)
        page = "Операции"
    }
    fun clearChartOperations(goBack: Boolean) {
        val origin = operationDrilldown?.sourcePage
        operationDrilldown = null
        resetOperationFilters()
        if (goBack && origin != null) page = origin
    }
    LaunchedEffect(page, hideBalances) {
        if (operationDrilldown != null && (page != "Операции" || hideBalances)) clearChartOperations(false)
    }
    BackHandler(enabled = page == "Операции" && operationDrilldown != null && dialog.isBlank() && !quickSheetOpen) {
        clearChartOperations(true)
    }

    // Only the unlocked owner may see/scan the private bank queue. Resume refreshes after
    // Settings permissions, switching from the bank, or starting the app.
    DisposableEffect(lifecycleOwner, s) {
        val observer = LifecycleEventObserver { _, event ->
            if (!guestMode && event == Lifecycle.Event.ON_RESUME) {
                bankAutoPrompt = true
                if (bankRefresh > 0 || bankCheckHistory.checks.isNotEmpty()) bankCheckTrigger = BankCheckTrigger.RESUME
                bankRefresh++
            }
        }
        if (!guestMode) lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(s, guestMode) {
        if (!guestMode) BankNotificationListener.connectionState.drop(1).collect { linked ->
            bankAccess = BankCheckHistoryStore.access(context)
            if (linked && !bankChecking && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                bankCheckTrigger = BankCheckTrigger.RESUME
                bankRefresh++
            }
        }
    }
    LaunchedEffect(s, bankRefresh) {
        if (!guestMode) {
            val trigger = bankCheckTrigger
            val hours = BankReviewRepository.hours(context)
            bankChecking = true
            try {
                bankCheckHistory = withContext(Dispatchers.IO) { BankCheckHistoryStore.read(context) }
                bankAccess = BankCheckHistoryStore.access(context)
                val (firstPush, sms) = withContext(Dispatchers.IO) {
                    val push = BankNotificationListener.scanRecent(context)
                    runCatching { BankReviewRepository.migrateLegacy(context, s) }
                    push to runCatching { BankReviewRepository.scanSms(context) }.getOrDefault(BankScanSource(BankScanStatus.FAILED))
                }
                bankAlerts = BankReviewRepository.visible(context)
                // A listener can connect after a cold launch; count the strongest snapshot, never sum both.
                delay(800)
                val second = withContext(Dispatchers.IO) { BankNotificationListener.awaitScan(context) }
                val push = if (second.status == BankScanStatus.READY) second.copy(recognized = maxOf(firstPush.recognized, second.recognized))
                    else if (firstPush.status == BankScanStatus.READY) firstPush else second
                bankAlerts = BankReviewRepository.visible(context)
                bankAccess = BankCheckHistoryStore.access(context)
                val entry = BankCheck(System.currentTimeMillis(), trigger, hours, sms, push,
                    bankAlerts.count { !it.operationResolved && it.amount != null },
                    bankAlerts.count { !it.balanceResolved && it.balance != null })
                bankCheckHistory = withContext(Dispatchers.IO) {
                    runCatching { BankCheckHistoryStore.check(context, entry) }
                    BankCheckHistoryStore.read(context)
                }
            } finally { bankChecking = false }
        }
    }
    LaunchedEffect(bankAlerts, hideBalances, dialog, bankAutoPrompt, guestMode) {
        if (!guestMode && !hideBalances && dialog.isBlank() && bankAlerts.isNotEmpty() && bankAutoPrompt) {
            bankAutoPrompt = false
            bankReviewOpen = true
        }
    }
    fun refreshBankReview() {
        if (guestMode) return
        if (bankChecking) return
        bankAutoPrompt = false
        bankCheckTrigger = BankCheckTrigger.MANUAL
        bankAlerts = BankReviewRepository.visible(context)
        bankRefresh++
    }
    fun noteBankDecision(decision: BankDecision) {
        runCatching { BankCheckHistoryStore.decision(context, decision) }
        bankCheckHistory = BankCheckHistoryStore.read(context)
    }
    fun openBankReview() {
        if (!guestMode) {
            bankAutoPrompt = false
            bankAlerts = BankReviewRepository.visible(context)
            bankReviewOpen = true
        }
    }


    LaunchedEffect(pendingQuickAction) {
        if (pendingQuickAction.isNotBlank()) {
            when (pendingQuickAction) {
                "voice" -> voiceQuickOpen = true
                "expense" -> { repeatSource = null; dialog = "expense" }
                "income" -> { repeatSource = null; dialog = "income" }
                "receipt" -> page = "Чеки"
                "cashback" -> page = "Кэшбэк"
            }
            onConsumeQuickAction()
        }
    }

    LaunchedEffect(s) {
        if (!guestMode) {
            NotificationHelper.ensureChannel(context)
            NotificationHelper.rescheduleAll(context, reminders)
        }
        if (s.consumeDuplicateAccountRepairNotice()) {
            uiScope.launch { snackbarHostState.showSnackbar("Одинаковые названия счетов исправлены. Балансы сохранены; проверьте историю этих счетов.") }
        }
        loading = true
        runCatching { ExchangeRates.loadEcbRates() }.onSuccess {
            rates = it
            s.saveRates(it)
            rateTime = s.loadRatesTime()
        }
        loading = false
    }

    fun saveCategoryHistory(value: List<CategoryChange>) {
        categoryChanges = value
        s.saveCategoryChanges(value)
    }

    LaunchedEffect(s, tx) {
        // A prewritten journal entry without a committed operation (e.g. power loss) is harmless.
        // Prune stale entries on startup/ledger changes; preserve valid undo even after rule deletion.
        val current = tx.associateBy { it.id }
        val valid = categoryChanges.filter { change ->
            current[change.txId]?.let { it.category == change.to && categoryFingerprint(it) == change.fingerprint } == true
        }
        if (valid != categoryChanges) saveCategoryHistory(valid)
    }

    fun applyCategoryPreview(preview: List<CategoryPreview>) {
        val changes = mutableListOf<CategoryChange>()
        val byId = preview.associateBy { it.operation.id }
        val updated = tx.map { t ->
            val item = byId[t.id]
            val rule = autoCategorySuggestion(t, autoRules, categories)
            if (item != null && rule != null && item.operation == t && rule == item.rule) {
                val after = t.copy(category = rule.category)
                changes.add(categoryChange(t, after, rule))
                after
            } else t
        }
        if (changes.isNotEmpty()) {
            // Persist undo evidence first. A crash before ledger save leaves only a nonmatching fingerprint.
            saveCategoryHistory(categoryChanges.filterNot { previous -> changes.any { it.txId == previous.txId } } + changes)
            tx = updated
            s.saveTransactions(tx)
        }
        uiScope.launch { snackbarHostState.showSnackbar("Изменено категорий: ${changes.size}") }
    }

    fun undoCategory(change: CategoryChange) {
        val t = tx.firstOrNull { it.id == change.txId }
        if (!canUndoCategoryChange(t, change, categories) || change !in categoryChanges) {
            uiScope.launch { snackbarHostState.showSnackbar("Операция уже изменена; отмена недоступна") }
            return
        }
        tx = tx.map { if (it.id == change.txId) it.copy(category = change.from) else it }
        s.saveTransactions(tx)
        saveCategoryHistory(categoryChanges.filterNot { it == change })
        uiScope.launch { snackbarHostState.showSnackbar("Категория восстановлена") }
    }

    fun canRecord(t: Transaction): Boolean {
        val error = transactionValidationError(t, accounts, rates) ?: return true
        uiScope.launch { snackbarHostState.showSnackbar(error) }
        return false
    }

    fun commitCoreLedger(next: CoreLedger, nextSubscriptions: List<Subscription>? = null): Boolean {
        if (!s.saveCoreLedger(next.accounts, next.transactions, next.goals, nextSubscriptions)) {
            uiScope.launch { snackbarHostState.showSnackbar("Не удалось сохранить операцию. Балансы не изменены.") }
            return false
        }
        accounts = next.accounts
        tx = next.transactions
        goals = next.goals
        nextSubscriptions?.let { subscriptions = it }
        if (!guestMode) BalanceWidget.updateAll(context)
        return true
    }

    fun record(rawT: Transaction, restoreAllocation: Boolean, applyRoundUp: Boolean = true, allowAutoCategory: Boolean = true,
        replacing: Transaction? = null, directGoal: Goal? = null, chargedSubscription: Subscription? = null): Boolean {
        if (rawT.splitTotal != null || rawT.reimbursementDebtId != null) return false
        if (!canRecord(rawT)) return false
        val nextSubscriptions = chargedSubscription?.let { charge ->
            val current = subscriptions.singleOrNull { it.id == charge.id && it == charge && it.active } ?: return false
            val advanced = subscriptionAfterCharge(current, System.currentTimeMillis())
            if (advanced.nextDate == current.nextDate) return false
            subscriptions.map { if (it.id == current.id) advanced else it }
        }
        val base = if (replacing == null) CoreLedger(accounts, tx, goals)
            else reverseCoreTransaction(CoreLedger(accounts, tx, goals), replacing.id, rates) ?: return false
        var nextAccounts = base.accounts
        var nextGoals = base.goals
        val categoryRule = if (!restoreAllocation && allowAutoCategory) autoCategorySuggestion(rawT, autoRules, categories) else null
        val t = categoryRule?.let { rawT.copy(category = it.category) } ?: rawT
        val id = if (base.transactions.any { it.id == t.id }) {
            var candidate = maxOf(System.currentTimeMillis(), (base.transactions.maxOfOrNull { it.id } ?: 0L) + 1L)
            while (base.transactions.any { it.id == candidate }) candidate++
            candidate
        } else t.id
        val source = nextAccounts.single { it.name == t.accountName }
        val target = if (t.operationType == "transfer") nextAccounts.single { it.name == t.toAccountName } else null
        val normalized = t.copy(
            id = id, balanceApplied = if (restoreAllocation) t.balanceApplied else t.timestamp <= System.currentTimeMillis(),
            roundUpGoalId = null, roundUpDebit = null, roundUpCredit = null
        )
        var stored = if (normalized.operationType == "transfer" && target != null)
            normalized.copy(transferTargetAmount = normalized.transferTargetAmount ?: (normalized.amount * (rateFactor(source.currency, target.currency, rates) ?: return false)))
        else normalized
        if (stored.repeat != "Не повторять" && stored.recurringId == null) stored = stored.copy(recurringId = stored.id)
        var roundUpMessage: String? = null
        if (stored.balanceApplied && stored.operationType == "transfer" && target != null) {
            val converted = stored.transferTargetAmount!!
            nextAccounts = nextAccounts.map {
                when (it.name) {
                    source.name -> it.copy(balance = it.balance - stored.amount)
                    target.name -> it.copy(balance = it.balance + converted)
                    else -> it
                }
            }
        } else if (stored.balanceApplied) {
            val delta = if (stored.income) stored.amount else -stored.amount
            nextAccounts = nextAccounts.map { if (it.name == source.name) it.copy(balance = it.balance + delta) else it }
            // Goal deposits use the existing exact goal-allocation metadata; zero extra debit
            // distinguishes the normal expense amount from the extra automatic round-up.
            val direct = directGoal ?: if (restoreAllocation && t.roundUpDebit == 0.0 && t.roundUpGoalId != null) {
                val current = nextGoals.singleOrNull { it.id == t.roundUpGoalId } ?: return false
                val credit = t.roundUpCredit ?: return false
                current.copy(saved = current.saved + credit)
            } else null
            if (direct != null) {
                val current = nextGoals.singleOrNull { it.id == direct.id } ?: return false
                val credit = direct.saved - current.saved
                if (stored.income || stored.operationType != "expense" || stored.category != "Цели" ||
                    !credit.isFinite() || credit <= 0.0 || direct.saved > current.target + 0.000001 ||
                    nextAccounts.single { it.name == source.name }.balance < -0.000001) return false
                nextGoals = nextGoals.map { if (it.id == current.id) current.copy(saved = direct.saved) else it }
                stored = stored.copy(roundUpGoalId = current.id, roundUpDebit = 0.0, roundUpCredit = credit)
            } else if (applyRoundUp && !stored.income && stored.operationType == "expense" && stored.category != "Цели") {
                val current = nextAccounts.single { it.name == source.name }
                val goal = if (restoreAllocation) nextGoals.firstOrNull { it.id == t.roundUpGoalId }
                    else nextGoals.firstOrNull { it.id == roundUpGoalId } ?: nextGoals.firstOrNull()
                val originalDebit = t.roundUpDebit
                val originalCredit = t.roundUpCredit
                val allocation = if (restoreAllocation) {
                    if (goal != null && originalDebit != null && originalCredit != null &&
                        originalDebit.isFinite() && originalCredit.isFinite() && originalDebit > 0 && originalCredit > 0 &&
                        current.balance >= originalDebit && goal.target - goal.saved + 0.000001 >= originalCredit
                    ) RoundUpAllocation(goal.id, originalDebit, originalCredit) else null
                } else goal?.let { calculateRoundUp(stored.amount, roundUpStep, current.balance, current.currency, it, rates) }
                if (restoreAllocation && originalDebit != null && originalDebit > 0.0 && allocation == null) {
                    // Undo is exact or doesn't happen; do not silently drop automatic savings.
                    uiScope.launch { snackbarHostState.showSnackbar("Не удалось восстановить исходное пополнение копилки") }
                    return false
                }
                if (goal != null && allocation != null) {
                    nextAccounts = nextAccounts.map { if (it.name == current.name) it.copy(balance = it.balance - allocation.debit) else it }
                    nextGoals = nextGoals.map { if (it.id == goal.id) it.copy(saved = it.saved + allocation.credit) else it }
                    stored = stored.copy(roundUpGoalId = allocation.goalId, roundUpDebit = allocation.debit, roundUpCredit = allocation.credit)
                    roundUpMessage = "Копилка: +${money(allocation.credit, goal.currency)} → «${goal.name}»"
                }
            }
        }
        // Write undo evidence before an automatic category; stale evidence is pruned on startup.
        val priorCategoryHistory = categoryChanges
        if (categoryRule != null) saveCategoryHistory(categoryChanges.filterNot { it.txId == stored.id } + categoryChange(rawT, stored, categoryRule))
        if (!commitCoreLedger(CoreLedger(nextAccounts, base.transactions + stored, nextGoals), nextSubscriptions)) {
            if (categoryRule != null) saveCategoryHistory(priorCategoryHistory)
            return false
        }
        if (categoryRule == null && replacing != null && categoryChanges.any { it.txId == replacing.id }) {
            saveCategoryHistory(categoryChanges.filterNot { it.txId == replacing.id })
        }
        roundUpMessage?.let { message -> uiScope.launch { snackbarHostState.showSnackbar(message) } }
        return true
    }

    fun add(rawT: Transaction) { record(rawT, false) }

    // Remember the account only after a new operation is actually recorded.
    // Preview/cancel and edits never write these preferences.
    fun addFromEntry(rawT: Transaction, allowRule: Boolean = true) {
        val count = tx.size
        record(rawT, false, allowAutoCategory = allowRule)
        if (tx.size > count && rawT.operationType in setOf("income", "expense")) {
            s.saveQuickEntryAccount(rawT.operationType, rawT.accountName)
        }
    }

    fun dailyEntryPreview(draft: Transaction): DailyExpensePreview {
        val normalized = draft
        return previewDailyExpense(normalized, accounts, tx, budgets, reminders, debts, subscriptions, currency,
            auto, rates, roundUpStep, goals.firstOrNull { it.id == roundUpGoalId } ?: goals.firstOrNull())
    }

    fun persistSplit(updated: SplitLedger?): Boolean {
        if (updated == null || !s.saveSplitLedger(updated)) {
            uiScope.launch { snackbarHostState.showSnackbar("Не удалось изменить разделённый чек. Проверьте сумму и связанные возвраты.") }
            return false
        }
        accounts = updated.accounts
        tx = updated.transactions
        debts = updated.debts
        if (!guestMode) BalanceWidget.updateAll(context)
        return true
    }
    fun removeCore(t: Transaction): Boolean {
        if (t.splitTotal != null || t.reimbursementDebtId != null)
            return persistSplit(SplitLedger(accounts, tx, debts).remove(t.id))
        val next = reverseCoreTransaction(CoreLedger(accounts, tx, goals), t.id, rates)
        if (next == null) {
            uiScope.launch { snackbarHostState.showSnackbar("Невозможно безопасно отменить эту операцию. Балансы не изменены.") }
            return false
        }
        if (!commitCoreLedger(next)) return false
        if (categoryChanges.any { it.txId == t.id }) saveCategoryHistory(categoryChanges.filterNot { it.txId == t.id })
        return true
    }

    fun remove(t: Transaction) { removeCore(t) }

    fun removeWithUndo(t: Transaction) {
        if (t.splitTotal != null || t.reimbursementDebtId != null) { remove(t); return }
        val stored = tx.singleOrNull { it.id == t.id } ?: return
        if (!removeCore(stored)) return
        uiScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = "Удалено: ${stored.title}",
                actionLabel = "Отменить",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                record(stored, true)
            }
        }
    }

    fun runQuickTemplate(tpl: QuickTemplate) {
        val targetAcc = accounts.firstOrNull { it.name == tpl.accountName } ?: accounts.firstOrNull { !it.hidden } ?: accounts.firstOrNull()
        if (targetAcc == null) {
            uiScope.launch { snackbarHostState.showSnackbar("Сначала создайте хотя бы один счёт") }
            return
        }
        val created = Transaction(
            id = System.currentTimeMillis(),
            title = tpl.title,
            amount = tpl.amount,
            income = tpl.income,
            accountName = targetAcc.name,
            category = tpl.category,
            timestamp = System.currentTimeMillis(),
            currency = targetAcc.currency,
            operationType = if (tpl.income) "income" else "expense"
        )
        val existingIds = tx.mapTo(mutableSetOf()) { it.id }
        if (!record(created, false)) return
        val recorded = tx.singleOrNull { it.id !in existingIds } ?: return
        val sign = if (tpl.income) "+" else "−"
        uiScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = "Записано: ${tpl.title} ($sign${money(tpl.amount, targetAcc.currency)})",
                actionLabel = "Отменить",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                remove(recorded)
            }
        }
    }

    fun replaceTransaction(old: Transaction, updated: Transaction) {
        if (old.splitTotal != null || old.reimbursementDebtId != null) return
        if (!canRecord(updated)) return
        // Direct goal deposits are linked to an exact contribution, not an ordinary editable expense.
        if (old.roundUpDebit == 0.0 && old.roundUpGoalId != null) {
            uiScope.launch { snackbarHostState.showSnackbar("Пополнение цели можно отменить и создать заново") }
            return
        }
        val seriesId = if (updated.repeat == "Не повторять") old.recurringId else (old.recurringId ?: old.id)
        record(updated.copy(id = old.id, recurringId = seriesId), false, allowAutoCategory = false, replacing = old)
    }

    fun postDueTransactions(): Boolean {
        val next = postDueCoreTransactions(CoreLedger(accounts, tx, goals), rates, System.currentTimeMillis()) ?: return false
        return commitCoreLedger(next)
    }

    LaunchedEffect(s) {
        while (true) {
            delay(60_000)
            postDueTransactions()
        }
    }

    LaunchedEffect(tx) {
        if (postDueTransactions()) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val recurring = tx.filter { it.operationType != "transfer" && it.repeat != "Не повторять" }
        val legacy = recurring.filter { it.recurringId == null }
        if (legacy.isNotEmpty()) {
            val migrated = tx.map { item ->
                if (item.operationType != "transfer" && item.repeat != "Не повторять" && item.recurringId == null) item.copy(recurringId = item.id) else item
            }
            tx = migrated
            s.saveTransactions(migrated)
        } else {
            var updatedTransactions = tx
            var updatedAccounts = accounts
            var generatedAny = false
            var nextTransactionId = maxOf(now, (tx.maxOfOrNull { it.id } ?: 0L) + 1L)
            activeRecurringSeeds(tx).forEach { seed ->
                var latest = seed
                val seriesId = latest.recurringId ?: latest.id
                if (transactionValidationError(latest, updatedAccounts, rates) != null) return@forEach
                var next = nextRecurringTimestamp(latest.timestamp, latest.repeat)
                var count = 0
                while (next <= now && count < 12) {
                    while (updatedTransactions.any { it.id == nextTransactionId }) nextTransactionId++
                    val occurrence = latest.copy(id = nextTransactionId++, timestamp = next, recurringId = seriesId, balanceApplied = true,
                        roundUpGoalId = null, roundUpDebit = null, roundUpCredit = null)
                    updatedTransactions = updatedTransactions + occurrence
                    updatedAccounts = updatedAccounts.map { account ->
                        if (account.name == occurrence.accountName) account.copy(balance = account.balance + if (occurrence.income) occurrence.amount else -occurrence.amount) else account
                    }
                    latest = occurrence
                    next = nextRecurringTimestamp(latest.timestamp, latest.repeat)
                    count++
                    generatedAny = true
                }
            }
            if (generatedAny) {
                commitCoreLedger(CoreLedger(updatedAccounts, updatedTransactions, goals))
            }
        }
    }

    val visible = remember(accounts) { accounts.filter { !it.hidden } }
    val total = remember(visible, currency, auto, rates) { visible.sumOf { conv(it.balance, it.currency, currency, auto, rates) } }
    val shown = remember(tx, filter, search, tagSearch, typeFilter, categoryFilter, fromDate, toDate, operationDrilldown) {
        filterFinanceHistory(tx, filter, search, tagSearch, typeFilter, categoryFilter, fromDate, toDate, operationDrilldown?.ids)
    }
    val usedCurrencies = remember(visible, tx) {
        buildSet { visible.forEach { add(it.currency) }; tx.forEach { add(it.currency) } }
    }
    val missingRates = remember(usedCurrencies, currency, rates) { usedCurrencies.filter { it != currency && it !in rates } }

    fun saveSettings(c: String, a: Boolean, t: String, st: String, bg: String, hide: Boolean, m: List<String>) {
        currency = c; auto = a; theme = t; style = st; bgStyle = bg; hideBalances = hide
        menu = m.filter { it in pages }.distinct()
        s.saveCurrency(c); s.saveAutoConversion(a); s.saveTheme(t); s.saveStyle(st)
        s.saveBackgroundStyle(bg); s.saveHideBalances(hide); s.saveMenu(menu); if (!guestMode) BalanceWidget.updateAll(context)
    }

    fun openTransferDialog() {
        val firstAcc = accounts.firstOrNull { !it.hidden } ?: accounts.firstOrNull()
        val secondAcc = accounts.firstOrNull { it.name != firstAcc?.name }
        repeatSource = Transaction(
            title = "Перевод между счетами",
            amount = 0.0,
            income = false,
            accountName = firstAcc?.name.orEmpty(),
            currency = firstAcc?.currency ?: currency,
            operationType = "transfer",
            toAccountName = secondAcc?.name.orEmpty()
        )
        dialog = "expense"
    }

    val primaryTabs = setOf("Главная", "Операции", "Бюджеты", "Хаб")
    val isSubScreen = page !in primaryTabs

    VIPFinanceTheme(theme = theme, style = style) {
        VipAmbientBackground(backgroundStyle = bgStyle) {
            Box(Modifier.fillMaxSize()) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        if (page == "Главная") "VIP FINANCE" else if (page == "Хаб") "Меню" else page,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    if (page == "Главная") {
                                        val compactTitle = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 340f
                                        Text(
                                            if (compactTitle) "Личный кабинет" else "Личный финансовый кабинет",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            navigationIcon = {
                                if (isSubScreen) {
                                    Surface(
                                        modifier = Modifier.padding(start = 12.dp, end = 6.dp).size(42.dp).clip(CircleShape).clickable { page = "Хаб" },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            },
                            actions = {
                                Surface(
                                    modifier = Modifier.padding(end = 6.dp).size(40.dp).clip(CircleShape).clickable {
                                        val nextTheme = when (theme) { "dark" -> "light"; "light" -> "system"; else -> "dark" }
                                        theme = nextTheme
                                        s.saveTheme(nextTheme)
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.32f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = when (theme) {
                                                "dark" -> Icons.Rounded.DarkMode
                                                "light" -> Icons.Rounded.LightMode
                                                else -> Icons.Rounded.Contrast
                                            },
                                            contentDescription = "Тема",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier.padding(end = 6.dp).size(40.dp).clip(CircleShape).clickable {
                                        hideBalances = !hideBalances
                                        s.saveHideBalances(hideBalances)
                                        if (!guestMode) BalanceWidget.updateAll(context)
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.32f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (hideBalances) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = "Скрыть баланс",
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier.padding(end = 12.dp).size(40.dp).clip(CircleShape).clickable { dialog = "settings" },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.32f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Tune, contentDescription = "Настройки", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        )
                    }
                ) { pad ->
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(top = pad.calculateTopPadding())
                            .padding(horizontal = 16.dp)
                    ) {
                        val bgUpdate = AppUpdater.uiState as? UpdateUiState.Downloading
                        if (bgUpdate != null && bgUpdate.inBackground) {
                            BackgroundUpdatePill(state = bgUpdate, onExpand = { AppUpdater.expandFromBackground() })
                        }
                        // Chart totals and their operation selections already exclude unavailable currency conversions.
                        val strictChartPage = page == "Общие финансы" || page == "Аналитика" || page == "Итоги месяца" || (page == "Операции" && operationDrilldown != null)
                        if (!strictChartPage && auto && missingRates.isNotEmpty()) {
                            Text(
                                "Нет актуального курса для ${missingRates.joinToString()}; суммы показаны без пересчёта.",
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else if (!strictChartPage && !auto && usedCurrencies.size > 1) {
                            Text(
                                "Автоконвертация выключена: итоги объединяют разные валюты.",
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        AnimatedContent(
                            targetState = page,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            transitionSpec = {
                                val direction = if (targetState == "Главная") -1 else 1
                                (fadeIn(tween(185)) + slideInHorizontally(tween(235)) { direction * it / 15 }) togetherWith
                                    (fadeOut(tween(130)) + slideOutHorizontally(tween(165)) { -direction * it / 26 })
                            },
                            label = "pageTransition"
                        ) { activePage ->
                            when (activePage) {
                                "Главная" -> Home(
                                    total = total, c = currency, accounts = accounts, auto = auto, r = rates,
                                    selected = selected,
                                    goals = goals, debts = debts, reminders = reminders, subscriptions = subscriptions,
                                    categories = categories, budgets = budgets, transactions = tx,
                                    templates = templates,
                                    bankReviewCount = bankAlerts.size,
                                    homeBlocks = homeBlocks,
                                    chartMode = homeChartMode,
                                    onChartModeChange = { mode -> homeChartMode = mode; s.saveHomeChartMode(mode) },
                                    hideBalances = hideBalances,
                                    onDrilldown = ::openChartOperations,
                                    onToggleHideBalances = { hideBalances = !hideBalances; s.saveHideBalances(hideBalances); if (!guestMode) BalanceWidget.updateAll(context) },
                                    onQuickExpense = { repeatSource = null; dialog = "expense" },
                                    onQuickIncome = { repeatSource = null; dialog = "income" },
                                    onQuickTransfer = { openTransferDialog() },
                                    onSmartInputSubmit = { parsed ->
                                        val targetAcc = accounts.firstOrNull { it.name == parsed.accountName } ?: accounts.firstOrNull { !it.hidden } ?: accounts.firstOrNull()
                                        if (targetAcc == null) {
                                            uiScope.launch { snackbarHostState.showSnackbar("Сначала создайте счёт") }
                                        } else {
                                            val newTx = Transaction(
                                                id = System.currentTimeMillis(),
                                                title = parsed.title,
                                                amount = parsed.amount,
                                                income = parsed.income,
                                                accountName = targetAcc.name,
                                                category = parsed.category,
                                                timestamp = System.currentTimeMillis(),
                                                currency = targetAcc.currency,
                                                operationType = if (parsed.income) "income" else "expense"
                                            )
                                            add(newTx)
                                            val sign = if (parsed.income) "+" else "−"
                                            uiScope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val res = snackbarHostState.showSnackbar(
                                                    message = "Записано: ${parsed.title} ($sign${money(parsed.amount, targetAcc.currency)})",
                                                    actionLabel = "Отменить",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (res == SnackbarResult.ActionPerformed) remove(newTx)
                                            }
                                        }
                                    },
                                    onOpenBankReview = { if (!guestMode) page = "Автопилот" },
                                    onRunTemplate = ::runQuickTemplate,
                                    onAddTemplate = { tpl -> templates = templates + tpl; s.saveTemplates(templates) },
                                    onDeleteTemplate = { tpl -> templates = templates.filterNot { it.id == tpl.id }; s.saveTemplates(templates) },
                                    onVoiceTransaction = ::add,
                                    onOpenBudgets = { page = "Бюджеты" },
                                    onAddAccount = { editingAccount = null; dialog = "account" },
                                    onManageAccount = { managingAccount = it },
                                    onNavigate = { page = it },
                                    pick = { selected = it }
                                )
                                "Хаб" -> HubScreen(
                                    accountsCount = visible.size,
                                    categoriesCount = categories.size,
                                    budgetsCount = budgets.size,
                                    goalsCount = goals.count { it.saved < it.target },
                                    debtsCount = debts.count { it.paid < it.amount },
                                    remindersCount = reminders.count { !it.done },
                                    cashbackRulesCount = cashbackRules.size,
                                    subscriptionsCount = subscriptions.count { it.active },
                                    pendingPushesCount = bankAlerts.size,
                                    shoppingCount = shoppingItems.count { !it.checked },
                                    projectsCount = projects.count { it.active },
                                    menuOrder = menu,
                                    onMenuChange = { updated -> menu = cleanMenuOrder(updated); s.saveMenu(menu) },
                                    onSplitBill = { splitBillOpen = true },
                                    onNavigate = { page = it },
                                    onOpenSettings = { dialog = "settings" },
                                    onCheckUpdate = { activity?.let { AppUpdater.checkNow(it) } },
                                    onReplaySplash = {
                                        activity?.let { act ->
                                            act.startActivity(
                                                Intent(act, SplashActivity::class.java).apply {
                                                    putExtra(SplashActivity.EXTRA_REPLAY_ONLY, true)
                                                }
                                            )
                                        }
                                    }
                                )
                                "Общие финансы" -> FamilyScreen(s, guestMode, hideBalances, sharedQuickAddSignal) { activity?.recreate() }
                                "Расходы" -> FlowCenter(false, tx, accounts, categories, currency, auto, rates, { repeatSource = null; dialog = "expense" }, { add(it) }, { if (it.splitTotal == null && it.reimbursementDebtId == null) { editingTransaction = it; dialog = "editTransaction" } else uiScope.launch { snackbarHostState.showSnackbar("Связанные операции изменяются через разделение чека и возвраты") } }, ::remove, { old, updated -> replaceTransaction(old, updated) })
                                "Доходы" -> FlowCenter(true, tx, accounts, categories, currency, auto, rates, { repeatSource = null; dialog = "income" }, { add(it) }, { if (it.splitTotal == null && it.reimbursementDebtId == null) { editingTransaction = it; dialog = "editTransaction" } else uiScope.launch { snackbarHostState.showSnackbar("Связанные операции изменяются через разделение чека и возвраты") } }, ::remove, { old, updated -> replaceTransaction(old, updated) })
                                "Автопилот" -> AutomationScreen(
                                    guestMode = guestMode,
                                    bankAlerts = bankAlerts,
                                    bankHistory = bankCheckHistory,
                                    bankAccess = bankAccess,
                                    bankChecking = bankChecking,
                                    hideBalances = hideBalances,
                                    onOpenSettings = { dialog = "settings" },
                                    autoRules = autoRules,
                                    categories = categories,
                                    transactions = tx,
                                    categoryChanges = categoryChanges,
                                    onApplyPreview = ::applyCategoryPreview,
                                    onUndoCategory = ::undoCategory,
                                    onOpenBankReview = ::openBankReview,
                                    onRefreshPushes = ::refreshBankReview,
                                    onAddRule = { rule ->
                                        if (autoRules.none { it.keyword.equals(rule.keyword, true) && it.income == rule.income }) {
                                            autoRules = autoRules + rule; s.saveAutoCategoryRules(autoRules)
                                        }
                                    },
                                    onDeleteRule = { rule -> autoRules = autoRules.filterNot { it.id == rule.id }; s.saveAutoCategoryRules(autoRules) }
                                )
                                "Конверты" -> EnvelopesScreen(
                                    config = envelopeConfig,
                                    transactions = tx,
                                    currency = currency,
                                    auto = auto,
                                    rates = rates,
                                    onSaveConfig = { cfg -> envelopeConfig = cfg; s.saveEnvelopeConfig(cfg); uiScope.launch { snackbarHostState.showSnackbar("Пропорции конвертов сохранены") } }
                                )
                                "Проекты" -> ProjectsScreen(
                                    projects = projects,
                                    transactions = tx,
                                    currency = currency,
                                    auto = auto,
                                    rates = rates,
                                    onAddProject = { proj -> projects = projects + proj; s.saveProjects(projects) },
                                    onDeleteProject = { proj -> projects = projects.filterNot { it.id == proj.id }; s.saveProjects(projects) },
                                    onAddExpenseToProject = { proj ->
                                        val defAcc = accounts.firstOrNull { !it.hidden } ?: accounts.firstOrNull()
                                        repeatSource = Transaction(title = proj.name, amount = 0.0, income = false, accountName = defAcc?.name.orEmpty(), category = "Путешествия", currency = defAcc?.currency ?: currency, operationType = "expense", tags = proj.tag)
                                        dialog = "expense"
                                    }
                                )
                                "Покупки" -> ShoppingListScreen(
                                    items = shoppingItems,
                                    accounts = accounts,
                                    categories = categories,
                                    currency = currency,
                                    onAdd = { item -> shoppingItems = shoppingItems + item; s.saveShoppingItems(shoppingItems) },
                                    onToggle = { item -> shoppingItems = shoppingItems.map { if (it.id == item.id) it.copy(checked = !it.checked) else it }; s.saveShoppingItems(shoppingItems) },
                                    onDelete = { item -> shoppingItems = shoppingItems.filterNot { it.id == item.id }; s.saveShoppingItems(shoppingItems) },
                                    onCheckout = { checked, totalAmt, accObj, catName ->
                                        val summary = checked.joinToString(", ") { it.name }.take(80)
                                        add(Transaction(id = System.currentTimeMillis(), title = "Покупки: $summary", amount = totalAmt, income = false, accountName = accObj.name, category = catName, timestamp = System.currentTimeMillis(), currency = accObj.currency, operationType = "expense"))
                                        val checkedIds = checked.mapTo(mutableSetOf()) { it.id }
                                        shoppingItems = shoppingItems.filterNot { it.id in checkedIds }
                                        s.saveShoppingItems(shoppingItems)
                                        uiScope.launch { snackbarHostState.showSnackbar("Чек закрыт: −${money(totalAmt, accObj.currency)}") }
                                    }
                                )
                                "Симулятор" -> SimulatorScreen(accounts, tx, currency, auto, rates)
                                "Калькуляторы" -> CalculatorsScreen(currency)
                                "Подписки" -> SubscriptionsScreen(
                                    subscriptions = subscriptions,
                                    accounts = accounts,
                                    currency = currency,
                                    auto = auto,
                                    rates = rates,
                                    onAdd = { sub -> subscriptions = subscriptions + sub.copy(priceObservedAfter = System.currentTimeMillis()); s.saveSubscriptions(subscriptions) },
                                    onEdit = { sub -> subscriptions = subscriptions.map { if (it.id == sub.id) subscriptionEditedPrice(it, sub, System.currentTimeMillis()) else it }; s.saveSubscriptions(subscriptions) },
                                    priceAlerts = subscriptionPriceAlerts,
                                    onResolvePrice = { alert, accept ->
                                        val now = System.currentTimeMillis()
                                        val current = subscriptionIncreases(subscriptions, tx, now).firstOrNull { it == alert }
                                        if (current != null) {
                                            subscriptions = subscriptions.map { if (it.id == current.subscriptionId) resolveSubscriptionIncrease(it,current,accept,now) else it }
                                            s.saveSubscriptions(subscriptions)
                                            uiScope.launch { snackbarHostState.showSnackbar(if (accept) "Цена обновлена. Счёт не изменён." else "Предложение скрыто") }
                                        }
                                    },
                                    onToggleActive = { sub -> subscriptions = subscriptions.map { if (it.id == sub.id) it.copy(active = !it.active) else it }; s.saveSubscriptions(subscriptions) },
                                    onDelete = { sub -> subscriptions = subscriptions.filterNot { it.id == sub.id }; s.saveSubscriptions(subscriptions) },
                                    onChargeNow = { sub ->
                                        // The subscription price is denominated in its saved currency;
                                        // never debit the same number of units from a different currency.
                                        val targetAcc = subscriptionChargeAccount(sub, accounts)
                                        if (targetAcc == null) {
                                            uiScope.launch { snackbarHostState.showSnackbar("Выберите счёт в валюте подписки") }
                                        } else if (record(Transaction(
                                            id = System.currentTimeMillis(),
                                            title = sub.name,
                                            amount = sub.amount,
                                            income = false,
                                            accountName = targetAcc.name,
                                            category = sub.category,
                                            timestamp = System.currentTimeMillis(),
                                            currency = sub.currency,
                                            operationType = "expense",
                                            note = "Списание подписки (${subscriptionPeriodLabel(sub)})"
                                        ), false, allowAutoCategory = false, chargedSubscription = sub)) {
                                            uiScope.launch { snackbarHostState.showSnackbar("Списано: ${sub.name} (−${money(sub.amount, targetAcc.currency)})") }
                                        }
                                    }
                                )
                                "Кэшбэк" -> CashbackScreen(cashbackRules, accounts, categories, tx, currency, auto, rates, { r0 -> cashbackRules = cashbackRules + r0; s.saveCashbackRules(cashbackRules); if(!guestMode) CashbackWidget.updateAll(context) }, { r0 -> cashbackRules = cashbackRules.filterNot { it.id == r0.id }; s.saveCashbackRules(cashbackRules); if(!guestMode) CashbackWidget.updateAll(context) }, privateMode = guestMode || hideBalances, onWidgetPreference = { cat,amount,enabled -> if(!guestMode) CashbackWidget.configure(context,cat,amount,enabled) })
                                "Операции" -> Operations(shown, accounts, filter, { filter = it }, { repeatSource = null; dialog = "expense" }, ::removeWithUndo, { if (it.splitTotal == null && it.reimbursementDebtId == null) { editingTransaction = it; dialog = "editTransaction" } else uiScope.launch { snackbarHostState.showSnackbar("Связанные операции изменяются через разделение чека и возвраты") } }, currency, auto, rates, search, { search = it }, tagSearch, { tagSearch = it }, newest, { newest = it }, typeFilter, { typeFilter = it }, categoryFilter, { categoryFilter = it }, fromDate, { fromDate = it }, toDate, { toDate = it }, categories.map { it.name }, { original -> if (original.splitTotal == null && original.reimbursementDebtId == null) { repeatSource = original; dialog = if (original.income) "income" else "expense" } }, compact = compactHistory, setCompact = { compactHistory = it; s.saveCompactHistory(it) }, hideBalances = hideBalances, drilldownCaption = operationDrilldown?.caption, onClearDrilldown = { clearChartOperations(false) }, onBackToChart = { clearChartOperations(true) })
                                "Счета" -> Accounts(accounts, tx, currency, auto, rates, { editingAccount = null; dialog = "account" }, { editingAccount = it; dialog = "account" }, { deletingAccount = it }, { selected = it }, { n -> val updated = accounts.map { if (it.name == n) it.copy(hidden = !it.hidden) else it }; accounts = updated; s.saveAccounts(updated) }, { account -> repeatSource = Transaction(title = "Перевод между счетами", amount = 0.0, income = false, accountName = account.name, currency = account.currency, operationType = "transfer", toAccountName = accounts.firstOrNull { it.name != account.name }?.name.orEmpty()); dialog = "expense" }, canRemove = { !linkedAccount(it.name) })
                                "Категории" -> Categories(
                                    items = categories,
                                    transactions = tx,
                                    currency = currency,
                                    auto = auto,
                                    rates = rates,
                                    add = { kind -> newCategoryKind = kind; editingCategory = null; dialog = "category" },
                                    edit = { editingCategory = it; dialog = "category" },
                                    remove = { c0 -> categories = categories.filterNot { it.id == c0.id }; s.saveCategories(categories) },
                                    onQuickAdd = { c0 ->
                                        val defaultAcc = accounts.firstOrNull { !it.hidden } ?: accounts.firstOrNull()
                                        repeatSource = Transaction(
                                            title = c0.name,
                                            amount = 0.0,
                                            income = c0.kind == "income",
                                            accountName = defaultAcc?.name.orEmpty(),
                                            category = c0.name,
                                            currency = defaultAcc?.currency ?: currency,
                                            operationType = if (c0.kind == "income") "income" else "expense"
                                        )
                                        dialog = if (c0.kind == "income") "income" else "expense"
                                    }
                                )
                                "Бюджеты" -> Budgets(budgets, tx, currency, auto, rates, accounts, categories, { editingBudget = null; dialog = "budget" }, { editingBudget = it; dialog = "budget" }, hideBalances = hideBalances, redistribute = { updated -> s.saveBudgets(updated); budgets = updated }) { b0 -> budgets = budgets.filterNot { it.id == b0.id }; s.saveBudgets(budgets) }
                                "Аналитика" -> chartPageStates.SaveableStateProvider("analytics-$guestMode") { Analytics(tx, currency, auto, rates, accounts, hideBalances, ::openChartOperations) }
                                "Итоги месяца" -> chartPageStates.SaveableStateProvider("monthly-$guestMode") { MonthlyReportScreen(tx, accounts, currency, auto, rates, envelopeConfig.wantsCategories, hideBalances, ::openChartOperations) }
                                "Календарь" -> SmartCalendar(tx, reminders, goals, budgets, debts, accounts, subscriptions, currency, auto, rates, { dialog = "expense" }, { dialog = "income" }, { dialog = "reminder" })
                                "Конвертер" -> Converter(currency, rates, loading, rateTime)
                                "Долги" -> Debts(debts, { dialog = "debt" }, { d -> editingDebt = d; dialog = if (d.splitTransactionId != null) "splitRepayment" else "debtProgress" }) { d -> if (d.splitTransactionId == null) { debts = debts.filterNot { it.id == d.id }; s.saveDebts(debts) } }
                                "Цели" -> Goals(goals, currency, auto, rates, roundUpStep, roundUpGoalId, { st, gId -> roundUpStep = st; roundUpGoalId = gId; s.saveRoundUpStep(st); s.saveRoundUpGoalId(gId) }, { editingGoalDetails = null; dialog = "goal" }, { g -> editingGoal = g; dialog = "goalProgress" }, { g -> editingGoalDetails = g; dialog = "goal" }) { g -> goals = goals.filterNot { it.id == g.id }; s.saveGoals(goals) }
                                "Напоминания" -> Reminders(reminders, { dialog = "reminder" }, { r -> val upd = r.copy(done = !r.done); reminders = reminders.map { if (it.id == r.id) upd else it }; s.saveReminders(reminders); if (!guestMode) NotificationHelper.scheduleReminder(context, upd) }, { r -> reminders = reminders.filterNot { it.id == r.id }; s.saveReminders(reminders); if (!guestMode) NotificationHelper.cancelReminder(context, r.id) })
                                "Чеки" -> Receipt(accounts, categories, tx, savedReceipts, hideBalances,
                                    { draft, accountName, link, create ->
                                        val acc = accounts.firstOrNull { it.name == accountName && !it.hidden && it.currency == draft.currency }
                                        val same = savedReceipts.any { (draft.fiscalKey.isNotBlank() && it.fiscalKey == draft.fiscalKey) ||
                                            (draft.fiscalKey.isBlank() && it.merchant == draft.merchant && it.timestamp / 60000 == draft.timestamp / 60000 && it.total == draft.total && it.currency == draft.currency && it.items == draft.items) }
                                        val previous = savedReceipts.singleOrNull { it.id == draft.id && it == draft }
                                        val relink = previous != null && link != null && !create && tx.none { it.id == previous.transactionId }
                                        if (!receiptValid(draft) || (same && !relink) || (link != null && acc == null)) false
                                        else {
                                            val candidates = receiptMatches(draft, acc, tx, savedReceipts)
                                            var stored = if (relink) draft else draft.copy(id = maxOf(System.currentTimeMillis(), (savedReceipts.maxOfOrNull { it.id } ?: 0L) + 1L))
                                            var ok = true
                                            var newAccounts = accounts
                                            var newTransactions = tx
                                            if (link != null) {
                                                if (candidates.none { it.id == link }) ok = false
                                                else stored = stored.copy(transactionId = link)
                                            } else if (create) {
                                                if (acc == null || receiptMatches(draft, acc, tx, emptyList()).isNotEmpty() || draft.timestamp > System.currentTimeMillis()) ok = false
                                                else {
                                                    val category = draft.items.map { it.category }.distinct().singleOrNull() ?: "Без категории"
                                                    val operation = Transaction(id = maxOf(System.currentTimeMillis(), (tx.maxOfOrNull { it.id } ?: 0L) + 1L), title = draft.merchant, amount = draft.total, income = false, accountName = acc.name,
                                                        category = category, currency = draft.currency, timestamp = draft.timestamp, note = "Добавлено из чека")
                                                    if (!canRecord(operation)) ok = false
                                                    else {
                                                        newAccounts = accounts.map { if(it.name==acc.name) it.copy(balance=it.balance-draft.total) else it }
                                                        newTransactions = tx + operation
                                                        stored = stored.copy(transactionId = operation.id)
                                                    }
                                                }
                                            }
                                            val updatedReceipts = if (relink) savedReceipts.map { if(it.id==stored.id)stored else it } else savedReceipts + stored
                                            val persisted = if (!ok) false else if (create)
                                                s.saveReceiptLedger(updatedReceipts, newAccounts, newTransactions)
                                            else s.saveReceiptOnly(updatedReceipts)
                                            if (persisted) {
                                                savedReceipts = updatedReceipts
                                                if (create) {
                                                    accounts = newAccounts; tx = newTransactions
                                                    if (!guestMode) BalanceWidget.updateAll(context)
                                                }
                                                true
                                            } else false
                                        }
                                    }) { imported -> statementImportDraft = imported }
                                "VIP Центр" -> SmartCenter(accounts, tx, debts, goals, budgets, categories, currency, auto, rates, { add(it) }, { imported -> imported.forEach { add(it) } }, { s.exportBackupJson() }, guestMode = guestMode)
                            }
                        }
                    }
                }

                // Floating Snackbar Host above FloatingVipDock
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 86.dp, start = 16.dp, end = 16.dp)
                )

                // Floating Pill Dock overlay at the bottom
                Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                    FloatingVipDock(
                        currentPage = page,
                        onSelectTab = { if (it == "Операции" && operationDrilldown != null) clearChartOperations(false); page = it },
                        onAddClick = { if (page == "Общие финансы") sharedQuickAddSignal++ else quickSheetOpen = true }
                    )
                }
            }
        }

        // LUXURY OBSIDIAN GOLD UPDATE MODAL
        AppUpdateDialogHost(activity = activity)

        // QUICK ACTION BOTTOM SHEET
        if (quickSheetOpen) {
            QuickActionSheet(
                onDismiss = { quickSheetOpen = false },
                onExpense = { repeatSource = null; dialog = "expense" },
                onIncome = { repeatSource = null; dialog = "income" },
                onTransfer = { openTransferDialog() },
                onAccount = { editingAccount = null; dialog = "account" },
                onGoal = { editingGoalDetails = null; dialog = "goal" },
                onReminder = { dialog = "reminder" },
                onSplitBill = { splitBillOpen = true }
            )
        }

        // GOLDEN CELEBRATION FIREWORKS OVERLAY (v13.0)
        celebrationState?.let { (cTitle, cSub) ->
            VipGoldCelebrationOverlay(
                visible = true,
                title = cTitle,
                subtitle = cSub,
                onDismiss = { celebrationState = null }
            )
        }

        // DIRECT VOICE STUDIO DIALOG (from App Shortcut / Quick Settings Tile)
        if (voiceQuickOpen) {
            VoiceStudioDialog(
                accounts = accounts,
                categories = categories,
                onDismiss = { voiceQuickOpen = false },
                onSaveTransactions = { list ->
                    list.forEach { add(it) }
                    voiceQuickOpen = false
                }
            )
        }

        // SPLIT BILL DIALOG (v11.0)
        if (splitBillOpen) {
            SplitBillDialog(
                accounts = accounts,
                categories = categories,
                defaultCurrency = currency,
                transactions = tx,
                onDismiss = { splitBillOpen = false },
                onConfirm = { title, account, category, amount, friends, existingId ->
                    if (persistSplit(SplitLedger(accounts, tx, debts).split(title, account, category, amount, friends, existingId, System.currentTimeMillis()))) {
                        splitBillOpen = false
                        uiScope.launch { snackbarHostState.showSnackbar("Чек разделён: ваша доля и долги друзей учтены") }
                    }
                }
            )
        }

        // DIALOGS
        when (dialog) {
            "account" -> AccountDialog(editingAccount, accounts.filterNot { it === editingAccount }.map { it.name }, { dialog = ""; editingAccount = null }) { updatedAccount ->
                val original = editingAccount
                if (!updatedAccount.balance.isFinite() || isDuplicateAccountName(updatedAccount.name, accounts.filterNot { it === original }.map { it.name })) {
                    uiScope.launch { snackbarHostState.showSnackbar("Счёт с таким названием уже существует или баланс некорректен") }
                    return@AccountDialog
                }
                if (original != null && original.currency != updatedAccount.currency && linkedAccount(original.name)) {
                    uiScope.launch { snackbarHostState.showSnackbar("Нельзя менять валюту счёта со связанными операциями и правилами. Создайте отдельный счёт.") }
                    return@AccountDialog
                }
                if (original == null) {
                    accounts = accounts + updatedAccount
                    s.saveAccounts(accounts)
                } else {
                    val nextAccounts = accounts.map { if (it.name == original.name) updatedAccount else it }
                    if (original.name != updatedAccount.name) {
                        val nextTx = tx.map { item -> item.copy(accountName = if (item.accountName == original.name) updatedAccount.name else item.accountName, toAccountName = if (item.toAccountName == original.name) updatedAccount.name else item.toAccountName) }
                        val nextBudgets = budgets.map { if (it.accountName == original.name) it.copy(accountName = updatedAccount.name) else it }
                        val nextTemplates = templates.map { if (it.accountName == original.name) it.copy(accountName = updatedAccount.name) else it }
                        val nextSubscriptions = subscriptions.map { if (it.accountName == original.name) it.copy(accountName = updatedAccount.name) else it }
                        val nextCashbackRules = cashbackRules.map { if (it.accountName == original.name) it.copy(accountName = updatedAccount.name) else it }
                        if (!s.saveAccountAndLinkedRecords(nextAccounts, nextTx, nextBudgets, nextTemplates, nextSubscriptions, nextCashbackRules)) {
                            uiScope.launch { snackbarHostState.showSnackbar("Не удалось переименовать счёт. Данные не изменены.") }
                            return@AccountDialog
                        }
                        accounts = nextAccounts; tx = nextTx; budgets = nextBudgets; templates = nextTemplates
                        subscriptions = nextSubscriptions; cashbackRules = nextCashbackRules
                        if (selected == original.name) selected = updatedAccount.name
                        for (kind in listOf("expense", "income")) {
                            if (s.loadQuickEntryAccount(kind) == original.name) s.saveQuickEntryAccount(kind, updatedAccount.name)
                        }
                    } else {
                        accounts = nextAccounts
                        s.saveAccounts(accounts)
                    }
                }
                if (!guestMode) BalanceWidget.updateAll(context); dialog = ""; editingAccount = null
            }
            "category" -> CategoryDialog(editingCategory, newCategoryKind, { dialog = ""; editingCategory = null }) { category ->
                categories = if (categories.any { it.id == category.id }) categories.map { if (it.id == category.id) category else it } else categories + category
                s.saveCategories(categories); dialog = ""; editingCategory = null
            }
            "expense", "income" -> TransactionDialog(
                accounts, categories, rates, dialog == "income", repeatSource,
                { dialog = ""; repeatSource = null },
                rememberedExpenseAccount = s.loadQuickEntryAccount("expense"),
                rememberedIncomeAccount = s.loadQuickEntryAccount("income"),
                history = tx,
                previewExpense = ::dailyEntryPreview,
                // A local function reference alone is not a cache key for changing rates/ledger.
                previewRevision = listOf(accounts, tx, budgets, reminders, debts, subscriptions,
                    currency, auto, rates, roundUpStep, roundUpGoalId, goals, autoRules),
                hideBalances = hideBalances,
                autoCategoryRules = autoRules,
                saveWithRule = { value, allow -> addFromEntry(value, allow); dialog = ""; repeatSource = null }
            ) { addFromEntry(it); dialog = ""; repeatSource = null }
            "editTransaction" -> editingTransaction?.let { original ->
                TransactionDialog(accounts, categories, rates, original.income, original, { dialog = ""; editingTransaction = null }) { updated ->
                    replaceTransaction(original, updated)
                    dialog = ""
                    editingTransaction = null
                }
            }
            "debt" -> DebtDialog({ dialog = "" }) { debts = debts + it; s.saveDebts(debts); dialog = "" }
            "splitRepayment" -> editingDebt?.let { debt ->
                SplitRepaymentDialog(debt, accounts, tx, { dialog = ""; editingDebt = null }) { account, amount, existingId ->
                    if (persistSplit(SplitLedger(accounts, tx, debts).repay(debt.id, account, amount, existingId, System.currentTimeMillis()))) {
                        dialog = ""; editingDebt = null
                    }
                }
            }
            "debtProgress" -> DebtProgressDialog(editingDebt, { dialog = ""; editingDebt = null }) { updated ->
                debts = debts.map { if (it.id == updated.id) updated else it }
                s.saveDebts(debts)
                if (updated.paid >= updated.totalDue() - 0.01) {
                    celebrationState = "Долг полностью погашен!" to "${updated.person} — обязательство закрыто на 100%"
                }
                dialog = ""; editingDebt = null
            }
            "goal" -> GoalDialog(currency, editingGoalDetails, { dialog = ""; editingGoalDetails = null }) { value ->
                goals = if (editingGoalDetails == null) goals + value else goals.map { if (it.id == value.id) value else it }
                s.saveGoals(goals)
                dialog = ""
                editingGoalDetails = null
            }
            "goalProgress" -> GoalProgressDialog(editingGoal, accounts, rates, { dialog = ""; editingGoal = null }) { updated, sourceAccount, debit ->
                val goalRecorded = record(Transaction(
                    title = "Пополнение цели: ${updated.name}",
                    amount = debit,
                    income = false,
                    accountName = sourceAccount.name,
                    category = "Цели",
                    timestamp = System.currentTimeMillis(),
                    currency = sourceAccount.currency,
                    operationType = "expense",
                    note = "Пополнение цели «${updated.name}»"
                ), false, applyRoundUp = false, allowAutoCategory = false, directGoal = updated)
                if (!goalRecorded) return@GoalProgressDialog
                if (updated.saved >= updated.target - 0.01 && updated.target > 0.0) {
                    celebrationState = "Цель достигнута!" to "«${updated.name}» — накоплено ${money(updated.saved, updated.currency)}"
                }
                dialog = ""
                editingGoal = null
            }
            "reminder" -> ReminderDialog({ dialog = "" }) { reminders = reminders + it; s.saveReminders(reminders); if (!guestMode) NotificationHelper.scheduleReminder(context, it); dialog = "" }
            "budget" -> BudgetDialog(accounts, categories, tx, currency, auto, rates, editingBudget, { dialog = ""; editingBudget = null }) { value -> budgets = if (editingBudget == null) budgets + value else budgets.map { if (it.id == value.id) value else it }; s.saveBudgets(budgets); dialog = ""; editingBudget = null }
            "receiptExpense" -> TransactionDialog(
                accounts, categories, rates, false, receiptDraft, { dialog = ""; receiptDraft = null },
                rememberedExpenseAccount = s.loadQuickEntryAccount("expense"),
                rememberedIncomeAccount = s.loadQuickEntryAccount("income"),
                history = tx,
                previewExpense = ::dailyEntryPreview,
                // A local function reference alone is not a cache key for changing rates/ledger.
                previewRevision = listOf(accounts, tx, budgets, reminders, debts, subscriptions,
                    currency, auto, rates, roundUpStep, roundUpGoalId, goals, autoRules),
                hideBalances = hideBalances,
                autoCategoryRules = autoRules,
                saveWithRule = { value, allow -> addFromEntry(value, allow); dialog = ""; receiptDraft = null }
            ) { addFromEntry(it); dialog = ""; receiptDraft = null }
            "settings" -> SettingsDialog(
                guestMode = guestMode,
                c = currency,
                auto = auto,
                theme = theme,
                style = style,
                bgStyle = bgStyle,
                hideBalances = hideBalances,
                biometricEnabled = biometricEnabled,
                biometricAvailable = biometricAvailable,
                onToggleBiometric = { enabled -> biometricEnabled = enabled; s.saveBiometricEnabled(enabled) },
                notificationsEnabled = notificationsEnabled,
                onToggleNotifications = { enabled -> notificationsEnabled = enabled; s.saveNotificationsEnabled(enabled); if (!guestMode) { if (enabled) NotificationHelper.rescheduleAll(context, reminders) else reminders.forEach { NotificationHelper.cancelReminder(context, it.id) } } },
                shakeToHide = shakeToHide,
                onToggleShakeToHide = { enabled -> shakeToHide = enabled; s.saveShakeToHide(enabled) },
                screenSecurity = screenSecurity,
                onToggleScreenSecurity = { enabled -> screenSecurity = enabled; s.saveScreenSecurity(enabled) },
                hasGuestPin = hasGuestPin,
                saveGuestPin = { pin -> s.saveGuestPin(pin); hasGuestPin = s.hasGuestPin() },
                homeBlocks = homeBlocks,
                onSaveHomeBlocks = { list -> homeBlocks = list; s.saveHomeBlocks(list) },
                autoBackupEnabled = autoBackupEnabled,
                onToggleAutoBackup = { enabled -> autoBackupEnabled = enabled; s.saveAutoBackupEnabled(enabled) },
                menu = menu,
                time = rateTime,
                currentPin = "",
                save = { c0, a0, t0, st0, bg0, hide0, m0 -> saveSettings(c0, a0, t0, st0, bg0, hide0, m0) },
                savePin = { s.savePin(it) },
                backup = { s.exportBackupJson() },
                importBackup = { json -> s.importBackupJson(json).also { if (it) { homeChartMode = s.loadHomeChartMode(); compactHistory = s.loadCompactHistory(); savedReceipts = s.loadSmartReceipts() } } },
                resetData = { s.resetAllData(); dialog = ""; activity?.recreate() },
                close = { dialog = ""; if (!guestMode) { bankAutoPrompt = true; bankCheckTrigger = BankCheckTrigger.SETTINGS; bankRefresh++ } }
            )
        }
        if (!guestMode && bankReviewOpen && !hideBalances && dialog.isBlank()) {
            BankReviewDialog(
                alerts = bankAlerts,
                accounts = accounts,
                transactions = tx,
                categories = categories,
                suggestCategory = { a ->
                    s.resolveCategoryWithRules(a.title, a.income == true, categories)
                        ?: if (a.income == true) "Прочие доходы" else "Покупки"
                },
                onRecord = { a, account, category ->
                    val already = tx.any { t -> a.aliases.any { t.note == "Банковская сверка: $it" } }
                    val amount = a.amount
                    if (!already && amount != null && a.income != null && accounts.any { it.name == account.name && it.currency == a.currency }) {
                        val candidate = Transaction(title = a.title, amount = amount, income = a.income,
                            accountName = account.name, category = category, timestamp = a.timestamp,
                            currency = a.currency, note = "Банковская сверка: ${a.id}")
                        if (record(candidate, false, applyRoundUp = false, allowAutoCategory = false)) {
                            BankReviewRepository.resolve(context, a.id, true)
                            noteBankDecision(BankDecision.RECORDED)
                            bankAlerts = BankReviewRepository.visible(context)
                            if (bankAlerts.isEmpty()) bankReviewOpen = false
                        }
                    } else if (already) {
                        BankReviewRepository.resolve(context, a.id, true)
                        noteBankDecision(BankDecision.ALREADY_RECORDED)
                        bankAlerts = BankReviewRepository.visible(context)
                        if (bankAlerts.isEmpty()) bankReviewOpen = false
                    }
                },
                onResolve = { a, operation ->
                    BankReviewRepository.resolve(context, a.id, operation)
                    noteBankDecision(if (operation) BankDecision.SKIPPED else BankDecision.BALANCE_KEPT)
                    bankAlerts = BankReviewRepository.visible(context)
                    if (bankAlerts.isEmpty()) bankReviewOpen = false
                },
                onAlreadyRecorded = { a ->
                    BankReviewRepository.resolve(context, a.id, true)
                    noteBankDecision(BankDecision.ALREADY_RECORDED)
                    bankAlerts = BankReviewRepository.visible(context)
                    if (bankAlerts.isEmpty()) bankReviewOpen = false
                },
                onBalance = { a, account ->
                    val value = a.balance
                    val newer = tx.any { it.balanceApplied && (it.accountName == account.name || it.toAccountName == account.name) && it.timestamp > a.balanceTime }
                    // A fresh scan/notification may have made this dialog stale while open.
                    val current = BankReviewRepository.visible(context).singleOrNull { it.id == a.id && !it.balanceResolved }
                    if (current == null || current.balance != value || current.balanceTime != a.balanceTime) {
                        bankAlerts = BankReviewRepository.visible(context)
                        if (bankAlerts.isEmpty()) bankReviewOpen = false
                    } else if (value != null && value.isFinite() && !newer && accounts.any { it.name == account.name && it.currency == a.currency }) {
                        accounts = accounts.map { if (it.name == account.name) it.copy(balance = value) else it }
                        s.saveAccounts(accounts)
                        BalanceWidget.updateAll(context)
                        BankReviewRepository.resolve(context, a.id, false)
                        noteBankDecision(BankDecision.BALANCE_ADJUSTED)
                        bankAlerts = BankReviewRepository.visible(context)
                        if (bankAlerts.isEmpty()) bankReviewOpen = false
                        uiScope.launch { snackbarHostState.showSnackbar("Учётный остаток скорректирован") }
                    }
                },
                onDismiss = { bankReviewOpen = false; bankAutoPrompt = false }
            )
        }
        statementImportDraft?.let { imported ->
            VipModalDialog(
                title = "Проверка выписки",
                subtitle = "Найдено операций: ${imported.size}",
                iconVector = Icons.Rounded.AccountBalance,
                onDismiss = { statementImportDraft = null },
                footer = {
                    ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { statementImportDraft = null }
                    ObsidianGoldButton("Импортировать", icon = Icons.Rounded.DownloadDone, modifier = Modifier.weight(1.4f)) {
                        imported.forEach { add(it) }; statementImportDraft = null
                    }
                }
            ) {
                Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("До подтверждения баланс счетов не изменяется.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    imported.take(20).forEach { operation ->
                        Text("${SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(operation.timestamp))} • ${operation.title} • ${if (operation.income) "+" else "−"}${money(operation.amount, operation.currency)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (imported.size > 20) Text("И ещё ${imported.size - 20} операций…", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        managingAccount?.let { account ->
            val linked=linkedAccount(account.name)
            VipModalDialog(
                title = "Управление счётом",
                subtitle = account.name,
                badge = "КОШЕЛЁК",
                iconVector = Icons.Rounded.AccountBalanceWallet,
                onDismiss = { managingAccount = null },
                footer = {
                    ObsidianGlassButton("Закрыть", modifier = Modifier.fillMaxWidth()) { managingAccount = null }
                }
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    ObsidianGoldButton("Изменить",Modifier.fillMaxWidth(),Icons.Rounded.Edit) {
                        managingAccount = null; editingAccount = account; dialog = "account"
                    }
                    ObsidianGlassButton("Удалить",Modifier.fillMaxWidth(),Icons.Rounded.DeleteOutline,
                        accent=ObsidianTokens.Coral,enabled=!linked) {
                        managingAccount = null; deletingAccount = account
                    }
                    if(linked) Text("Есть связанные операции, подписки или правила. Сначала перенесите или удалите связи в соответствующих разделах. Счёт можно скрыть.",
                        color=ObsidianTokens.MutedBeige,style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        deletingAccount?.let { account ->
            VipModalDialog(
                title = "Удалить «${account.name}»?",
                subtitle = "Это действие нельзя отменить",
                iconVector = Icons.Rounded.DeleteOutline,
                accentColor = MaterialTheme.colorScheme.error,
                onDismiss = { deletingAccount = null },
                footer = {
                    ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { deletingAccount = null }
                    ObsidianGoldButton("Удалить", icon = Icons.Rounded.DeleteOutline, danger = true, enabled = !linkedAccount(account.name), modifier = Modifier.weight(1.3f)) {
                        if (linkedAccount(account.name)) { deletingAccount = null; return@ObsidianGoldButton }
                        accounts = accounts.filterNot { it.name == account.name }
                        s.saveAccounts(accounts)
                        if (!guestMode) BalanceWidget.updateAll(context)
                        if (selected == account.name) selected = null
                        deletingAccount = null
                    }
                }
            ) {
                Text(
                    "Удалить можно только счёт без связанных операций, подписок, бюджетов, шаблонов и правил. Остаток счёта будет исключён из общего капитала. Если нужно временно убрать счёт, используйте кнопку «Скрыть».",
                    modifier = Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// VIP Finance 9.0 Atelier Private Edition



