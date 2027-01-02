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
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingRepository
import com.example.domain.CustomCategory
import com.example.domain.ListReceiptApplyResult
import com.example.domain.ListReconcileAction
import com.example.domain.ReceiptReconciler
import com.example.domain.ReconciledListItem
import com.example.domain.ScannedReceipt
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "ListReceiptScanVM"

sealed interface ListReceiptScanUiState {
    data object Idle : ListReceiptScanUiState

    data class Scanning(
        val previewBitmap: Bitmap? = null,
        val statusLabel: String = "Reading receipt & matching list items..."
    ) : ListReceiptScanUiState

    data class Review(
        val receipt: ScannedReceipt,
        val items: List<ReconciledListItem>,
        val availableListItems: List<ShoppingItemEntity>,
        val recentAudits: List<AuditRecordEntity> = emptyList(),
        val markMatchedAsChecked: Boolean = true,
        val previewBitmap: Bitmap? = null,
        val isApplying: Boolean = false,
        val applyError: String? = null
    ) : ListReceiptScanUiState {
        val matchedCount: Int get() = items.count { it.action == ListReconcileAction.UPDATE_ITEM }
        val newCount: Int get() = items.count { it.action == ListReconcileAction.ADD_NEW }
        val skippedCount: Int get() = items.count { it.action == ListReconcileAction.SKIP }
        val priceIncreaseCount: Int
            get() = items.count { it.action != ListReconcileAction.SKIP && it.priceComparison?.isIncrease == true }
        val priceDecreaseCount: Int
            get() = items.count { it.action != ListReconcileAction.SKIP && it.priceComparison?.isDecrease == true }
        val priceChangeCount: Int
            get() = items.count { it.action != ListReconcileAction.SKIP && it.priceComparison?.isSignificantChange == true }
        val uncheckedMatchedCount: Int
            get() = items.count {
                it.action == ListReconcileAction.UPDATE_ITEM && it.matchedItem?.isChecked == false
            }
        val activeSum: Double
            get() = ReceiptReconciler.roundMoney(
                items.filter { it.action != ListReconcileAction.SKIP }.sumOf { it.effectiveLineTotal }
            )
    }

    data class Error(
        val message: String,
        val previewBitmap: Bitmap? = null
    ) : ListReceiptScanUiState
}

class ListReceiptScanViewModel(
    private val listId: Long,
    private val repository: ShoppingRepository,
    private val scannerService: ReceiptScannerService = ReceiptScannerService()
) : ViewModel() {

    private val _uiState = MutableStateFlow<ListReceiptScanUiState>(ListReceiptScanUiState.Idle)
    val uiState: StateFlow<ListReceiptScanUiState> = _uiState.asStateFlow()

    private var lastBitmap: Bitmap? = null
    private var lastCustomCategories: List<CustomCategory> = emptyList()

    fun reset() {
        _uiState.value = ListReceiptScanUiState.Idle
        lastBitmap = null
    }

    fun scanFromUri(
        context: Context,
        uri: Uri,
        customCategories: List<CustomCategory>
    ) {
        lastCustomCategories = customCategories
        _uiState.value = ListReceiptScanUiState.Scanning(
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
                _uiState.value = ListReceiptScanUiState.Error(
                    message = e.localizedMessage ?: "Could not load receipt photo."
                )
            }
        }
    }

    fun retryLastScan() {
        val bitmap = lastBitmap ?: run {
            _uiState.value = ListReceiptScanUiState.Idle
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
        _uiState.value = ListReceiptScanUiState.Scanning(
            previewBitmap = bitmap,
            statusLabel = "Extracting prices & matching items in your list..."
        )
        try {
            val validCodes = ShoppingCategory.entries.map { it.code }.toSet() +
                customCategories.map { it.code.uppercase() }
            val receipt = scannerService.scanReceipt(bitmap, validCodes)
            val listItems = repository.getListItemsOnce(listId)
            val recentAudits = repository.getAuditRecordsForActiveWorkspaceOnce()
            val matched = ReceiptReconciler.matchListItems(receipt, listItems, recentAudits)
            val hasUncheckedMatches = matched.any {
                it.action == ListReconcileAction.UPDATE_ITEM && it.matchedItem?.isChecked == false
            }
            _uiState.value = ListReceiptScanUiState.Review(
                receipt = receipt,
                items = matched,
                availableListItems = listItems,
                recentAudits = recentAudits,
                markMatchedAsChecked = hasUncheckedMatches,
                previewBitmap = bitmap
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "List receipt scan timed out", e)
            _uiState.value = ListReceiptScanUiState.Error(
                message = "Receipt scan timed out. Please try again with a clearer photo or better connection.",
                previewBitmap = bitmap
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "List receipt scan failed", e)
            _uiState.value = ListReceiptScanUiState.Error(
                message = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not read this receipt. Make sure the text is sharp and well lit.",
                previewBitmap = bitmap
            )
        }
    }

    fun toggleMarkMatchedAsChecked() {
        val current = _uiState.value as? ListReceiptScanUiState.Review ?: return
        _uiState.value = current.copy(markMatchedAsChecked = !current.markMatchedAsChecked)
    }

    fun toggleItemIncluded(itemId: Int) {
        val current = _uiState.value as? ListReceiptScanUiState.Review ?: return
        _uiState.value = current.copy(
            items = current.items.map { item ->
                if (item.extracted.id != itemId) {
                    item
                } else {
                    val nextAction = when {
                        item.action != ListReconcileAction.SKIP -> ListReconcileAction.SKIP
                        item.matchedItem != null -> ListReconcileAction.UPDATE_ITEM
                        else -> ListReconcileAction.ADD_NEW
                    }
                    item.copy(action = nextAction)
                }
            }
        )
    }

    fun updateItemPrice(itemId: Int, rawText: String) {
        val current = _uiState.value as? ListReceiptScanUiState.Review ?: return
        val cleaned = rawText.replace(',', '.').trim()
        val parsed = if (cleaned.isEmpty()) 0.0 else cleaned.toDoubleOrNull() ?: return
        if (!parsed.isFinite() || parsed < 0.0) return
        _uiState.value = current.copy(
            items = current.items.map { item ->
                if (item.extracted.id != itemId) {
                    item
                } else {
                    val comparison = ReceiptReconciler.findLastPriceComparison(
                        itemName = item.matchedItem?.name ?: item.extracted.name,
                        currentUnitPrice = parsed,
                        existingAudits = current.recentAudits,
                        excludeSourceItemId = item.matchedItem?.id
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
        val current = _uiState.value as? ListReceiptScanUiState.Review ?: return
        _uiState.value = current.copy(
            items = current.items.map { item ->
                if (item.extracted.id != itemId) {
                    item
                } else {
                    val step = ShoppingUnit.stepFor(item.extracted.unit)
                    val rawNext = if (deltaSign > 0) item.extracted.quantity + step else item.extracted.quantity - step
                    val clamped = rawNext.coerceAtLeast(step)
                    val rounded = ReceiptReconciler.roundMoney(clamped)
                    item.copy(extracted = item.extracted.copy(quantity = rounded))
                }
            }
        )
    }

    fun assignListItemMatch(itemId: Int, listItem: ShoppingItemEntity?) {
        val current = _uiState.value as? ListReceiptScanUiState.Review ?: return
        _uiState.value = current.copy(
            items = current.items.map { item ->
                if (item.extracted.id != itemId) {
                    item
                } else {
                    val comparison = ReceiptReconciler.findLastPriceComparison(
                        itemName = listItem?.name ?: item.extracted.name,
                        currentUnitPrice = item.extracted.unitPrice,
                        existingAudits = current.recentAudits,
                        excludeSourceItemId = listItem?.id
                    )
                    if (listItem == null) {
                        item.copy(
                            action = ListReconcileAction.ADD_NEW,
                            matchedItem = null,
                            priceComparison = comparison
                        )
                    } else {
                        item.copy(
                            action = ListReconcileAction.UPDATE_ITEM,
                            matchedItem = listItem,
                            priceComparison = comparison
                        )
                    }
                }
            }
        )
    }

    fun applyToList(
        onApplied: (ListReceiptApplyResult) -> Unit
    ) {
        val current = _uiState.value as? ListReceiptScanUiState.Review ?: return
        if (current.isApplying) return
        _uiState.value = current.copy(isApplying = true, applyError = null)
        viewModelScope.launch {
            try {
                val result = repository.applyReceiptToList(
                    listId = listId,
                    receiptDateMs = current.receipt.receiptDateMs,
                    items = current.items,
                    markMatchedAsChecked = current.markMatchedAsChecked
                )
                reset()
                onApplied(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to apply receipt prices to list", e)
                _uiState.value = current.copy(
                    isApplying = false,
                    applyError = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not save receipt prices to this list. Please try again."
                )
            }
        }
    }

    class Factory(
        private val listId: Long,
        private val repository: ShoppingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ListReceiptScanViewModel(listId, repository) as T
        }
    }
}
