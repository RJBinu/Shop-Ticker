package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.data.AuditRecordEntity
import com.example.data.ShoppingItemEntity
import com.example.data.StapleTemplateItemEntity

@Immutable
data class ItemSuggestion(
    val name: String,
    val quantity: Double,
    val unit: String,
    val category: String,
    val note: String,
    val frequency: Int,
    val lastUsedAt: Long,
    val lastUnitPrice: Double? = null,
    val lastPriceAt: Long = 0L
)

object ItemSuggestionEngine {

    private data class MutableEntry(
        var name: String,
        var quantity: Double,
        var unit: String,
        var category: String,
        var note: String,
        var frequency: Int,
        var lastUsedAt: Long,
        var lastUnitPrice: Double? = null,
        var lastPriceAt: Long = 0L
    )

    fun buildSuggestions(
        listItems: List<ShoppingItemEntity>,
        auditRecords: List<AuditRecordEntity>,
        stapleItems: List<StapleTemplateItemEntity> = emptyList()
    ): List<ItemSuggestion> {
        val map = LinkedHashMap<String, MutableEntry>()

        fun record(
            rawName: String,
            quantity: Double,
            unit: String,
            category: String,
            note: String,
            timestamp: Long,
            weight: Int = 1,
            unitPrice: Double? = null
        ) {
            val cleanName = rawName.trim()
            if (cleanName.isEmpty()) return
            val key = cleanName.lowercase()
            val safeQty = if (quantity > 0.0) quantity else 1.0
            val safeUnit = unit.trim().ifEmpty { "pcs" }
            val safeCategory = category.trim().ifEmpty { ShoppingCategory.OTHER.code }
            val cleanNote = note.trim()
            val validPrice = unitPrice?.takeIf { it.isFinite() && it >= 0.0 }

            val existing = map[key]
            if (existing == null) {
                map[key] = MutableEntry(
                    name = cleanName,
                    quantity = safeQty,
                    unit = safeUnit,
                    category = safeCategory,
                    note = cleanNote,
                    frequency = weight,
                    lastUsedAt = timestamp,
                    lastUnitPrice = validPrice,
                    lastPriceAt = if (validPrice != null) timestamp else 0L
                )
            } else {
                existing.frequency += weight
                if (timestamp >= existing.lastUsedAt) {
                    existing.name = cleanName
                    existing.quantity = safeQty
                    existing.unit = safeUnit
                    existing.category = safeCategory
                    if (cleanNote.isNotEmpty()) {
                        existing.note = cleanNote
                    }
                    existing.lastUsedAt = timestamp
                } else if (existing.note.isEmpty() && cleanNote.isNotEmpty()) {
                    existing.note = cleanNote
                }
                if (validPrice != null && (existing.lastUnitPrice == null || timestamp >= existing.lastPriceAt)) {
                    existing.lastUnitPrice = validPrice
                    existing.lastPriceAt = timestamp
                }
            }
        }

        for (item in listItems) {
            record(
                rawName = item.name,
                quantity = item.quantity,
                unit = item.unit,
                category = item.category,
                note = item.note,
                timestamp = item.checkedAt ?: item.createdAt,
                weight = 1,
                unitPrice = item.unitPrice
            )
        }
        for (audit in auditRecords) {
            record(
                rawName = audit.itemName,
                quantity = audit.quantity,
                unit = audit.unit,
                category = audit.category,
                note = "",
                timestamp = audit.shoppedAt,
                weight = 2,
                unitPrice = audit.unitPrice
            )
        }
        for (staple in stapleItems) {
            record(
                rawName = staple.name,
                quantity = staple.quantity,
                unit = staple.unit,
                category = staple.category,
                note = staple.note,
                timestamp = 0L,
                weight = 2,
                unitPrice = null
            )
        }

        return map.values
            .map {
                ItemSuggestion(
                    name = it.name,
                    quantity = it.quantity,
                    unit = it.unit,
                    category = it.category,
                    note = it.note,
                    frequency = it.frequency,
                    lastUsedAt = it.lastUsedAt,
                    lastUnitPrice = it.lastUnitPrice,
                    lastPriceAt = it.lastPriceAt
                )
            }
            .sortedWith(
                compareByDescending<ItemSuggestion> { it.frequency }
                    .thenByDescending { it.lastUsedAt }
                    .thenBy { it.name.lowercase() }
            )
    }

    fun findLastPrice(
        allSuggestions: List<ItemSuggestion>,
        rawName: String
    ): Double? {
        val target = rawName.trim().lowercase()
        if (target.isEmpty() || allSuggestions.isEmpty()) return null
        return allSuggestions
            .firstOrNull { it.name.trim().lowercase() == target }
            ?.lastUnitPrice
    }

    fun filterSuggestions(
        allSuggestions: List<ItemSuggestion>,
        rawQuery: String,
        existingUncheckedNames: Set<String> = emptySet(),
        limit: Int = 8
    ): List<ItemSuggestion> {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty() || allSuggestions.isEmpty()) return emptyList()

        val normalizedExisting = existingUncheckedNames.mapTo(HashSet()) { it.trim().lowercase() }

        val prefixMatches = mutableListOf<ItemSuggestion>()
        val substringMatches = mutableListOf<ItemSuggestion>()

        for (suggestion in allSuggestions) {
            val lower = suggestion.name.lowercase()
            if (lower in normalizedExisting) continue
            when {
                lower.startsWith(query) -> prefixMatches.add(suggestion)
                lower.contains(query) -> substringMatches.add(suggestion)
            }
        }

        return (prefixMatches + substringMatches).take(limit)
    }

    fun smartRebuyPicks(
        allSuggestions: List<ItemSuggestion>,
        existingUncheckedNames: Set<String> = emptySet(),
        limit: Int = 8
    ): List<ItemSuggestion> {
        if (allSuggestions.isEmpty() || limit <= 0) return emptyList()
        val normalizedExisting = existingUncheckedNames.mapTo(HashSet()) { it.trim().lowercase() }
        return allSuggestions
            .asSequence()
            .filter { it.name.trim().lowercase() !in normalizedExisting }
            .filter { it.frequency >= 2 || it.lastUsedAt > 0L }
            .take(limit)
            .toList()
    }
}
