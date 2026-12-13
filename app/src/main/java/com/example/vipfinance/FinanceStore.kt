package com.example.vipfinance

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class FinanceStore(context: Context) {
    private val prefs = context.getSharedPreferences("vip_finance", Context.MODE_PRIVATE)

    private fun preserveUnreadableValue(key: String) {
        val raw = prefs.getString(key, null) ?: return
        val recoveryKey = "recovery_$key"
        if (prefs.contains(recoveryKey)) return
        prefs.edit().putString(recoveryKey, raw).apply()
    }

    private inline fun <T> loadList(key: String, crossinline parse: (JSONObject) -> T): List<T> =
        runCatching {
            val raw = prefs.getString(key, "[]") ?: "[]"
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

    fun loadAccounts(): List<Account> = loadList("accounts") { o ->
        Account(o.optString("name"), o.optDouble("balance"), o.optBoolean("hidden"), o.optString("type", "Счёт"), o.optString("currency", "RUB"), o.optString("icon", "account_balance"), o.optString("iconColor", "#5B35F5"))
    }

    fun saveAccounts(items: List<Account>) {
        val a=JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("name",x.name);put("balance",x.balance);put("hidden",x.hidden);put("type",x.type);put("currency",x.currency);put("icon",x.icon);put("iconColor",x.iconColor) }) }
        prefs.edit().putString("accounts",a.toString()).apply()
    }

    fun loadTransactions(): List<Transaction> = loadList("transactions") { o ->
        Transaction(
            id = o.optLong("id"), title = o.optString("title"), amount = o.optDouble("amount"), income = o.optBoolean("income"),
            accountName = o.optString("accountName"), category = o.optString("category", "Без категории"),
            timestamp = o.optLong("timestamp", System.currentTimeMillis()), currency = o.optString("currency", "RUB"),
            operationType = o.optString("operationType", if (o.optBoolean("income")) "income" else "expense"),
            toAccountName = o.optString("toAccountName", ""), note = o.optString("note", ""), repeat = o.optString("repeat", "Не повторять"),
            tags = o.optString("tags", ""),
            transferTargetAmount = if (o.has("transferTargetAmount") && !o.isNull("transferTargetAmount")) o.optDouble("transferTargetAmount") else null,
            recurringId = if (o.has("recurringId") && !o.isNull("recurringId")) o.optLong("recurringId") else null,
            balanceApplied = o.optBoolean("balanceApplied", true)
        )
    }

    fun saveTransactions(items: List<Transaction>) {
        val a=JSONArray()
        items.forEach { x -> a.put(JSONObject().apply { put("id",x.id);put("title",x.title);put("amount",x.amount);put("income",x.income);put("accountName",x.accountName);put("category",x.category);put("timestamp",x.timestamp);put("currency",x.currency);put("operationType",x.operationType);put("toAccountName",x.toAccountName);put("note",x.note);put("repeat",x.repeat);put("tags",x.tags);put("balanceApplied",x.balanceApplied);if(x.transferTargetAmount!=null)put("transferTargetAmount",x.transferTargetAmount);if(x.recurringId!=null)put("recurringId",x.recurringId) }) }
        prefs.edit().putString("transactions",a.toString()).apply()
    }

    fun loadCategories(): List<Category> = loadList("categories") { o ->
        Category(o.optLong("id"), o.optString("name"), o.optString("kind", "expense"), o.optString("icon", "category"), o.optString("color", "#5B35F5"))
    }

    fun saveCategories(items: List<Category>) {
        val a=JSONArray();items.forEach{x->a.put(JSONObject().apply{put("id",x.id);put("name",x.name);put("kind",x.kind);put("icon",x.icon);put("color",x.color)})};prefs.edit().putString("categories",a.toString()).apply()
    }

    fun loadDebts(): List<Debt> = loadList("debts") { o ->
        Debt(o.optLong("id"), o.optString("person"), o.optDouble("amount"), o.optBoolean("mine"), o.optBoolean("interest"), o.optDouble("interestRate", 0.0), o.optString("dueDate"), o.optString("note"), o.optDouble("paid", 0.0))
    }

    fun saveDebts(items: List<Debt>) {
        val a=JSONArray();items.forEach{x->a.put(JSONObject().apply{put("id",x.id);put("person",x.person);put("amount",x.amount);put("mine",x.mine);put("interest",x.interest);put("interestRate",x.interestRate);put("dueDate",x.dueDate);put("note",x.note);put("paid",x.paid)})};prefs.edit().putString("debts",a.toString()).apply()
    }

    fun loadGoals(): List<Goal> = loadList("goals") { o ->
        Goal(o.optLong("id"), o.optString("name"), o.optDouble("target"), o.optDouble("saved"), o.optString("currency", "RUB"), o.optString("deadline"))
    }

    fun saveGoals(items: List<Goal>) {
        val a=JSONArray();items.forEach{x->a.put(JSONObject().apply{put("id",x.id);put("name",x.name);put("target",x.target);put("saved",x.saved);put("currency",x.currency);put("deadline",x.deadline)})};prefs.edit().putString("goals",a.toString()).apply()
    }

    fun loadReminders(): List<Reminder> = loadList("reminders") { o ->
        Reminder(o.optLong("id"), o.optString("title"), o.optDouble("amount"), o.optString("date"), o.optString("repeat", "Один раз"), o.optBoolean("done"))
    }

    fun saveReminders(items: List<Reminder>) {
        val a=JSONArray();items.forEach{x->a.put(JSONObject().apply{put("id",x.id);put("title",x.title);put("amount",x.amount);put("date",x.date);put("repeat",x.repeat);put("done",x.done)})};prefs.edit().putString("reminders",a.toString()).apply()
    }

    fun loadCurrency(): String = prefs.getString("currency","RUB") ?: "RUB"
    fun saveCurrency(v:String)=prefs.edit().putString("currency",v).apply()
    fun loadAutoConversion():Boolean=prefs.getBoolean("auto_conversion",true)
    fun saveAutoConversion(v:Boolean)=prefs.edit().putBoolean("auto_conversion",v).apply()
    fun loadTheme():String=prefs.getString("theme","system") ?: "system"
    fun saveTheme(v:String)=prefs.edit().putString("theme",v).apply()
    private fun ensureUnifiedPaletteMigration() {
        if (!prefs.getBoolean("v12_unified_gold_migrated", false)) {
            prefs.edit()
                .putString("style", "obsidian")
                .putString("bg_style", "gold_glow")
                .putBoolean("v12_unified_gold_migrated", true)
                .apply()
        }
    }
    fun loadStyle():String {
        ensureUnifiedPaletteMigration()
        return when(prefs.getString("style","obsidian") ?: "obsidian"){
            "classic" -> "obsidian"
            "ocean" -> "emerald"
            "graphite" -> "platinum"
            else -> prefs.getString("style","obsidian") ?: "obsidian"
        }
    }
    fun saveStyle(v:String)=prefs.edit().putString("style",v).apply()
    fun loadBackgroundStyle():String {
        ensureUnifiedPaletteMigration()
        return prefs.getString("bg_style","gold_glow") ?: "gold_glow"
    }
    fun saveBackgroundStyle(v:String)=prefs.edit().putString("bg_style",v).apply()
    fun loadHideBalances():Boolean=prefs.getBoolean("hide_balances",false)
    fun saveHideBalances(v:Boolean)=prefs.edit().putBoolean("hide_balances",v).apply()
    fun loadBiometricEnabled():Boolean=prefs.getBoolean("biometric_enabled",false)
    fun saveBiometricEnabled(v:Boolean)=prefs.edit().putBoolean("biometric_enabled",v).apply()
    fun loadRoundUpStep():Int=prefs.getInt("roundup_step",0)
    fun saveRoundUpStep(v:Int)=prefs.edit().putInt("roundup_step",v).apply()
    fun loadRoundUpGoalId():Long=prefs.getLong("roundup_goal_id",0L)
    fun saveRoundUpGoalId(v:Long)=prefs.edit().putLong("roundup_goal_id",v).apply()
    fun loadNotificationsEnabled():Boolean=prefs.getBoolean("notifications_enabled",true)
    fun saveNotificationsEnabled(v:Boolean)=prefs.edit().putBoolean("notifications_enabled",v).apply()

    fun loadSubscriptions(): List<Subscription> = loadList("subscriptions") { o ->
        Subscription(
            id = o.optLong("id", System.currentTimeMillis()),
            name = o.optString("name"),
            amount = o.optDouble("amount"),
            currency = o.optString("currency", "RUB"),
            category = o.optString("category", "Подписки"),
            accountName = o.optString("accountName", ""),
            period = o.optString("period", "Месяц"),
            nextDate = o.optString("nextDate", ""),
            active = o.optBoolean("active", true),
            icon = o.optString("icon", "subscriptions"),
            color = o.optString("color", "#7A68B8")
        )
    }

    fun saveSubscriptions(items: List<Subscription>) {
        val a = JSONArray()
        items.forEach { x ->
            a.put(JSONObject().apply {
                put("id", x.id); put("name", x.name); put("amount", x.amount)
                put("currency", x.currency); put("category", x.category); put("accountName", x.accountName)
                put("period", x.period); put("nextDate", x.nextDate); put("active", x.active)
                put("icon", x.icon); put("color", x.color)
            })
        }
        prefs.edit().putString("subscriptions", a.toString()).apply()
    }

    fun loadTemplates(): List<QuickTemplate> = loadList("quick_templates") { o ->
        QuickTemplate(
            id = o.optLong("id", System.currentTimeMillis()),
            title = o.optString("title"),
            amount = o.optDouble("amount"),
            category = o.optString("category", "Продукты"),
            accountName = o.optString("accountName", ""),
            income = o.optBoolean("income", false),
            currency = o.optString("currency", "RUB")
        )
    }

    fun saveTemplates(items: List<QuickTemplate>) {
        val a = JSONArray()
        items.forEach { x ->
            a.put(JSONObject().apply {
                put("id", x.id); put("title", x.title); put("amount", x.amount)
                put("category", x.category); put("accountName", x.accountName)
                put("income", x.income); put("currency", x.currency)
            })
        }
        prefs.edit().putString("quick_templates", a.toString()).apply()
    }

    fun loadCashbackRules(): List<CashbackRule> = loadList("cashback_rules") { o ->
        CashbackRule(
            id = o.optLong("id", System.currentTimeMillis()),
            accountName = o.optString("accountName"),
            category = o.optString("category"),
            percent = o.optDouble("percent", 1.0)
        )
    }

    fun saveCashbackRules(items: List<CashbackRule>) {
        val a = JSONArray()
        items.forEach { x ->
            a.put(JSONObject().apply {
                put("id", x.id); put("accountName", x.accountName)
                put("category", x.category); put("percent", x.percent)
            })
        }
        prefs.edit().putString("cashback_rules", a.toString()).apply()
    }
    fun loadMenu(): List<String> = runCatching {
        val savedOrder = prefs.getString("menu_order", null)
        if (!savedOrder.isNullOrBlank()) {
            val a = JSONArray(savedOrder)
            buildList { for (i in 0 until a.length()) add(a.getString(i)) }
        } else {
            val old = prefs.getStringSet("menu", null)
            val standardOrder = listOf("Главная", "Операции", "Счета", "Категории", "Бюджеты", "Аналитика", "Календарь", "Конвертер", "Долги", "Цели", "Напоминания", "Чеки", "VIP Центр")
            if (old.isNullOrEmpty()) standardOrder else standardOrder.filter { it in old }
        }
    }.getOrDefault(listOf("Главная", "Операции", "Счета", "Категории", "Бюджеты", "Аналитика", "Календарь", "Конвертер", "Долги", "Цели", "Напоминания", "Чеки", "VIP Центр"))
    fun saveMenu(v: List<String>) {
        val clean = v.distinct()
        prefs.edit()
            .putString("menu_order", JSONArray(clean).toString())
            .putStringSet("menu", clean.toSet())
            .apply()
    }
    fun saveRates(rates:Map<String,Double>){val j=JSONObject();rates.forEach{(k,v)->j.put(k,v)};prefs.edit().putString("rates",j.toString()).putLong("rates_time",System.currentTimeMillis()).apply()}
    fun loadRates(): Map<String, Double> =runCatching{val j=JSONObject(prefs.getString("rates","{}"));buildMap{j.keys().forEach{k->put(k,j.optDouble(k))}}}.getOrDefault(emptyMap())
    fun loadRatesTime():Long=prefs.getLong("rates_time",0L)
    fun loadBudgets(): List<Budget> = loadList("budgets") { o ->
        Budget(o.optLong("id"), o.optString("name"), o.optString("category"), o.optString("accountName"), o.optDouble("limit"), o.optString("currency", "RUB"), o.optString("period", "Месяц"))
    }

    fun saveBudgets(items: List<Budget>) {
        val a=JSONArray();items.forEach{x->a.put(JSONObject().apply{put("id",x.id);put("name",x.name);put("category",x.category);put("accountName",x.accountName);put("limit",x.limit);put("currency",x.currency);put("period",x.period)})};prefs.edit().putString("budgets",a.toString()).apply()
    }

    fun resetAllData() { prefs.edit().clear().commit() }

    fun loadPin(): String = prefs.getString("app_pin", "") ?: ""
    fun hasPin(): Boolean = loadPin().isNotBlank()

    fun verifyPin(candidate: String): Boolean {
        val stored = loadPin()
        if (stored.isBlank()) return true
        if (!stored.startsWith("pbkdf2" + '$')) {
            val matches = MessageDigest.isEqual(stored.toByteArray(), candidate.toByteArray())
            if (matches) savePin(candidate)
            return matches
        }
        val parts = stored.split('$')
        if (parts.size != 4) return false
        val salt = runCatching { parts[2].hexToBytes() }.getOrNull() ?: return false
        val expected = runCatching { parts[3].hexToBytes() }.getOrNull() ?: return false
        return MessageDigest.isEqual(pinHash(candidate, salt, parts[1].toIntOrNull() ?: 120_000), expected)
    }

    fun savePin(v: String) {
        if (v.isBlank()) { prefs.edit().remove("app_pin").apply(); return }
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val hash = pinHash(v, salt, 120_000).joinToString("") { "%02x".format(it) }
        val encoded = listOf("pbkdf2", "120000", salt.joinToString("") { "%02x".format(it) }, hash).joinToString("$" )
        prefs.edit().putString("app_pin", encoded).apply()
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

    fun importBackupJson(json: String): Boolean {
        val before = prefs.all.toMap()
        val result = runCatching {
        val root = JSONObject(json)
        require(root.optString("format") == "VIP Finance backup")
        val a = root.optJSONArray("accounts") ?: JSONArray()
        saveAccounts(buildList { for (i in 0 until a.length()) { val o=a.getJSONObject(i); add(Account(o.optString("name"),o.optDouble("balance"),o.optBoolean("hidden"),o.optString("type","Счёт"),o.optString("currency","RUB"),o.optString("icon","account_balance"),o.optString("iconColor","#5B35F5"))) } })
        val t = root.optJSONArray("transactions") ?: JSONArray()
        saveTransactions(buildList { for (i in 0 until t.length()) { val o=t.getJSONObject(i); add(Transaction(o.optLong("id"),o.optString("title"),o.optDouble("amount"),o.optBoolean("income"),o.optString("accountName"),o.optString("category","Без категории"),o.optLong("timestamp",System.currentTimeMillis()),o.optString("currency","RUB"),o.optString("operationType",if(o.optBoolean("income"))"income" else "expense"),o.optString("toAccountName",""),o.optString("note",""),o.optString("repeat","Не повторять"),o.optString("tags",""),if(o.has("transferTargetAmount")&&!o.isNull("transferTargetAmount"))o.optDouble("transferTargetAmount") else null,if(o.has("recurringId")&&!o.isNull("recurringId"))o.optLong("recurringId") else null,o.optBoolean("balanceApplied",true))) } })
        val c = root.optJSONArray("categories") ?: JSONArray()
        saveCategories(buildList { for (i in 0 until c.length()) { val o=c.getJSONObject(i); add(Category(o.optLong("id"),o.optString("name"),o.optString("kind","expense"),o.optString("icon","category"),o.optString("color","#5B35F5"))) } })
        val b = root.optJSONArray("budgets") ?: JSONArray()
        saveBudgets(buildList { for (i in 0 until b.length()) { val o=b.getJSONObject(i); add(Budget(o.optLong("id"),o.optString("name"),o.optString("category"),o.optString("accountName"),o.optDouble("limit"),o.optString("currency","RUB"),o.optString("period","Месяц"))) } })
        val d = root.optJSONArray("debts") ?: JSONArray()
        saveDebts(buildList { for (i in 0 until d.length()) { val o=d.getJSONObject(i); add(Debt(o.optLong("id"),o.optString("person"),o.optDouble("amount"),o.optBoolean("mine"),o.optBoolean("interest"),o.optDouble("interestRate"),o.optString("dueDate"),o.optString("note"),o.optDouble("paid",0.0))) } })
        val g = root.optJSONArray("goals") ?: JSONArray()
        saveGoals(buildList { for (i in 0 until g.length()) { val o=g.getJSONObject(i); add(Goal(o.optLong("id"),o.optString("name"),o.optDouble("target"),o.optDouble("saved"),o.optString("currency","RUB"),o.optString("deadline"))) } })
        val rr = root.optJSONArray("reminders") ?: JSONArray()
        saveReminders(buildList { for (i in 0 until rr.length()) { val o=rr.getJSONObject(i); add(Reminder(o.optLong("id"),o.optString("title"),o.optDouble("amount"),o.optString("date"),o.optString("repeat","Один раз"),o.optBoolean("done"))) } })
        val qt = root.optJSONArray("quickTemplates")
        if (qt != null) {
            saveTemplates(buildList { for (i in 0 until qt.length()) { val o=qt.getJSONObject(i); add(QuickTemplate(o.optLong("id"),o.optString("title"),o.optDouble("amount"),o.optString("category","Продукты"),o.optString("accountName",""),o.optBoolean("income",false),o.optString("currency","RUB"))) } })
        }
        val subs = root.optJSONArray("subscriptions")
        if (subs != null) {
            saveSubscriptions(buildList { for (i in 0 until subs.length()) { val o=subs.getJSONObject(i); add(Subscription(o.optLong("id"),o.optString("name"),o.optDouble("amount"),o.optString("currency","RUB"),o.optString("category","Подписки"),o.optString("accountName",""),o.optString("period","Месяц"),o.optString("nextDate",""),o.optBoolean("active",true),o.optString("icon","subscriptions"),o.optString("color","#7A68B8"))) } })
        }
        val cb = root.optJSONArray("cashbackRules")
        if (cb != null) {
            saveCashbackRules(buildList { for (i in 0 until cb.length()) { val o=cb.getJSONObject(i); add(CashbackRule(o.optLong("id"),o.optString("accountName"),o.optString("category"),o.optDouble("percent",1.0))) } })
        }
        root.optJSONObject("settings")?.let { q ->
            saveCurrency(q.optString("currency","RUB")); saveAutoConversion(q.optBoolean("autoConversion",true)); saveTheme(q.optString("theme","system")); saveStyle(q.optString("style","obsidian")); saveBackgroundStyle(q.optString("bgStyle","aurora")); saveHideBalances(q.optBoolean("hideBalances",false)); saveBiometricEnabled(q.optBoolean("biometricEnabled",false)); saveRoundUpStep(q.optInt("roundUpStep",0)); saveRoundUpGoalId(q.optLong("roundUpGoalId",0L)); saveNotificationsEnabled(q.optBoolean("notificationsEnabled",true))
            val menuArr=q.optJSONArray("menu"); if(menuArr!=null){ saveMenu(buildList { for(i in 0 until menuArr.length()) add(menuArr.getString(i)) }) }
            val ratesObj=q.optJSONObject("rates"); if(ratesObj!=null){ val map=buildMap<String,Double>{ ratesObj.keys().forEach{ k->put(k,ratesObj.optDouble(k)) } }; saveRates(map) }; if(q.has("ratesTime")) prefs.edit().putLong("rates_time",q.optLong("ratesTime")).apply()
        }
        true
        }
        if (result.isFailure) restorePreferences(before)
        return result.getOrDefault(false)
    }

    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("format", "VIP Finance backup")
        root.put("version", 1)
        fun arr(block: (JSONArray) -> Unit): JSONArray = JSONArray().also(block)

        root.put("accounts", arr { a -> loadAccounts().forEach { x ->
            a.put(JSONObject().apply { put("name",x.name);put("balance",x.balance);put("hidden",x.hidden);put("type",x.type);put("currency",x.currency);put("icon",x.icon);put("iconColor",x.iconColor) })
        }})
        root.put("transactions", arr { a -> loadTransactions().forEach { x ->
            a.put(JSONObject().apply { put("id",x.id);put("title",x.title);put("amount",x.amount);put("income",x.income);put("accountName",x.accountName);put("category",x.category);put("timestamp",x.timestamp);put("currency",x.currency);put("operationType",x.operationType);put("toAccountName",x.toAccountName);put("note",x.note);put("repeat",x.repeat);put("tags",x.tags);put("balanceApplied",x.balanceApplied);if(x.transferTargetAmount!=null)put("transferTargetAmount",x.transferTargetAmount);if(x.recurringId!=null)put("recurringId",x.recurringId) })
        }})
        root.put("categories", arr { a -> loadCategories().forEach { x ->
            a.put(JSONObject().apply { put("id",x.id);put("name",x.name);put("kind",x.kind);put("icon",x.icon);put("color",x.color) })
        }})
        root.put("budgets", arr { a -> loadBudgets().forEach { x ->
            a.put(JSONObject().apply { put("id",x.id);put("name",x.name);put("category",x.category);put("accountName",x.accountName);put("limit",x.limit);put("currency",x.currency);put("period",x.period) })
        }})
        root.put("debts", arr { a -> loadDebts().forEach { x ->
            a.put(JSONObject().apply { put("id",x.id);put("person",x.person);put("amount",x.amount);put("mine",x.mine);put("interest",x.interest);put("interestRate",x.interestRate);put("dueDate",x.dueDate);put("note",x.note);put("paid",x.paid) })
        }})
        root.put("goals", arr { a -> loadGoals().forEach { x ->
            a.put(JSONObject().apply { put("id",x.id);put("name",x.name);put("target",x.target);put("saved",x.saved);put("currency",x.currency);put("deadline",x.deadline) })
        }})
        root.put("reminders", arr { a -> loadReminders().forEach { x ->
            a.put(JSONObject().apply { put("id",x.id);put("title",x.title);put("amount",x.amount);put("date",x.date);put("repeat",x.repeat);put("done",x.done) })
        }})
        root.put("quickTemplates", arr { a -> loadTemplates().forEach { x ->
            a.put(JSONObject().apply { put("id",x.id);put("title",x.title);put("amount",x.amount);put("category",x.category);put("accountName",x.accountName);put("income",x.income);put("currency",x.currency) })
        }})
        root.put("subscriptions", arr { a -> loadSubscriptions().forEach { x ->
            a.put(JSONObject().apply { put("id",x.id);put("name",x.name);put("amount",x.amount);put("currency",x.currency);put("category",x.category);put("accountName",x.accountName);put("period",x.period);put("nextDate",x.nextDate);put("active",x.active);put("icon",x.icon);put("color",x.color) })
        }})
        root.put("cashbackRules", arr { a -> loadCashbackRules().forEach { x ->
            a.put(JSONObject().apply { put("id",x.id);put("accountName",x.accountName);put("category",x.category);put("percent",x.percent) })
        }})
        root.put("settings", JSONObject().apply {
            put("currency", loadCurrency())
            put("autoConversion", loadAutoConversion())
            put("theme", loadTheme())
            put("style", loadStyle())
            put("bgStyle", loadBackgroundStyle())
            put("hideBalances", loadHideBalances())
            put("biometricEnabled", loadBiometricEnabled())
            put("roundUpStep", loadRoundUpStep())
            put("roundUpGoalId", loadRoundUpGoalId())
            put("notificationsEnabled", loadNotificationsEnabled())
            put("menu", JSONArray(loadMenu().toList()))
            put("rates", JSONObject().apply { loadRates().forEach { (k,v) -> put(k,v) } })
            put("ratesTime", loadRatesTime())
        })
        return root.toString(2)
    }


}
