package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.ReceiptReconciler
import com.example.domain.ScannedReceipt
import com.example.domain.ScannedReceiptItem
import com.example.domain.ShoppingCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ReceiptScannerService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class ReceiptScannerService {

    private val categoryCodes: List<String> = ShoppingCategory.entries.map { it.code }

    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "merchantName" to Schema.string(description = "Store or merchant name at the top of the receipt"),
            "receiptDate" to Schema.string(
                description = "Purchase date formatted as YYYY-MM-DD if visible",
                nullable = true
            ),
            "currencyHint" to Schema.string(
                description = "Currency symbol or code such as $, EUR, GBP, AED, INR if visible",
                nullable = true
            ),
            "subtotal" to Schema.double(
                description = "Subtotal before tax if printed",
                nullable = true
            ),
            "tax" to Schema.double(
                description = "Total tax amount if printed",
                nullable = true
            ),
            "total" to Schema.double(
                description = "Final grand total paid on the receipt if visible",
                nullable = true
            ),
            "items" to Schema.array(
                description = "Purchased line items only (exclude subtotal, tax, total, change, payment lines, loyalty balances)",
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Clean human-readable item name without internal SKU barcodes"),
                        "quantity" to Schema.double(description = "Quantity purchased; default 1.0 if omitted"),
                        "unit" to Schema.string(description = "Short unit like kg, g, lb, oz, L, ml, pack, or empty string"),
                        "unitPrice" to Schema.double(description = "Price per single unit (divide line total by quantity when needed)"),
                        "lineTotal" to Schema.double(
                            description = "Total printed price for this line item",
                            nullable = true
                        ),
                        "category" to Schema.enumeration(
                            values = categoryCodes,
                            description = "Best matching shopping aisle category"
                        )
                    ),
                    optionalProperties = listOf("lineTotal")
                )
            )
        ),
        optionalProperties = listOf("receiptDate", "currencyHint", "subtotal", "tax", "total")
    )

    private val systemPrompt = content {
        text(
            "You are a precise shopping receipt parser. Extract the merchant name, purchase date (YYYY-MM-DD), " +
                "totals, and every purchased item with its clean name, quantity, unit, unit price, line total, and aisle category. " +
                "Do not include subtotal, tax, grand total, tender/card payment, change, savings summary, or store address lines as items. " +
                "If a line gives weight or quantity and a total price (for example '2 x 3.50 = 7.00'), set quantity=2, unitPrice=3.50, lineTotal=7.00. " +
                "If an item only has a line total and quantity > 0, compute unitPrice = lineTotal / quantity. " +
                "Keep names concise and readable."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = receiptSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL throws HTTP 400).
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun scanReceipt(
        bitmap: Bitmap,
        validCategoryCodes: Set<String>
    ): ScannedReceipt {
        val prompt = content {
            image(bitmap)
            text("Extract all items and prices from this receipt as structured JSON.")
        }

        val jsonText = try {
            runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
        } catch (e: ResponseStoppedException) {
            Log.e(TAG, "Receipt scan response stopped before completing", e)
            error("This receipt was too long to read all at once. Try cropping it into two photos.")
        } catch (e: ServerException) {
            val msg = e.message.orEmpty()
            if ("app check" in msg.lowercase() || Regex("\\b403\\b").containsMatchIn(msg)) {
                Log.e(TAG, "App Check or authorization rejected receipt scan", e)
                error("AI verification failed (HTTP 403). Please reopen the app and try again.")
            }
            throw e
        }

        if (jsonText.isBlank()) {
            error("No receipt data could be read. Try a clearer photo with good lighting.")
        }

        return parseReceiptJson(jsonText, validCategoryCodes)
    }

    internal fun parseReceiptJson(
        jsonString: String,
        validCategoryCodes: Set<String>
    ): ScannedReceipt {
        val root = JSONObject(jsonString)
        val merchant = root.optString("merchantName").trim().ifEmpty { "Receipt Scan" }
        val dateIso = root.optString("receiptDate").takeIf { it.isNotBlank() && it != "null" }
        val currencyHint = root.optString("currencyHint").takeIf { it.isNotBlank() && it != "null" }
        val subtotal = root.optNullableDouble("subtotal")
        val tax = root.optNullableDouble("tax")
        val total = root.optNullableDouble("total")

        val itemsArray = root.optJSONArray("items")
        val items = mutableListOf<ScannedReceiptItem>()
        if (itemsArray != null) {
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isEmpty()) continue
                val qty = obj.optDouble("quantity", 1.0)
                    .takeIf { it.isFinite() && it > 0.0 } ?: 1.0
                val unit = obj.optString("unit").trim().take(24)
                val lineTotal = obj.optNullableDouble("lineTotal")
                val rawUnitPrice = obj.optNullableDouble("unitPrice")
                val unitPrice = when {
                    rawUnitPrice != null && rawUnitPrice >= 0.0 -> rawUnitPrice
                    lineTotal != null && lineTotal >= 0.0 -> ReceiptReconciler.roundMoney(lineTotal / qty)
                    else -> 0.0
                }
                val category = ReceiptReconciler.normalizeCategoryCode(
                    raw = obj.optString("category"),
                    validCodes = validCategoryCodes
                )
                items.add(
                    ScannedReceiptItem(
                        id = i,
                        name = name,
                        quantity = qty,
                        unit = unit,
                        unitPrice = ReceiptReconciler.roundMoney(unitPrice),
                        lineTotal = lineTotal?.let { ReceiptReconciler.roundMoney(it) },
                        categoryCode = category
                    )
                )
            }
        }

        if (items.isEmpty()) {
            error("No purchased items were detected on this receipt.")
        }

        return ScannedReceipt(
            merchantName = merchant,
            receiptDateIso = dateIso,
            receiptDateMs = ReceiptReconciler.parseReceiptDateMs(dateIso),
            currencyHint = currencyHint,
            subtotal = subtotal?.let { ReceiptReconciler.roundMoney(it) },
            tax = tax?.let { ReceiptReconciler.roundMoney(it) },
            total = total?.let { ReceiptReconciler.roundMoney(it) },
            items = items
        )
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return v.takeIf { it.isFinite() && it >= 0.0 }
    }
}
