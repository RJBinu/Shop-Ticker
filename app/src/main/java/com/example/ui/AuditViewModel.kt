package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.ShoppingRepository
import com.example.domain.AuditAnalytics
import com.example.domain.AuditComputationResult
import com.example.domain.AuditPeriod
import com.example.domain.AuditSortField
import com.example.domain.AuditViewMode
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingUnit
import com.example.domain.SortDirection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuditFilterControls(
    val period: AuditPeriod = AuditPeriod.WEEK,
    val periodOffset: Int = 0,
    val sortField: AuditSortField = AuditSortField.SHOPPED_AT,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val viewMode: AuditViewMode = AuditViewMode.ENTRIES,
    val searchQuery: String = "",
    val categoryFilter: ShoppingCategory? = null,
    val unitFilter: String? = null,
    val listTitleFilter: String? = null
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            categoryFilter != null ||
            unitFilter != null ||
            listTitleFilter != null
}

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
    val totalAllTimeCount: Int = 0
)

class AuditViewModel(
    private val repository: ShoppingRepository,
    private val settingsFlow: kotlinx.coroutines.flow.Flow<AppSettings>
) : ViewModel() {

    private val controls = MutableStateFlow(AuditFilterControls())

    val uiState: StateFlow<AuditUiState> = combine(
        repository.allAuditRecords,
        controls,
        settingsFlow
    ) { allRecords, currentControls, settings ->
        val effectiveUnitFilter = currentControls.unitFilter
        val result = AuditAnalytics.analyze(
            allRecords = allRecords,
            period = currentControls.period,
            periodOffset = currentControls.periodOffset,
            sortField = currentControls.sortField,
            sortDirection = currentControls.sortDirection,
            searchQuery = currentControls.searchQuery,
            categoryFilter = currentControls.categoryFilter,
            unitFilter = effectiveUnitFilter,
            listTitleFilter = currentControls.listTitleFilter
        )
        AuditUiState(
            controls = currentControls,
            analytics = result,
            settings = settings,
            totalAllTimeCount = allRecords.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AuditUiState()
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
        controls.value = controls.value.copy(searchQuery = query)
    }

    fun setCategoryFilter(category: ShoppingCategory?) {
        val current = controls.value
        controls.value = current.copy(
            categoryFilter = if (current.categoryFilter == category) null else category
        )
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
        controls.value = controls.value.copy(
            searchQuery = "",
            categoryFilter = null,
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
