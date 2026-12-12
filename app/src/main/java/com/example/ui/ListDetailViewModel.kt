package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.ItemSortOrder
import com.example.data.SettingsRepository
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListWithItems
import com.example.data.ShoppingRepository
import com.example.domain.ParserOptions
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingTextParser
import com.example.domain.formatQuantityWithUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ListDetailUiState(
    val isLoading: Boolean = true,
    val listTitle: String = "",
    val createdAt: Long = 0L,
    val allUncheckedCount: Int = 0,
    val allCheckedCount: Int = 0,
    val uncheckedItems: List<ShoppingItemEntity> = emptyList(),
    val checkedItems: List<ShoppingItemEntity> = emptyList(),
    val availableCategories: List<ShoppingCategory> = emptyList(),
    val selectedCategoryFilter: ShoppingCategory? = null,
    val groupByCategory: Boolean = false,
    val settings: AppSettings = AppSettings()
) {
    val totalCount: Int get() = allUncheckedCount + allCheckedCount
    val checkedCount: Int get() = allCheckedCount
    val progress: Float
        get() = if (totalCount == 0) 0f else checkedCount.toFloat() / totalCount.toFloat()
}

class ListDetailViewModel(
    private val listId: Long,
    private val repository: ShoppingRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val selectedCategoryFilter = MutableStateFlow<ShoppingCategory?>(null)
    private val groupByCategoryOverride = MutableStateFlow<Boolean?>(null)

    val uiState: StateFlow<ListDetailUiState> = combine(
        repository.observeList(listId),
        selectedCategoryFilter,
        groupByCategoryOverride,
        settingsRepository.settings
    ) { relation: ShoppingListWithItems?,
        filter: ShoppingCategory?,
        groupedOverride: Boolean?,
        currentSettings: AppSettings ->
        if (relation == null) {
            ListDetailUiState(isLoading = false, settings = currentSettings)
        } else {
            val sorted = when (currentSettings.itemSortOrder) {
                ItemSortOrder.ORIGINAL -> relation.items.sortedWith(compareBy({ it.sortOrder }, { it.id }))
                ItemSortOrder.NAME_ASC -> relation.items.sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
                ItemSortOrder.CATEGORY -> relation.items.sortedWith(
                    compareBy({ ShoppingCategory.fromCode(it.category).ordinal }, { it.sortOrder }, { it.id })
                )
            }
            val presentCategories = sorted
                .map { ShoppingCategory.fromCode(it.category) }
                .distinct()
                .sortedBy { it.ordinal }

            val effectiveFilter = if (filter != null && filter in presentCategories) filter else null
            val filtered = if (effectiveFilter == null) {
                sorted
            } else {
                sorted.filter { ShoppingCategory.fromCode(it.category) == effectiveFilter }
            }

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
                settings = currentSettings
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ListDetailUiState(isLoading = true)
    )

    fun selectCategoryFilter(category: ShoppingCategory?) {
        selectedCategoryFilter.value = if (selectedCategoryFilter.value == category) null else category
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
        overrideCategory: String?
    ) {
        viewModelScope.launch {
            repository.addSingleItem(
                listId = listId,
                rawNameInput = rawInput,
                overrideQuantity = overrideQuantity,
                overrideUnit = overrideUnit,
                overrideCategory = overrideCategory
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
            val parsed = ShoppingTextParser.parseVerticalList(rawText, options)
            repository.addParsedItemsToList(listId, parsed)
        }
    }

    fun updateItemDetails(
        item: ShoppingItemEntity,
        name: String,
        quantity: Double,
        unit: String,
        category: String
    ) {
        viewModelScope.launch {
            repository.updateItemDetails(item, name, quantity, unit, category)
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
