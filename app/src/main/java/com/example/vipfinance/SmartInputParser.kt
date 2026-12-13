package com.example.vipfinance

import com.example.vipfinance.core.categorySearchAliases
import java.util.Locale

internal data class SmartParsedTx(
    val title: String,
    val amount: Double,
    val income: Boolean,
    val accountName: String,
    val category: String,
    val currency: String
)

internal object SmartInputParser {
    private val incomeHints = listOf(
        "зп", "зарплата", "аванс", "премия", "бонус", "кэшбэк", "кешбек",
        "доход", "поступление", "подарок", "вернули", "возврат", "фриланс", "дивиденды"
    )

    private val amountRegex = Regex("""([+-]?)\s*(\d+(?:[.,]\d{1,2})?)\s*([кk]|тыс\.?)?(?=\s|$)""", RegexOption.IGNORE_CASE)

    fun parse(
        rawInput: String,
        accounts: List<Account>,
        categories: List<Category>,
        defaultCurrency: String
    ): SmartParsedTx? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null

        val match = amountRegex.findAll(trimmed).lastOrNull() ?: return null
        val sign = match.groupValues[1]
        val numStr = match.groupValues[2].replace(',', '.')
        val suffix = match.groupValues[3].lowercase(Locale.getDefault())
        val baseVal = numStr.toDoubleOrNull() ?: return null
        val multiplier = if (suffix == "к" || suffix == "k" || suffix.startsWith("тыс")) 1000.0 else 1.0
        val amount = baseVal * multiplier
        if (amount <= 0.0) return null

        val withoutAmount = (trimmed.substring(0, match.range.first) + " " + trimmed.substring(match.range.last + 1))
            .replace(Regex("""\s+"""), " ")
            .trim()
        val lower = withoutAmount.lowercase(Locale.getDefault())

        val isIncome = sign == "+" || (sign != "-" && incomeHints.any { hint -> lower.contains(hint) })

        val matchedAccount = accounts
            .filter { !it.hidden }
            .sortedByDescending { it.name.length }
            .firstOrNull { acc ->
                val accLower = acc.name.lowercase(Locale.getDefault())
                accLower.length >= 2 && (lower.contains(accLower) || (accLower.length >= 4 && lower.contains(accLower.take(4))))
            }
            ?: accounts.firstOrNull { !it.hidden }
            ?: accounts.firstOrNull()

        val cleanedTitleRaw = if (matchedAccount != null) {
            val accLower = matchedAccount.name.lowercase(Locale.getDefault())
            val words = withoutAmount.split(" ").filter { word ->
                val wl = word.lowercase(Locale.getDefault())
                wl.isNotBlank() && wl != accLower && !(accLower.length >= 4 && wl.startsWith(accLower.take(4)))
            }
            words.joinToString(" ").trim()
        } else withoutAmount

        val targetKind = if (isIncome) "income" else "expense"
        val kindCategories = categories.filter { it.kind == targetKind }
        val matchedCategory = kindCategories.firstOrNull { cat ->
            val cl = cat.name.lowercase(Locale.getDefault())
            lower.contains(cl) || categorySearchAliases[cat.name].orEmpty().any { alias ->
                lower.contains(alias.lowercase(Locale.getDefault()))
            }
        }?.name ?: kindCategories.firstOrNull()?.name ?: if (isIncome) "Прочие доходы" else "Другое"

        val finalTitle = cleanedTitleRaw
            .ifBlank { matchedCategory }
            .replaceFirstChar { it.uppercase(Locale.getDefault()) }

        return SmartParsedTx(
            title = finalTitle,
            amount = amount,
            income = isIncome,
            accountName = matchedAccount?.name.orEmpty(),
            category = matchedCategory,
            currency = matchedAccount?.currency ?: defaultCurrency
        )
    }
}
