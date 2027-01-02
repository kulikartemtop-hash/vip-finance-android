package com.example.vipfinance

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class VipFinanceDatabase private constructor(context: Context, databaseName: String? = DB_NAME) :
    SQLiteOpenHelper(context.applicationContext, databaseName, null, DB_VERSION) {

    init {
        runCatching { setWriteAheadLoggingEnabled(true) }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS entity_store (
                entity_key TEXT PRIMARY KEY NOT NULL,
                payload TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS tx_records (
                id INTEGER PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                amount REAL NOT NULL,
                income INTEGER NOT NULL,
                account_name TEXT NOT NULL,
                category TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                currency TEXT NOT NULL,
                operation_type TEXT NOT NULL,
                to_account_name TEXT NOT NULL,
                note TEXT NOT NULL,
                repeat_rule TEXT NOT NULL,
                tags TEXT NOT NULL,
                transfer_target_amount REAL,
                recurring_id INTEGER,
                balance_applied INTEGER NOT NULL,
                receipt_uri TEXT NOT NULL,
                roundup_goal_id INTEGER,
                roundup_debit REAL,
                roundup_credit REAL,
                split_total REAL,
                reimbursement_debt_id INTEGER
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tx_timestamp ON tx_records(timestamp DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tx_account ON tx_records(account_name)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tx_category ON tx_records(category)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
        if (oldVersion < 2) {
            val existing = db.rawQuery("PRAGMA table_info(tx_records)", null).use { cursor ->
                buildSet { while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("name"))) }
            }
            if ("roundup_goal_id" !in existing) db.execSQL("ALTER TABLE tx_records ADD COLUMN roundup_goal_id INTEGER")
            if ("roundup_debit" !in existing) db.execSQL("ALTER TABLE tx_records ADD COLUMN roundup_debit REAL")
            if ("roundup_credit" !in existing) db.execSQL("ALTER TABLE tx_records ADD COLUMN roundup_credit REAL")
        }
        if (oldVersion < 3) {
            val existing = db.rawQuery("PRAGMA table_info(tx_records)", null).use { cursor ->
                buildSet { while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("name"))) }
            }
            if ("split_total" !in existing) db.execSQL("ALTER TABLE tx_records ADD COLUMN split_total REAL")
            if ("reimbursement_debt_id" !in existing) db.execSQL("ALTER TABLE tx_records ADD COLUMN reimbursement_debt_id INTEGER")
        }
    }

    /** Both the transaction rows and the account/goal balances commit together. */
    internal fun persistCoreLedger(items: List<Transaction>, entities: Map<String, String>): Boolean = runCatching {
        inWriteTransaction {
            persistTransactionDelta(items)
            entities.forEach { (key, json) -> putEntityJson(key, json, strict = true) }
        }
        true
    }.getOrDefault(false)

    /** Import may call several ordinary writers; an invalid later record rolls back all canonical rows. */
    internal fun <T> inWriteTransaction(block: () -> T): T {
        val database = writableDatabase
        database.beginTransaction()
        try {
            val value = block()
            database.setTransactionSuccessful()
            return value
        } finally { database.endTransaction() }
    }

    fun persistSplitLedger(items: List<Transaction>, accountsJson: String, debtsJson: String): Boolean = runCatching {
        val database = writableDatabase
        database.beginTransaction()
        try {
            replaceAllTransactions(items, strict = true)
            mapOf("accounts" to accountsJson, "debts" to debtsJson).forEach { (key, json) ->
                val values = ContentValues().apply {
                    put("entity_key", key); put("payload", json); put("updated_at", System.currentTimeMillis())
                }
                check(database.insertWithOnConflict("entity_store", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
            }
            database.setTransactionSuccessful()
        } finally { database.endTransaction() }
        true
    }.getOrDefault(false)

    internal fun persistReceiptOnly(receiptsJson: String): Boolean = runCatching {
        val values = ContentValues().apply {
            put("entity_key", "smart_receipts"); put("payload", receiptsJson); put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("entity_store", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L
    }.getOrDefault(false)

    internal fun persistReceiptLedger(items: List<Transaction>, accountsJson: String, receiptsJson: String): Boolean = runCatching {
        val database = writableDatabase
        database.beginTransaction()
        try {
            replaceAllTransactions(items, strict = true)
            mapOf("accounts" to accountsJson, "smart_receipts" to receiptsJson).forEach { (key, json) ->
                val values = ContentValues().apply {
                    put("entity_key", key); put("payload", json); put("updated_at", System.currentTimeMillis())
                }
                check(database.insertWithOnConflict("entity_store", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
            }
            database.setTransactionSuccessful()
        } finally { database.endTransaction() }
        true
    }.getOrDefault(false)

    fun getEntityJson(key: String): String? {
        return runCatching {
            readableDatabase.query(
                "entity_store",
                arrayOf("payload"),
                "entity_key = ?",
                arrayOf(key),
                null, null, null
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    fun putEntityJson(key: String, json: String, strict: Boolean = false) {
        runCatching {
            val db = writableDatabase
            val cv = ContentValues().apply {
                put("entity_key", key)
                put("payload", json)
                put("updated_at", System.currentTimeMillis())
            }
            check(db.insertWithOnConflict("entity_store", null, cv, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
        }.onFailure { if (strict) throw it }
    }

    fun loadAllTransactions(strict: Boolean = false): List<Transaction>? {
        return runCatching {
            val hasRow = readableDatabase.rawQuery("SELECT COUNT(*) FROM entity_store WHERE entity_key = 'tx_migrated'", null).use {
                it.moveToFirst() && it.getInt(0) > 0
            }
            if (!hasRow) return null
            val list = mutableListOf<Transaction>()
            readableDatabase.query(
                "tx_records", null, null, null, null, null, "timestamp DESC"
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        Transaction(
                            id = c.getLong(c.getColumnIndexOrThrow("id")),
                            title = c.getString(c.getColumnIndexOrThrow("title")),
                            amount = c.getDouble(c.getColumnIndexOrThrow("amount")),
                            income = c.getInt(c.getColumnIndexOrThrow("income")) == 1,
                            accountName = c.getString(c.getColumnIndexOrThrow("account_name")),
                            category = c.getString(c.getColumnIndexOrThrow("category")),
                            timestamp = c.getLong(c.getColumnIndexOrThrow("timestamp")),
                            currency = c.getString(c.getColumnIndexOrThrow("currency")),
                            operationType = c.getString(c.getColumnIndexOrThrow("operation_type")),
                            toAccountName = c.getString(c.getColumnIndexOrThrow("to_account_name")),
                            note = c.getString(c.getColumnIndexOrThrow("note")),
                            repeat = c.getString(c.getColumnIndexOrThrow("repeat_rule")),
                            tags = c.getString(c.getColumnIndexOrThrow("tags")),
                            transferTargetAmount = c.getColumnIndexOrThrow("transfer_target_amount").let { idx -> if (c.isNull(idx)) null else c.getDouble(idx) },
                            recurringId = c.getColumnIndexOrThrow("recurring_id").let { idx -> if (c.isNull(idx)) null else c.getLong(idx) },
                            balanceApplied = c.getInt(c.getColumnIndexOrThrow("balance_applied")) == 1,
                            receiptUri = c.getString(c.getColumnIndexOrThrow("receipt_uri")),
                            roundUpGoalId = c.getColumnIndexOrThrow("roundup_goal_id").let { idx -> if (c.isNull(idx)) null else c.getLong(idx) },
                            roundUpDebit = c.getColumnIndexOrThrow("roundup_debit").let { idx -> if (c.isNull(idx)) null else c.getDouble(idx) },
                            roundUpCredit = c.getColumnIndexOrThrow("roundup_credit").let { idx -> if (c.isNull(idx)) null else c.getDouble(idx) },
                            splitTotal = c.getColumnIndexOrThrow("split_total").let { idx -> if (c.isNull(idx)) null else c.getDouble(idx) },
                            reimbursementDebtId = c.getColumnIndexOrThrow("reimbursement_debt_id").let { idx -> if (c.isNull(idx)) null else c.getLong(idx) }
                        )
                    )
                }
            }
            list
        }.getOrElse { if (strict) throw it else null }
    }

    /** The ordinary path updates only touched rows; migration/import still replace the complete table. */
    private fun persistTransactionDelta(items: List<Transaction>) {
        require(items.map { it.id }.distinct().size == items.size)
        val current = loadAllTransactions(strict = true)
        if (current == null) {
            replaceAllTransactions(items, strict = true)
            return
        }
        val database = writableDatabase
        val oldById = current.associateBy { it.id }
        val newIds = items.mapTo(hashSetOf()) { it.id }
        current.filterNot { it.id in newIds }.forEach {
            check(database.delete("tx_records", "id = ?", arrayOf(it.id.toString())) == 1)
        }
        val cv = ContentValues()
        items.filter { oldById[it.id] != it }.forEach { t ->
            populateTransactionValues(cv, t)
            check(database.insertWithOnConflict("tx_records", null, cv, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
        }
    }

    private fun populateTransactionValues(cv: ContentValues, t: Transaction) {
        cv.clear()
        cv.put("id", t.id)
        cv.put("title", t.title)
        cv.put("amount", t.amount)
        cv.put("income", if (t.income) 1 else 0)
        cv.put("account_name", t.accountName)
        cv.put("category", t.category)
        cv.put("timestamp", t.timestamp)
        cv.put("currency", t.currency)
        cv.put("operation_type", t.operationType)
        cv.put("to_account_name", t.toAccountName)
        cv.put("note", t.note)
        cv.put("repeat_rule", t.repeat)
        cv.put("tags", t.tags)
        if (t.transferTargetAmount != null) cv.put("transfer_target_amount", t.transferTargetAmount) else cv.putNull("transfer_target_amount")
        if (t.recurringId != null) cv.put("recurring_id", t.recurringId) else cv.putNull("recurring_id")
        cv.put("balance_applied", if (t.balanceApplied) 1 else 0)
        cv.put("receipt_uri", t.receiptUri)
        if (t.roundUpGoalId != null) cv.put("roundup_goal_id", t.roundUpGoalId) else cv.putNull("roundup_goal_id")
        if (t.roundUpDebit != null) cv.put("roundup_debit", t.roundUpDebit) else cv.putNull("roundup_debit")
        if (t.roundUpCredit != null) cv.put("roundup_credit", t.roundUpCredit) else cv.putNull("roundup_credit")
        if (t.splitTotal != null) cv.put("split_total", t.splitTotal) else cv.putNull("split_total")
        if (t.reimbursementDebtId != null) cv.put("reimbursement_debt_id", t.reimbursementDebtId) else cv.putNull("reimbursement_debt_id")
    }

    fun replaceAllTransactions(items: List<Transaction>, strict: Boolean = false) {
        runCatching {
            val db = writableDatabase
            if (strict) require(items.map { it.id }.distinct().size == items.size)
            db.beginTransaction()
            try {
                db.delete("tx_records", null, null)
                val cv = ContentValues()
                items.forEach { t ->
                    populateTransactionValues(cv, t)
                    check(db.insertWithOnConflict("tx_records", null, cv, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
                }
                val marker = ContentValues().apply {
                    put("entity_key", "tx_migrated")
                    put("payload", "1")
                    put("updated_at", System.currentTimeMillis())
                }
                check(db.insertWithOnConflict("entity_store", null, marker, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }.onFailure { if (strict) throw it }
    }

    fun clearAll() {
        runCatching {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.delete("entity_store", null, null)
                db.delete("tx_records", null, null)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    companion object {
        private const val DB_NAME = "vip_finance_v13.db"
        private const val DB_VERSION = 3

        @Volatile
        private var INSTANCE: VipFinanceDatabase? = null

        // An in-memory database never shares files or records with the private profile.
        internal fun createGuest(context: Context): VipFinanceDatabase = VipFinanceDatabase(context, null)

        fun getInstance(context: Context): VipFinanceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: VipFinanceDatabase(context).also { INSTANCE = it }
            }
        }
    }
}

