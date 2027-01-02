package com.example.vipfinance

import java.util.Locale
import java.util.Currency

internal data class PriceKey(val item: String, val unit: String, val currency: String)
internal data class PriceObservation private constructor(
    val receiptId: Long,
    val index: Int,
    val merchant: String,
    val merchantKey: String,
    val timestamp: Long,
    val name: String,
    val key: PriceKey,
    val normalizedQuantity: Double,
    val total: Double
) {
    companion object {
        fun fromReceipt(receiptId: Long, index: Int, merchant: String, timestamp: Long,
                        currency: String, name: String, quantity: Double, unit: String,
                        lineTotal: Double): PriceObservation? {
            val item = priceTextKey(name)
            val store = priceTextKey(merchant)
            val curr = currency.trim().uppercase(Locale.ROOT)
            if (item.isBlank() || store.isBlank() || timestamp <= 0L || index < 0 ||
                !quantity.isFinite() || quantity <= 0 || !lineTotal.isFinite() || lineTotal <= 0 ||
                runCatching { Currency.getInstance(curr) }.isFailure) return null
            val (base, scale) = when (priceTextKey(unit)) {
                "шт", "шт.", "штука", "штук", "pc", "pcs" -> "шт" to 1.0
                "кг", "kg" -> "кг" to 1.0
                "г", "гр", "гр.", "g" -> "кг" to 0.001
                "л", "l" -> "л" to 1.0
                "мл", "ml" -> "л" to 0.001
                else -> return null // no guessing when measure is unknown
            }
            val q = quantity * scale
            if (!q.isFinite() || q <= 0 || !(lineTotal / q).isFinite()) return null
            return PriceObservation(receiptId, index, merchant.trim(), store, timestamp, name.trim(),
                PriceKey(item, base, curr), q, lineTotal)
        }
    }
}

internal fun priceTextKey(value: String): String =
    value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

internal data class PriceEvidence(
    val receiptId: Long, val merchant: String, val merchantKey: String, val timestamp: Long,
    val price: Double, val quantity: Double
)
internal data class PriceStoreHistory(val latest: PriceEvidence, val previous: PriceEvidence?) {
    val changePercent: Double? get() = previous?.let { ((latest.price / it.price - 1) * 100).takeIf(Double::isFinite) }
}
internal data class ItemPriceHistory(
    val key: PriceKey, val displayName: String, val evidence: List<PriceEvidence>,
    val stores: List<PriceStoreHistory>
) {
    val cheapest: PriceStoreHistory? get() = stores.minByOrNull { it.latest.price }
    val mostExpensive: PriceStoreHistory? get() = stores.maxByOrNull { it.latest.price }
    val observedDifference: Double? get() = if (stores.size >= 2)
        (mostExpensive!!.latest.price - cheapest!!.latest.price).takeIf(Double::isFinite) else null
}

/** Only confirmed, non-future receipt lines. Same receipt/item lines are combined
 * into a weighted paid price. Cross-currency conversions, approximate names and
 * package-to-weight assumptions are intentionally excluded. */
internal fun itemPriceHistory(observations: List<PriceObservation>, now: Long = System.currentTimeMillis()): List<ItemPriceHistory> =
    observations.asSequence()
        .filter { it.timestamp <= now }
        .distinctBy { it.receiptId to it.index }
        .groupBy { it.key }
        .mapNotNull { (key, lines) ->
            val evidence = lines.groupBy { Triple(it.receiptId, it.merchantKey, it.timestamp) }.values.mapNotNull { group ->
                val first = group.first()
                val quantity = group.sumOf { it.normalizedQuantity }
                val price = group.sumOf { it.total } / quantity
                if (!quantity.isFinite() || !price.isFinite() || price <= 0) null
                else PriceEvidence(first.receiptId, first.merchant, first.merchantKey, first.timestamp, price, quantity)
            }.sortedWith(compareByDescending<PriceEvidence> { it.timestamp }.thenByDescending { it.receiptId })
            if (evidence.isEmpty()) return@mapNotNull null
            val stores = evidence.groupBy { it.merchantKey }.values.map { history ->
                val latest = history.first()
                PriceStoreHistory(latest, history.firstOrNull { it.timestamp < latest.timestamp })
            }.sortedBy { it.latest.price }
            ItemPriceHistory(key, lines.maxByOrNull { it.timestamp }!!.name, evidence, stores)
        }.sortedWith(compareByDescending<ItemPriceHistory> { it.evidence.first().timestamp }.thenBy { it.displayName })
