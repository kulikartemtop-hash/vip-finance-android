package com.example.vipfinance

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow

data class VoiceParsedDraft(
    val transaction: Transaction,
    val confidence: Int, // 0..100
    val dateLabel: String,
    val rawClause: String
)

object VoiceTransactionParser {

    private val splitConnectors = Regex(
        """\s*(?:(?<!\d),|,(?!\d)|;|\bи\s+ещ[её]\b|\bа\s+также\b|\bа\s+ещ[её]\b|\bплюс\b|\bпотом\b|\bзатем\b)\s*""",
        RegexOption.IGNORE_CASE
    )

    // Russian speech recognition may insert a period, comma, or non-breaking
    // space as a thousands separator. Match groups of exactly three digits,
    // never the 1–2 decimal digits used for real kopecks.
    private val groupedAmount = Regex(
        """(?<![\d.,])([1-9]\d{0,2}(?:[ .,\u00A0\u202F]\d{3})+)([.,]\d{1,2})?(?!\d|[.,]\d)"""
    )
    private val plainAmount = Regex("""(?<![\d.,])\d+(?:[.,]\d{1,2})?(?!\d|[.,]\d)""")

    fun normalizeRecognizedAmounts(text: String): String = groupedAmount.replace(text) { match ->
        val whole = match.groupValues[1].filter { it.isDigit() }
        val fractional = match.groupValues[2].replace('.', ',')
        whole + fractional
    }

    private val transferKeywords = listOf(
        "перевел", "перевела", "перевести", "перевод", "перекинул", "перекинула",
        "скинул на", "скинула на", "перебросил", "перебросила",
        "снял", "сняла", "обналичил", "обналичила",
        "положил на", "положила на", "внес на", "внесла на", "пополнил карту", "пополнил счет"
    )

    private val incomeKeywords = listOf(
        "получил", "получила", "получено", "заработал", "заработала", "пришла", "пришло", "пришли",
        "зарплата", "зарплату", "зп", "аванс", "премия", "премию", "бонус",
        "доход", "поступил", "поступила", "поступление", "начислили", "начислил",
        "кэшбэк", "кешбек", "кэшбек", "вернули", "возврат", "рефанд",
        "продал", "продала", "фриланс", "подработка", "подработку",
        "подарили", "подарок", "дивиденды", "проценты по вкладу", "выручка", "прибыль"
    )

    private val expenseKeywords = listOf(
        "потратил", "потратила", "потратить", "потрачено", "купил", "купила",
        "оплатил", "оплатила", "заплатил", "заплатила", "расход", "покупка",
        "отдал", "отдала", "списали", "списалось", "поел", "поела", "попил", "попила",
        "заправил", "заправился", "заправилась", "сходил", "сходила", "заказал", "заказала", "взял", "взяла"
    )

    private val merchantToCategory = linkedMapOf(
        // Продукты
        "пятерочк" to "Продукты", "магнит" to "Продукты", "перекрест" to "Продукты",
        "вкусвилл" to "Продукты", "лент" to "Продукты", "дикси" to "Продукты",
        "ашан" to "Продукты", "окей" to "Продукты", "метро кэш" to "Продукты",
        "красное и белое" to "Продукты", "кб" to "Продукты", "самокат" to "Продукты",
        "лавк" to "Продукты", "продукт" to "Продукты", "супермаркет" to "Продукты",
        "магазин" to "Продукты", "еда" to "Продукты", "еду" to "Продукты",
        "молок" to "Продукты", "хлеб" to "Продукты", "мяс" to "Продукты", "овощ" to "Продукты", "фрукт" to "Продукты",

        // Топливо
        "бензин" to "Топливо", "дизел" to "Топливо", "солярк" to "Топливо", "топлив" to "Топливо",
        "заправ" to "Топливо", "азс" to "Топливо", "лукойл" to "Топливо", "газпромнефт" to "Топливо",
        "роснефт" to "Топливо", "татнефт" to "Топливо", "шелл" to "Топливо", "газ на авто" to "Топливо",

        // Автомобиль и ремонт
        "мойк" to "Автомобиль", "автомойк" to "Автомобиль", "шиномонтаж" to "Автомобиль",
        "парковк" to "Автомобиль", "стоянк" to "Автомобиль", "осаго" to "Автомобиль",
        "каско" to "Автомобиль", "штраф" to "Налоги и комиссии", "гибдд" to "Налоги и комиссии",
        "автосервис" to "Ремонт", "сервис" to "Ремонт", "запчаст" to "Ремонт",
        "масло в машин" to "Автомобиль", "ремонт авто" to "Ремонт", "ремонт машин" to "Ремонт", "ремонт" to "Ремонт",

        // Рестораны и кафе
        "кофе" to "Рестораны и кафе", "кофейн" to "Рестораны и кафе", "капучино" to "Рестораны и кафе",
        "латте" to "Рестораны и кафе", "раф" to "Рестораны и кафе", "кафе" to "Рестораны и кафе",
        "ресторан" to "Рестораны и кафе", "кфс" to "Рестораны и кафе", "kfc" to "Рестораны и кафе",
        "бургер" to "Рестораны и кафе", "вкусно и точк" to "Рестораны и кафе", "макдак" to "Рестораны и кафе",
        "додо" to "Рестораны и кафе", "пицц" to "Рестораны и кафе", "суши" to "Рестораны и кафе",
        "ролл" to "Рестораны и кафе", "шаурм" to "Рестораны и кафе", "шаверм" to "Рестораны и кафе",
        "столов" to "Рестораны и кафе", "обед" to "Рестораны и кафе", "ужин" to "Рестораны и кафе",
        "завтрак" to "Рестораны и кафе", "бар" to "Рестораны и кафе", "кальян" to "Рестораны и кафе",
        "доставка еды" to "Рестораны и кафе",

        // Транспорт
        "такси" to "Транспорт", "яндекс такси" to "Транспорт", "убер" to "Транспорт",
        "метро" to "Транспорт", "автобус" to "Транспорт", "троллейбус" to "Транспорт",
        "трамвай" to "Транспорт", "маршрутк" to "Транспорт", "проезд" to "Транспорт",
        "электричк" to "Транспорт", "каршеринг" to "Транспорт", "поезд" to "Путешествия",
        "самолет" to "Путешествия", "авиабилет" to "Путешествия", "отел" to "Путешествия", "гостиниц" to "Путешествия",

        // Покупки и одежда
        "вайлдберриз" to "Покупки", "wildberries" to "Покупки", "вб" to "Покупки",
        "озон" to "Покупки", "ozon" to "Покупки", "яндекс маркет" to "Покупки", "маркетплейс" to "Покупки",
        "днс" to "Покупки", "dns" to "Покупки", "мвидео" to "Покупки", "эльдорадо" to "Покупки",
        "одежд" to "Одежда и обувь", "обув" to "Одежда и обувь", "кроссовк" to "Одежда и обувь",
        "куртк" to "Одежда и обувь", "джинс" to "Одежда и обувь", "футболк" to "Одежда и обувь",
        "цветы" to "Покупки", "букет" to "Покупки", "барбер" to "Покупки", "стрижк" to "Покупки", "парикмахер" to "Покупки",

        // Здоровье и спорт
        "аптек" to "Здоровье", "лекарств" to "Здоровье", "таблетк" to "Здоровье",
        "врач" to "Здоровье", "стоматолог" to "Здоровье", "зубн" to "Здоровье",
        "клиник" to "Здоровье", "анализ" to "Здоровье", "больниц" to "Здоровье", "витамин" to "Здоровье",
        "спортзал" to "Спорт", "фитнес" to "Спорт", "зал" to "Спорт", "бассейн" to "Спорт", "тренировк" to "Спорт",

        // Жильё, связь, подписки
        "квартир" to "Жильё", "аренд" to "Жильё", "коммунал" to "Жильё", "жкх" to "Жильё",
        "квартплат" to "Жильё", "электричеств" to "Жильё", "свет" to "Жильё", "вода" to "Жильё",
        "интернет" to "Связь", "телефон" to "Связь", "связ" to "Связь", "мтс" to "Связь",
        "билайн" to "Связь", "мегафон" to "Связь", "теле2" to "Связь", "ростелеком" to "Связь",
        "подписк" to "Подписки", "яндекс плюс" to "Подписки", "телеграм" to "Подписки",
        "впн" to "Подписки", "vpn" to "Подписки", "спотифай" to "Подписки", "кинопоиск" to "Подписки", "ютуб" to "Подписки",

        // Развлечения, животные, образование, кредиты
        "кино" to "Развлечения", "театр" to "Развлечения", "концерт" to "Развлечения",
        "бильярд" to "Развлечения", "боулинг" to "Развлечения", "игр" to "Развлечения", "стим" to "Развлечения",
        "корм" to "Домашние животные", "ветеринар" to "Домашние животные", "кот" to "Домашние животные", "собак" to "Домашние животные",
        "курс" to "Образование", "учеб" to "Образование", "репетитор" to "Образование", "книг" to "Образование",
        "кредит" to "Кредиты", "ипотек" to "Кредиты", "налог" to "Налоги и комиссии", "комисс" to "Налоги и комиссии",

        // Доходы
        "зарплат" to "Зарплата", "зп" to "Зарплата", "аванс" to "Зарплата", "оклад" to "Зарплата",
        "преми" to "Премия", "бонус" to "Премия",
        "подработк" to "Подработка", "фриланс" to "Подработка", "халтур" to "Подработка",
        "бизнес" to "Бизнес", "выручк" to "Бизнес", "прибыл" to "Бизнес",
        "инвестиц" to "Инвестиции", "дивиденд" to "Инвестиции", "акци" to "Инвестиции",
        "вклад" to "Проценты по вкладам", "депозит" to "Проценты по вкладам",
        "кэшбэк" to "Кэшбэк", "кешбек" to "Кэшбэк", "кэшбек" to "Кэшбэк",
        "подар" to "Подарки", "возврат" to "Возврат средств", "вернули" to "Возврат средств",
        "продал" to "Продажа вещей", "авито" to "Продажа вещей"
    )

    private val bankNicknames = mapOf(
        "тиньк" to listOf("тинькофф", "тиньков", "тинька", "т-банк", "тбанк", "tinkoff", "t-bank"),
        "налич" to listOf("наличк", "наличн", "кэш", "кеш", "налом", "нал", "cash"),
        "сбер" to listOf("сбербанк", "сбера", "сберу", "sber"),
        "альф" to listOf("альфа", "альфы", "альфабанк", "alfa"),
        "втб" to listOf("втб", "vtb"),
        "озон" to listOf("озон банк", "озон карта", "ozon"),
        "яндекс" to listOf("яндекс пэй", "яндекс банк", "yandex"),
        "райф" to listOf("райффайзен", "райф", "raiffeisen"),
        "газпром" to listOf("газпромбанк", "газпром")
    )

    fun chooseBestCandidate(
        candidates: List<String>,
        accounts: List<Account>,
        categories: List<Category>,
        now: Long = System.currentTimeMillis()
    ): Pair<String, List<VoiceParsedDraft>> {
        if (candidates.isEmpty()) return "" to emptyList()
        var bestText = normalizeRecognizedAmounts(candidates.first().trim())
        var bestDrafts = parseAll(bestText, accounts, categories, now)
        var bestScore = scoreHypothesis(bestText, bestDrafts)

        candidates.drop(1).forEach { raw ->
            val trimmed = normalizeRecognizedAmounts(raw.trim())
            if (trimmed.isBlank()) return@forEach
            val drafts = parseAll(trimmed, accounts, categories, now)
            val score = scoreHypothesis(trimmed, drafts)
            if (score > bestScore) {
                bestScore = score
                bestText = trimmed
                bestDrafts = drafts
            }
        }
        return bestText to bestDrafts
    }

    private fun scoreHypothesis(text: String, drafts: List<VoiceParsedDraft>): Int {
        var score = drafts.sumOf { it.confidence }
        if (drafts.isNotEmpty()) score += 40
        if (Regex("""\d""").containsMatchIn(text)) score += 10
        return score
    }

    fun parseAll(
        text: String,
        accounts: List<Account>,
        categories: List<Category>,
        now: Long = System.currentTimeMillis()
    ): List<VoiceParsedDraft> {
        val cleaned = normalizeRecognizedAmounts(text.trim())
        if (cleaned.isBlank()) return emptyList()

        // Try splitting into multiple chained operations ONLY if each clause yields a valid amount
        val rawParts = cleaned.split(splitConnectors).map { it.trim() }.filter { it.length >= 3 }
        if (rawParts.size > 1) {
            val parsedParts = rawParts.mapIndexedNotNull { idx, part ->
                parseSingle(part, accounts, categories, now + idx)
            }
            if (parsedParts.size >= 2) return parsedParts
        }
        return listOfNotNull(parseSingle(cleaned, accounts, categories, now))
    }

    fun parseSingle(
        rawText: String,
        accounts: List<Account>,
        categories: List<Category>,
        now: Long = System.currentTimeMillis()
    ): VoiceParsedDraft? {
        if (rawText.isBlank()) return null
        val normalized = normalizeRecognizedAmounts(rawText).lowercase(Locale.getDefault())
            .replace('ё', 'е')
            .replace(Regex("""\s+"""), " ")
            .trim()

        val amount = extractSmartAmount(normalized) ?: return null
        if (!amount.isFinite() || amount <= 0.0) return null

        val (timestamp, dateLabel) = extractDate(normalized, now)
        val currencyOverride = extractCurrency(normalized)

        val visibleAccounts = accounts.filter { !it.hidden }.ifEmpty { accounts }
        if (visibleAccounts.isEmpty()) return null

        // Determine operation type: transfer vs income vs expense
        val isTransferVerb = transferKeywords.any { normalized.contains(it) }
        val isCashWithdrawal = listOf("снял", "сняла", "обналичил", "обналичила").any { normalized.contains(it) }
        val isCashDeposit = listOf("положил на", "положила на", "внес на", "внесла на").any { normalized.contains(it) }
        val (sourceAcc, targetAcc) = resolveAccounts(normalized, visibleAccounts, isTransferVerb, isCashWithdrawal, isCashDeposit)

        val isTransfer = isTransferVerb && targetAcc != null && sourceAcc.name != targetAcc.name
        val hasIncomeWord = incomeKeywords.any { normalized.contains(it) }
        val hasExpenseWord = expenseKeywords.any { normalized.contains(it) }
        val isIncome = !isTransfer && hasIncomeWord && !hasExpenseWord

        val resolvedCategory = if (isTransfer) {
            "Перевод"
        } else {
            resolveCategory(normalized, categories, isIncome)
        }

        val cleanTitle = buildCleanTitle(
            normalized = normalized,
            category = resolvedCategory,
            sourceAccount = sourceAcc,
            targetAccount = targetAcc,
            isTransfer = isTransfer,
            isIncome = isIncome
        )

        var confidence = 55
        if (amount > 0.0) confidence += 15
        if (resolvedCategory != "Другое" && resolvedCategory != "Прочие доходы") confidence += 15
        if (explicitAccountMentioned(normalized, sourceAcc)) confidence += 10
        if (isTransfer && targetAcc != null) confidence += 5
        confidence = confidence.coerceIn(40, 99)

        val tx = Transaction(
            id = timestamp,
            title = cleanTitle,
            amount = amount,
            income = isIncome,
            accountName = sourceAcc.name,
            category = resolvedCategory,
            timestamp = timestamp,
            currency = currencyOverride ?: sourceAcc.currency,
            operationType = when {
                isTransfer -> "transfer"
                isIncome -> "income"
                else -> "expense"
            },
            toAccountName = if (isTransfer) targetAcc?.name.orEmpty() else ""
        )

        return VoiceParsedDraft(
            transaction = tx,
            confidence = confidence,
            dateLabel = dateLabel,
            rawClause = rawText.trim()
        )
    }

    private fun extractDate(text: String, now: Long): Pair<Long, String> {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        return when {
            text.contains("позавчера") -> {
                cal.add(Calendar.DAY_OF_YEAR, -2)
                cal.timeInMillis to "Позавчера"
            }
            text.contains("вчера") -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.timeInMillis to "Вчера"
            }
            text.contains("на прошлой неделе") -> {
                cal.add(Calendar.DAY_OF_YEAR, -7)
                cal.timeInMillis to "Неделю назад"
            }
            else -> now to "Сегодня"
        }
    }

    private fun extractCurrency(text: String): String? = when {
        Regex("""\b(доллар\w*|бакс\w*|usd|\$)\b""").containsMatchIn(text) -> "USD"
        Regex("""\b(евро|eur|€)\b""").containsMatchIn(text) -> "EUR"
        Regex("""\b(фунт\w*|gbp|£)\b""").containsMatchIn(text) -> "GBP"
        Regex("""\b(юан\w*|cny)\b""").containsMatchIn(text) -> "CNY"
        else -> null
    }

    private fun explicitAccountMentioned(text: String, account: Account): Boolean {
        return matchAccountInSegment(text, listOf(account)) != null
    }

    private fun resolveAccounts(
        text: String,
        accounts: List<Account>,
        isTransferVerb: Boolean,
        isCashWithdrawal: Boolean,
        isCashDeposit: Boolean
    ): Pair<Account, Account?> {
        val defaultAcc = accounts.first()
        val cashAcc = accounts.firstOrNull { a ->
            val l = a.name.lowercase(Locale.getDefault())
            val t = a.type.lowercase(Locale.getDefault())
            t.contains("налич") || l.contains("налич") || l.contains("кэш") || l.contains("кеш")
        }

        if (isTransferVerb) {
            // Try splitting by " на " / " в " to separate source from destination
            val toRegex = Regex("""\b(?:на|в|во)\s+(.+)$""")
            val fromRegex = Regex("""\b(?:с|со|из)\s+(.+?)(?=\s+\b(?:на|в|во)\b|$)""")

            val fromSeg = fromRegex.find(text)?.groupValues?.getOrNull(1).orEmpty()
            val toSeg = toRegex.find(text)?.groupValues?.getOrNull(1).orEmpty()

            var src = matchAccountInSegment(fromSeg, accounts)
            var dst = matchAccountInSegment(toSeg, accounts.filter { it.name != src?.name })

            if (isCashWithdrawal) {
                src = src ?: matchAccountInSegment(text, accounts.filter { it.name != cashAcc?.name }) ?: defaultAcc
                dst = dst ?: cashAcc
            } else if (isCashDeposit) {
                dst = dst ?: matchAccountInSegment(text, accounts.filter { it.name != cashAcc?.name })
                src = src ?: cashAcc ?: defaultAcc
            } else {
                // Find all mentioned accounts ordered by appearance in text
                val ordered = findAllMentionedAccounts(text, accounts)
                if (src == null && ordered.isNotEmpty()) src = ordered.first()
                if (dst == null && ordered.size >= 2) dst = ordered.firstOrNull { it.name != src?.name }
            }
            return (src ?: defaultAcc) to dst
        }

        val matched = matchAccountInSegment(text, accounts)
        if (matched != null) return matched to null

        val wantsCard = listOf("карты", "карту", "картой", "карта").any { text.contains(it) }
        val wantsCash = listOf("налич", "кэш", "кеш", "налом").any { text.contains(it) }
        val wantsAcc = listOf("счета", "счет", "со счета").any { text.contains(it) }

        val byType = when {
            wantsCash -> cashAcc
            wantsCard -> accounts.firstOrNull { it.type.contains("карт", true) }
            wantsAcc -> accounts.firstOrNull { it.type.contains("сч", true) }
            else -> null
        }
        return (byType ?: defaultAcc) to null
    }

    private fun findAllMentionedAccounts(text: String, accounts: List<Account>): List<Account> {
        val hits = mutableListOf<Pair<Int, Account>>()
        accounts.forEach { acc ->
            val pos = findAccountPosition(text, acc)
            if (pos >= 0) hits.add(pos to acc)
        }
        return hits.sortedBy { it.first }.map { it.second }.distinctBy { it.name }
    }

    private fun matchAccountInSegment(segment: String, accounts: List<Account>): Account? {
        if (segment.isBlank()) return null
        // 1. Exact or nickname stem match (longest name first)
        accounts.sortedByDescending { it.name.length }.forEach { acc ->
            if (findAccountPosition(segment, acc) >= 0) return acc
        }
        // 2. Fuzzy Levenshtein match against words in segment
        val words = segment.split(Regex("""[^а-яa-z0-9]+""")).filter { it.length >= 4 }
        var bestAcc: Account? = null
        var bestDist = Int.MAX_VALUE
        for (acc in accounts) {
            val accClean = acc.name.lowercase(Locale.getDefault()).replace('ё', 'е').trim()
            if (accClean.length < 4) continue
            val stem = accClean.take(min(6, accClean.length))
            for (w in words) {
                val wStem = w.take(min(6, w.length))
                val dist = levenshtein(stem, wStem)
                if (dist <= 2 && dist < bestDist) {
                    bestDist = dist
                    bestAcc = acc
                }
            }
        }
        return bestAcc
    }

    private fun findAccountPosition(text: String, acc: Account): Int {
        val accLow = acc.name.lowercase(Locale.getDefault()).replace('ё', 'е').trim()
        if (accLow.length >= 2) {
            val idx = text.indexOf(accLow)
            if (idx >= 0) return idx
        }
        if (accLow.length >= 5) {
            val stem = accLow.dropLast(1)
            val idx = text.indexOf(stem)
            if (idx >= 0) return idx
            val shortStem = accLow.take(5)
            val idx2 = text.indexOf(shortStem)
            if (idx2 >= 0) return idx2
        }
        bankNicknames.forEach { (key, aliases) ->
            if (accLow.contains(key)) {
                aliases.forEach { alias ->
                    val idx = text.indexOf(alias)
                    if (idx >= 0) return idx
                }
            }
        }
        return -1
    }

    private fun resolveCategory(text: String, categories: List<Category>, isIncome: Boolean): String {
        val targetKind = if (isIncome) "income" else "expense"
        val kindCats = categories.filter { it.kind == targetKind }
        val pool = kindCats.ifEmpty { categories }

        // 1. Check rich merchant / keyword dictionary
        for ((keyword, targetCatName) in merchantToCategory) {
            val matched = if (keyword.length <= 2) {
                Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(text)
            } else {
                text.contains(keyword)
            }
            if (matched) {
                pool.firstOrNull { it.name.replace('ё', 'е').equals(targetCatName.replace('ё', 'е'), true) }?.let { return it.name }
                categories.firstOrNull { it.name.replace('ё', 'е').equals(targetCatName.replace('ё', 'е'), true) }?.let { return it.name }
                pool.firstOrNull {
                    val cn = it.name.replace('ё', 'е').lowercase(Locale.getDefault())
                    val tn = targetCatName.replace('ё', 'е').lowercase(Locale.getDefault())
                    cn.contains(tn) || tn.contains(cn)
                }?.let { return it.name }
            }
        }

        // 2. Direct match against user's custom category names (and stems)
        pool.sortedByDescending { it.name.length }.firstOrNull { cat ->
            val low = cat.name.lowercase(Locale.getDefault()).replace('ё', 'е')
            text.contains(low) || (low.length >= 5 && text.contains(low.dropLast(1)))
        }?.let { return it.name }

        // 3. Sensible fallback
        return if (isIncome) {
            pool.firstOrNull { it.name.equals("Прочие доходы", true) }?.name
                ?: pool.firstOrNull()?.name ?: "Доход"
        } else {
            pool.firstOrNull { it.name.equals("Другое", true) }?.name
                ?: pool.firstOrNull()?.name ?: "Другое"
        }
    }

    private fun buildCleanTitle(
        normalized: String,
        category: String,
        sourceAccount: Account,
        targetAccount: Account?,
        isTransfer: Boolean,
        isIncome: Boolean
    ): String {
        if (isTransfer && targetAccount != null) {
            return "Перевод: ${sourceAccount.name} → ${targetAccount.name}"
        }
        var cleaned = normalized
        // Remove account mentions & bank nicknames
        val accNames = listOfNotNull(sourceAccount.name, targetAccount?.name)
            .map { it.lowercase(Locale.getDefault()).replace('ё', 'е') }
        accNames.forEach { accLow ->
            cleaned = cleaned.replace(accLow, " ")
            if (accLow.length >= 5) cleaned = cleaned.replace(Regex("""\b${Regex.escape(accLow.take(5))}[а-яa-z0-9-]*\b"""), " ")
            bankNicknames.forEach { (key, aliases) ->
                if (accLow.contains(key)) {
                    aliases.forEach { alias -> cleaned = cleaned.replace(Regex("""\b${Regex.escape(alias)}[а-яa-z0-9-]*\b"""), " ") }
                }
            }
        }
        // Remove numbers, slang number words, verbs, filler prepositions, dates, currency words
        val removePatterns = listOf(
            """\d+(?:[\s.,]\d+)*\s*(?:к|k|тыс\.?|тысяч\w*|руб\w*|р\.?|доллар\w*|бакс\w*|евро|копе\w*)?""",
            """\b(полтор\w*|полтыщ\w*|полтысяч\w*|пятихатк\w*|косар\w*|соток|сотк\w*|тыщ\w*|тысяч\w*|миллион\w*|лям\w*|с\s+половин\w*)\b""",
            """\b(ноль|один|одна|два|две|три|четыре|пять|шесть|семь|восемь|девять|десять|одиннадцать|двенадцать|тринадцать|четырнадцать|пятнадцать|шестнадцать|семнадцать|восемнадцать|девятнадцать|двадцать|тридцать|сорок|пятьдесят|шестьдесят|семьдесят|восемьдесят|девяносто|сто|двести|триста|четыреста|пятьсот|шестьсот|семьсот|восемьсот|девятьсот)\b""",
            """\b(я|мне|сегодня|вчера|позавчера|на\s+прошлой\s+неделе|рублей|рубля|рубль|руб|долларов|доллара|евро|копеек|копейки)\b""",
            """\b(потратил\w*|купил\w*|оплатил\w*|заплатил\w*|отдал\w*|списал\w*|получил\w*|пришл\w*|заработал\w*|начислил\w*|вернул\w*|подарил\w*|продал\w*|перевел\w*|перекинул\w*|снял\w*|положил\w*|поел\w*|попил\w*|сходил\w*|заказал\w*|взял\w*|расход|доход|покупка)\b""",
            """\b(с\s+карты|на\s+карту|по\s+карте|картой|карта|карту|карты|со\s+счета|с\s+счета|на\s+счет|счет|наличными|наличкой|налом|кэшем|кэш|кешем|кеш)\b""",
            """\b(на|за|в|во|от|с|со|из|по|для|у|к|про|и)\b"""
        )
        removePatterns.forEach { pat ->
            cleaned = cleaned.replace(Regex(pat, RegexOption.IGNORE_CASE), " ")
        }
        cleaned = cleaned.replace(Regex("""[^а-яa-z0-9\s-]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        val result = if (cleaned.length >= 2) cleaned else category
        return result.replaceFirstChar { it.uppercase(Locale.getDefault()) }.take(48)
    }

    private fun extractSmartAmount(text: String): Double? {
        // 1. Slang & Russian fraction shortcuts
        val slangPatterns = listOf(
            Regex("""\bполтор(?:ы|а)\s*(?:тысяч\w*|тыщ\w*)\b""") to 1500.0,
            Regex("""\bполторашк\w*\b""") to 1500.0,
            Regex("""\bполтыщ\w*|\bполтысяч\w*\b""") to 500.0,
            Regex("""\bпятихатк\w*\b""") to 500.0,
            Regex("""\b(\d+)\s+с\s+половиной\s*(?:тысяч\w*|тыщ\w*)\b""") to -1.0,
            Regex("""\b(два|две|три|четыре|пять|шесть|семь|восемь|девять|десять)\s+с\s+половиной\s*(?:тысяч\w*|тыщ\w*)\b""") to -2.0,
            Regex("""\b(\d+)\s+косар\w*\b""") to -3.0,
            Regex("""\b(два|три|четыре|пять|шесть|семь|восемь|девять|десять)\s+косар\w*\b""") to -4.0,
            Regex("""\bкосар\w*\b""") to 1000.0,
            Regex("""\bсотку|\bсотка\b""") to 100.0
        )
        val smallWords = mapOf(
            "один" to 1, "одна" to 1, "два" to 2, "две" to 2, "три" to 3, "четыре" to 4,
            "пять" to 5, "шесть" to 6, "семь" to 7, "восемь" to 8, "девять" to 9, "десять" to 10
        )
        for ((regex, value) in slangPatterns) {
            val m = regex.find(text) ?: continue
            return when (value) {
                -1.0 -> (m.groupValues[1].toDoubleOrNull() ?: 0.0) * 1000.0 + 500.0
                -2.0 -> (smallWords[m.groupValues[1]]?.toDouble() ?: 0.0) * 1000.0 + 500.0
                -3.0 -> (m.groupValues[1].toDoubleOrNull() ?: 1.0) * 1000.0
                -4.0 -> (smallWords[m.groupValues[1]]?.toDouble() ?: 1.0) * 1000.0
                else -> value
            }
        }

        // 2. Digit with explicit multiplier suffix: "90к", "2.5к", "3,5 тыщи", "15 тысяч", "2 800"
        val scaledDigit = Regex("""(?<![\d.,])(\d+(?:[.,]\d{1,2})?)\s*(к|k|тыс\.?|тысяч[а-я]*|тыщ[а-я]*|млн|миллион[а-я]*|лям[а-я]*)(?=\s|$|[^а-яa-z])""")
        scaledDigit.find(text)?.let { m ->
            val base = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            val unit = m.groupValues[2]
            if (base != null && base.isFinite() && base > 0.0) {
                val mult = if (unit.startsWith("м") || unit.startsWith("л")) 1_000_000.0 else 1000.0
                return (base * mult).takeIf { it.isFinite() }
            }
        }

        // 3. Thousands separators were normalised before splitting clauses.
        // A period/comma followed by 1–2 digits is still a true decimal amount.
        val rubKop = Regex("""(?<![\d.,])(\d+)\s*(?:руб(?:лей|ля|ль)?\.?|₽)\s*(\d{1,2})\s*коп(?:еек|ейка|ейки|ейку|\.?)(?=$|[^а-яa-z0-9])""").find(text)
        if (rubKop != null) {
            val r = rubKop.groupValues[1].toDoubleOrNull() ?: return null
            val k = rubKop.groupValues[2].toDoubleOrNull() ?: return null
            return (r + k / 100.0).takeIf { it.isFinite() && it > 0.0 }
        }
        plainAmount.find(text)?.let { match ->
            val parsed = match.value.replace(',', '.').toDoubleOrNull()
            if (parsed != null && parsed.isFinite() && parsed > 0.0) return parsed
        }

        // 4. Full spoken Russian words ("две тысячи восемьсот пятьдесят")
        return parseRussianSpokenNumber(text)
    }

    private fun parseRussianSpokenNumber(text: String): Double? {
        val ones = mapOf(
            "ноль" to 0, "один" to 1, "одна" to 1, "одну" to 1, "два" to 2, "две" to 2,
            "три" to 3, "четыре" to 4, "пять" to 5, "шесть" to 6, "семь" to 7, "восемь" to 8, "девять" to 9
        )
        val teens = mapOf(
            "десять" to 10, "одиннадцать" to 11, "двенадцать" to 12, "тринадцать" to 13,
            "четырнадцать" to 14, "пятнадцать" to 15, "шестнадцать" to 16,
            "семнадцать" to 17, "восемнадцать" to 18, "девятнадцать" to 19
        )
        val tens = mapOf(
            "двадцать" to 20, "тридцать" to 30, "сорок" to 40, "пятьдесят" to 50,
            "шестьдесят" to 60, "семьдесят" to 70, "восемьдесят" to 80, "девяносто" to 90
        )
        val hundreds = mapOf(
            "сто" to 100, "двести" to 200, "триста" to 300, "четыреста" to 400,
            "пятьсот" to 500, "шестьсот" to 600, "семьсот" to 700, "восемьсот" to 800, "девятьсот" to 900
        )
        val words = text.split(Regex("""[^а-я0-9]+""")).filter { it.isNotBlank() }
        var total = 0L
        var current = 0L
        var found = false
        for (w in words) {
            when {
                ones[w] != null -> { current += ones[w]!!; found = true }
                teens[w] != null -> { current += teens[w]!!; found = true }
                tens[w] != null -> { current += tens[w]!!; found = true }
                hundreds[w] != null -> { current += hundreds[w]!!; found = true }
                w.startsWith("тысяч") || w.startsWith("тыщ") -> {
                    total += if (current == 0L) 1000L else current * 1000L
                    current = 0L
                    found = true
                }
                w.startsWith("миллион") || w.startsWith("лям") -> {
                    total += if (current == 0L) 1_000_000L else current * 1_000_000L
                    current = 0L
                    found = true
                }
            }
        }
        val result = total + current
        return if (found && result > 0L) result.toDouble() else null
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(curr[j] + 1, prev[j + 1] + 1, prev[j] + cost)
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }
}

fun parseVoiceTransaction(text: String, accounts: List<Account>, categories: List<Category>, timestamp: Long): Transaction? {
    return VoiceTransactionParser.parseSingle(text, accounts, categories, timestamp)?.transaction
}

/** A voice draft shows whole rubles without inserted grouping or zero kopecks. */
internal fun formatVoiceAmount(amount: Double): String {
    val pattern = if (amount % 1.0 == 0.0) "%.0f" else "%.2f"
    return String.format(Locale.ROOT, pattern, amount).replace('.', ',')
}
