package com.example.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.ItemSortOrder
import com.example.data.SettingsRepository
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListWithItems
import com.example.data.ShoppingRepository
import com.example.data.StapleTemplateWithItems
import com.example.domain.CategoryInfo
import com.example.domain.ItemSuggestion
import com.example.domain.ParserOptions
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingTextParser
import com.example.domain.formatQuantityWithUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class ListDetailUiState(
    val isLoading: Boolean = true,
    val listTitle: String = "",
    val createdAt: Long = 0L,
    val allUncheckedCount: Int = 0,
    val allCheckedCount: Int = 0,
    val uncheckedItems: List<ShoppingItemEntity> = emptyList(),
    val checkedItems: List<ShoppingItemEntity> = emptyList(),
    val availableCategories: List<CategoryInfo> = emptyList(),
    val selectedCategoryFilter: CategoryInfo? = null,
    val groupByCategory: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val budget: Double? = null,
    val totalEstimatedCost: Double = 0.0,
    val checkedCost: Double = 0.0,
    val pricedItemCount: Int = 0,
    val unpricedItemCount: Int = 0
) {
    val totalCount: Int get() = allUncheckedCount + allCheckedCount
    val checkedCount: Int get() = allCheckedCount
    val progress: Float
        get() = if (totalCount == 0) 0f else checkedCount.toFloat() / totalCount.toFloat()
    val remainingBudget: Double?
        get() = budget?.let { it - totalEstimatedCost }
    val isOverBudget: Boolean
        get() = budget != null && totalEstimatedCost > budget + 0.0001
    val budgetProgress: Float
        get() = when {
            budget == null -> 0f
            budget <= 0.0 -> if (totalEstimatedCost > 0.0) 1f else 0f
            else -> (totalEstimatedCost / budget).toFloat().coerceIn(0f, 1f)
        }
}

class ListDetailViewModel(
    private val listId: Long,
    private val repository: ShoppingRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val selectedCategoryFilterCode = MutableStateFlow<String?>(null)
    private val groupByCategoryOverride = MutableStateFlow<Boolean?>(null)

    val uiState: StateFlow<ListDetailUiState> = combine(
        repository.observeList(listId),
        selectedCategoryFilterCode,
        groupByCategoryOverride,
        settingsRepository.settings
    ) { relation: ShoppingListWithItems?,
        filterCode: String?,
        groupedOverride: Boolean?,
        currentSettings: AppSettings ->
        if (relation == null) {
            ListDetailUiState(isLoading = false, settings = currentSettings)
        } else {
            val customCategories = currentSettings.customCategories
            val categoryOrder = currentSettings.categoryOrder
            val sorted = when (currentSettings.itemSortOrder) {
                ItemSortOrder.ORIGINAL -> relation.items.sortedWith(compareBy({ it.sortOrder }, { it.id }))
                ItemSortOrder.NAME_ASC -> relation.items.sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
                ItemSortOrder.CATEGORY -> relation.items.sortedWith(
                    compareBy(
                        { ShoppingCategory.sortOrderIndex(it.category, customCategories, categoryOrder) },
                        { it.sortOrder },
                        { it.id }
                    )
                )
            }
            val presentCategories = sorted
                .map { ShoppingCategory.resolve(it.category, customCategories) }
                .distinctBy { it.code }
                .sortedBy { ShoppingCategory.sortOrderIndex(it.code, customCategories, categoryOrder) }

            val effectiveFilter = if (filterCode != null) {
                presentCategories.firstOrNull { it.code.equals(filterCode, ignoreCase = true) }
            } else {
                null
            }
            val filtered = if (effectiveFilter == null) {
                sorted
            } else {
                sorted.filter {
                    ShoppingCategory.resolve(it.category, customCategories).code
                        .equals(effectiveFilter.code, ignoreCase = true)
                }
            }

            val pricedItems = sorted.filter { it.unitPrice != null }
            val totalEstimated = pricedItems.sumOf { it.lineTotal ?: 0.0 }
            val checkedTotal = pricedItems.filter { it.isChecked }.sumOf { it.lineTotal ?: 0.0 }

            ListDetailUiState(
                isLoading = false,
                listTitle = relation.list.title,
                createdAt = relation.list.createdAt,
                allUncheckedCount = sorted.count { !it.isChecked },
                allCheckedCount = sorted.count { it.isChecked },
                uncheckedItems = filtered.filter { !it.isChecked },
                checkedItems = filtered.filter { it.isChecked },
                availableCategories = presentCategories,
                selectedCategoryFilter = effectiveFilter,
                groupByCategory = groupedOverride ?: currentSettings.defaultGroupByCategory,
                settings = currentSettings,
                budget = relation.list.budget,
                totalEstimatedCost = totalEstimated,
                checkedCost = checkedTotal,
                pricedItemCount = pricedItems.size,
                unpricedItemCount = sorted.size - pricedItems.size
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ListDetailUiState(isLoading = true)
        )

    val itemSuggestions: StateFlow<List<ItemSuggestion>> = repository.itemSuggestions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val templates: StateFlow<List<StapleTemplateWithItems>> = repository.allTemplates
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val otherLists: StateFlow<List<ShoppingListWithItems>> = repository.allLists
        .map { all -> all.filter { it.list.id != listId } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun selectCategoryFilter(categoryCode: String?) {
        selectedCategoryFilterCode.value = if (
            categoryCode != null &&
            selectedCategoryFilterCode.value.equals(categoryCode, ignoreCase = true)
        ) {
            null
        } else {
            categoryCode
        }
    }

    fun toggleGroupByCategory() {
        val current = groupByCategoryOverride.value ?: uiState.value.settings.defaultGroupByCategory
        groupByCategoryOverride.value = !current
    }

    fun toggleItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repository.toggleItemChecked(item)
        }
    }

    fun addQuickItem(
        rawInput: String,
        overrideQuantity: Double?,
        overrideUnit: String?,
        overrideCategory: String?,
        overrideNote: String = "",
        overrideUnitPrice: Double? = null
    ) {
        viewModelScope.launch {
            repository.addSingleItem(
                listId = listId,
                rawNameInput = rawInput,
                overrideQuantity = overrideQuantity,
                overrideUnit = overrideUnit,
                overrideCategory = overrideCategory,
                overrideNote = overrideNote,
                overrideUnitPrice = overrideUnitPrice
            )
        }
    }

    fun appendVerticalText(rawText: String) {
        viewModelScope.launch {
            val s = settingsRepository.settings.first()
            val options = ParserOptions(
                defaultUnit = s.defaultUnit,
                defaultQuantity = s.defaultQuantity,
                trailingNumberAsQuantity = s.trailingNumberAsQuantity,
                stripBulletsAndNumbers = s.stripBulletsAndNumbers
            )
            val parsed = ShoppingTextParser.parseList(rawText, options)
            repository.addParsedItemsToList(listId, parsed)
        }
    }

    fun updateItemDetails(
        item: ShoppingItemEntity,
        name: String,
        quantity: Double,
        unit: String,
        category: String,
        note: String = item.note,
        unitPrice: Double? = item.unitPrice
    ) {
        viewModelScope.launch {
            repository.updateItemDetails(item, name, quantity, unit, category, note, unitPrice)
        }
    }

    fun updateItemUnitPrice(item: ShoppingItemEntity, unitPrice: Double?) {
        viewModelScope.launch {
            repository.updateItemUnitPrice(item, unitPrice)
        }
    }

    fun updateListBudget(budget: Double?) {
        viewModelScope.launch {
            repository.updateListBudget(listId, budget)
        }
    }

    fun stepItemQuantity(item: ShoppingItemEntity, deltaSign: Int) {
        viewModelScope.launch {
            repository.stepItemQuantity(item, deltaSign)
        }
    }

    fun reorderUncheckedItems(orderedItems: List<ShoppingItemEntity>) {
        if (orderedItems.isEmpty()) return
        viewModelScope.launch {
            val currentOrder = settingsRepository.settings.first().itemSortOrder
            if (currentOrder != ItemSortOrder.ORIGINAL) {
                settingsRepository.setItemSortOrder(ItemSortOrder.ORIGINAL)
            }
            val checkedIds = uiState.value.checkedItems.map { it.id }
            repository.reorderListItems(
                listId = listId,
                orderedItemIds = orderedItems.map { it.id } + checkedIds
            )
        }
    }

    fun addCustomCategory(label: String, colorIndex: Int, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val created = settingsRepository.addCustomCategory(label, colorIndex)
            if (created != null) {
                onCreated(created.code)
            }
        }
    }

    fun updateCategoryOrder(order: List<String>) {
        viewModelScope.launch {
            settingsRepository.setCategoryOrder(order)
        }
    }

    fun resetCategoryOrder() {
        viewModelScope.launch {
            settingsRepository.resetCategoryOrder()
        }
    }

    fun deleteItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repository.deleteItem(item.id, item.listId)
        }
    }

    fun restoreItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repository.restoreItem(item)
        }
    }

    fun bulkDeleteItems(itemIds: Set<Long>) {
        if (itemIds.isEmpty()) return
        viewModelScope.launch {
            repository.bulkDeleteItems(itemIds.toList(), listId)
        }
    }

    fun bulkRecategorizeItems(itemIds: Set<Long>, categoryCode: String) {
        if (itemIds.isEmpty()) return
        viewModelScope.launch {
            repository.bulkRecategorizeItems(itemIds.toList(), listId, categoryCode)
        }
    }

    fun bulkMoveItemsToExistingList(
        itemIds: Set<Long>,
        targetListId: Long,
        onComplete: (Int) -> Unit
    ) {
        if (itemIds.isEmpty()) return
        viewModelScope.launch {
            val moved = repository.bulkMoveItemsToList(listId, targetListId, itemIds.toList())
            onComplete(moved)
        }
    }

    fun bulkMoveItemsToNewList(
        itemIds: Set<Long>,
        onCreated: (Long?) -> Unit
    ) {
        if (itemIds.isEmpty()) return
        viewModelScope.launch {
            val newId = repository.bulkMoveItemsToNewList(listId, itemIds.toList())
            onCreated(newId)
        }
    }

    fun renameList(newTitle: String) {
        viewModelScope.launch {
            repository.renameList(listId, newTitle)
        }
    }

    fun uncheckAll() {
        viewModelScope.launch {
            repository.setAllChecked(listId, checked = false)
        }
    }

    fun deleteAllChecked() {
        viewModelScope.launch {
            repository.deleteCheckedItems(listId)
        }
    }

    fun saveCurrentListAsTemplate(customTitle: String?, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val savedId = repository.saveListAsTemplate(listId, customTitle)
            onComplete(savedId != null)
        }
    }

    fun appendTemplateToList(templateId: Long, onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            val addedCount = repository.appendTemplateToList(templateId, listId)
            onComplete(addedCount)
        }
    }

    fun duplicateCurrentList(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val newId = repository.duplicateList(listId)
            if (newId != null) {
                onCreated(newId)
            }
        }
    }

    fun moveUncheckedToNewList(onCreated: (Long?) -> Unit) {
        viewModelScope.launch {
            val newId = repository.moveUncheckedItemsToNewList(listId)
            onCreated(newId)
        }
    }

    fun mergeWithList(
        targetListId: Long,
        moveCurrentToTrash: Boolean,
        onMerged: (mergedCount: Int, movedCurrentToTrash: Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val mergedCount = repository.mergeLists(
                sourceListId = listId,
                targetListId = targetListId,
                deleteSourceAfterMerge = moveCurrentToTrash
            )
            onMerged(mergedCount, moveCurrentToTrash)
        }
    }

    fun buildVerticalCopyText(): String {
        val state = uiState.value
        val s = state.settings
        val items = if (s.copyOnlyUnchecked && state.uncheckedItems.isNotEmpty()) {
            state.uncheckedItems
        } else {
            state.uncheckedItems + state.checkedItems
        }
        return items.joinToString("\n") { item ->
            if (s.copyIncludeQuantities) {
                "${formatQuantityWithUnit(item.quantity, item.unit)} ${item.name}"
            } else {
                item.name
            }
        }
    }

    class Factory(
        private val listId: Long,
        private val repository: ShoppingRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ListDetailViewModel(listId, repository, settingsRepository) as T
        }
    }
}
