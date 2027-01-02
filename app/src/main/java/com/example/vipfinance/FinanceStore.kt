package com.example.vipfinance

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class FinanceStore(context: Context, private val guestSession: Boolean = false) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(if (guestSession) "vip_finance_guest_session" else "vip_finance", Context.MODE_PRIVATE)
    private val db = if (guestSession) VipFinanceDatabase.createGuest(appContext) else VipFinanceDatabase.getInstance(appContext)
    // Only the calling import thread should promote normal persistence failures to exceptions.
    private val importInProgress = ThreadLocal<Boolean>()

    init {
        // Only the disposable guest preferences are cleared; the owner's store is never touched.
        if (guestSession) prefs.edit().clear().commit()
    }

    internal fun closeGuestSession() {
        if (guestSession) {
            db.close()
            prefs.edit().clear().commit()
        }
    }

    companion object {
        private val LEGACY_HOME_DEFAULT = listOf(
            "hero", "quick_actions", "smart_input", "push_inbox", "safe_to_spend",
            "templates", "accounts", "pulse", "recent", "budgets", "voice"
        )
        val DEFAULT_HOME_BLOCKS = listOf(
            "hero", "quick_actions", "accounts", "push_inbox", "pulse", "recent",
            "budgets", "smart_input", "templates", "voice", "safe_to_spend"
        )

        // Keep custom positions and visibility, but synchronize the unchanged legacy
        // default with the new Home rendering and its customization settings.
        internal fun normalizeHomeBlocks(blocks: List<String>): List<String> =
            if (blocks == LEGACY_HOME_DEFAULT) DEFAULT_HOME_BLOCKS else blocks

        fun homeBlockLabel(key: String): String = when (key) {
            "hero" -> "Карточка капитала"
            "quick_actions" -> "Быстрые кнопки"
            "smart_input" -> "Умная строка ввода"
            "push_inbox" -> "Входящие пуши банков"
            "safe_to_spend" -> "Лимит на сегодня (резерв без капитала и пульса)"
            "templates" -> "Быстрые шаблоны"
            "accounts" -> "3D-карусель счетов"
            "pulse" -> "Финансовый пульс"
            "recent" -> "Последние операции"
            "budgets" -> "Бюджеты"
            "voice" -> "Голосовой ввод"
            else -> key
        }
    }

    private fun preserveUnreadableValue(key: String) {
        val raw = prefs.getString(key, null) ?: return
        val recoveryKey = "recovery_$key"
        if (prefs.contains(recoveryKey)) return
        prefs.edit().putString(recoveryKey, raw).apply()
    }

    private fun readEntityRaw(key: String): String {
        val fromDb = db.getEntityJson(key)
        if (fromDb != null) return fromDb
        val fromPrefs = prefs.getString(key, null)
        if (fromPrefs != null) {
            db.putEntityJson(key, fromPrefs)
            return fromPrefs
        }
        return "[]"
    }

    private fun writeEntityRaw(key: String, json: String) {
        db.putEntityJson(key, json, strict = importInProgress.get() == true)
        prefs.edit().putString(key, json).apply()
    }

    private inline fun <T> loadList(key: String, crossinline parse: (JSONObject) -> T): List<T> =
        runCatching {
            val raw = readEntityRaw(key)
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = runCatching { parse(array.getJSONObject(i)) }
                        .onFailure { preserveUnreadableValue(key) }
                        .getOrNull()
                    if (item != null) add(item)
                }
            }
        }.getOrElse {
            preserveUnreadableValue(key)
            emptyList()
        }

    fun loadAccounts(): List<Account> {
        val items = loadList("accounts") { o ->
            Account(
                o.optString("name"),
                o.optDouble("balance"),
                o.optBoolean("hidden"),
                o.optString("type", "Счёт"),
                o.optString("currency", "RUB"),
                o.optString("icon", "account_balance"),
                o.optString("iconColor", "#D9B86C")
            )
        }
        val safe = uniqueAccountNames(items)
        if (safe != items) saveAccounts(items)
        return safe
    }

    private fun accountsJson(items: List<Account>): String {
        val a = JSONArray()
        items.forEach { x ->
            a.put(JSONObject().apply {
                put("name", x.name); put("balance", x.balance); put("hidden", x.hidden)
                put("type", x.type); put("currency", x.currency); put("icon", x.icon); put("iconColor", x.iconColor)
            })
        }
        return a.toString()
    }

    fun saveAccounts(items: List<Account>) {
        val safe = uniqueAccountNames(items)
        if (safe != items) {
            // Preserve all account balances and the original duplicate data; historical references
            // remain with the first exact-name account because old versions had no unique IDs.
            val editor = prefs.edit().putBoolean("duplicate_accounts_repaired_notice", true)
            if (!prefs.contains("recovery_duplicate_accounts")) editor.putString("recovery_duplicate_accounts", accountsJson(items))
            editor.commit()
        }
        writeEntityRaw("accounts", accountsJson(safe))
    }

    internal fun consumeDuplicateAccountRepairNotice(): Boolean {
        val pending = prefs.getBoolean("duplicate_accounts_repaired_notice", false)
        if (pending) prefs.edit().remove("duplicate_accounts_repaired_notice").apply()
        return pending
    }

    fun loadTransactions(): List<Transaction> {
        db.loadAllTransactions()?.let { return it }
        val legacy = loadList("transactions") { o ->
            Transaction(
                id = o.optLong("id"),
                title = o.optString("title"),
                amount = o.optDouble("amount"),
                income = o.optBoolean("income"),
                accountName = o.optString("accountName"),
                category = o.optString("category", "Без категории"),
                timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                currency = o.optString("currency", "RUB"),
                operationType = o.optString("operationType", if (o.optBoolean("income")) "income" else "expense"),
                toAccountName = o.optString("toAccountName", ""),
                note = o.optString("note", ""),
                repeat = o.optString("repeat", "Не повторять"),
                tags = o.optString("tags", ""),
                transferTargetAmount = if (o.has("transferTargetAmount") && !o.isNull("transferTargetAmount")) o.optDouble("transferTargetAmount") else null,
                recurringId = if (o.has("recurringId") && !o.isNull("recurringId")) o.optLong("recurringId") else null,
                balanceApplied = o.optBoolean("balanceApplied", true),
                receiptUri = o.optString("receiptUri", ""),
                roundUpGoalId = if (o.has("roundUpGoalId") && !o.isNull("roundUpGoalId")) o.optLong("roundUpGoalId") else null,
                roundUpDebit = if (o.has("roundUpDebit") && !o.isNull("roundUpDebit")) o.optDouble("roundUpDebit") else null,
                roundUpCredit = if (o.has("roundUpCredit") && !o.isNull("roundUpCredit")) o.optDouble("roundUpCredit") else null,
                splitTotal = if (o.has("splitTotal") && !o.isNull("splitTotal")) o.optDouble("splitTotal") else null,
                reimbursementDebtId = if (o.has("reimbursementDebtId") && !o.isNull("reimbursementDebtId")) o.optLong("reimbursementDebtId") else null
            )
        }
        // Repair duplicate legacy IDs before SQLite's primary key can overwrite one.
        // Keep the original raw payload as recovery evidence; historical ambiguous links
        // continue pointing at the first legacy ID instead of guessing.
        val normalized = normalizeTransactionIds(legacy)
        if (normalized != legacy) {
            val raw = prefs.getString("transactions", null) ?: db.getEntityJson("transactions")
            if (raw != null && !prefs.contains("recovery_duplicate_transactions"))
                prefs.edit().putString("recovery_duplicate_transactions", raw).commit()
        }
        if (runCatching { db.replaceAllTransactions(normalized, strict = true) }.isSuccess && normalized != legacy)
            prefs.edit().putString("transactions", transactionsJson(normalized)).apply()
        return normalized
    }

    fun saveTransactions(items: List<Transaction>) {
        db.replaceAllTransactions(items, strict = importInProgress.get() == true)
        prefs.edit().putString("transactions", transactionsJson(items)).apply()
    }

    private fun transactionsJson(items: List<Transaction>): String {
        val a = JSONArray()
        items.forEach { x ->
            a.put(JSONObject().apply {
                put("id", x.id); put("title", x.title); put("amount", x.amount); put("income", x.income)
                put("accountName", x.accountName); put("category", x.category); put("timestamp", x.timestamp)
                put("currency", x.currency); put("operationType", x.operationType); put("toAccountName", x.toAccountName)
                put("note", x.note); put("repeat", x.repeat); put("tags", x.tags); put("balanceApplied", x.balanceApplied)
                if (x.transferTargetAmount != null) put("transferTargetAmount", x.transferTargetAmount)
                if (x.recurringId != null) put("recurringId", x.recurringId)
                if (x.receiptUri.isNotBlank()) put("receiptUri", x.receiptUri)
                if (x.roundUpGoalId != null) put("roundUpGoalId", x.roundUpGoalId)
                if (x.roundUpDebit != null) put("roundUpDebit", x.roundUpDebit)
                if (x.roundUpCredit != null) put("roundUpCredit", x.roundUpCredit); if (x.splitTotal != null) put("splitTotal", x.splitTotal); if (x.reimbursementDebtId != null) put("reimbursementDebtId", x.reimbursementDebtId)
            })
        }
        return a.toString()
    }

    fun loadCategories(): List<Category> = loadList("categories") { o ->
        Category(o.optLong("id"), o.optString("name"), o.optString("kind", "expense"), o.optString("icon", "category"), o.optString("color", "#D9B86C"))
    }

    fun saveCategories(items: List<Category>) {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("kind", x.kind); put("icon", x.icon); put("color", x.color) }) }
        writeEntityRaw("categories", a.toString())
    }

    fun loadDebts(): List<Debt> = loadList("debts") { o ->
        Debt(o.optLong("id"), o.optString("person"), o.optDouble("amount"), o.optBoolean("mine"), o.optBoolean("interest"), o.optDouble("interestRate", 0.0), o.optString("dueDate"), o.optString("note"), o.optDouble("paid", 0.0), o.optString("currency", "RUB"), if (o.has("splitTransactionId") && !o.isNull("splitTransactionId")) o.optLong("splitTransactionId") else null)
    }

    fun saveDebts(items: List<Debt>) { writeEntityRaw("debts", debtsJson(items)) }

    private fun debtsJson(items: List<Debt>): String {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("person", x.person); put("amount", x.amount); put("mine", x.mine); put("interest", x.interest); put("interestRate", x.interestRate); put("dueDate", x.dueDate); put("note", x.note); put("paid", x.paid); put("currency", x.currency); if (x.splitTransactionId != null) put("splitTransactionId", x.splitTransactionId) }) }
        return a.toString()
    }

    internal fun saveSplitLedger(ledger: SplitLedger): Boolean {
        val accountPayload = accountsJson(ledger.accounts)
        val debtPayload = debtsJson(ledger.debts)
        val txPayload = transactionsJson(ledger.transactions)
        if (!db.persistSplitLedger(ledger.transactions, accountPayload, debtPayload)) return false
        prefs.edit().putString("accounts", accountPayload).putString("debts", debtPayload).putString("transactions", txPayload).apply()
        return true
    }

    fun loadGoals(): List<Goal> = loadList("goals") { o ->
        Goal(o.optLong("id"), o.optString("name"), o.optDouble("target"), o.optDouble("saved"), o.optString("currency", "RUB"), o.optString("deadline"))
    }

    fun saveGoals(items: List<Goal>) = writeEntityRaw("goals", goalsJson(items))

    private fun goalsJson(items: List<Goal>): String = JSONArray().apply {
        items.forEach { x -> put(JSONObject().apply { put("id", x.id); put("name", x.name); put("target", x.target); put("saved", x.saved); put("currency", x.currency); put("deadline", x.deadline) }) }
    }.toString()

    internal fun saveAccountAndLinkedRecords(accounts: List<Account>, transactions: List<Transaction>,
        budgets: List<Budget>, templates: List<QuickTemplate>, subscriptions: List<Subscription>,
        cashbackRules: List<CashbackRule>): Boolean {
        val before = prefs.all.toMap()
        val result = runCatching {
            importInProgress.set(true)
            try {
                db.inWriteTransaction {
                    saveAccounts(accounts)
                    saveTransactions(transactions)
                    saveBudgets(budgets)
                    saveTemplates(templates)
                    saveSubscriptions(subscriptions)
                    saveCashbackRules(cashbackRules)
                    true
                }
            } finally { importInProgress.remove() }
        }
        if (result.isFailure) restorePreferences(before)
        return result.getOrDefault(false)
    }

    internal fun saveCoreLedger(accounts: List<Account>, transactions: List<Transaction>, goals: List<Goal>,
        subscriptions: List<Subscription>? = null): Boolean = runCatching {
        require(accounts.map { it.name }.distinct().size == accounts.size)
        val entities = buildMap {
            put("accounts", accountsJson(accounts)); put("goals", goalsJson(goals))
            subscriptions?.let { put("subscriptions", subscriptionsJson(it)) }
        }
        val txPayload = transactionsJson(transactions)
        if (!db.persistCoreLedger(transactions, entities)) return false
        // SQLite is canonical. The preference mirror is updated as one editor only after commit.
        val editor = prefs.edit().putString("transactions", txPayload)
        entities.forEach { (key, payload) -> editor.putString(key, payload) }
        editor.apply()
        true
    }.getOrDefault(false)

    fun loadReminders(): List<Reminder> = loadList("reminders") { o ->
        Reminder(o.optLong("id"), o.optString("title"), o.optDouble("amount"), o.optString("date"), o.optString("repeat", "Один раз"), o.optBoolean("done"))
    }

    fun saveReminders(items: List<Reminder>) {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("title", x.title); put("amount", x.amount); put("date", x.date); put("repeat", x.repeat); put("done", x.done) }) }
        writeEntityRaw("reminders", a.toString())
    }

    fun loadBudgets(): List<Budget> = loadList("budgets") { o ->
        Budget(o.optLong("id"), o.optString("name"), o.optString("category"), o.optString("accountName"), o.optDouble("limit"), o.optString("currency", "RUB"), o.optString("period", "Месяц"), o.optString("matchingMode", BUDGET_MATCH_LEGACY), o.optInt("rolloverStartMonth", 0), o.optString("rolloverLimits", ""), o.optString("monthlyAllocationChanges", ""))
    }

    fun saveBudgets(items: List<Budget>) {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("category", x.category); put("accountName", x.accountName); put("limit", x.limit); put("currency", x.currency); put("period", x.period); put("matchingMode", x.matchingMode); put("rolloverStartMonth", x.rolloverStartMonth); put("rolloverLimits", x.rolloverLimits); put("monthlyAllocationChanges", x.monthlyAllocationChanges) }) }
        writeEntityRaw("budgets", a.toString())
    }

    fun loadTemplates(): List<QuickTemplate> = loadList("quick_templates") { o ->
        QuickTemplate(o.optLong("id", System.currentTimeMillis()), o.optString("title"), o.optDouble("amount"), o.optString("category", "Продукты"), o.optString("accountName", ""), o.optBoolean("income", false), o.optString("currency", "RUB"))
    }

    fun saveTemplates(items: List<QuickTemplate>) {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("title", x.title); put("amount", x.amount); put("category", x.category); put("accountName", x.accountName); put("income", x.income); put("currency", x.currency) }) }
        writeEntityRaw("quick_templates", a.toString())
    }

    fun loadCashbackRules(): List<CashbackRule> = loadList("cashback_rules") { o ->
        CashbackRule(o.optLong("id", System.currentTimeMillis()), o.optString("accountName"), o.optString("category"), o.optDouble("percent", 1.0), if (o.has("monthlyCap") && !o.isNull("monthlyCap")) o.optDouble("monthlyCap") else null, o.optLong("validFrom", 0), o.optLong("validUntil", Long.MAX_VALUE))
    }

    fun saveCashbackRules(items: List<CashbackRule>) {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("accountName", x.accountName); put("category", x.category); put("percent", x.percent); x.monthlyCap?.let { put("monthlyCap", it) }; put("validFrom", x.validFrom); put("validUntil", x.validUntil) }) }
        writeEntityRaw("cashback_rules", a.toString())
    }

    fun loadSubscriptions(): List<Subscription> = loadList("subscriptions") { o ->
        Subscription(o.optLong("id", System.currentTimeMillis()), o.optString("name"), o.optDouble("amount"), o.optString("currency", "RUB"), o.optString("category", "Подписки"), o.optString("accountName", ""), o.optString("period", "Месяц"), o.optString("nextDate", ""), o.optBoolean("active", true), o.optString("icon", "subscriptions"), o.optString("color", "#D9B86C"), o.optInt("intervalCount", 1).coerceIn(1, MAX_SUBSCRIPTION_INTERVAL), o.optInt("anchorDay", 0).coerceIn(0, 31), o.optString("priceHistory", ""), o.optString("priceReviewed", ""), o.optString("priceNotified", ""), o.optLong("priceObservedAfter", 0))
    }

    fun saveSubscriptions(items: List<Subscription>) = writeEntityRaw("subscriptions", subscriptionsJson(items))

    private fun subscriptionsJson(items: List<Subscription>): String = JSONArray().apply {
        items.forEach { x -> put(JSONObject().apply { put("id", x.id); put("name", x.name); put("amount", x.amount); put("currency", x.currency); put("category", x.category); put("accountName", x.accountName); put("period", x.period); put("intervalCount", subscriptionInterval(x)); put("anchorDay", x.anchorDay); put("priceHistory", x.priceHistory); put("priceReviewed", x.priceReviewed); put("priceNotified", x.priceNotified); put("priceObservedAfter", x.priceObservedAfter); put("nextDate", x.nextDate); put("active", x.active); put("icon", x.icon); put("color", x.color) }) }
    }.toString()

    // --- v13 NEW ENTITIES ---
    fun loadAutoCategoryRules(): List<AutoCategoryRule> = loadList("auto_cat_rules") { o ->
        AutoCategoryRule(o.optLong("id", System.currentTimeMillis()), o.optString("keyword"), o.optString("category"), o.optBoolean("income", false))
    }

    fun saveAutoCategoryRules(items: List<AutoCategoryRule>) {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("keyword", x.keyword); put("category", x.category); put("income", x.income) }) }
        writeEntityRaw("auto_cat_rules", a.toString())
    }

    fun resolveCategoryWithRules(text: String, income: Boolean, categories: List<Category>): String? =
        matchingCategoryRule(text, income, loadAutoCategoryRules(), categories)?.category

    internal fun loadCategoryChanges(): List<CategoryChange> = loadList("auto_cat_changes") { o ->
        CategoryChange(o.getLong("txId"), o.getString("from"), o.getString("to"),
            o.getLong("ruleId"), o.getString("keyword"), o.getString("fingerprint"), o.getLong("appliedAt"))
    }

    private fun categoryChangesJson(items: List<CategoryChange>): JSONArray = JSONArray().also { a ->
        items.forEach { x -> a.put(JSONObject().apply {
            put("txId", x.txId); put("from", x.from); put("to", x.to); put("ruleId", x.ruleId)
            put("keyword", x.keyword); put("fingerprint", x.fingerprint); put("appliedAt", x.appliedAt)
        }) }
    }

    internal fun saveCategoryChanges(items: List<CategoryChange>) {
        writeEntityRaw("auto_cat_changes", categoryChangesJson(items).toString())
    }

    fun loadShoppingItems(): List<ShoppingItem> = loadList("shopping_items") { o ->
        ShoppingItem(o.optLong("id", System.currentTimeMillis()), o.optString("name"), o.optDouble("estimatedPrice", 0.0), o.optBoolean("checked", false), o.optString("category", "Продукты"))
    }

    fun saveShoppingItems(items: List<ShoppingItem>) {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("estimatedPrice", x.estimatedPrice); put("checked", x.checked); put("category", x.category) }) }
        writeEntityRaw("shopping_items", a.toString())
    }

    fun loadProjects(): List<FinanceProject> = loadList("finance_projects") { o ->
        FinanceProject(o.optLong("id", System.currentTimeMillis()), o.optString("name"), o.optDouble("budget", 0.0), o.optString("currency", "RUB"), o.optString("tag"), o.optBoolean("active", true), o.optLong("createdAt", System.currentTimeMillis()))
    }

    fun saveProjects(items: List<FinanceProject>) {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("budget", x.budget); put("currency", x.currency); put("tag", x.tag); put("active", x.active); put("createdAt", x.createdAt) }) }
        writeEntityRaw("finance_projects", a.toString())
    }

    fun loadPendingPushes(): List<PendingPushTx> = loadList("pending_push_tx") { o ->
        PendingPushTx(o.optLong("id", System.currentTimeMillis()), o.optString("bankName"), o.optString("title"), o.optDouble("amount"), o.optBoolean("income", false), o.optString("accountName"), o.optString("category", "Покупки"), o.optString("currency", "RUB"), o.optLong("timestamp", System.currentTimeMillis()), o.optString("rawText", ""))
    }

    fun savePendingPushes(items: List<PendingPushTx>) {
        val a = JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("bankName", x.bankName); put("title", x.title); put("amount", x.amount); put("income", x.income); put("accountName", x.accountName); put("category", x.category); put("currency", x.currency); put("timestamp", x.timestamp); put("rawText", x.rawText) }) }
        writeEntityRaw("pending_push_tx", a.toString())
    }

    fun loadEnvelopeConfig(): EnvelopeConfig = runCatching {
        val raw = db.getEntityJson("envelope_config") ?: prefs.getString("envelope_config", null) ?: return EnvelopeConfig()
        val o = JSONObject(raw)
        val needsArr = o.optJSONArray("needsCategories")
        val wantsArr = o.optJSONArray("wantsCategories")
        val needs = if (needsArr != null) buildSet { for (i in 0 until needsArr.length()) add(needsArr.getString(i)) } else EnvelopeConfig().needsCategories
        val wants = if (wantsArr != null) buildSet { for (i in 0 until wantsArr.length()) add(wantsArr.getString(i)) } else EnvelopeConfig().wantsCategories
        EnvelopeConfig(
            needsPct = o.optInt("needsPct", 50).coerceIn(10, 80),
            wantsPct = o.optInt("wantsPct", 30).coerceIn(5, 80),
            savingsPct = o.optInt("savingsPct", 20).coerceIn(5, 80),
            needsCategories = needs,
            wantsCategories = wants
        )
    }.getOrDefault(EnvelopeConfig())

    private fun envelopeConfigJson(cfg: EnvelopeConfig): JSONObject = JSONObject().apply {
        put("needsPct", cfg.needsPct)
        put("wantsPct", cfg.wantsPct)
        put("savingsPct", cfg.savingsPct)
        put("needsCategories", JSONArray(cfg.needsCategories.toList()))
        put("wantsCategories", JSONArray(cfg.wantsCategories.toList()))
    }

    fun saveEnvelopeConfig(cfg: EnvelopeConfig) = writeEntityRaw("envelope_config", envelopeConfigJson(cfg).toString())

    // --- SETTINGS ---
    private fun ensureUnifiedPaletteMigration() {
        if (!prefs.getBoolean("v12_unified_gold_migrated", false)) {
            prefs.edit()
                .putString("style", VipStyles.GOLD)
                .putString("bg_style", "gold_glow")
                .putBoolean("v12_unified_gold_migrated", true)
                .apply()
        }
    }

    // Device-local defaults in the same isolated owner/guest store as the ledger.
    internal fun loadQuickEntryAccount(kind: String): String? =
        if (kind in setOf("income", "expense")) prefs.getString("quick_entry_account_$kind", null) else null
    internal fun saveQuickEntryAccount(kind: String, name: String?) {
        if (kind !in setOf("income", "expense")) return
        val editor = prefs.edit()
        if (name.isNullOrBlank()) editor.remove("quick_entry_account_$kind")
        else editor.putString("quick_entry_account_$kind", name)
        editor.apply()
    }

    fun loadCurrency(): String = prefs.getString("currency", "RUB") ?: "RUB"
    fun saveCurrency(v: String) = prefs.edit().putString("currency", v).apply()
    fun loadAutoConversion(): Boolean = prefs.getBoolean("auto_conversion", true)
    fun saveAutoConversion(v: Boolean) = prefs.edit().putBoolean("auto_conversion", v).apply()
    fun loadTheme(): String = prefs.getString("theme", "dark") ?: "dark"
    fun saveTheme(v: String) = prefs.edit().putString("theme", v).apply()
    fun loadStyle(): String {
        ensureUnifiedPaletteMigration()
        val stored = prefs.getString("style", VipStyles.GOLD) ?: VipStyles.GOLD
        val normalized = VipStyles.normalize(stored)
        if (stored != normalized) prefs.edit().putString("style", normalized).apply()
        return normalized
    }
    fun saveStyle(v: String) = prefs.edit().putString("style", VipStyles.normalize(v)).apply()
    internal fun loadHomeChartMode(): HomeChartMode {
        val stored = prefs.getString("home_chart_mode", null)
        return HomeChartMode.fromKey(stored) ?: HomeChartMode.initialForStyle(loadStyle()).also {
            saveHomeChartMode(it)
        }
    }
    internal fun saveHomeChartMode(mode: HomeChartMode) = prefs.edit().putString("home_chart_mode", mode.key).apply()
    fun loadBackgroundStyle(): String {
        ensureUnifiedPaletteMigration()
        return prefs.getString("bg_style", "gold_glow") ?: "gold_glow"
    }
    fun saveBackgroundStyle(v: String) = prefs.edit().putString("bg_style", v).apply()
    fun loadCompactHistory(): Boolean = prefs.getBoolean("compact_history", false)
    fun saveCompactHistory(v: Boolean) = prefs.edit().putBoolean("compact_history", v).apply()
    fun loadHideBalances(): Boolean = prefs.getBoolean("hide_balances", false)
    fun saveHideBalances(v: Boolean) = prefs.edit().putBoolean("hide_balances", v).apply()
    fun loadBiometricEnabled(): Boolean = prefs.getBoolean("biometric_enabled", false)
    fun saveBiometricEnabled(v: Boolean) = prefs.edit().putBoolean("biometric_enabled", v).apply()
    fun loadRoundUpStep(): Int = prefs.getInt("roundup_step", 0)
    fun saveRoundUpStep(v: Int) = prefs.edit().putInt("roundup_step", v).apply()
    fun loadRoundUpGoalId(): Long = prefs.getLong("roundup_goal_id", 0L)
    fun saveRoundUpGoalId(v: Long) = prefs.edit().putLong("roundup_goal_id", v).apply()
    fun loadNotificationsEnabled(): Boolean = prefs.getBoolean("notifications_enabled", true)
    fun saveNotificationsEnabled(v: Boolean) = prefs.edit().putBoolean("notifications_enabled", v).apply()

    // v13 settings
    fun loadShakeToHide(): Boolean = prefs.getBoolean("shake_to_hide", true)
    fun saveShakeToHide(v: Boolean) = prefs.edit().putBoolean("shake_to_hide", v).apply()
    fun loadScreenSecurity(): Boolean = prefs.getBoolean("screen_security", false)
    fun saveScreenSecurity(v: Boolean) = prefs.edit().putBoolean("screen_security", v).apply()
    fun loadPushAutoAdd(): Boolean = prefs.getBoolean("push_auto_add", false)
    fun savePushAutoAdd(v: Boolean) = prefs.edit().putBoolean("push_auto_add", v).apply()
    fun loadAutoBackupEnabled(): Boolean = prefs.getBoolean("auto_backup_enabled", true)
    fun saveAutoBackupEnabled(v: Boolean) = prefs.edit().putBoolean("auto_backup_enabled", v).apply()
    fun loadLastAutoBackupTime(): Long = prefs.getLong("last_auto_backup_time", 0L)
    fun saveLastAutoBackupTime(v: Long) = prefs.edit().putLong("last_auto_backup_time", v).apply()

    fun loadHomeBlocks(): List<String> = runCatching {
        val raw = prefs.getString("home_blocks_v13", null) ?: return DEFAULT_HOME_BLOCKS
        val a = JSONArray(raw)
        normalizeHomeBlocks(buildList { for (i in 0 until a.length()) add(a.getString(i)) }.filter { it in DEFAULT_HOME_BLOCKS }.distinct().ifEmpty { DEFAULT_HOME_BLOCKS })
    }.getOrDefault(DEFAULT_HOME_BLOCKS)

    fun saveHomeBlocks(blocks: List<String>) {
        val clean = blocks.filter { it in DEFAULT_HOME_BLOCKS }.distinct().ifEmpty { listOf("hero") }
        prefs.edit().putString("home_blocks_v13", JSONArray(clean).toString()).apply()
    }

    fun loadMenu(): List<String> = runCatching {
        val savedOrder = prefs.getString("menu_order", null)
        val saved = if (!savedOrder.isNullOrBlank()) {
            val a = JSONArray(savedOrder)
            buildList { for (i in 0 until a.length()) add(a.getString(i)) }
        } else {
            prefs.getStringSet("menu", null)?.let { old -> defaultMenuOrder.filter { it in old } }
        }
        val current = if (prefs.getBoolean("menu_layout_v18", false)) cleanMenuOrder(saved ?: defaultMenuOrder)
        else migrateLegacyMenu(saved)
        if (!prefs.getBoolean("menu_family_v184", false)) {
            val upgraded = cleanMenuOrder(current + "Общие финансы")
            saveMenu(upgraded)
            upgraded
        } else current
    }.getOrDefault(defaultMenuOrder)

    fun saveMenu(v: List<String>) {
        val clean = cleanMenuOrder(v)
        prefs.edit().putString("menu_order", JSONArray(clean).toString()).putStringSet("menu", clean.toSet())
            .putBoolean("menu_layout_v18", true).putBoolean("menu_family_v184", true).apply()
    }

    fun saveRates(rates: Map<String, Double>) {
        val j = JSONObject(); rates.forEach { (k, v) -> j.put(k, v) }
        prefs.edit().putString("rates", j.toString()).putLong("rates_time", System.currentTimeMillis()).apply()
    }
    fun loadRates(): Map<String, Double> = runCatching {
        val j = JSONObject(prefs.getString("rates", "{}") ?: "{}")
        buildMap { j.keys().forEach { k -> put(k, j.optDouble(k)) } }
    }.getOrDefault(emptyMap())
    fun loadRatesTime(): Long = prefs.getLong("rates_time", 0L)

    fun resetAllData() {
        if (!guestSession) BankReviewRepository.clear(appContext)
        db.clearAll()
        prefs.edit().clear().commit()
    }

    // --- REAL PIN & GUEST DECOY PIN ---
    fun loadPin(): String = prefs.getString("app_pin", "") ?: ""
    fun hasPin(): Boolean = loadPin().isNotBlank()
    fun hasGuestPin(): Boolean = (prefs.getString("guest_pin", "") ?: "").isNotBlank()

    fun verifyPin(candidate: String): Boolean = verifyHashed("app_pin", candidate)
    fun verifyGuestPin(candidate: String): Boolean {
        if (!hasGuestPin()) return false
        return verifyHashed("guest_pin", candidate)
    }

    fun savePin(v: String) = saveHashed("app_pin", v)
    fun saveGuestPin(v: String) = saveHashed("guest_pin", v)

    private fun verifyHashed(key: String, candidate: String): Boolean {
        val stored = prefs.getString(key, "") ?: ""
        if (stored.isBlank()) return key == "app_pin"
        if (!stored.startsWith("pbkdf2$")) {
            val matches = MessageDigest.isEqual(stored.toByteArray(), candidate.toByteArray())
            if (matches) saveHashed(key, candidate)
            return matches
        }
        val parts = stored.split('$')
        if (parts.size != 4) return false
        val salt = runCatching { parts[2].hexToBytes() }.getOrNull() ?: return false
        val expected = runCatching { parts[3].hexToBytes() }.getOrNull() ?: return false
        return MessageDigest.isEqual(pinHash(candidate, salt, parts[1].toIntOrNull() ?: 120_000), expected)
    }

    private fun saveHashed(key: String, v: String) {
        if (v.isBlank()) { prefs.edit().remove(key).apply(); return }
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val hash = pinHash(v, salt, 120_000).joinToString("") { "%02x".format(it) }
        val encoded = listOf("pbkdf2", "120000", salt.joinToString("") { "%02x".format(it) }, hash).joinToString("$")
        prefs.edit().putString(key, encoded).apply()
    }

    private fun pinHash(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
    }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0)
        return chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }

    private fun restorePreferences(snapshot: Map<String, *>) {
        val editor = prefs.edit().clear()
        snapshot.forEach { (key, value) ->
            when (value) {
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }
        editor.commit()
    }

    internal fun loadSmartReceipts(): List<SavedReceipt> = loadList("smart_receipts", ::receiptFromJson)
    internal fun saveSmartReceipts(items: List<SavedReceipt>) {
        writeEntityRaw("smart_receipts", JSONArray().apply { items.forEach { put(receiptJson(it)) } }.toString())
    }

    // Linking or saving a receipt without a debit must never touch financial rows.
    internal fun saveReceiptOnly(receipts: List<SavedReceipt>): Boolean {
        val payload = JSONArray().apply { receipts.forEach { put(receiptJson(it)) } }.toString()
        if (!db.persistReceiptOnly(payload)) return false
        prefs.edit().putString("smart_receipts", payload).apply()
        return true
    }

    internal fun saveReceiptLedger(receipts: List<SavedReceipt>, accounts: List<Account>, transactions: List<Transaction>): Boolean {
        val accountPayload = accountsJson(accounts)
        val txPayload = transactionsJson(transactions)
        val receiptPayload = JSONArray().apply { receipts.forEach { put(receiptJson(it)) } }.toString()
        if (!db.persistReceiptLedger(transactions, accountPayload, receiptPayload)) return false
        prefs.edit().putString("accounts", accountPayload).putString("transactions", txPayload).putString("smart_receipts", receiptPayload).apply()
        return true
    }

    fun importBackupJson(json: String): Boolean {
        val before = prefs.all.toMap()
        val result = runCatching {
            val root = JSONObject(json)
            require(root.optString("format") == "VIP Finance backup")
            // A truncated wrapper containing only the format marker must never erase the ledger.
            require(root.optJSONArray("accounts") != null && root.optJSONArray("transactions") != null)
            val arrays = listOf("accounts", "transactions", "categories", "budgets", "debts", "goals", "reminders",
                "quickTemplates", "subscriptions", "cashbackRules", "autoCategoryRules", "autoCategoryChanges",
                "shoppingItems", "projects", "smartReceipts")
            require(arrays.all { !root.has(it) || root.optJSONArray(it) != null })
            require(listOf("settings", "envelopeConfig").all { !root.has(it) || root.optJSONObject(it) != null })
            importInProgress.set(true)
            try {
                db.inWriteTransaction {
                    val incomingReceipts = (root.optJSONArray("smartReceipts") ?: JSONArray()).let { a -> (0 until a.length()).map { receiptFromJson(a.getJSONObject(it)) } }
                    require(incomingReceipts.all(::receiptValid))
                    val a = root.optJSONArray("accounts") ?: JSONArray()
                    saveAccounts(buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(Account(o.optString("name"), o.optDouble("balance"), o.optBoolean("hidden"), o.optString("type", "Счёт"), o.optString("currency", "RUB"), o.optString("icon", "account_balance"), o.optString("iconColor", "#D9B86C"))) } })
                    val t = root.optJSONArray("transactions") ?: JSONArray()
                    saveTransactions(buildList { for (i in 0 until t.length()) { val o = t.getJSONObject(i); add(Transaction(o.optLong("id"), o.optString("title"), o.optDouble("amount"), o.optBoolean("income"), o.optString("accountName"), o.optString("category", "Без категории"), o.optLong("timestamp", System.currentTimeMillis()), o.optString("currency", "RUB"), o.optString("operationType", if (o.optBoolean("income")) "income" else "expense"), o.optString("toAccountName", ""), o.optString("note", ""), o.optString("repeat", "Не повторять"), o.optString("tags", ""), if (o.has("transferTargetAmount") && !o.isNull("transferTargetAmount")) o.optDouble("transferTargetAmount") else null, if (o.has("recurringId") && !o.isNull("recurringId")) o.optLong("recurringId") else null, o.optBoolean("balanceApplied", true), o.optString("receiptUri", ""), if (o.has("roundUpGoalId") && !o.isNull("roundUpGoalId")) o.optLong("roundUpGoalId") else null, if (o.has("roundUpDebit") && !o.isNull("roundUpDebit")) o.optDouble("roundUpDebit") else null, if (o.has("roundUpCredit") && !o.isNull("roundUpCredit")) o.optDouble("roundUpCredit") else null, if (o.has("splitTotal") && !o.isNull("splitTotal")) o.optDouble("splitTotal") else null, if (o.has("reimbursementDebtId") && !o.isNull("reimbursementDebtId")) o.optLong("reimbursementDebtId") else null)) } })
                    val c = root.optJSONArray("categories") ?: JSONArray()
                    saveCategories(buildList { for (i in 0 until c.length()) { val o = c.getJSONObject(i); add(Category(o.optLong("id"), o.optString("name"), o.optString("kind", "expense"), o.optString("icon", "category"), o.optString("color", "#D9B86C"))) } })
                    val b = root.optJSONArray("budgets") ?: JSONArray()
                    saveBudgets(buildList { for (i in 0 until b.length()) { val o = b.getJSONObject(i); add(Budget(o.optLong("id"), o.optString("name"), o.optString("category"), o.optString("accountName"), o.optDouble("limit"), o.optString("currency", "RUB"), o.optString("period", "Месяц"), o.optString("matchingMode", BUDGET_MATCH_LEGACY), o.optInt("rolloverStartMonth", 0), o.optString("rolloverLimits", ""), o.optString("monthlyAllocationChanges", ""))) } })
                    val d = root.optJSONArray("debts") ?: JSONArray()
                    saveDebts(buildList { for (i in 0 until d.length()) { val o = d.getJSONObject(i); add(Debt(o.optLong("id"), o.optString("person"), o.optDouble("amount"), o.optBoolean("mine"), o.optBoolean("interest"), o.optDouble("interestRate"), o.optString("dueDate"), o.optString("note"), o.optDouble("paid", 0.0), o.optString("currency", "RUB"), if (o.has("splitTransactionId") && !o.isNull("splitTransactionId")) o.optLong("splitTransactionId") else null)) } })
                    val g = root.optJSONArray("goals") ?: JSONArray()
                    saveGoals(buildList { for (i in 0 until g.length()) { val o = g.getJSONObject(i); add(Goal(o.optLong("id"), o.optString("name"), o.optDouble("target"), o.optDouble("saved"), o.optString("currency", "RUB"), o.optString("deadline"))) } })
                    val rr = root.optJSONArray("reminders") ?: JSONArray()
                    saveReminders(buildList { for (i in 0 until rr.length()) { val o = rr.getJSONObject(i); add(Reminder(o.optLong("id"), o.optString("title"), o.optDouble("amount"), o.optString("date"), o.optString("repeat", "Один раз"), o.optBoolean("done"))) } })
                    root.optJSONArray("quickTemplates")?.let { qt ->
                        saveTemplates(buildList { for (i in 0 until qt.length()) { val o = qt.getJSONObject(i); add(QuickTemplate(o.optLong("id"), o.optString("title"), o.optDouble("amount"), o.optString("category", "Продукты"), o.optString("accountName", ""), o.optBoolean("income", false), o.optString("currency", "RUB"))) } })
                    }
                    root.optJSONArray("subscriptions")?.let { subs ->
                        saveSubscriptions(buildList { for (i in 0 until subs.length()) { val o = subs.getJSONObject(i); add(Subscription(o.optLong("id"), o.optString("name"), o.optDouble("amount"), o.optString("currency", "RUB"), o.optString("category", "Подписки"), o.optString("accountName", ""), o.optString("period", "Месяц"), o.optString("nextDate", ""), o.optBoolean("active", true), o.optString("icon", "subscriptions"), o.optString("color", "#D9B86C"), o.optInt("intervalCount", 1).coerceIn(1, MAX_SUBSCRIPTION_INTERVAL), o.optInt("anchorDay", 0).coerceIn(0, 31), o.optString("priceHistory", ""), o.optString("priceReviewed", ""), o.optString("priceNotified", ""), o.optLong("priceObservedAfter", 0))) } })
                    }
                    root.optJSONArray("cashbackRules")?.let { cb ->
                        saveCashbackRules(buildList { for (i in 0 until cb.length()) { val o = cb.getJSONObject(i); add(CashbackRule(o.optLong("id"), o.optString("accountName"), o.optString("category"), o.optDouble("percent", 1.0), if (o.has("monthlyCap") && !o.isNull("monthlyCap")) o.optDouble("monthlyCap") else null, o.optLong("validFrom", 0), o.optLong("validUntil", Long.MAX_VALUE))) } })
                    }
                    root.optJSONArray("autoCategoryRules")?.let { ar ->
                        saveAutoCategoryRules(buildList { for (i in 0 until ar.length()) { val o = ar.getJSONObject(i); add(AutoCategoryRule(o.optLong("id"), o.optString("keyword"), o.optString("category"), o.optBoolean("income", false))) } })
                    }
                    writeEntityRaw("auto_cat_changes", (root.optJSONArray("autoCategoryChanges") ?: JSONArray()).toString())
                    root.optJSONArray("shoppingItems")?.let { si ->
                        saveShoppingItems(buildList { for (i in 0 until si.length()) { val o = si.getJSONObject(i); add(ShoppingItem(o.optLong("id"), o.optString("name"), o.optDouble("estimatedPrice", 0.0), o.optBoolean("checked", false), o.optString("category", "Продукты"))) } })
                    }
                    root.optJSONArray("projects")?.let { pr ->
                        saveProjects(buildList { for (i in 0 until pr.length()) { val o = pr.getJSONObject(i); add(FinanceProject(o.optLong("id"), o.optString("name"), o.optDouble("budget", 0.0), o.optString("currency", "RUB"), o.optString("tag"), o.optBoolean("active", true), o.optLong("createdAt", System.currentTimeMillis()))) } })
                    }
                    root.optJSONObject("settings")?.let { q ->
                        saveCurrency(q.optString("currency", "RUB")); saveAutoConversion(q.optBoolean("autoConversion", true))
                        saveTheme(q.optString("theme", "system")); saveStyle(q.optString("style", VipStyles.GOLD))
                        HomeChartMode.fromKey(q.optString("homeChartMode"))?.let { saveHomeChartMode(it) }
                        if (q.has("compactHistory")) saveCompactHistory(q.optBoolean("compactHistory", false))
                        for (kind in listOf("expense", "income")) {
                            // Older backups have no default and must not keep stale names from another ledger.
                            saveQuickEntryAccount(kind, q.optString(if (kind == "income") "quickEntryIncomeAccount" else "quickEntryExpenseAccount").takeIf { it.isNotBlank() })
                        }
                        saveBackgroundStyle(q.optString("bgStyle", "gold_glow")); saveHideBalances(q.optBoolean("hideBalances", false))
                        saveBiometricEnabled(q.optBoolean("biometricEnabled", false)); saveRoundUpStep(q.optInt("roundUpStep", 0))
                        saveRoundUpGoalId(q.optLong("roundUpGoalId", 0L)); saveNotificationsEnabled(q.optBoolean("notificationsEnabled", true))
                        saveShakeToHide(q.optBoolean("shakeToHide", true)); saveScreenSecurity(q.optBoolean("screenSecurity", false))
                        savePushAutoAdd(q.optBoolean("pushAutoAdd", false)); saveAutoBackupEnabled(q.optBoolean("autoBackupEnabled", true))
                        q.optJSONArray("menu")?.let { arr ->
                            val menu = buildList { for (i in 0 until arr.length()) add(arr.getString(i)) }
                            val layoutVersion = q.optInt("menuLayoutVersion", 1)
                            val restored = if (layoutVersion >= 2) menu else migrateLegacyMenu(menu)
                            saveMenu(if (layoutVersion < 3) cleanMenuOrder(restored + "Общие финансы") else restored)
                        }
                        q.optJSONArray("homeBlocks")?.let { arr -> saveHomeBlocks(buildList { for (i in 0 until arr.length()) add(arr.getString(i)) }) }
                        q.optJSONObject("rates")?.let { robj -> saveRates(buildMap { robj.keys().forEach { k -> put(k, robj.optDouble(k)) } }) }
                        if (q.has("ratesTime")) prefs.edit().putLong("rates_time", q.optLong("ratesTime")).apply()
                    }
                    root.optJSONObject("envelopeConfig")?.let { e ->
                        val needs = e.getInt("needsPct"); val wants = e.getInt("wantsPct"); val savings = e.getInt("savingsPct")
                        val n = e.getJSONArray("needsCategories"); val w = e.getJSONArray("wantsCategories")
                        require(needs in 10..80 && wants in 5..80 && savings in 5..80)
                        saveEnvelopeConfig(EnvelopeConfig(needs, wants, savings,
                            (0 until n.length()).map { n.getString(it) }.toSet(),
                            (0 until w.length()).map { w.getString(it) }.toSet()))
                    }
                    saveSmartReceipts(incomingReceipts)
                    true
                }
            } finally { importInProgress.remove() }
        }
        if (result.isFailure) restorePreferences(before)
        return result.getOrDefault(false)
    }

    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("format", "VIP Finance backup")
        root.put("version", 2)
        fun arr(block: (JSONArray) -> Unit): JSONArray = JSONArray().also(block)

        root.put("accounts", arr { a -> loadAccounts().forEach { x -> a.put(JSONObject().apply { put("name", x.name); put("balance", x.balance); put("hidden", x.hidden); put("type", x.type); put("currency", x.currency); put("icon", x.icon); put("iconColor", x.iconColor) }) } })
        root.put("transactions", arr { a -> loadTransactions().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("title", x.title); put("amount", x.amount); put("income", x.income); put("accountName", x.accountName); put("category", x.category); put("timestamp", x.timestamp); put("currency", x.currency); put("operationType", x.operationType); put("toAccountName", x.toAccountName); put("note", x.note); put("repeat", x.repeat); put("tags", x.tags); put("balanceApplied", x.balanceApplied); if (x.transferTargetAmount != null) put("transferTargetAmount", x.transferTargetAmount); if (x.recurringId != null) put("recurringId", x.recurringId); if (x.receiptUri.isNotBlank()) put("receiptUri", x.receiptUri); if (x.roundUpGoalId != null) put("roundUpGoalId", x.roundUpGoalId); if (x.roundUpDebit != null) put("roundUpDebit", x.roundUpDebit); if (x.roundUpCredit != null) put("roundUpCredit", x.roundUpCredit); if (x.splitTotal != null) put("splitTotal", x.splitTotal); if (x.reimbursementDebtId != null) put("reimbursementDebtId", x.reimbursementDebtId) }) } })
        root.put("categories", arr { a -> loadCategories().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("kind", x.kind); put("icon", x.icon); put("color", x.color) }) } })
        root.put("budgets", arr { a -> loadBudgets().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("category", x.category); put("accountName", x.accountName); put("limit", x.limit); put("currency", x.currency); put("period", x.period); put("matchingMode", x.matchingMode); put("rolloverStartMonth", x.rolloverStartMonth); put("rolloverLimits", x.rolloverLimits); put("monthlyAllocationChanges", x.monthlyAllocationChanges) }) } })
        root.put("debts", arr { a -> loadDebts().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("person", x.person); put("amount", x.amount); put("mine", x.mine); put("interest", x.interest); put("interestRate", x.interestRate); put("dueDate", x.dueDate); put("note", x.note); put("paid", x.paid); put("currency", x.currency); if (x.splitTransactionId != null) put("splitTransactionId", x.splitTransactionId) }) } })
        root.put("goals", arr { a -> loadGoals().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("target", x.target); put("saved", x.saved); put("currency", x.currency); put("deadline", x.deadline) }) } })
        root.put("reminders", arr { a -> loadReminders().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("title", x.title); put("amount", x.amount); put("date", x.date); put("repeat", x.repeat); put("done", x.done) }) } })
        root.put("quickTemplates", arr { a -> loadTemplates().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("title", x.title); put("amount", x.amount); put("category", x.category); put("accountName", x.accountName); put("income", x.income); put("currency", x.currency) }) } })
        root.put("subscriptions", arr { a -> loadSubscriptions().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("amount", x.amount); put("currency", x.currency); put("category", x.category); put("accountName", x.accountName); put("period", x.period); put("intervalCount", subscriptionInterval(x)); put("anchorDay", x.anchorDay); put("priceHistory", x.priceHistory); put("priceReviewed", x.priceReviewed); put("priceNotified", x.priceNotified); put("priceObservedAfter", x.priceObservedAfter); put("nextDate", x.nextDate); put("active", x.active); put("icon", x.icon); put("color", x.color) }) } })
        root.put("cashbackRules", arr { a -> loadCashbackRules().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("accountName", x.accountName); put("category", x.category); put("percent", x.percent); x.monthlyCap?.let { put("monthlyCap", it) }; put("validFrom", x.validFrom); put("validUntil", x.validUntil) }) } })
        root.put("autoCategoryRules", arr { a -> loadAutoCategoryRules().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("keyword", x.keyword); put("category", x.category); put("income", x.income) }) } })
        root.put("autoCategoryChanges", categoryChangesJson(loadCategoryChanges()))
        root.put("smartReceipts", JSONArray().apply { loadSmartReceipts().forEach { put(receiptJson(it)) } })
        root.put("shoppingItems", arr { a -> loadShoppingItems().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("estimatedPrice", x.estimatedPrice); put("checked", x.checked); put("category", x.category) }) } })
        root.put("projects", arr { a -> loadProjects().forEach { x -> a.put(JSONObject().apply { put("id", x.id); put("name", x.name); put("budget", x.budget); put("currency", x.currency); put("tag", x.tag); put("active", x.active); put("createdAt", x.createdAt) }) } })
        root.put("envelopeConfig", envelopeConfigJson(loadEnvelopeConfig()))
        root.put("settings", JSONObject().apply {
            put("currency", loadCurrency()); put("autoConversion", loadAutoConversion())
            put("theme", loadTheme()); put("style", loadStyle()); put("bgStyle", loadBackgroundStyle())
            put("homeChartMode", loadHomeChartMode().key)
            put("compactHistory", loadCompactHistory())
            loadQuickEntryAccount("expense")?.let { put("quickEntryExpenseAccount", it) }
            loadQuickEntryAccount("income")?.let { put("quickEntryIncomeAccount", it) }
            put("hideBalances", loadHideBalances()); put("biometricEnabled", loadBiometricEnabled())
            put("roundUpStep", loadRoundUpStep()); put("roundUpGoalId", loadRoundUpGoalId())
            put("notificationsEnabled", loadNotificationsEnabled()); put("shakeToHide", loadShakeToHide())
            put("screenSecurity", loadScreenSecurity()); put("pushAutoAdd", loadPushAutoAdd())
            put("autoBackupEnabled", loadAutoBackupEnabled())
            put("menu", JSONArray(loadMenu().toList())); put("menuLayoutVersion", 3)
            put("homeBlocks", JSONArray(loadHomeBlocks().toList()))
            put("rates", JSONObject().apply { loadRates().forEach { (k, v) -> put(k, v) } })
            put("ratesTime", loadRatesTime())
        })
        return root.toString(2)
    }
}



