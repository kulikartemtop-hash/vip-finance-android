package com.example.vipfinance

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StatementImportResult(
    val transactions: List<Transaction>,
    val message: String
)

object BankStatementParser {
    private data class Header(
        val date: Int,
        val description: Int,
        val amount: Int,
        val debit: Int,
        val credit: Int,
        val type: Int
    )

    fun parse(text: String, account: Account?): StatementImportResult {
        if (account == null) return StatementImportResult(emptyList(), "Сначала добавьте и выберите видимый счёт.")
        val lines = text.removePrefix("\uFEFF").lineSequence().filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return StatementImportResult(emptyList(), "Файл пуст.")
        val delimiter = detectDelimiter(lines.take(8))
            ?: return StatementImportResult(emptyList(), "Не удалось определить разделитель CSV.")
        val rows = lines.map { splitCsvLine(it, delimiter) }
        val headerIndex = rows.indexOfFirst { row ->
            val labels = row.map(::normalizeHeader)
            labels.any(::isDateHeader) && (labels.any(::isAmountHeader) || labels.any(::isDebitHeader) || labels.any(::isCreditHeader))
        }
        if (headerIndex < 0) return StatementImportResult(emptyList(), "Не нашёл в файле заголовки даты и суммы. Операции не добавлены.")

        val labels = rows[headerIndex].map(::normalizeHeader)
        val header = Header(
            date = labels.indexOfFirst(::isDateHeader),
            description = labels.indexOfFirst(::isDescriptionHeader),
            amount = labels.indexOfFirst(::isAmountHeader),
            debit = labels.indexOfFirst(::isDebitHeader),
            credit = labels.indexOfFirst(::isCreditHeader),
            type = labels.indexOfFirst(::isTypeHeader)
        )
        if (header.amount < 0 && header.debit < 0 && header.credit < 0) {
            return StatementImportResult(emptyList(), "Не удалось определить колонку суммы. Операции не добавлены.")
        }

        val transactions = rows.drop(headerIndex + 1).mapNotNull { row ->
            val date = row.getOrNull(header.date)?.let(::parseDate) ?: return@mapNotNull null
            val signedOrSeparateAmount = resolveAmount(row, header) ?: return@mapNotNull null
            val description = row.getOrNull(header.description)?.trim().orEmpty()
            val type = row.getOrNull(header.type).orEmpty().lowercase(Locale.ROOT)
            val directionText = "$type $description".lowercase(Locale.ROOT)
            val income = when {
                header.credit >= 0 && header.debit >= 0 && header.credit != header.debit -> signedOrSeparateAmount.second
                listOf("зачис", "поступ", "возврат", "income", "credit", "пополн").any(directionText::contains) -> true
                listOf("списан", "покуп", "оплат", "расход", "debit", "withdraw", "перевод отправ").any(directionText::contains) -> false
                signedOrSeparateAmount.first < 0.0 -> false
                signedOrSeparateAmount.first > 0.0 -> true
                else -> return@mapNotNull null
            }
            val amount = kotlin.math.abs(signedOrSeparateAmount.first)
            if (!amount.isFinite() || amount <= 0.0) return@mapNotNull null
            val title = description.ifBlank { if (income) "Импортированный доход" else "Импортированный расход" }
            Transaction(
                title = title.take(100), amount = amount, income = income, accountName = account.name,
                category = "Импорт", timestamp = date, currency = account.currency,
                operationType = if (income) "income" else "expense", balanceApplied = date <= System.currentTimeMillis()
            )
        }
        val message = if (transactions.isEmpty()) {
            "Подходящих строк с датой, суммой и типом операции не найдено. Проверьте формат файла; ничего не импортировано."
        } else {
            "Найдено ${transactions.size} операций. Проверьте предварительный просмотр перед импортом."
        }
        return StatementImportResult(transactions, message)
    }

    private fun resolveAmount(row: List<String>, header: Header): Pair<Double, Boolean>? {
        if (header.credit >= 0 && header.debit >= 0 && header.credit != header.debit) {
            val credit = parseAmount(row.getOrNull(header.credit).orEmpty())
            val debit = parseAmount(row.getOrNull(header.debit).orEmpty())
            return when {
                credit != null && credit != 0.0 -> abs(credit) to true
                debit != null && debit != 0.0 -> abs(debit) to false
                else -> null
            }
        }
        val raw = row.getOrNull(header.amount)?.let(::parseAmount) ?: return null
        return raw to false
    }

    private fun parseAmount(raw: String): Double? {
        var value = raw.trim().replace("\u00A0", "").replace("\u202F", "").replace(" ", "")
        if (value.isBlank() || value in setOf("—", "-")) return null
        val parentheses = value.startsWith("(") && value.endsWith(")")
        value = value.removePrefix("(").removeSuffix(")")
            .replace(Regex("[^0-9,.+\\-]"), "")
        val decimal = maxOf(value.lastIndexOf(','), value.lastIndexOf('.'))
        val normalized = if (decimal >= 0) {
            value.substring(0, decimal).replace(",", "").replace(".", "") + "." + value.substring(decimal + 1)
        } else value
        val parsed = normalized.toDoubleOrNull() ?: return null
        return if (parentheses) -kotlin.math.abs(parsed) else parsed
    }

    private fun parseDate(raw: String): Long? {
        val value = raw.trim()
        val formats = listOf("dd.MM.yyyy HH:mm:ss", "dd.MM.yyyy HH:mm", "dd.MM.yyyy", "dd/MM/yyyy HH:mm", "dd/MM/yyyy", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd")
        return formats.firstNotNullOfOrNull { pattern ->
            runCatching {
                SimpleDateFormat(pattern, Locale.ROOT).apply { isLenient = false }.parse(value)?.time
            }.getOrNull()
        }
    }

    private fun detectDelimiter(lines: List<String>): Char? {
        val candidates = listOf(';', '\t', ',')
        return candidates.map { delimiter -> delimiter to lines.sumOf { countDelimiterOutsideQuotes(it, delimiter) } }
            .maxByOrNull { it.second }?.takeIf { it.second > 0 }?.first
    }

    private fun countDelimiterOutsideQuotes(line: String, delimiter: Char): Int {
        var quoted = false
        var count = 0
        var i = 0
        while (i < line.length) {
            when {
                line[i] == '"' && quoted && line.getOrNull(i + 1) == '"' -> i++
                line[i] == '"' -> quoted = !quoted
                line[i] == delimiter && !quoted -> count++
            }
            i++
        }
        return count
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val char = line[i]
            when {
                char == '"' && quoted && line.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                char == '"' -> quoted = !quoted
                char == delimiter && !quoted -> { result += cell.toString(); cell.clear() }
                else -> cell.append(char)
            }
            i++
        }
        result += cell.toString()
        return result
    }

    private fun normalizeHeader(value: String) = value.trim().trim('"').lowercase(Locale.ROOT)
        .replace('ё', 'е').replace(Regex("\\s+"), " ")

    private fun isDateHeader(value: String) = listOf("дата", "date", "время операции", "operation date").any(value::contains)
    private fun isAmountHeader(value: String) = listOf("сумма", "amount", "сумма операции", "operation amount").any(value::contains) && !isDebitHeader(value) && !isCreditHeader(value)
    private fun isDebitHeader(value: String) = listOf("списан", "расход", "debit", "withdrawal").any(value::contains)
    private fun isCreditHeader(value: String) = listOf("зачис", "приход", "credit", "deposit").any(value::contains)
    private fun isDescriptionHeader(value: String) = listOf("описан", "назначен", "операц", "merchant", "description", "detail", "comment", "контрагент").any(value::contains)
    private fun isTypeHeader(value: String) = listOf("тип", "type", "вид операции", "operation type").any(value::contains)

    private fun abs(value: Double): Double = kotlin.math.abs(value)


    fun parsePdfBytes(bytes: ByteArray, account: Account?): StatementImportResult {
        if (account == null) return StatementImportResult(emptyList(), "Сначала добавьте и выберите видимый счёт.")
        val extracted = extractPdfText(bytes)
        if (extracted.isBlank()) {
            return StatementImportResult(
                emptyList(),
                "Не удалось извлечь текст из PDF (возможно, это скан или защищённый файл). Попробуйте CSV/TXT выписку."
            )
        }
        // First try CSV parser in case table separated cleanly
        val lines = extracted.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        val dateRegex = Regex("""\b(\d{2}\.\d{2}\.(?:20)?\d{2})\b""")
        val amountRegex = Regex("""([+-]?\s*\d{1,3}(?:[\s\u00A0]\d{3})*(?:[.,]\d{2}))\s*(?:₽|RUB|руб|USD|EUR|\$|€)?""", RegexOption.IGNORE_CASE)

        val results = mutableListOf<Transaction>()
        var nextId = System.currentTimeMillis()
        for (idx in lines.indices) {
            val line = lines[idx]
            val dateMatch = dateRegex.find(line) ?: continue
            val block = buildString {
                append(line)
                if (idx + 1 < lines.size && dateRegex.find(lines[idx + 1]) == null) {
                    append(" ").append(lines[idx + 1])
                }
            }
            val dateTs = parseDate(dateMatch.groupValues[1]) ?: continue
            val amounts = amountRegex.findAll(block).toList()
            if (amounts.isEmpty()) continue
            val amtToken = amounts.first().groupValues[1].replace("\u00A0", "").replace(" ", "").replace(',', '.')
            val signed = amtToken.toDoubleOrNull() ?: continue
            val amount = kotlin.math.abs(signed)
            if (!amount.isFinite() || amount <= 0.0) continue

            val lower = block.lowercase(Locale.getDefault())
            val income = signed > 0 && (
                amtToken.startsWith("+") ||
                    listOf("пополн", "зачис", "поступ", "возврат", "кэшбэк", "зарплат").any { lower.contains(it) }
                )
            val cleanedTitle = block
                .replace(dateRegex, " ")
                .replace(amountRegex, " ")
                .replace(Regex("""\b\d{2}:\d{2}\b"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .ifBlank { if (income) "Поступление (PDF)" else "Операция (PDF)" }
                .take(80)

            results.add(
                Transaction(
                    id = nextId++,
                    title = cleanedTitle,
                    amount = amount,
                    income = income,
                    accountName = account.name,
                    category = if (income) "Прочие доходы" else "Импорт",
                    timestamp = dateTs,
                    currency = account.currency,
                    operationType = if (income) "income" else "expense",
                    note = "Импорт из PDF-выписки",
                    balanceApplied = dateTs <= System.currentTimeMillis()
                )
            )
        }
        val msg = if (results.isEmpty()) {
            "В PDF найден текст, но строки с датой и суммой не распознаны. Попробуйте выгрузить CSV-выписку из банка."
        } else {
            "Из PDF найдено ${results.size} операций. Проверьте список перед импортом."
        }
        return StatementImportResult(results, msg)
    }

    private fun extractPdfText(bytes: ByteArray): String {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val out = StringBuilder()
        val streamRegex = Regex("""stream\r?\n(.*?)\r?\nendstream""", RegexOption.DOT_MATCHES_ALL)
        for (m in streamRegex.findAll(raw)) {
            val streamBytes = m.groupValues[1].toByteArray(Charsets.ISO_8859_1)
            val decoded = inflateOrRaw(streamBytes)
            extractPdfOperators(decoded, out)
        }
        if (out.isEmpty()) {
            extractPdfOperators(raw, out)
        }
        return out.toString()
    }

    private fun inflateOrRaw(input: ByteArray): String {
        return runCatching {
            val inflater = java.util.zip.Inflater()
            inflater.setInput(input)
            val buf = ByteArray(4096)
            val baos = java.io.ByteArrayOutputStream()
            var guard = 0
            while (!inflater.finished() && guard++ < 512) {
                val n = inflater.inflate(buf)
                if (n <= 0) break
                baos.write(buf, 0, n)
            }
            inflater.end()
            val arr = baos.toByteArray()
            if (arr.isNotEmpty()) String(arr, Charsets.ISO_8859_1) else String(input, Charsets.ISO_8859_1)
        }.getOrElse { String(input, Charsets.ISO_8859_1) }
    }

    private fun extractPdfOperators(content: String, out: StringBuilder) {
        val tjRegex = Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)\s*Tj""")
        val tjArrayRegex = Regex("""\[(.*?)\]\s*TJ""", RegexOption.DOT_MATCHES_ALL)
        val hexRegex = Regex("""<([0-9A-Fa-f]{4,})>""")

        fun decodeLiteral(s: String): String = s
            .replace("\\(", "(").replace("\\)", ")").replace("\\\\", "\\")
            .replace("\\n", "\n").replace("\\r", " ")

        fun decodeHex(hex: String): String {
            if (hex.length % 4 == 0) {
                val sb = StringBuilder()
                for (i in hex.indices step 4) {
                    val code = hex.substring(i, i + 4).toIntOrNull(16) ?: continue
                    if (code in 32..0x04FF) sb.append(code.toChar())
                }
                if (sb.isNotEmpty()) return sb.toString()
            }
            return ""
        }

        tjRegex.findAll(content).forEach { m ->
            val t = decodeLiteral(m.groupValues[1])
            if (t.isNotBlank()) out.append(t).append('\n')
        }
        tjArrayRegex.findAll(content).forEach { m ->
            val inner = m.groupValues[1]
            val line = StringBuilder()
            Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)|<([0-9A-Fa-f]{4,})>""").findAll(inner).forEach { tok ->
                if (tok.groupValues[1].isNotEmpty()) line.append(decodeLiteral(tok.groupValues[1]))
                else if (tok.groupValues[2].isNotEmpty()) line.append(decodeHex(tok.groupValues[2]))
            }
            if (line.isNotBlank()) out.append(line).append('\n')
        }
        if (out.isEmpty()) {
            hexRegex.findAll(content).forEach { m ->
                val t = decodeHex(m.groupValues[1])
                if (t.length >= 2) out.append(t).append(' ')
            }
        }
    }

}
