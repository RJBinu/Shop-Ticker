package com.example.domain

import com.example.data.AuditRecordEntity
import com.example.data.ShoppingItemEntity
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.round

enum class ReconcileAction {
    UPDATE_AUDIT,
    ADD_NEW,
    SKIP
}

data class ScannedReceiptItem(
    val id: Int,
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = "",
    val unitPrice: Double,
    val lineTotal: Double? = null,
    val categoryCode: String = ShoppingCategory.OTHER.code
)

data class ScannedReceipt(
    val merchantName: String,
    val receiptDateIso: String?,
    val receiptDateMs: Long,
    val currencyHint: String?,
    val subtotal: Double?,
    val tax: Double?,
    val total: Double?,
    val items: List<ScannedReceiptItem>
)

data class PriceComparison(
    val previousPrice: Double,
    val currentPrice: Double,
    val deltaAmount: Double,
    val percentChange: Double,
    val sourceLabel: String
) {
    val isIncrease: Boolean get() = deltaAmount >= 0.01 && abs(percentChange) >= 1.0
    val isDecrease: Boolean get() = deltaAmount <= -0.01 && abs(percentChange) >= 1.0
    val isSignificantChange: Boolean get() = isIncrease || isDecrease
}

data class ReconciledReceiptItem(
    val extracted: ScannedReceiptItem,
    val action: ReconcileAction,
    val matchedAudit: AuditRecordEntity? = null,
    val matchScore: Float = 0f,
    val candidateAudits: List<AuditRecordEntity> = emptyList(),
    val priceComparison: PriceComparison? = null
) {
    val effectiveLineTotal: Double
        get() = (extracted.unitPrice.coerceAtLeast(0.0)) * (extracted.quantity.takeIf { it > 0.0 } ?: 1.0)
}

data class ReceiptReconciliationResult(
    val updatedCount: Int,
    val addedCount: Int,
    val linkedItemsUpdated: Int
)

enum class ListReconcileAction {
    UPDATE_ITEM,
    ADD_NEW,
    SKIP
}

data class ReconciledListItem(
    val extracted: ScannedReceiptItem,
    val action: ListReconcileAction,
    val matchedItem: ShoppingItemEntity? = null,
    val matchScore: Float = 0f,
    val candidateItems: List<ShoppingItemEntity> = emptyList(),
    val priceComparison: PriceComparison? = null
) {
    val effectiveLineTotal: Double
        get() = (extracted.unitPrice.coerceAtLeast(0.0)) * (extracted.quantity.takeIf { it > 0.0 } ?: 1.0)
}

data class ListReceiptApplyResult(
    val updatedCount: Int,
    val addedCount: Int,
    val checkedCount: Int
)

object ReceiptReconciler {

    private val STOP_WORDS = setOf(
        "org", "organic", "fresh", "large", "small", "med", "medium", "pack",
        "pkg", "pk", "bag", "box", "btl", "bottle", "can", "jar", "oz", "lb",
        "lbs", "kg", "g", "ml", "l", "ct", "ea", "each", "count", "the", "of",
        "and", "with", "in", "for", "size", "brand", "great", "value", "store"
    )

    private const val MIN_MATCH_SCORE = 0.45f
    private const val ONE_DAY_MS = 86_400_000L

    fun normalizeItemText(raw: String): String {
        return raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun significantTokens(raw: String): Set<String> {
        val norm = normalizeItemText(raw)
        if (norm.isEmpty()) return emptySet()
        val words = norm.split(' ').filter { it.length >= 2 }
        val filtered = words.filter { it !in STOP_WORDS && !it.all(Char::isDigit) }.toSet()
        return if (filtered.isNotEmpty()) filtered else words.toSet()
    }

    fun scoreNameSimilarity(
        receiptItemName: String,
        targetItemName: String
    ): Float {
        val normReceipt = normalizeItemText(receiptItemName)
        val normTarget = normalizeItemText(targetItemName)
        if (normReceipt.isEmpty() || normTarget.isEmpty()) return 0f

        val baseScore = when {
            normReceipt == normTarget -> 0.95f
            normReceipt.contains(normTarget) && normTarget.length >= 3 -> {
                0.72f + (normTarget.length.toFloat() / max(normReceipt.length, 1) * 0.18f)
            }
            normTarget.contains(normReceipt) && normReceipt.length >= 3 -> {
                0.70f + (normReceipt.length.toFloat() / max(normTarget.length, 1) * 0.18f)
            }
            else -> {
                val rTokens = significantTokens(normReceipt)
                val tTokens = significantTokens(normTarget)
                if (rTokens.isEmpty() || tTokens.isEmpty()) {
                    0f
                } else {
                    val overlap = rTokens.count { rTok ->
                        tTokens.any { tTok ->
                            rTok == tTok ||
                                (rTok.length >= 4 && tTok.startsWith(rTok.take(4))) ||
                                (tTok.length >= 4 && rTok.startsWith(tTok.take(4)))
                        }
                    }
                    if (overlap == 0) {
                        0f
                    } else {
                        val coverage = overlap.toFloat() / minOf(rTokens.size, tTokens.size).toFloat()
                        val union = (rTokens.size + tTokens.size - overlap).toFloat()
                        val jaccard = overlap.toFloat() / union
                        (coverage * 0.55f) + (jaccard * 0.35f)
                    }
                }
            }
        }
        return if (baseScore < 0.30f) 0f else baseScore
    }

    /**
     * Scores similarity between an extracted receipt line item and an existing audit record.
     * Higher scores mean a stronger match (0f..1f+).
     */
    fun scoreMatch(
        receiptItemName: String,
        receiptDateMs: Long,
        audit: AuditRecordEntity
    ): Float {
        var baseScore = scoreNameSimilarity(receiptItemName, audit.itemName)
        if (baseScore == 0f) return 0f

        // Mild recency boost (up to +0.10 for items shopped within 7 days of the receipt date)
        val daysApart = abs(receiptDateMs - audit.shoppedAt) / ONE_DAY_MS
        val recencyBonus = when {
            daysApart <= 3L -> 0.10f
            daysApart <= 14L -> 0.06f
            daysApart <= 30L -> 0.03f
            else -> 0f
        }
        // Prefer reconciling unpriced entries first
        val unpricedBonus = if (audit.unitPrice == null) 0.06f else 0f

        baseScore += recencyBonus + unpricedBonus
        return baseScore.coerceIn(0f, 1.15f)
    }

    fun computePriceComparison(
        previousPrice: Double,
        currentPrice: Double,
        sourceLabel: String
    ): PriceComparison? {
        if (previousPrice <= 0.0 || currentPrice <= 0.0) return null
        val delta = roundMoney(currentPrice - previousPrice)
        val pct = (delta / previousPrice) * 100.0
        return PriceComparison(
            previousPrice = previousPrice,
            currentPrice = currentPrice,
            deltaAmount = delta,
            percentChange = pct,
            sourceLabel = sourceLabel.ifBlank { "Last buy" }
        )
    }

    /**
     * Finds the most recent priced audit entry matching [itemName] and computes
     * the delta vs [currentUnitPrice]. Optionally excludes the audit record currently
     * being edited ([excludeAuditId]) or the matched list item's synced entry ([excludeSourceItemId]).
     */
    fun findLastPriceComparison(
        itemName: String,
        currentUnitPrice: Double,
        existingAudits: List<AuditRecordEntity>,
        excludeAuditId: Long? = null,
        excludeSourceItemId: Long? = null
    ): PriceComparison? {
        if (currentUnitPrice <= 0.0 || existingAudits.isEmpty()) return null
        val bestPrior = existingAudits
            .asSequence()
            .filter { audit ->
                val price = audit.unitPrice
                price != null && price > 0.0 &&
                    (excludeAuditId == null || audit.id != excludeAuditId) &&
                    (excludeSourceItemId == null || audit.sourceItemId != excludeSourceItemId)
            }
            .map { audit -> audit to scoreNameSimilarity(itemName, audit.itemName) }
            .filter { (_, score) -> score >= 0.55f }
            .sortedWith(
                compareByDescending<Pair<AuditRecordEntity, Float>> { if (it.second >= 0.80f) 1 else 0 }
                    .thenByDescending { it.first.shoppedAt }
                    .thenByDescending { it.second }
            )
            .firstOrNull()
            ?.first ?: return null

        val previousPrice = bestPrior.unitPrice ?: return null
        return computePriceComparison(
            previousPrice = previousPrice,
            currentPrice = currentUnitPrice,
            sourceLabel = bestPrior.listTitle
        )
    }

    /**
     * Matches every extracted receipt item to the best unique existing audit record.
     * Unmatched items default to ADD_NEW so nothing from the receipt is lost.
     */
    fun matchItems(
        receipt: ScannedReceipt,
        existingAudits: List<AuditRecordEntity>
    ): List<ReconciledReceiptItem> {
        val claimedAuditIds = mutableSetOf<Long>()

        // Compute scored candidates for each receipt line item
        val scoredPerItem = receipt.items.map { item ->
            val candidates = existingAudits
                .map { audit -> audit to scoreMatch(item.name, receipt.receiptDateMs, audit) }
                .filter { (_, score) -> score >= MIN_MATCH_SCORE }
                .sortedWith(
                    compareByDescending<Pair<AuditRecordEntity, Float>> { it.second }
                        .thenBy { if (it.first.unitPrice == null) 0 else 1 }
                        .thenByDescending { it.first.shoppedAt }
                )
            item to candidates
        }

        // Assign strongest global matches first so duplicate receipt lines don't collide on one audit row
        val assignments = mutableMapOf<Int, Pair<AuditRecordEntity, Float>>()
        scoredPerItem
            .flatMap { (item, cands) ->
                cands.map { (audit, score) -> Triple(item.id, audit, score) }
            }
            .sortedByDescending { it.third }
            .forEach { (itemId, audit, score) ->
                if (itemId !in assignments && audit.id !in claimedAuditIds) {
                    assignments[itemId] = audit to score
                    claimedAuditIds.add(audit.id)
                }
            }

        return scoredPerItem.map { (item, cands) ->
            val best = assignments[item.id]
            val comparison = findLastPriceComparison(
                itemName = best?.first?.itemName ?: item.name,
                currentUnitPrice = item.unitPrice,
                existingAudits = existingAudits,
                excludeAuditId = best?.first?.id
            )
            if (best != null) {
                ReconciledReceiptItem(
                    extracted = item,
                    action = ReconcileAction.UPDATE_AUDIT,
                    matchedAudit = best.first,
                    matchScore = best.second,
                    candidateAudits = cands.map { it.first },
                    priceComparison = comparison
                )
            } else {
                ReconciledReceiptItem(
                    extracted = item,
                    action = ReconcileAction.ADD_NEW,
                    matchedAudit = null,
                    matchScore = 0f,
                    candidateAudits = cands.map { it.first },
                    priceComparison = comparison
                )
            }
        }
    }

    /**
     * Matches every extracted receipt item to the best unique item in a shopping list.
     * Prefers unpriced items on ties; unmatched receipt lines default to ADD_NEW.
     */
    fun matchListItems(
        receipt: ScannedReceipt,
        listItems: List<ShoppingItemEntity>,
        recentAudits: List<AuditRecordEntity> = emptyList()
    ): List<ReconciledListItem> {
        val claimedItemIds = mutableSetOf<Long>()

        val scoredPerItem = receipt.items.map { extracted ->
            val candidates = listItems
                .map { listItem ->
                    var score = scoreNameSimilarity(extracted.name, listItem.name)
                    if (score > 0f) {
                        if (listItem.unitPrice == null) score += 0.06f
                        score = score.coerceIn(0f, 1.15f)
                    }
                    listItem to score
                }
                .filter { (_, score) -> score >= MIN_MATCH_SCORE }
                .sortedWith(
                    compareByDescending<Pair<ShoppingItemEntity, Float>> { it.second }
                        .thenBy { if (it.first.unitPrice == null) 0 else 1 }
                        .thenBy { it.first.sortOrder }
                )
            extracted to candidates
        }

        val assignments = mutableMapOf<Int, Pair<ShoppingItemEntity, Float>>()
        scoredPerItem
            .flatMap { (extracted, cands) ->
                cands.map { (listItem, score) -> Triple(extracted.id, listItem, score) }
            }
            .sortedByDescending { it.third }
            .forEach { (extractedId, listItem, score) ->
                if (extractedId !in assignments && listItem.id !in claimedItemIds) {
                    assignments[extractedId] = listItem to score
                    claimedItemIds.add(listItem.id)
                }
            }

        return scoredPerItem.map { (extracted, cands) ->
            val best = assignments[extracted.id]
            val comparison = findLastPriceComparison(
                itemName = best?.first?.name ?: extracted.name,
                currentUnitPrice = extracted.unitPrice,
                existingAudits = recentAudits,
                excludeSourceItemId = best?.first?.id
            )
            if (best != null) {
                ReconciledListItem(
                    extracted = extracted,
                    action = ListReconcileAction.UPDATE_ITEM,
                    matchedItem = best.first,
                    matchScore = best.second,
                    candidateItems = cands.map { it.first },
                    priceComparison = comparison
                )
            } else {
                ReconciledListItem(
                    extracted = extracted,
                    action = ListReconcileAction.ADD_NEW,
                    matchedItem = null,
                    matchScore = 0f,
                    candidateItems = cands.map { it.first },
                    priceComparison = comparison
                )
            }
        }
    }

    fun normalizeCategoryCode(raw: String?, validCodes: Set<String>): String {
        if (raw.isNullOrBlank()) return ShoppingCategory.OTHER.code
        val upper = raw.trim().uppercase(Locale.US)
        if (upper in validCodes) return upper
        return when {
            "PRODUCE" in upper || "FRUIT" in upper || "VEG" in upper -> ShoppingCategory.PRODUCE.code
            "DAIRY" in upper || "MILK" in upper || "CHEESE" in upper -> ShoppingCategory.DAIRY.code
            "BAKE" in upper || "BREAD" in upper -> ShoppingCategory.BAKERY.code
            "MEAT" in upper || "FISH" in upper || "SEAFOOD" in upper -> ShoppingCategory.MEAT_SEAFOOD.code
            "PANTRY" in upper || "GROCERY" in upper || "SNACK" in upper -> ShoppingCategory.PANTRY.code
            "DRINK" in upper || "BEVERAGE" in upper -> ShoppingCategory.BEVERAGES.code
            "FROZEN" in upper -> ShoppingCategory.FROZEN.code
            "HOUSE" in upper || "CLEAN" in upper -> ShoppingCategory.HOUSEHOLD.code
            else -> ShoppingCategory.OTHER.code
        }
    }

    fun parseReceiptDateMs(rawIso: String?, fallbackMs: Long = System.currentTimeMillis()): Long {
        if (rawIso.isNullOrBlank()) return fallbackMs
        val clean = rawIso.trim().take(10)
        val patterns = listOf("yyyy-MM-dd", "MM/dd/yyyy", "dd/MM/yyyy")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val parsed = sdf.parse(clean)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return fallbackMs
    }

    fun roundMoney(value: Double): Double = round(value * 100.0) / 100.0
}
