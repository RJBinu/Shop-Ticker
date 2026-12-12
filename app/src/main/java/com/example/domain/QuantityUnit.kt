package com.example.domain

import kotlin.math.roundToInt

enum class ShoppingUnit(
    val code: String,
    val label: String,
    val defaultStep: Double
) {
    PCS("pcs", "pcs", 1.0),
    KG("kg", "kg", 0.5),
    G("g", "g", 100.0),
    L("L", "L", 0.5),
    ML("ml", "ml", 100.0),
    PACK("pack", "pack", 1.0),
    BOTTLE("bottle", "bottle", 1.0),
    BOX("box", "box", 1.0),
    BAG("bag", "bag", 1.0),
    DOZEN("dozen", "dozen", 1.0);

    companion object {
        val quickChoices: List<ShoppingUnit> = entries

        fun stepFor(unitCode: String): Double {
            return entries.firstOrNull { it.code.equals(unitCode, ignoreCase = true) }?.defaultStep
                ?: 1.0
        }
    }
}

fun formatQuantity(quantity: Double): String {
    val rounded = (quantity * 100.0).roundToInt() / 100.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toInt().toString()
    } else {
        rounded.toString().trimEnd('0').trimEnd('.')
    }
}

fun formatQuantityWithUnit(quantity: Double, unit: String): String {
    val q = formatQuantity(quantity)
    val cleanUnit = unit.trim()
    return if (cleanUnit.isEmpty()) q else "$q $cleanUnit"
}
