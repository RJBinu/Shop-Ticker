package com.example.data

import android.net.Uri
import com.example.domain.DayNameFormatter
import com.example.domain.ParsedShoppingItem
import com.example.domain.ParserOptions
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingTextParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ShoppingRepository(
    private val dao: ShoppingDao,
    private val backupManager: LocalBackupManager,
    private val settingsRepository: SettingsRepository
) {
    private val backupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val allLists: Flow<List<ShoppingListWithItems>> = dao.observeAllListsWithItems()
    val backupStatus: StateFlow<BackupStatus> = backupManager.status

    fun observeList(listId: Long): Flow<ShoppingListWithItems?> = dao.observeListWithItems(listId)

    suspend fun suggestUniqueDayTitle(timestampMillis: Long = System.currentTimeMillis()): String {
        val currentSettings = settingsRepository.settings.first()
        val base = DayNameFormatter.baseNameForTimestamp(
            timestampMillis = timestampMillis,
            style = currentSettings.dayFormatStyle,
            prefix = currentSettings.listNamePrefix
        )
        val existing = dao.getTitlesStartingWith(base)
        return DayNameFormatter.uniqueDayName(
            timestampMillis = timestampMillis,
            existingTitlesWithSamePrefix = existing,
            style = currentSettings.dayFormatStyle,
            prefix = currentSettings.listNamePrefix
        )
    }

    suspend fun createListFromParsedItems(
        items: List<ParsedShoppingItem>,
        customTitle: String? = null
    ): Long {
        val currentSettings = settingsRepository.settings.first()
        val now = System.currentTimeMillis()
        val resolvedTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: suggestUniqueDayTitle(now)

        val listEntity = ShoppingListEntity(
            title = resolvedTitle,
            createdAt = now,
            updatedAt = now
        )
        val itemEntities = items.mapIndexed { index, parsed ->
            val categoryCode = if (currentSettings.autoInferCategory) {
                ShoppingCategory.inferFromName(parsed.name).code
            } else {
                ShoppingCategory.OTHER.code
            }
            ShoppingItemEntity(
                listId = 0L,
                name = parsed.name,
                quantity = parsed.quantity,
                unit = parsed.unit,
                category = categoryCode,
                isChecked = false,
                sortOrder = index,
                createdAt = now
            )
        }
        val listId = dao.insertListWithItems(listEntity, itemEntities)
        triggerAutoBackupIfEnabled()
        return listId
    }

    suspend fun createEmptyDayList(): Long {
        return createListFromParsedItems(emptyList(), null)
    }

    suspend fun restoreList(snapshot: ShoppingListWithItems): Long {
        val id = dao.insertListWithItems(
            snapshot.list.copy(id = 0L),
            snapshot.items.map { it.copy(id = 0L) }
        )
        triggerAutoBackupIfEnabled()
        return id
    }

    suspend fun renameList(listId: Long, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        dao.updateListTitle(listId, trimmed, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteList(listId: Long) {
        dao.deleteListById(listId)
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteAllLists() {
        dao.deleteAllLists()
        triggerAutoBackupIfEnabled()
    }

    suspend fun addParsedItemsToList(listId: Long, items: List<ParsedShoppingItem>) {
        if (items.isEmpty()) return
        val currentSettings = settingsRepository.settings.first()
        val now = System.currentTimeMillis()
        val startOrder = dao.getMaxSortOrder(listId) + 1
        val entities = items.mapIndexed { index, parsed ->
            val categoryCode = if (currentSettings.autoInferCategory) {
                ShoppingCategory.inferFromName(parsed.name).code
            } else {
                ShoppingCategory.OTHER.code
            }
            ShoppingItemEntity(
                listId = listId,
                name = parsed.name,
                quantity = parsed.quantity,
                unit = parsed.unit,
                category = categoryCode,
                isChecked = false,
                sortOrder = startOrder + index,
                createdAt = now
            )
        }
        dao.insertItems(entities)
        dao.touchListUpdatedAt(listId, now)
        triggerAutoBackupIfEnabled()
    }

    suspend fun addSingleItem(
        listId: Long,
        rawNameInput: String,
        overrideQuantity: Double? = null,
        overrideUnit: String? = null,
        overrideCategory: String? = null
    ) {
        val currentSettings = settingsRepository.settings.first()
        val parserOptions = ParserOptions(
            defaultUnit = currentSettings.defaultUnit,
            defaultQuantity = currentSettings.defaultQuantity,
            trailingNumberAsQuantity = currentSettings.trailingNumberAsQuantity,
            stripBulletsAndNumbers = currentSettings.stripBulletsAndNumbers
        )
        val parsed = ShoppingTextParser.parseSingleLine(rawNameInput, parserOptions) ?: return
        val finalQty = overrideQuantity?.takeIf { it > 0.0 } ?: parsed.quantity
        val finalUnit = overrideUnit?.trim()?.takeIf { it.isNotEmpty() } ?: parsed.unit
        val finalCategory = overrideCategory?.takeIf { it.isNotBlank() }
            ?: if (currentSettings.autoInferCategory) {
                ShoppingCategory.inferFromName(parsed.name).code
            } else {
                ShoppingCategory.OTHER.code
            }
        val now = System.currentTimeMillis()
        val nextOrder = dao.getMaxSortOrder(listId) + 1
        dao.insertItem(
            ShoppingItemEntity(
                listId = listId,
                name = parsed.name,
                quantity = finalQty,
                unit = finalUnit,
                category = finalCategory,
                isChecked = false,
                sortOrder = nextOrder,
                createdAt = now
            )
        )
        dao.touchListUpdatedAt(listId, now)
        triggerAutoBackupIfEnabled()
    }

    suspend fun toggleItemChecked(item: ShoppingItemEntity) {
        dao.updateItem(item.copy(isChecked = !item.isChecked))
        dao.touchListUpdatedAt(item.listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateItemDetails(
        item: ShoppingItemEntity,
        name: String,
        quantity: Double,
        unit: String,
        category: String = item.category
    ) {
        val cleanName = name.trim().ifEmpty { item.name }
        val safeQty = if (quantity > 0.0) quantity else item.quantity
        val cleanUnit = unit.trim().ifEmpty { "pcs" }
        val cleanCategory = ShoppingCategory.fromCode(category).code
        dao.updateItem(
            item.copy(
                name = cleanName,
                quantity = safeQty,
                unit = cleanUnit,
                category = cleanCategory
            )
        )
        dao.touchListUpdatedAt(item.listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun restoreItem(item: ShoppingItemEntity) {
        dao.insertItem(item.copy(id = 0L))
        dao.touchListUpdatedAt(item.listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteItem(itemId: Long, listId: Long) {
        dao.deleteItemById(itemId)
        dao.touchListUpdatedAt(listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun setAllChecked(listId: Long, checked: Boolean) {
        dao.setAllItemsChecked(listId, checked)
        dao.touchListUpdatedAt(listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteCheckedItems(listId: Long) {
        dao.deleteCheckedItems(listId)
        dao.touchListUpdatedAt(listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun exportBackupToUri(uri: Uri): Result<Int> {
        val all = dao.getAllListsWithItemsOnce()
        return backupManager.exportToUri(uri, all)
    }

    suspend fun importBackupFromUri(uri: Uri): Result<Int> {
        val parsed = backupManager.importFromUri(uri)
        return parsed.map { entries ->
            dao.replaceAllFromBackup(entries)
            triggerAutoBackupIfEnabled()
            entries.size
        }
    }

    suspend fun restoreLatestLocalAutoBackup(): Result<Int> {
        val folderUri = settingsRepository.settings.first().autoBackupFolderUri
        val entries = backupManager.readAutoBackupIfAvailable(customFolderUri = folderUri)
            ?: return Result.failure(IllegalStateException("No automatic local backup found yet"))
        dao.replaceAllFromBackup(entries)
        triggerAutoBackupIfEnabled()
        return Result.success(entries.size)
    }

    suspend fun runManualAutoBackupNow() {
        val folderUri = settingsRepository.settings.first().autoBackupFolderUri
        val all = dao.getAllListsWithItemsOnce()
        backupManager.writeAutoBackup(all, customFolderUri = folderUri)
    }

    private fun triggerAutoBackupIfEnabled() {
        backupScope.launch {
            val currentSettings = settingsRepository.settings.first()
            if (currentSettings.autoBackupEnabled) {
                val all = dao.getAllListsWithItemsOnce()
                backupManager.writeAutoBackup(
                    lists = all,
                    customFolderUri = currentSettings.autoBackupFolderUri
                )
            }
        }
    }
}
