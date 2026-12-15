package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.BackupStatus
import com.example.data.ListSortOrder
import com.example.data.SettingsRepository
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListWithItems
import com.example.data.ShoppingRepository
import com.example.domain.ParserOptions
import com.example.domain.ShoppingTextParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val repository: ShoppingRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    val lists: StateFlow<List<ShoppingListWithItems>> = combine(
        repository.allLists,
        settings
    ) { rawLists, currentSettings ->
        when (currentSettings.listSortOrder) {
            ListSortOrder.NEWEST_FIRST -> rawLists.sortedByDescending { it.list.createdAt }
            ListSortOrder.OLDEST_FIRST -> rawLists.sortedBy { it.list.createdAt }
            ListSortOrder.NAME_ASC -> rawLists.sortedBy { it.list.title.lowercase() }
            ListSortOrder.MOST_REMAINING -> rawLists.sortedByDescending {
                it.items.count { item -> !item.isChecked }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val backupStatus: StateFlow<BackupStatus> = repository.backupStatus

    private val _suggestedDayTitle = MutableStateFlow("")
    val suggestedDayTitle: StateFlow<String> = _suggestedDayTitle.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun refreshSuggestedDayTitle() {
        viewModelScope.launch {
            _suggestedDayTitle.value = repository.suggestUniqueDayTitle()
        }
    }

    fun currentParserOptions(): ParserOptions {
        val s = settings.value
        return ParserOptions(
            defaultUnit = s.defaultUnit,
            defaultQuantity = s.defaultQuantity,
            trailingNumberAsQuantity = s.trailingNumberAsQuantity,
            stripBulletsAndNumbers = s.stripBulletsAndNumbers
        )
    }

    fun createListFromText(
        rawText: String,
        customTitle: String?,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val parsed = ShoppingTextParser.parseVerticalList(rawText, currentParserOptions())
            if (parsed.isEmpty()) {
                _statusMessage.value = "Add at least one item line to create a list"
                return@launch
            }
            val newId = repository.createListFromParsedItems(parsed, customTitle)
            onCreated(newId)
        }
    }

    fun createEmptyList(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val newId = repository.createEmptyDayList()
            onCreated(newId)
        }
    }

    fun renameList(listId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameList(listId, newTitle)
        }
    }

    fun deleteList(list: ShoppingListWithItems) {
        viewModelScope.launch {
            repository.deleteList(list.list.id)
        }
    }

    fun restoreDeletedList(list: ShoppingListWithItems) {
        viewModelScope.launch {
            repository.restoreList(list)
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

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            repository.exportBackupToUri(uri)
                .onSuccess { count ->
                    _statusMessage.value = "Exported $count list${if (count == 1) "" else "s"} to backup file"
                }
                .onFailure {
                    _statusMessage.value = "Could not export backup file"
                }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            repository.importBackupFromUri(uri)
                .onSuccess { count ->
                    _statusMessage.value = "Restored $count list${if (count == 1) "" else "s"} from backup"
                }
                .onFailure {
                    _statusMessage.value = "Invalid or unreadable backup file"
                }
        }
    }

    fun restoreAutoBackup() {
        viewModelScope.launch {
            repository.restoreLatestLocalAutoBackup()
                .onSuccess { count ->
                    _statusMessage.value = "Restored $count list${if (count == 1) "" else "s"} from auto-backup"
                }
                .onFailure { err ->
                    _statusMessage.value = err.message ?: "No auto-backup available"
                }
        }
    }

    fun setAutoBackupFolder(uri: String, label: String) {
        viewModelScope.launch {
            settingsRepository.setAutoBackupFolder(uri, label)
            repository.runManualAutoBackupNow()
            _statusMessage.value = "Auto-backup folder set to $label"
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    class Factory(
        private val repository: ShoppingRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository, settingsRepository) as T
        }
    }
}
