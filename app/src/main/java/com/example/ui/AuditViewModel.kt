package com.example.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.AuditRecordEntity
import com.example.data.ShoppingListWithItems
import com.example.data.ShoppingRepository
import com.example.domain.AuditAnalytics
import com.example.domain.AuditComputationResult
import com.example.domain.AuditPeriod
import com.example.domain.AuditSortField
import com.example.domain.AuditViewMode
import com.example.domain.ShoppingCategory
import com.example.domain.SortDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class AuditFilterControls(
    val period: AuditPeriod = AuditPeriod.WEEK,
    val periodOffset: Int = 0,
    val sortField: AuditSortField = AuditSortField.SHOPPED_AT,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val viewMode: AuditViewMode = AuditViewMode.ENTRIES,
    val searchQuery: String = "",
    val categoryCodeFilter: String? = null,
    val unitFilter: String? = null,
    val listTitleFilter: String? = null
) {
    val hasActiveDropdownFilters: Boolean
        get() = categoryCodeFilter != null ||
            unitFilter != null ||
            listTitleFilter != null

    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() || hasActiveDropdownFilters
}

@Immutable
data class AuditUiState(
    val controls: AuditFilterControls = AuditFilterControls(),
    val analytics: AuditComputationResult = AuditAnalytics.analyze(
        allRecords = emptyList(),
        period = AuditPeriod.WEEK,
        periodOffset = 0,
        sortField = AuditSortField.SHOPPED_AT,
        sortDirection = SortDirection.DESCENDING
    ),
    val settings: AppSettings = AppSettings(),
    val totalAllTimeCount: Int = 0,
    val allAuditRecords: List<AuditRecordEntity> = emptyList()
)

class AuditViewModel(
    private val repository: ShoppingRepository,
    private val settingsFlow: kotlinx.coroutines.flow.Flow<AppSettings>
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val controls = MutableStateFlow(AuditFilterControls())

    private val computedAuditFlow = combine(
        repository.allAuditRecords,
        controls,
        _searchQuery,
        settingsFlow.map { it.customCategories to it.categoryOrder }.distinctUntilChanged()
    ) { allRecords, currentControls, query, (customCategories, categoryOrder) ->
        val effectiveControls = currentControls.copy(searchQuery = query)
        val result = AuditAnalytics.analyze(
            allRecords = allRecords,
            period = effectiveControls.period,
            periodOffset = effectiveControls.periodOffset,
            sortField = effectiveControls.sortField,
            sortDirection = effectiveControls.sortDirection,
            searchQuery = query,
            categoryCodeFilter = effectiveControls.categoryCodeFilter,
            customCategories = customCategories,
            categoryOrder = categoryOrder,
            unitFilter = effectiveControls.unitFilter,
            listTitleFilter = effectiveControls.listTitleFilter
        )
        AuditUiState(
            controls = effectiveControls,
            analytics = result,
            totalAllTimeCount = allRecords.size,
            allAuditRecords = allRecords
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<AuditUiState> = combine(
        computedAuditFlow,
        _searchQuery,
        settingsFlow.distinctUntilChanged()
    ) { computedState, liveQuery, settings ->
        computedState.copy(
            controls = computedState.controls.copy(searchQuery = liveQuery),
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AuditUiState()
    )

    val targetLists: StateFlow<List<ShoppingListWithItems>> = repository.allLists
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setPeriod(period: AuditPeriod) {
        controls.value = controls.value.copy(
            period = period,
            periodOffset = 0
        )
    }

    fun stepPeriod(delta: Int) {
        val current = controls.value
        if (current.period == AuditPeriod.ALL) return
        val nextOffset = (current.periodOffset + delta).coerceAtMost(0)
        controls.value = current.copy(periodOffset = nextOffset)
    }

    fun setViewMode(mode: AuditViewMode) {
        controls.value = controls.value.copy(viewMode = mode)
    }

    fun selectSortField(field: AuditSortField) {
        val current = controls.value
        if (current.sortField == field) {
            val nextDir = if (current.sortDirection == SortDirection.DESCENDING) {
                SortDirection.ASCENDING
            } else {
                SortDirection.DESCENDING
            }
            controls.value = current.copy(sortDirection = nextDir)
        } else {
            val defaultDir = when (field) {
                AuditSortField.ITEM_NAME,
                AuditSortField.UNIT,
                AuditSortField.CATEGORY,
                AuditSortField.LIST_TITLE,
                AuditSortField.DAY_OF_WEEK -> SortDirection.ASCENDING

                AuditSortField.SHOPPED_AT,
                AuditSortField.QUANTITY,
                AuditSortField.FREQUENCY -> SortDirection.DESCENDING
            }
            controls.value = current.copy(
                sortField = field,
                sortDirection = defaultDir
            )
        }
    }

    fun toggleSortDirection() {
        val current = controls.value
        val nextDir = if (current.sortDirection == SortDirection.DESCENDING) {
            SortDirection.ASCENDING
        } else {
            SortDirection.DESCENDING
        }
        controls.value = current.copy(sortDirection = nextDir)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(categoryCode: String?) {
        val current = controls.value
        val next = if (current.categoryCodeFilter.equals(categoryCode, ignoreCase = true)) {
            null
        } else {
            categoryCode
        }
        controls.value = current.copy(categoryCodeFilter = next)
    }

    fun setUnitFilter(unit: String?) {
        val current = controls.value
        val next = if (current.unitFilter.equals(unit, ignoreCase = true)) null else unit
        controls.value = current.copy(unitFilter = next)
    }

    fun setListTitleFilter(listTitle: String?) {
        val current = controls.value
        val next = if (current.listTitleFilter.equals(listTitle, ignoreCase = true)) null else listTitle
        controls.value = current.copy(listTitleFilter = next)
    }

    fun clearAllFilters() {
        _searchQuery.value = ""
        controls.value = controls.value.copy(
            searchQuery = "",
            categoryCodeFilter = null,
            unitFilter = null,
            listTitleFilter = null
        )
    }

    fun deleteAuditRecord(auditId: Long) {
        viewModelScope.launch {
            repository.deleteAuditRecord(auditId)
        }
    }

    fun clearAuditHistory() {
        viewModelScope.launch {
            repository.clearAllAuditRecords()
        }
    }

    fun addAuditItemToList(
        targetListId: Long?,
        name: String,
        quantity: Double,
        unit: String,
        category: String,
        onComplete: (listId: Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val resolvedId = repository.addAuditItemToList(
                targetListId = targetListId,
                name = name,
                quantity = quantity,
                unit = unit,
                category = category
            )
            onComplete(resolvedId)
        }
    }

    class Factory(
        private val repository: ShoppingRepository,
        private val settingsFlow: kotlinx.coroutines.flow.Flow<AppSettings>
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuditViewModel(repository, settingsFlow) as T
        }
    }
}
