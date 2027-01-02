package com.example.domain

import com.example.data.AuditRecordEntity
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

data class ReconciledReceiptItem(
    val extracted: ScannedReceiptItem,
    val action: ReconcileAction,
    val matchedAudit: AuditRecordEntity? = null,
    val matchScore: Float = 0f,
    val candidateAudits: List<AuditRecordEntity> = emptyList()
) {
    val effectiveLineTotal: Double
        get() = (extracted.unitPrice.coerceAtLeast(0.0)) * (extracted.quantity.takeIf { it > 0.0 } ?: 1.0)
}

data class ReceiptReconciliationResult(
    val updatedCount: Int,
    val addedCount: Int,
    val linkedItemsUpdated: Int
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

    /**
     * Scores similarity between an extracted receipt line item and an existing audit record.
     * Higher scores mean a stronger match (0f..1f+).
     */
    fun scoreMatch(
        receiptItemName: String,
        receiptDateMs: Long,
        audit: AuditRecordEntity
    ): Float {
        val normReceipt = normalizeItemText(receiptItemName)
        val normAudit = normalizeItemText(audit.itemName)
        if (normReceipt.isEmpty() || normAudit.isEmpty()) return 0f

        var baseScore = when {
            normReceipt == normAudit -> 0.95f
            normReceipt.contains(normAudit) && normAudit.length >= 3 -> {
                0.72f + (normAudit.length.toFloat() / max(normReceipt.length, 1) * 0.18f)
            }
            normAudit.contains(normReceipt) && normReceipt.length >= 3 -> {
                0.70f + (normReceipt.length.toFloat() / max(normAudit.length, 1) * 0.18f)
            }
            else -> {
                val rTokens = significantTokens(normReceipt)
                val aTokens = significantTokens(normAudit)
                if (rTokens.isEmpty() || aTokens.isEmpty()) {
                    0f
                } else {
                    val overlap = rTokens.count { rTok ->
                        aTokens.any { aTok ->
                            rTok == aTok ||
                                (rTok.length >= 4 && aTok.startsWith(rTok.take(4))) ||
                                (aTok.length >= 4 && rTok.startsWith(aTok.take(4)))
                        }
                    }
                    if (overlap == 0) {
                        0f
                    } else {
                        val coverage = overlap.toFloat() / minOf(rTokens.size, aTokens.size).toFloat()
                        val union = (rTokens.size + aTokens.size - overlap).toFloat()
                        val jaccard = overlap.toFloat() / union
                        (coverage * 0.55f) + (jaccard * 0.35f)
                    }
                }
            }
        }

        if (baseScore < 0.30f) return 0f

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
            if (best != null) {
                ReconciledReceiptItem(
                    extracted = item,
                    action = ReconcileAction.UPDATE_AUDIT,
                    matchedAudit = best.first,
                    matchScore = best.second,
                    candidateAudits = cands.map { it.first }
                )
            } else {
                ReconciledReceiptItem(
                    extracted = item,
                    action = ReconcileAction.ADD_NEW,
                    matchedAudit = null,
                    matchScore = 0f,
                    candidateAudits = cands.map { it.first }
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
