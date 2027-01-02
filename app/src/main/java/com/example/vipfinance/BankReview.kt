package com.example.vipfinance

import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

internal const val BANK_HOUR = 3_600_000L
internal val BANK_WINDOWS = listOf(24, 48, 72)
internal const val BANK_DEFAULT_HOURS = 72

internal data class BankAlert(
    val id: String,
    val bank: String,
    val card: String,
    val title: String,
    val amount: Double?,
    val income: Boolean?,
    val balance: Double?,
    val currency: String,
    val timestamp: Long,
    val source: String,
    val aliases: Set<String> = setOf(id),
    val operationResolved: Boolean = amount == null,
    val balanceResolved: Boolean = balance == null,
    val sources: Set<String> = setOf(source),
    // Operation time is the earliest matched alert; balance belongs to its own observation.
    val balanceObservedAt: Long? = balance?.let { timestamp }
) {
    val pending: Boolean get() = !operationResolved || !balanceResolved
    val balanceTime: Long get() = balanceObservedAt ?: timestamp
}

internal object BankReview {
    private val space = "[\\s\\u00a0\\u202f]"
    private val number = "[+-]?$space*\\d+(?:$space+\\d{3})*(?:[.,]\\d{1,2})?"
    private val units = "(₽|руб(?:лей|ля|ль|\\.)?|RUB|USD|\\$|EUR|€|р\\.?)"
    private val money = Regex("($number)$space*$units", RegexOption.IGNORE_CASE)
    private val balanceLabel = Regex("(?:баланс|остаток|доступно|доступный остаток|доступные средства|available balance|balance)\\s*[:=]?\\s*", RegexOption.IGNORE_CASE)
    private val cardLabel = Regex("(?iu)(?:(?:карт[аыуе]?|card|сч[её]т|мир|mir|visa|mastercard)\\s*(?:[№:*xх•·-]+\\s*)*|[*xх•·]{2,}\\s*)(\\d{4})(?!\\d)")
    private val incomeWords = Regex("(?iu)(?:зачисл|пополн|поступлен|перевод от|возврат|к[эе]шб[эе]к|cashback|credit|refund)")
    private val expenseWords = Regex("(?iu)(?:покупк|оплат|списан|сняти[ея]|выдач[ааи]|перевод (?:на|по|в)|плат[её]ж|purchase|payment|debit|расход)")
    private val sensitive = Regex("(?iu)(?:код(?:\\s|:|\\d)|парол|otp|cvv|cvc|никому не|одноразов|подтвердите|подтверждени[ея]|кодовое слово|пин-код|pin code|промокод)")
    private val unsuccessful = Regex("(?iu)(?:отказ|отклон|не (?:прош[её]л|выполн|удал[ао]сь|оплачен)|отмен[аено]|недостаточно|неуспеш|не удалось|заблокирован)")

    internal fun hash(text: String): String = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    private fun norm(s: String) = s.lowercase(Locale.ROOT).replace('ё','е').replace(Regex("[^а-яa-z0-9]"), "")
    private fun value(s: String) = s.replace(Regex(space), "").replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && abs(it) <= 1e13 }
    private fun currency(s: String) = when (s.uppercase(Locale.ROOT)) {
        "$", "USD" -> "USD"
        "€", "EUR" -> "EUR"
        else -> "RUB"
    }

    fun smsBank(sender: String): String? = when (norm(sender)) {
        "900", "sber", "sberbank", "сбер", "сбербанк" -> "Сбер"
        "tbank", "тинькофф", "tinkoff", "тбанк", "tinkoffbank" -> "Т-Банк"
        "vtb", "vtb24", "втб" -> "ВТБ"
        "alfabank", "alfa", "альфабанк", "альфа" -> "Альфа-Банк"
        "ozonbank", "озонбанк" -> "Озон Банк"
        "raiffeisen", "raif", "райффайзен" -> "Райффайзен"
        "gazprombank", "gpb", "газпромбанк" -> "Газпромбанк"
        "yandexbank", "yandexpay", "яндекспэй" -> "Яндекс Пэй"
        "ofdru", "ofd", "taxcom", "такском", "platformaofd", "платформаофд", "firstofd", "1ofd" -> "Электронный чек"
        else -> null
    }

    fun parse(bank: String, text: String, at: Long, source: String, sourceKey: String): BankAlert? {
        if (text.isBlank() || sensitive.containsMatchIn(text) || unsuccessful.containsMatchIn(text)) return null
        val card = cardLabel.find(text)?.groupValues?.get(1).orEmpty()
        val clean = cardLabel.replace(text, " ")
        val balLabel = balanceLabel.find(clean)
        val balMatch = balLabel?.let { money.find(clean, it.range.last + 1) }
            ?.takeIf { it.range.first - balLabel!!.range.last <= 12 }
        val bankBalance = balMatch?.groupValues?.get(1)?.let(::value)
        val transactionText = if (balLabel != null && balMatch != null) clean.substring(0, balLabel.range.first) else clean
        val candidate = money.find(transactionText)
        val rawAmount = candidate?.groupValues?.get(1)?.let(::value)
        val receipt = bank == "Электронный чек" && Regex("(?iu)(кассовый чек|электронный чек|чек прихода|чек покупки|итого к оплате)").containsMatchIn(transactionText)
        val hasIncome = incomeWords.containsMatchIn(transactionText)
        val hasExpense = expenseWords.containsMatchIn(transactionText) || receipt
        val direction = when {
            Regex("(?iu)возврат|refund").containsMatchIn(transactionText) -> true
            hasIncome && !hasExpense -> true
            hasExpense && !hasIncome -> false
            hasIncome && hasExpense -> null
            rawAmount != null && candidate!!.groupValues[1].trimStart().startsWith("+") -> true
            rawAmount != null && candidate!!.groupValues[1].trimStart().startsWith("-") -> false
            else -> null
        }
        val amount = rawAmount?.let(::abs)?.takeIf { it > 0 && direction != null }
        val curr = candidate?.takeIf { amount != null }?.let { currency(it.groupValues[2]) }
            ?: balMatch?.let { currency(it.groupValues[2]) } ?: return null
        val balance = bankBalance?.takeIf { balMatch != null && currency(balMatch.groupValues[2]) == curr && bank != "Электронный чек" }
        if (amount == null && balance == null) return null
        // Store only a short normalized merchant, never the raw message, link, card or authentication code.
        val merchant = if (candidate != null && amount != null) {
            transactionText.substring(candidate.range.last + 1)
                .replace(Regex("(?iu)^(?:\\s|[.,;:—-]|(?:в|at)\\b)+"), "")
                .split(Regex("(?iu)[\\n;]|(?:\\s+(?:карта|card|счет|счёт|баланс|остаток|доступно)\\b)|https?://"))[0]
                .replace(Regex("\\d{4,}"), "").trim().take(45)
                .takeIf { it.any(Char::isLetter) && it.length >= 2 && !sensitive.containsMatchIn(it) }
        } else null
        val title = when {
            Regex("(?iu)перевод").containsMatchIn(transactionText) -> if (merchant == null) "Перевод" else "Перевод: $merchant"
            merchant != null -> merchant
            receipt -> "Электронный чек"
            amount == null -> "Остаток по уведомлению"
            direction == true -> "Поступление"
            else -> "Покупка"
        }
        val id = hash("$source|$sourceKey|$at|$bank|$text").take(40)
        return BankAlert(id, bank, card, title, amount, direction, balance, curr, at, source)
    }

    fun suggestedAccount(a: BankAlert, accounts: List<Account>): Account? {
        if (a.card.isBlank() || a.bank == "Электронный чек") return null
        val aliases = when (a.bank) {
            "Сбер" -> listOf("сбер", "sber")
            "Т-Банк" -> listOf("тбанк", "tbank", "тиньк", "tinkoff")
            "ВТБ" -> listOf("втб", "vtb")
            "Альфа-Банк" -> listOf("альфа", "alfa")
            else -> listOf(norm(a.bank))
        }
        return accounts.singleOrNull { !it.hidden && it.currency == a.currency && it.name.trim().endsWith(a.card) && aliases.any { bank -> norm(it.name).contains(bank) } }
    }

    fun similarTransactions(a: BankAlert, account: Account, transactions: List<Transaction>): List<Transaction> {
        val amount = a.amount ?: return emptyList()
        return transactions.filter { it.accountName == account.name && it.currency == a.currency &&
            (it.operationType != "transfer" || it.reimbursementDebtId != null) && it.income == a.income && abs((it.splitTotal ?: it.amount) - amount) < 0.005 &&
            abs(it.timestamp - a.timestamp) <= 2 * BANK_HOUR
        }.sortedBy { abs(it.timestamp - a.timestamp) }
    }

    fun crossSourceMatch(a: BankAlert, b: BankAlert): Boolean {
        // Only link separate sources with strong evidence. Equal purchases within the same source remain separate.
        if (a.sources.intersect(b.sources).isNotEmpty() || a.bank != b.bank || a.card.isBlank() || a.card != b.card ||
            a.currency != b.currency || a.amount == null || b.amount == null || a.income != b.income ||
            abs(a.amount - b.amount) >= 0.005 || abs(a.timestamp - b.timestamp) > 120_000) return false
        // A conflicting known balance is positive evidence of separate transactions,
        // even for the same merchant, card and amount.
        if (a.balance != null && b.balance != null) return abs(a.balance - b.balance) < 0.005
        val sameMerchant = norm(a.title) == norm(b.title) && a.title !in listOf("Покупка", "Поступление", "Перевод", "Электронный чек")
        return sameMerchant
    }

    fun merge(previous: List<BankAlert>, new: BankAlert): List<BankAlert> {
        if (previous.any { new.id in it.aliases }) return previous
        val matches = previous.filter { crossSourceMatch(it, new) }
        if (matches.size != 1) return previous + new
        val old = matches.single()
        val useNewBalance = new.balance != null && (old.balance == null || new.balanceTime >= old.balanceTime)
        val updatedBalance = if (useNewBalance) new.balance else old.balance
        return previous.map {
            if (it.id != old.id) it else old.copy(
                aliases = old.aliases + new.aliases,
                operationResolved = old.operationResolved || new.operationResolved,
                sources = old.sources + new.sources,
                balance = updatedBalance,
                balanceObservedAt = if (useNewBalance) new.balanceTime else old.balanceObservedAt,
                balanceResolved = updatedBalance == null ||
                    (old.balanceResolved && old.balance != null && abs(updatedBalance - old.balance) < 0.005) ||
                    (new.balanceResolved && new.balance != null && abs(updatedBalance - new.balance) < 0.005),
                timestamp = minOf(old.timestamp, new.timestamp)
            )
        }
    }

    fun visible(alerts: List<BankAlert>, now: Long, hours: Int): List<BankAlert> {
        val cutoff = now - hours * BANK_HOUR
        val window = cutoff..(now + 60_000)
        val recent = alerts.map { a ->
            a.copy(
                operationResolved = a.operationResolved || a.timestamp !in window,
                balanceResolved = a.balanceResolved || a.balanceTime !in window
            )
        }.filter { it.timestamp in window || (it.balance != null && it.balanceTime in window) }
        val latest = recent.filter { it.balance != null && it.balanceTime in window && it.card.isNotBlank() }
            .groupBy { Triple(it.bank, it.card, it.currency) }
            .mapValues { (_, group) -> group.maxByOrNull { it.balanceTime }!!.id }
        return recent.map { a ->
            if (a.card.isNotBlank() && a.balance != null && latest[Triple(a.bank, a.card, a.currency)] != a.id) a.copy(balanceResolved = true) else a
        }.filter { it.pending }.sortedBy { if (!it.operationResolved) it.timestamp else it.balanceTime }
    }
}
