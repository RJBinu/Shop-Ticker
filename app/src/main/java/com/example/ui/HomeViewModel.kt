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
import com.example.data.StapleTemplateItemEntity
import com.example.data.StapleTemplateWithItems
import com.example.data.WorkspaceCounts
import com.example.data.WorkspaceEntity
import com.example.domain.ItemSuggestion
import com.example.domain.ParserOptions
import com.example.domain.ShoppingTextParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val repository: ShoppingRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.ensureWorkspacesInitialized()
        }
    }

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val totalListCount: StateFlow<Int> = repository.allLists
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val lists: StateFlow<List<ShoppingListWithItems>> = combine(
        repository.allLists,
        settings.map { it.listSortOrder }.distinctUntilChanged(),
        _searchQuery
    ) { rawLists, sortOrder, rawQuery ->
        val query = rawQuery.trim().lowercase()
        val filtered = if (query.isEmpty()) {
            rawLists
        } else {
            rawLists.filter { relation ->
                relation.list.title.lowercase().contains(query) ||
                    relation.items.any { item ->
                        item.name.lowercase().contains(query) ||
                            item.note.lowercase().contains(query)
                    }
            }
        }
        val secondaryComparator: Comparator<ShoppingListWithItems> = when (sortOrder) {
            ListSortOrder.NEWEST_FIRST -> compareByDescending<ShoppingListWithItems> { it.list.createdAt }
                .thenByDescending { it.list.id }
            ListSortOrder.OLDEST_FIRST -> compareBy<ShoppingListWithItems> { it.list.createdAt }
                .thenBy { it.list.id }
            ListSortOrder.NAME_ASC -> compareBy<ShoppingListWithItems> { it.list.title.lowercase() }
            ListSortOrder.MOST_REMAINING -> compareByDescending<ShoppingListWithItems> {
                it.items.count { item -> !item.isChecked }
            }.thenByDescending { it.list.createdAt }
        }
        filtered.sortedWith(
            compareByDescending<ShoppingListWithItems> { it.list.isPinned }
                .then(secondaryComparator)
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    val trashedLists: StateFlow<List<ShoppingListWithItems>> = repository.trashedLists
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

    val itemSuggestions: StateFlow<List<ItemSuggestion>> = repository.itemSuggestions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val backupStatus: StateFlow<BackupStatus> = repository.backupStatus

    val workspaces: StateFlow<List<WorkspaceEntity>> = repository.allWorkspaces
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeWorkspace: StateFlow<WorkspaceEntity?> = repository.activeWorkspace
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val workspaceCounts: StateFlow<Map<String, WorkspaceCounts>> = repository.workspaceCounts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    private val _suggestedDayTitle = MutableStateFlow("")
    val suggestedDayTitle: StateFlow<String> = _suggestedDayTitle.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun refreshSuggestedDayTitle() {
        viewModelScope.launch {
            _suggestedDayTitle.value = repository.suggestUniqueDayTitle()
        }
    }

    fun switchWorkspace(workspaceId: String) {
        viewModelScope.launch {
            repository.switchWorkspace(workspaceId)
            _suggestedDayTitle.value = repository.suggestUniqueDayTitle()
        }
    }

    fun createWorkspace(name: String, iconKey: String, colorIndex: Int) {
        viewModelScope.launch {
            val created = repository.createWorkspace(
                name = name,
                iconKey = iconKey,
                colorIndex = colorIndex,
                switchToCreated = true
            )
            if (created != null) {
                _suggestedDayTitle.value = repository.suggestUniqueDayTitle()
                _statusMessage.value = "Switched to ${created.name}"
            }
        }
    }

    fun updateWorkspace(workspaceId: String, name: String, iconKey: String, colorIndex: Int) {
        viewModelScope.launch {
            repository.updateWorkspace(workspaceId, name, iconKey, colorIndex)
            _statusMessage.value = "Updated account \"${name.trim().take(32)}\""
        }
    }

    fun deleteWorkspace(workspaceId: String) {
        viewModelScope.launch {
            val deleted = repository.deleteWorkspace(workspaceId)
            if (deleted) {
                _suggestedDayTitle.value = repository.suggestUniqueDayTitle()
                _statusMessage.value = "Deleted account"
            } else {
                _statusMessage.value = "Cannot delete the last remaining account"
            }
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
            val parsed = ShoppingTextParser.parseList(rawText, currentParserOptions())
            if (parsed.isEmpty()) {
                _statusMessage.value = "Add at least one item to create a list"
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

    fun toggleListPinned(listId: Long, currentPinned: Boolean) {
        viewModelScope.launch {
            repository.setListPinned(listId, !currentPinned)
        }
    }

    fun deleteList(list: ShoppingListWithItems) {
        viewModelScope.launch {
            repository.deleteList(list.list.id)
        }
    }

    fun restoreDeletedList(list: ShoppingListWithItems) {
        viewModelScope.launch {
            repository.restoreListFromTrash(list.list.id)
        }
    }

    fun restoreListFromTrash(list: ShoppingListWithItems) {
        viewModelScope.launch {
            repository.restoreListFromTrash(list.list.id)
            _statusMessage.value = "Restored \"${list.list.title}\""
        }
    }

    fun permanentlyDeleteList(list: ShoppingListWithItems) {
        viewModelScope.launch {
            repository.permanentlyDeleteList(list.list.id)
            _statusMessage.value = "Permanently deleted \"${list.list.title}\""
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            _statusMessage.value = "Trash emptied"
        }
    }

    fun duplicateList(list: ShoppingListWithItems, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val newId = repository.duplicateList(list.list.id)
            if (newId != null) {
                _statusMessage.value = "Duplicated \"${list.list.title}\""
                onCreated(newId)
            }
        }
    }

    fun moveUncheckedItemsToNewList(list: ShoppingListWithItems, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val newId = repository.moveUncheckedItemsToNewList(list.list.id)
            if (newId != null) {
                _statusMessage.value = "Moved remaining items to a new list"
                onCreated(newId)
            } else {
                _statusMessage.value = "No unchecked items left to move"
            }
        }
    }

    fun mergeLists(
        sourceList: ShoppingListWithItems,
        targetList: ShoppingListWithItems,
        moveSourceToTrash: Boolean
    ) {
        viewModelScope.launch {
            val count = repository.mergeLists(
                sourceListId = sourceList.list.id,
                targetListId = targetList.list.id,
                deleteSourceAfterMerge = moveSourceToTrash
            )
            _statusMessage.value = if (count > 0) {
                "Merged $count item${if (count == 1) "" else "s"} into \"${targetList.list.title}\""
            } else {
                "No items to merge from \"${sourceList.list.title}\""
            }
        }
    }

    fun createListFromNote(title: String, body: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val newId = repository.createListFromNote(title, body)
            if (newId != null) {
                onCreated(newId)
            } else {
                _statusMessage.value = "Add at least one item line in the note to create a list"
            }
        }
    }

    fun updateItemDetails(
        item: ShoppingItemEntity,
        name: String,
        quantity: Double,
        unit: String,
        category: String,
        note: String = item.note
    ) {
        viewModelScope.launch {
            repository.updateItemDetails(item, name, quantity, unit, category, note)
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

    fun createListFromTemplate(templateId: Long, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val newId = repository.createListFromTemplate(templateId)
            if (newId != null) {
                onCreated(newId)
            } else {
                _statusMessage.value = "Template is no longer available"
            }
        }
    }

    fun saveListAsTemplate(listId: Long, customTitle: String?) {
        viewModelScope.launch {
            val savedId = repository.saveListAsTemplate(listId, customTitle)
            _statusMessage.value = if (savedId != null) {
                "Saved as staple template"
            } else {
                "Add at least one item before saving a template"
            }
        }
    }

    fun createEmptyTemplate(title: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.createEmptyTemplate(title)
            onCreated(id)
        }
    }

    fun renameTemplate(templateId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameTemplate(templateId, newTitle)
        }
    }

    fun deleteTemplate(templateId: Long) {
        viewModelScope.launch {
            repository.deleteTemplate(templateId)
            _statusMessage.value = "Deleted staple template"
        }
    }

    fun addTemplateItem(
        templateId: Long,
        rawInput: String,
        overrideQuantity: Double? = null,
        overrideUnit: String? = null,
        overrideCategory: String? = null,
        overrideNote: String = ""
    ) {
        viewModelScope.launch {
            repository.addTemplateItem(
                templateId = templateId,
                rawNameInput = rawInput,
                overrideQuantity = overrideQuantity,
                overrideUnit = overrideUnit,
                overrideCategory = overrideCategory,
                overrideNote = overrideNote
            )
        }
    }

    fun updateTemplateItemDetails(
        item: StapleTemplateItemEntity,
        name: String,
        quantity: Double,
        unit: String,
        category: String,
        note: String
    ) {
        viewModelScope.launch {
            repository.updateTemplateItemDetails(item, name, quantity, unit, category, note)
        }
    }

    fun deleteTemplateItem(itemId: Long, templateId: Long) {
        viewModelScope.launch {
            repository.deleteTemplateItem(itemId, templateId)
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
            val error = repository.backupStatus.value.lastError
            _statusMessage.value = if (error == null) {
                "Auto-backup folder set to $label"
            } else {
                error
            }
        }
    }

    fun retryAutoBackup() {
        viewModelScope.launch {
            repository.runManualAutoBackupNow()
            val status = repository.backupStatus.value
            _statusMessage.value = status.lastError
                ?: "Backup saved to ${status.activeLocationLabel}"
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
