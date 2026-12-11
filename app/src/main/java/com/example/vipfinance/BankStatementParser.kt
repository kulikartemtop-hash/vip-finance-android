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
}
