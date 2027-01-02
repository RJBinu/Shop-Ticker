package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.ReceiptImageHelper
import com.example.ai.ReceiptScannerService
import com.example.data.AuditRecordEntity
import com.example.data.ShoppingRepository
import com.example.domain.CustomCategory
import com.example.domain.ReceiptReconciler
import com.example.domain.ReceiptReconciliationResult
import com.example.domain.ReconcileAction
import com.example.domain.ReconciledReceiptItem
import com.example.domain.ScannedReceipt
import com.example.domain.ShoppingCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "ReceiptScanViewModel"

sealed interface ReceiptScanUiState {
    data object Idle : ReceiptScanUiState

    data class Scanning(
        val previewBitmap: Bitmap? = null,
        val statusLabel: String = "Reading receipt & matching audit history..."
    ) : ReceiptScanUiState

    data class Review(
        val receipt: ScannedReceipt,
        val merchantName: String,
        val items: List<ReconciledReceiptItem>,
        val availableAudits: List<AuditRecordEntity>,
        val previewBitmap: Bitmap? = null,
        val isApplying: Boolean = false,
        val applyError: String? = null
    ) : ReceiptScanUiState {
        val matchedCount: Int get() = items.count { it.action == ReconcileAction.UPDATE_AUDIT }
        val newCount: Int get() = items.count { it.action == ReconcileAction.ADD_NEW }
        val skippedCount: Int get() = items.count { it.action == ReconcileAction.SKIP }
        val priceIncreaseCount: Int
            get() = items.count { it.action != ReconcileAction.SKIP && it.priceComparison?.isIncrease == true }
        val priceDecreaseCount: Int
            get() = items.count { it.action != ReconcileAction.SKIP && it.priceComparison?.isDecrease == true }
        val priceChangeCount: Int
            get() = items.count { it.action != ReconcileAction.SKIP && it.priceComparison?.isSignificantChange == true }
        val activeSum: Double
            get() = ReceiptReconciler.roundMoney(
                items.filter { it.action != ReconcileAction.SKIP }.sumOf { it.effectiveLineTotal }
            )
    }

    data class Error(
        val message: String,
        val previewBitmap: Bitmap? = null
    ) : ReceiptScanUiState
}

class ReceiptScanViewModel(
    private val repository: ShoppingRepository,
    private val scannerService: ReceiptScannerService = ReceiptScannerService()
) : ViewModel() {

    private val _uiState = MutableStateFlow<ReceiptScanUiState>(ReceiptScanUiState.Idle)
    val uiState: StateFlow<ReceiptScanUiState> = _uiState.asStateFlow()

    private var lastBitmap: Bitmap? = null
    private var lastCustomCategories: List<CustomCategory> = emptyList()

    fun reset() {
        _uiState.value = ReceiptScanUiState.Idle
        lastBitmap = null
    }

    fun scanFromUri(
        context: Context,
        uri: Uri,
        customCategories: List<CustomCategory>
    ) {
        lastCustomCategories = customCategories
        _uiState.value = ReceiptScanUiState.Scanning(
            previewBitmap = null,
            statusLabel = "Preparing receipt photo..."
        )
        viewModelScope.launch {
            try {
                val bitmap = ReceiptImageHelper.loadScaledBitmap(context.applicationContext, uri)
                lastBitmap = bitmap
                runScan(bitmap, customCategories)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load receipt image", e)
                _uiState.value = ReceiptScanUiState.Error(
                    message = e.localizedMessage ?: "Could not load receipt photo."
                )
            }
        }
    }

    fun retryLastScan() {
        val bitmap = lastBitmap ?: run {
            _uiState.value = ReceiptScanUiState.Idle
            return
        }
        viewModelScope.launch {
            runScan(bitmap, lastCustomCategories)
        }
    }

    private suspend fun runScan(
        bitmap: Bitmap,
        customCategories: List<CustomCategory>
    ) {
        _uiState.value = ReceiptScanUiState.Scanning(
            previewBitmap = bitmap,
            statusLabel = "Extracting prices & matching audit history..."
        )
        try {
            val validCodes = ShoppingCategory.entries.map { it.code }.toSet() +
                customCategories.map { it.code.uppercase() }
            val receipt = scannerService.scanReceipt(bitmap, validCodes)
            val existingAudits = repository.getAuditRecordsForActiveWorkspaceOnce()
            val reconciled = ReceiptReconciler.matchItems(receipt, existingAudits)
            _uiState.value = ReceiptScanUiState.Review(
                receipt = receipt,
                merchantName = receipt.merchantName,
                items = reconciled,
                availableAudits = existingAudits,
                previewBitmap = bitmap
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Receipt scan timed out", e)
            _uiState.value = ReceiptScanUiState.Error(
                message = "Receipt scan timed out. Please try again with a clearer photo or better connection.",
                previewBitmap = bitmap
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Receipt scan failed", e)
            _uiState.value = ReceiptScanUiState.Error(
                message = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not read this receipt. Make sure the text is sharp and well lit.",
                previewBitmap = bitmap
            )
        }
    }

    fun updateMerchantName(name: String) {
        val current = _uiState.value as? ReceiptScanUiState.Review ?: return
        _uiState.value = current.copy(merchantName = name)
    }

    fun toggleItemIncluded(itemId: Int) {
        val current = _uiState.value as? ReceiptScanUiState.Review ?: return
        _uiState.value = current.copy(
            items = current.items.map { item ->
                if (item.extracted.id != itemId) {
                    item
                } else {
                    val nextAction = when {
                        item.action != ReconcileAction.SKIP -> ReconcileAction.SKIP
                        item.matchedAudit != null -> ReconcileAction.UPDATE_AUDIT
                        else -> ReconcileAction.ADD_NEW
                    }
                    item.copy(action = nextAction)
                }
            }
        )
    }

    fun updateItemPrice(itemId: Int, rawText: String) {
        val current = _uiState.value as? ReceiptScanUiState.Review ?: return
        val cleaned = rawText.replace(',', '.').trim()
        val parsed = if (cleaned.isEmpty()) 0.0 else cleaned.toDoubleOrNull() ?: return
        if (!parsed.isFinite() || parsed < 0.0) return
        _uiState.value = current.copy(
            items = current.items.map { item ->
                if (item.extracted.id != itemId) {
                    item
                } else {
                    val comparison = ReceiptReconciler.findLastPriceComparison(
                        itemName = item.matchedAudit?.itemName ?: item.extracted.name,
                        currentUnitPrice = parsed,
                        existingAudits = current.availableAudits,
                        excludeAuditId = item.matchedAudit?.id
                    )
                    item.copy(
                        extracted = item.extracted.copy(unitPrice = parsed),
                        priceComparison = comparison
                    )
                }
            }
        )
    }

    fun updateItemQuantity(itemId: Int, deltaSign: Int) {
        val current = _uiState.value as? ReceiptScanUiState.Review ?: return
        _uiState.value = current.copy(
            items = current.items.map { item ->
                if (item.extracted.id != itemId) {
                    item
                } else {
                    val step = com.example.domain.ShoppingUnit.stepFor(item.extracted.unit)
                    val rawNext = if (deltaSign > 0) item.extracted.quantity + step else item.extracted.quantity - step
                    val clamped = rawNext.coerceAtLeast(step)
                    val rounded = ReceiptReconciler.roundMoney(clamped)
                    item.copy(extracted = item.extracted.copy(quantity = rounded))
                }
            }
        )
    }

    fun updateItemName(itemId: Int, name: String) {
        val current = _uiState.value as? ReceiptScanUiState.Review ?: return
        _uiState.value = current.copy(
            items = current.items.map { item ->
                if (item.extracted.id != itemId) item
                else item.copy(extracted = item.extracted.copy(name = name))
            }
        )
    }

    fun assignAuditMatch(itemId: Int, audit: AuditRecordEntity?) {
        val current = _uiState.value as? ReceiptScanUiState.Review ?: return
        _uiState.value = current.copy(
            items = current.items.map { item ->
                if (item.extracted.id != itemId) {
                    item
                } else {
                    val comparison = ReceiptReconciler.findLastPriceComparison(
                        itemName = audit?.itemName ?: item.extracted.name,
                        currentUnitPrice = item.extracted.unitPrice,
                        existingAudits = current.availableAudits,
                        excludeAuditId = audit?.id
                    )
                    if (audit == null) {
                        item.copy(
                            action = ReconcileAction.ADD_NEW,
                            matchedAudit = null,
                            priceComparison = comparison
                        )
                    } else {
                        item.copy(
                            action = ReconcileAction.UPDATE_AUDIT,
                            matchedAudit = audit,
                            priceComparison = comparison
                        )
                    }
                }
            }
        )
    }

    fun applyReconciliation(
        onApplied: (ReceiptReconciliationResult) -> Unit
    ) {
        val current = _uiState.value as? ReceiptScanUiState.Review ?: return
        if (current.isApplying) return
        _uiState.value = current.copy(isApplying = true, applyError = null)
        viewModelScope.launch {
            try {
                val result = repository.reconcileReceipt(
                    merchantName = current.merchantName,
                    receiptDateMs = current.receipt.receiptDateMs,
                    items = current.items
                )
                reset()
                onApplied(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to apply receipt reconciliation", e)
                _uiState.value = current.copy(
                    isApplying = false,
                    applyError = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not save reconciled receipt items. Please try again."
                )
            }
        }
    }

    class Factory(
        private val repository: ShoppingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReceiptScanViewModel(repository) as T
        }
    }
}
