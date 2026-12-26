package com.example.data

import android.content.Context
import android.net.Uri
import com.example.domain.DayNameFormatter
import com.example.domain.ExtractedRecipeDraft
import com.example.domain.ItemSuggestion
import com.example.domain.ItemSuggestionEngine
import com.example.domain.ParsedShoppingItem
import com.example.domain.ParserOptions
import com.example.domain.RecipeHelpers
import com.example.domain.RecipeIngredient
import com.example.domain.RecipeJsonCodec
import com.example.domain.RecipeStep
import com.example.domain.SavedRecipe
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingTextParser
import com.example.domain.ShoppingUnit
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ShoppingRepository(
    private val dao: ShoppingDao,
    private val backupManager: LocalBackupManager,
    private val settingsRepository: SettingsRepository
) {
    private val backupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backupMutex = Mutex()
    @Volatile
    private var pendingBackupJob: Job? = null

    val allLists: Flow<List<ShoppingListWithItems>> = dao.observeAllListsWithItems()
    val trashedLists: Flow<List<ShoppingListWithItems>> = dao.observeTrashedListsWithItems()
    val allAuditRecords: Flow<List<AuditRecordEntity>> = dao.observeAllAuditRecords()
    val allNotes: Flow<List<NoteEntity>> = dao.observeAllNotes()
    val trashedNotes: Flow<List<NoteEntity>> = dao.observeTrashedNotes()
    val allTemplates: Flow<List<StapleTemplateWithItems>> = dao.observeAllTemplatesWithItems()
    val allRecipes: Flow<List<SavedRecipe>> = dao.observeAllRecipes()
        .map { entities -> entities.map { it.toDomain() } }
    val itemSuggestions: Flow<List<ItemSuggestion>> = combine(
        dao.observeAllShoppingItems(),
        dao.observeAllAuditRecords(),
        dao.observeAllTemplateItems()
    ) { items, audits, stapleItems ->
        ItemSuggestionEngine.buildSuggestions(
            listItems = items,
            auditRecords = audits,
            stapleItems = stapleItems
        )
    }.flowOn(Dispatchers.Default)
    val backupStatus: StateFlow<BackupStatus> = backupManager.status

    fun observeList(listId: Long): Flow<ShoppingListWithItems?> = dao.observeListWithItems(listId)
    fun observeTemplate(templateId: Long): Flow<StapleTemplateWithItems?> =
        dao.observeTemplateWithItems(templateId)
    fun observeRecipe(recipeId: Long): Flow<SavedRecipe?> =
        dao.observeRecipeById(recipeId).map { it?.toDomain() }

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

    suspend fun createListFromNote(title: String, body: String): Long? {
        val currentSettings = settingsRepository.settings.first()
        val options = ParserOptions(
            defaultUnit = currentSettings.defaultUnit,
            defaultQuantity = currentSettings.defaultQuantity,
            trailingNumberAsQuantity = currentSettings.trailingNumberAsQuantity,
            stripBulletsAndNumbers = currentSettings.stripBulletsAndNumbers
        )
        val parsed = ShoppingTextParser.parseList(body, options)
        if (parsed.isEmpty()) return null
        val customTitle = title.trim().takeIf { it.isNotEmpty() }
        return createListFromParsedItems(parsed, customTitle)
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

    suspend fun setListPinned(listId: Long, pinned: Boolean) {
        dao.updateListPinned(listId, pinned)
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteList(listId: Long) {
        dao.moveListToTrash(listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun restoreListFromTrash(listId: Long) {
        dao.restoreListFromTrash(listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun permanentlyDeleteList(listId: Long) {
        dao.deleteListById(listId)
    }

    suspend fun emptyTrash() {
        dao.deleteAllTrashedLists()
    }

    suspend fun duplicateList(sourceListId: Long): Long? {
        val source = dao.getListWithItemsOnce(sourceListId) ?: return null
        val now = System.currentTimeMillis()
        val baseTitle = "${source.list.title.trim().ifEmpty { "Shopping List" }} (Copy)"
        val uniqueTitle = resolveUniqueSuffixTitle(baseTitle)
        val sortedItems = source.items.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val copiedItems = sortedItems.mapIndexed { index, item ->
            ShoppingItemEntity(
                listId = 0L,
                name = item.name,
                note = item.note,
                quantity = item.quantity,
                unit = item.unit,
                category = item.category,
                isChecked = false,
                checkedAt = null,
                sortOrder = index,
                createdAt = now
            )
        }
        val newId = dao.insertListWithItems(
            list = ShoppingListEntity(
                title = uniqueTitle,
                createdAt = now,
                updatedAt = now
            ),
            items = copiedItems
        )
        triggerAutoBackupIfEnabled()
        return newId
    }

    suspend fun moveUncheckedItemsToNewList(sourceListId: Long): Long? {
        val source = dao.getListWithItemsOnce(sourceListId) ?: return null
        val unchecked = source.items
            .filter { !it.isChecked }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        if (unchecked.isEmpty()) return null
        val now = System.currentTimeMillis()
        val baseTitle = "${source.list.title.trim().ifEmpty { "Shopping List" }} (Remaining)"
        val uniqueTitle = resolveUniqueSuffixTitle(baseTitle)
        val movedItems = unchecked.mapIndexed { index, item ->
            ShoppingItemEntity(
                listId = 0L,
                name = item.name,
                note = item.note,
                quantity = item.quantity,
                unit = item.unit,
                category = item.category,
                isChecked = false,
                checkedAt = null,
                sortOrder = index,
                createdAt = now
            )
        }
        val newId = dao.insertListWithItems(
            list = ShoppingListEntity(
                title = uniqueTitle,
                createdAt = now,
                updatedAt = now
            ),
            items = movedItems
        )
        dao.deleteItemsByIds(unchecked.map { it.id })
        dao.touchListUpdatedAt(sourceListId, now)
        triggerAutoBackupIfEnabled()
        return newId
    }

    suspend fun mergeLists(
        sourceListId: Long,
        targetListId: Long,
        deleteSourceAfterMerge: Boolean = false
    ): Int {
        if (sourceListId == targetListId) return 0
        val source = dao.getListWithItemsOnce(sourceListId) ?: return 0
        val target = dao.getListWithItemsOnce(targetListId) ?: return 0
        val now = System.currentTimeMillis()
        val startOrder = dao.getMaxSortOrder(targetListId) + 1
        val plan = planListMerge(
            targetItems = target.items,
            sourceItems = source.items,
            targetListId = targetListId,
            startSortOrder = startOrder,
            nowMillis = now
        )
        for (updated in plan.itemsToUpdate) {
            dao.updateItem(updated)
        }
        if (plan.itemsToInsert.isNotEmpty()) {
            dao.insertItems(plan.itemsToInsert)
        }
        dao.touchListUpdatedAt(targetListId, now)
        if (deleteSourceAfterMerge) {
            dao.moveListToTrash(sourceListId, now)
        }
        triggerAutoBackupIfEnabled()
        return plan.mergedItemCount
    }

    private suspend fun resolveUniqueSuffixTitle(baseTitle: String): String {
        val existing = dao.getTitlesStartingWith(baseTitle)
        if (existing.none { it.equals(baseTitle, ignoreCase = true) }) return baseTitle
        var counter = 2
        while (existing.any { it.equals("$baseTitle $counter", ignoreCase = true) }) {
            counter++
        }
        return "$baseTitle $counter"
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
        overrideCategory: String? = null,
        overrideNote: String = ""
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
        val finalCategory = overrideCategory?.takeIf { it.isNotBlank() }?.let {
            ShoppingCategory.sanitizeCode(it, currentSettings.customCategories)
        } ?: if (currentSettings.autoInferCategory) {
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
                note = overrideNote.trim(),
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
        val now = System.currentTimeMillis()
        val nextChecked = !item.isChecked
        dao.updateItem(
            item.copy(
                isChecked = nextChecked,
                checkedAt = if (nextChecked) now else null
            )
        )
        if (nextChecked) {
            val listTitle = dao.getListTitleById(item.listId) ?: "Shopping List"
            dao.deleteAuditBySourceItemId(item.id)
            dao.insertAuditRecord(
                AuditRecordEntity(
                    sourceItemId = item.id,
                    listId = item.listId,
                    listTitle = listTitle,
                    itemName = item.name,
                    quantity = item.quantity,
                    unit = item.unit,
                    category = item.category,
                    shoppedAt = now
                )
            )
        } else {
            dao.deleteAuditBySourceItemId(item.id)
        }
        dao.touchListUpdatedAt(item.listId, now)
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateItemDetails(
        item: ShoppingItemEntity,
        name: String,
        quantity: Double,
        unit: String,
        category: String = item.category,
        note: String = item.note
    ) {
        val customCategories = settingsRepository.settings.first().customCategories
        val cleanName = name.trim().ifEmpty { item.name }
        val cleanNote = note.trim()
        val safeQty = if (quantity > 0.0) quantity else item.quantity
        val cleanUnit = unit.trim().ifEmpty { "pcs" }
        val cleanCategory = ShoppingCategory.sanitizeCode(category, customCategories)
        dao.updateItem(
            item.copy(
                name = cleanName,
                note = cleanNote,
                quantity = safeQty,
                unit = cleanUnit,
                category = cleanCategory
            )
        )
        if (item.isChecked) {
            dao.updateAuditForSourceItem(
                sourceItemId = item.id,
                name = cleanName,
                quantity = safeQty,
                unit = cleanUnit,
                category = cleanCategory
            )
        }
        dao.touchListUpdatedAt(item.listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun stepItemQuantity(item: ShoppingItemEntity, deltaSign: Int) {
        val step = ShoppingUnit.stepFor(item.unit)
        val rawNext = if (deltaSign > 0) item.quantity + step else item.quantity - step
        val clamped = rawNext.coerceAtLeast(step)
        val rounded = (clamped * 100.0).roundToLong() / 100.0
        dao.updateItem(item.copy(quantity = rounded))
        if (item.isChecked) {
            dao.updateAuditForSourceItem(
                sourceItemId = item.id,
                name = item.name,
                quantity = rounded,
                unit = item.unit,
                category = item.category
            )
        }
        dao.touchListUpdatedAt(item.listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun reorderListItems(listId: Long, orderedItemIds: List<Long>) {
        if (orderedItemIds.isEmpty()) return
        dao.reorderItems(orderedItemIds)
        dao.touchListUpdatedAt(listId, System.currentTimeMillis())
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

    suspend fun bulkDeleteItems(itemIds: List<Long>, listId: Long) {
        if (itemIds.isEmpty()) return
        dao.deleteItemsByIds(itemIds)
        dao.touchListUpdatedAt(listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun bulkRecategorizeItems(
        itemIds: List<Long>,
        listId: Long,
        categoryCode: String
    ) {
        if (itemIds.isEmpty()) return
        val idSet = itemIds.toSet()
        val customCategories = settingsRepository.settings.first().customCategories
        val cleanCategory = ShoppingCategory.sanitizeCode(categoryCode, customCategories)
        dao.updateCategoryForItems(itemIds, cleanCategory)
        val checkedItems = dao.getItemsForList(listId).filter { it.id in idSet && it.isChecked }
        for (item in checkedItems) {
            dao.updateAuditForSourceItem(
                sourceItemId = item.id,
                name = item.name,
                quantity = item.quantity,
                unit = item.unit,
                category = cleanCategory
            )
        }
        dao.touchListUpdatedAt(listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun bulkMoveItemsToList(
        sourceListId: Long,
        targetListId: Long,
        itemIds: List<Long>
    ): Int {
        if (itemIds.isEmpty() || sourceListId == targetListId) return 0
        val idSet = itemIds.toSet()
        val sourceItems = dao.getItemsForList(sourceListId)
            .filter { it.id in idSet }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        if (sourceItems.isEmpty()) return 0
        val targetItems = dao.getItemsForList(targetListId)
        val now = System.currentTimeMillis()
        val startOrder = dao.getMaxSortOrder(targetListId) + 1
        val plan = planListMerge(
            targetItems = targetItems,
            sourceItems = sourceItems,
            targetListId = targetListId,
            startSortOrder = startOrder,
            nowMillis = now
        )
        for (updated in plan.itemsToUpdate) {
            dao.updateItem(updated)
        }
        if (plan.itemsToInsert.isNotEmpty()) {
            dao.insertItems(plan.itemsToInsert)
        }
        dao.deleteItemsByIds(sourceItems.map { it.id })
        dao.touchListUpdatedAt(sourceListId, now)
        dao.touchListUpdatedAt(targetListId, now)
        triggerAutoBackupIfEnabled()
        return sourceItems.size
    }

    suspend fun bulkMoveItemsToNewList(
        sourceListId: Long,
        itemIds: List<Long>,
        customTitle: String? = null
    ): Long? {
        if (itemIds.isEmpty()) return null
        val idSet = itemIds.toSet()
        val sourceTitle = dao.getListTitleById(sourceListId)?.trim().orEmpty()
            .ifEmpty { "Shopping List" }
        val sourceItems = dao.getItemsForList(sourceListId)
            .filter { it.id in idSet }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        if (sourceItems.isEmpty()) return null
        val now = System.currentTimeMillis()
        val resolvedTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: resolveUniqueSuffixTitle("$sourceTitle (Moved)")
        val movedEntities = sourceItems.mapIndexed { index, item ->
            ShoppingItemEntity(
                listId = 0L,
                name = item.name,
                note = item.note,
                quantity = item.quantity,
                unit = item.unit,
                category = item.category,
                isChecked = false,
                checkedAt = null,
                sortOrder = index,
                createdAt = now
            )
        }
        val newListId = dao.insertListWithItems(
            list = ShoppingListEntity(
                title = resolvedTitle,
                createdAt = now,
                updatedAt = now
            ),
            items = movedEntities
        )
        dao.deleteItemsByIds(sourceItems.map { it.id })
        dao.touchListUpdatedAt(sourceListId, now)
        triggerAutoBackupIfEnabled()
        return newListId
    }

    suspend fun addAuditItemToList(
        targetListId: Long?,
        name: String,
        quantity: Double,
        unit: String,
        category: String
    ): Long {
        val customCategories = settingsRepository.settings.first().customCategories
        val cleanName = name.trim().ifEmpty { "Item" }
        val safeQty = if (quantity > 0.0) quantity else 1.0
        val cleanUnit = unit.trim().ifEmpty { "pcs" }
        val cleanCategory = ShoppingCategory.sanitizeCode(category, customCategories)
        val now = System.currentTimeMillis()

        if (targetListId != null) {
            val existingItems = dao.getItemsForList(targetListId)
            val match = existingItems.firstOrNull {
                !it.isChecked &&
                    it.name.trim().equals(cleanName, ignoreCase = true) &&
                    it.unit.trim().equals(cleanUnit, ignoreCase = true)
            }
            if (match != null) {
                dao.updateItem(match.copy(quantity = match.quantity + safeQty))
            } else {
                val nextOrder = dao.getMaxSortOrder(targetListId) + 1
                dao.insertItem(
                    ShoppingItemEntity(
                        listId = targetListId,
                        name = cleanName,
                        quantity = safeQty,
                        unit = cleanUnit,
                        category = cleanCategory,
                        isChecked = false,
                        sortOrder = nextOrder,
                        createdAt = now
                    )
                )
            }
            dao.touchListUpdatedAt(targetListId, now)
            triggerAutoBackupIfEnabled()
            return targetListId
        } else {
            val title = suggestUniqueDayTitle(now)
            val newId = dao.insertListWithItems(
                list = ShoppingListEntity(
                    title = title,
                    createdAt = now,
                    updatedAt = now
                ),
                items = listOf(
                    ShoppingItemEntity(
                        listId = 0L,
                        name = cleanName,
                        quantity = safeQty,
                        unit = cleanUnit,
                        category = cleanCategory,
                        isChecked = false,
                        sortOrder = 0,
                        createdAt = now
                    )
                )
            )
            triggerAutoBackupIfEnabled()
            return newId
        }
    }

    suspend fun setAllChecked(listId: Long, checked: Boolean) {
        val now = System.currentTimeMillis()
        val currentItems = dao.getItemsForList(listId)
        dao.setAllItemsCheckedWithTime(listId, checked, if (checked) now else null)
        if (checked) {
            val listTitle = dao.getListTitleById(listId) ?: "Shopping List"
            val newAuditRecords = currentItems
                .filter { !it.isChecked }
                .map { item ->
                    AuditRecordEntity(
                        sourceItemId = item.id,
                        listId = listId,
                        listTitle = listTitle,
                        itemName = item.name,
                        quantity = item.quantity,
                        unit = item.unit,
                        category = item.category,
                        shoppedAt = now
                    )
                }
            if (newAuditRecords.isNotEmpty()) {
                dao.insertAuditRecords(newAuditRecords)
            }
        } else {
            val ids = currentItems.map { it.id }
            if (ids.isNotEmpty()) {
                dao.deleteAuditBySourceItemIds(ids)
            }
        }
        dao.touchListUpdatedAt(listId, now)
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteCheckedItems(listId: Long) {
        dao.deleteCheckedItems(listId)
        dao.touchListUpdatedAt(listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteAuditRecord(auditId: Long) {
        dao.deleteAuditRecordById(auditId)
        triggerAutoBackupIfEnabled()
    }

    suspend fun clearAllAuditRecords() {
        dao.clearAllAuditRecords()
        triggerAutoBackupIfEnabled()
    }

    suspend fun getNoteById(noteId: Long): NoteEntity? = dao.getNoteById(noteId)

    suspend fun saveNote(
        noteId: Long,
        header: String,
        body: String,
        createdAt: Long
    ): Long {
        val cleanHeader = header.trim()
        val cleanBody = body.trimEnd()
        val now = System.currentTimeMillis()
        if (cleanHeader.isEmpty() && cleanBody.isBlank()) {
            if (noteId > 0L) {
                dao.deleteNoteById(noteId)
                triggerAutoBackupIfEnabled()
            }
            return 0L
        }
        val savedId = if (noteId > 0L) {
            dao.updateNote(
                NoteEntity(
                    id = noteId,
                    header = cleanHeader,
                    body = cleanBody,
                    createdAt = createdAt,
                    updatedAt = now
                )
            )
            noteId
        } else {
            dao.insertNote(
                NoteEntity(
                    header = cleanHeader,
                    body = cleanBody,
                    createdAt = createdAt,
                    updatedAt = now
                )
            )
        }
        triggerAutoBackupIfEnabled()
        return savedId
    }

    suspend fun restoreNote(note: NoteEntity): Long {
        val id = dao.insertNote(note.copy(id = 0L, deletedAt = null))
        triggerAutoBackupIfEnabled()
        return id
    }

    suspend fun deleteNote(noteId: Long) {
        dao.moveNoteToTrash(noteId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun restoreNoteFromTrash(noteId: Long) {
        dao.restoreNoteFromTrash(noteId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun permanentlyDeleteNote(noteId: Long) {
        dao.deleteNoteById(noteId)
    }

    suspend fun emptyNotesTrash() {
        dao.deleteAllTrashedNotes()
    }

    suspend fun createEmptyTemplate(title: String): Long {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifEmpty { "Weekly Staples" }
        val newId = dao.insertTemplate(
            StapleTemplateEntity(
                title = cleanTitle,
                createdAt = now,
                updatedAt = now
            )
        )
        triggerAutoBackupIfEnabled()
        return newId
    }

    suspend fun saveListAsTemplate(listId: Long, customTitle: String? = null): Long? {
        val sourceItems = dao.getItemsForList(listId)
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        if (sourceItems.isEmpty()) return null
        val listTitle = dao.getListTitleById(listId).orEmpty()
        val resolvedTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: listTitle.takeIf { it.isNotBlank() }?.let { "$it Staples" }
            ?: "Weekly Staples"
        val now = System.currentTimeMillis()
        val templateItems = sourceItems.mapIndexed { idx, item ->
            StapleTemplateItemEntity(
                templateId = 0L,
                name = item.name,
                note = item.note,
                quantity = item.quantity,
                unit = item.unit,
                category = item.category,
                sortOrder = idx
            )
        }
        val newId = dao.insertTemplateWithItems(
            StapleTemplateEntity(
                title = resolvedTitle,
                createdAt = now,
                updatedAt = now
            ),
            templateItems
        )
        triggerAutoBackupIfEnabled()
        return newId
    }

    suspend fun createListFromTemplate(templateId: Long, customTitle: String? = null): Long? {
        val templateWithItems = dao.getTemplateWithItemsOnce(templateId) ?: return null
        val now = System.currentTimeMillis()
        val resolvedTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: suggestUniqueDayTitle(now)
        val sortedItems = templateWithItems.items
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val listItems = sortedItems.mapIndexed { idx, item ->
            ShoppingItemEntity(
                listId = 0L,
                name = item.name,
                note = item.note,
                quantity = item.quantity,
                unit = item.unit,
                category = item.category,
                isChecked = false,
                sortOrder = idx,
                createdAt = now
            )
        }
        val newListId = dao.insertListWithItems(
            ShoppingListEntity(
                title = resolvedTitle,
                createdAt = now,
                updatedAt = now
            ),
            listItems
        )
        triggerAutoBackupIfEnabled()
        return newListId
    }

    suspend fun appendTemplateToList(templateId: Long, targetListId: Long): Int {
        val templateWithItems = dao.getTemplateWithItemsOnce(templateId) ?: return 0
        val existingUncheckedNames = dao.getItemsForList(targetListId)
            .filter { !it.isChecked }
            .mapTo(HashSet()) { it.name.trim().lowercase() }
        val toInsert = templateWithItems.items
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
            .filter { it.name.trim().lowercase() !in existingUncheckedNames }
        if (toInsert.isEmpty()) return 0

        val now = System.currentTimeMillis()
        val startOrder = dao.getMaxSortOrder(targetListId) + 1
        val entities = toInsert.mapIndexed { idx, item ->
            ShoppingItemEntity(
                listId = targetListId,
                name = item.name,
                note = item.note,
                quantity = item.quantity,
                unit = item.unit,
                category = item.category,
                isChecked = false,
                sortOrder = startOrder + idx,
                createdAt = now
            )
        }
        dao.insertItems(entities)
        dao.touchListUpdatedAt(targetListId, now)
        triggerAutoBackupIfEnabled()
        return entities.size
    }

    suspend fun renameTemplate(templateId: Long, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        dao.updateTemplateTitle(templateId, trimmed, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteTemplate(templateId: Long) {
        dao.deleteTemplateById(templateId)
        triggerAutoBackupIfEnabled()
    }

    suspend fun addTemplateItem(
        templateId: Long,
        rawNameInput: String,
        overrideQuantity: Double? = null,
        overrideUnit: String? = null,
        overrideCategory: String? = null,
        overrideNote: String = ""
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
        val finalCategory = overrideCategory?.takeIf { it.isNotBlank() }?.let {
            ShoppingCategory.sanitizeCode(it, currentSettings.customCategories)
        } ?: if (currentSettings.autoInferCategory) {
            ShoppingCategory.inferFromName(parsed.name).code
        } else {
            ShoppingCategory.OTHER.code
        }
        val nextOrder = dao.getMaxTemplateSortOrder(templateId) + 1
        dao.insertTemplateItem(
            StapleTemplateItemEntity(
                templateId = templateId,
                name = parsed.name,
                note = overrideNote.trim(),
                quantity = finalQty,
                unit = finalUnit,
                category = finalCategory,
                sortOrder = nextOrder
            )
        )
        dao.touchTemplateUpdatedAt(templateId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateTemplateItemDetails(
        item: StapleTemplateItemEntity,
        name: String,
        quantity: Double,
        unit: String,
        category: String,
        note: String
    ) {
        val customCategories = settingsRepository.settings.first().customCategories
        val cleanName = name.trim().ifEmpty { item.name }
        val safeQty = if (quantity > 0.0) quantity else item.quantity
        val cleanUnit = unit.trim().ifEmpty { "pcs" }
        val cleanCategory = ShoppingCategory.sanitizeCode(category, customCategories)
        dao.updateTemplateItem(
            item.copy(
                name = cleanName,
                note = note.trim(),
                quantity = safeQty,
                unit = cleanUnit,
                category = cleanCategory
            )
        )
        dao.touchTemplateUpdatedAt(item.templateId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteTemplateItem(itemId: Long, templateId: Long) {
        dao.deleteTemplateItemById(itemId)
        dao.touchTemplateUpdatedAt(templateId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun saveExtractedRecipe(draft: ExtractedRecipeDraft): Long {
        val now = System.currentTimeMillis()
        val baseServings = draft.servings.coerceIn(1, 50)
        val cleanTitle = draft.title.trim().ifEmpty { "Extracted Recipe" }.take(160)
        val entity = RecipeEntity(
            title = cleanTitle,
            summary = draft.summary.trim().take(500),
            sourceUrl = draft.sourceUrl.trim().take(500),
            sourcePlatform = draft.sourcePlatform.code,
            sourceCaption = draft.sourceCaption.trim().take(2000),
            servings = baseServings,
            desiredServings = baseServings,
            prepTimeMinutes = draft.prepTimeMinutes.coerceIn(0, 1440),
            cookTimeMinutes = draft.cookTimeMinutes.coerceIn(0, 1440),
            mealPlanDay = draft.mealPlanDay.trim().take(32),
            ingredientsJson = RecipeJsonCodec.encodeIngredients(draft.ingredients),
            stepsJson = RecipeJsonCodec.encodeSteps(draft.steps),
            completedStepNumbersCsv = "",
            createdAt = now,
            updatedAt = now
        )
        val newId = dao.insertRecipe(entity)
        triggerAutoBackupIfEnabled()
        return newId
    }

    suspend fun updateRecipeDesiredServings(recipeId: Long, desiredServings: Int) {
        val existing = dao.getRecipeByIdOnce(recipeId) ?: return
        val clamped = desiredServings.coerceIn(1, 50)
        if (existing.desiredServings == clamped) return
        dao.updateRecipe(
            existing.copy(
                desiredServings = clamped,
                updatedAt = System.currentTimeMillis()
            )
        )
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateRecipeMealPlanDay(recipeId: Long, mealPlanDay: String) {
        val existing = dao.getRecipeByIdOnce(recipeId) ?: return
        val cleanDay = mealPlanDay.trim().take(32)
        if (existing.mealPlanDay == cleanDay) return
        dao.updateRecipe(
            existing.copy(
                mealPlanDay = cleanDay,
                updatedAt = System.currentTimeMillis()
            )
        )
        triggerAutoBackupIfEnabled()
    }

    suspend fun toggleRecipeStepCompleted(recipeId: Long, stepNumber: Int) {
        val existing = dao.getRecipeByIdOnce(recipeId) ?: return
        val current = RecipeHelpers.parseCompletedStepsCsv(existing.completedStepNumbersCsv).toMutableSet()
        if (!current.add(stepNumber)) {
            current.remove(stepNumber)
        }
        dao.updateRecipe(
            existing.copy(
                completedStepNumbersCsv = RecipeHelpers.formatCompletedStepsCsv(current),
                updatedAt = System.currentTimeMillis()
            )
        )
        triggerAutoBackupIfEnabled()
    }

    suspend fun resetRecipeProgress(recipeId: Long) {
        val existing = dao.getRecipeByIdOnce(recipeId) ?: return
        if (existing.completedStepNumbersCsv.isEmpty()) return
        dao.updateRecipe(
            existing.copy(
                completedStepNumbersCsv = "",
                updatedAt = System.currentTimeMillis()
            )
        )
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteRecipe(recipeId: Long) {
        dao.deleteRecipeById(recipeId)
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateRecipeDetails(
        recipeId: Long,
        title: String,
        summary: String,
        prepTimeMinutes: Int,
        cookTimeMinutes: Int,
        ingredients: List<RecipeIngredient>,
        steps: List<RecipeStep>
    ) {
        val existing = dao.getRecipeByIdOnce(recipeId) ?: return
        val cleanTitle = title.trim().ifEmpty { existing.title }.take(160)
        val cleanSummary = summary.trim().take(500)
        val normalizedIngredients = ingredients.mapIndexed { idx, ing ->
            ing.copy(
                id = ing.id.ifBlank { "ing_${idx + 1}" },
                name = ing.name.trim().ifEmpty { "Ingredient" }.take(200),
                quantity = ing.quantity.coerceIn(0.05, 100_000.0),
                unit = RecipeHelpers.normalizeCulinaryUnit(ing.unit),
                prepNote = ing.prepNote.trim().take(200)
            )
        }
        val normalizedSteps = steps.mapIndexed { idx, step ->
            val stepNum = idx + 1
            step.copy(
                stepNumber = stepNum,
                title = step.title.trim().ifEmpty { "Step $stepNum" }.take(120),
                instruction = step.instruction.trim().take(1200),
                durationMinutes = step.durationMinutes?.takeIf { it > 0 }?.coerceAtMost(1440)
            )
        }.filter { it.instruction.isNotEmpty() || it.title.isNotEmpty() }
            .mapIndexed { idx, step -> step.copy(stepNumber = idx + 1) }

        val validStepNums = normalizedSteps.map { it.stepNumber }.toSet()
        val keptCompleted = RecipeHelpers.parseCompletedStepsCsv(existing.completedStepNumbersCsv)
            .filter { it in validStepNums }
            .toSet()

        dao.updateRecipe(
            existing.copy(
                title = cleanTitle,
                summary = cleanSummary,
                prepTimeMinutes = prepTimeMinutes.coerceIn(0, 1440),
                cookTimeMinutes = cookTimeMinutes.coerceIn(0, 1440),
                ingredientsJson = RecipeJsonCodec.encodeIngredients(normalizedIngredients),
                stepsJson = RecipeJsonCodec.encodeSteps(normalizedSteps),
                completedStepNumbersCsv = RecipeHelpers.formatCompletedStepsCsv(keptCompleted),
                updatedAt = System.currentTimeMillis()
            )
        )
        triggerAutoBackupIfEnabled()
    }

    suspend fun addMultiRecipeIngredientsToList(
        recipes: List<SavedRecipe>,
        targetListId: Long?,
        customNewListTitle: String? = null
    ): Long {
        if (recipes.isEmpty()) return targetListId ?: 0L
        val customCategories = settingsRepository.settings.first().customCategories
        val now = System.currentTimeMillis()

        val rawEntities = recipes.flatMap { recipe ->
            recipe.ingredients.map { ing ->
                val scaledQty = RecipeHelpers.scaleIngredientQuantity(
                    baseQuantity = ing.quantity,
                    baseServings = recipe.baseServings,
                    targetServings = recipe.desiredServings
                )
                val cleanName = ing.name.trim().ifEmpty { "Ingredient" }.take(200)
                val cleanUnit = RecipeHelpers.normalizeCulinaryUnit(ing.unit).take(40)
                val cleanCategory = ShoppingCategory.sanitizeCode(ing.category, customCategories)
                val noteParts = buildList {
                    if (ing.prepNote.isNotBlank()) add(ing.prepNote.trim())
                    if (recipe.title.isNotBlank()) add("For ${recipe.title.trim()}")
                }
                ShoppingItemEntity(
                    listId = targetListId ?: 0L,
                    name = cleanName,
                    note = noteParts.joinToString(" · ").take(500),
                    quantity = scaledQty,
                    unit = cleanUnit,
                    category = cleanCategory,
                    isChecked = false,
                    sortOrder = 0,
                    createdAt = now
                )
            }
        }

        // Consolidate duplicate items across multiple selected recipes before inserting or merging.
        val consolidatedByKey = linkedMapOf<String, ShoppingItemEntity>()
        for (item in rawEntities) {
            val key = mergeItemKey(item.name, item.unit)
            val prev = consolidatedByKey[key]
            if (prev == null) {
                consolidatedByKey[key] = item.copy(sortOrder = consolidatedByKey.size)
            } else {
                val combinedNote = when {
                    item.note.isBlank() -> prev.note
                    prev.note.isBlank() -> item.note
                    prev.note.contains(item.note, ignoreCase = true) -> prev.note
                    else -> "${prev.note}; ${item.note}".take(500)
                }
                consolidatedByKey[key] = prev.copy(
                    quantity = prev.quantity + item.quantity,
                    note = combinedNote
                )
            }
        }
        val consolidated = consolidatedByKey.values.toList()

        if (targetListId != null) {
            val existingItems = dao.getItemsForList(targetListId)
            val startOrder = dao.getMaxSortOrder(targetListId) + 1
            val plan = planListMerge(
                targetItems = existingItems,
                sourceItems = consolidated,
                targetListId = targetListId,
                startSortOrder = startOrder,
                nowMillis = now
            )
            for (updated in plan.itemsToUpdate) {
                dao.updateItem(updated)
            }
            if (plan.itemsToInsert.isNotEmpty()) {
                dao.insertItems(plan.itemsToInsert)
            }
            dao.touchListUpdatedAt(targetListId, now)
            triggerAutoBackupIfEnabled()
            return targetListId
        } else {
            val fallbackTitle = when {
                recipes.size == 1 -> recipes.first().title
                else -> "Meal Plan (${recipes.size} recipes)"
            }
            val resolvedTitle = customNewListTitle?.trim()?.takeIf { it.isNotEmpty() }
                ?: fallbackTitle.takeIf { it.isNotBlank() }
                ?: suggestUniqueDayTitle(now)
            val newId = dao.insertListWithItems(
                list = ShoppingListEntity(
                    title = resolvedTitle.take(160),
                    createdAt = now,
                    updatedAt = now
                ),
                items = consolidated
            )
            triggerAutoBackupIfEnabled()
            return newId
        }
    }

    suspend fun addRecipeIngredientsToList(
        targetListId: Long?,
        customNewListTitle: String?,
        ingredients: List<RecipeIngredient>,
        baseServings: Int,
        desiredServings: Int,
        recipeTitle: String = ""
    ): Long {
        val customCategories = settingsRepository.settings.first().customCategories
        val now = System.currentTimeMillis()
        val scaledEntities = ingredients.mapIndexed { idx, ing ->
            val scaledQty = RecipeHelpers.scaleIngredientQuantity(
                baseQuantity = ing.quantity,
                baseServings = baseServings,
                targetServings = desiredServings
            )
            val cleanName = ing.name.trim().ifEmpty { "Ingredient" }.take(200)
            val cleanUnit = ing.unit.trim().ifEmpty { "pcs" }.take(40)
            val cleanCategory = ShoppingCategory.sanitizeCode(ing.category, customCategories)
            val noteParts = buildList {
                if (ing.prepNote.isNotBlank()) add(ing.prepNote.trim())
                if (recipeTitle.isNotBlank()) add("For ${recipeTitle.trim()}")
            }
            ShoppingItemEntity(
                listId = targetListId ?: 0L,
                name = cleanName,
                note = noteParts.joinToString(" · ").take(500),
                quantity = scaledQty,
                unit = cleanUnit,
                category = cleanCategory,
                isChecked = false,
                sortOrder = idx,
                createdAt = now
            )
        }

        if (targetListId != null) {
            val existingItems = dao.getItemsForList(targetListId)
            val startOrder = dao.getMaxSortOrder(targetListId) + 1
            val plan = planListMerge(
                targetItems = existingItems,
                sourceItems = scaledEntities,
                targetListId = targetListId,
                startSortOrder = startOrder,
                nowMillis = now
            )
            for (updated in plan.itemsToUpdate) {
                dao.updateItem(updated)
            }
            if (plan.itemsToInsert.isNotEmpty()) {
                dao.insertItems(plan.itemsToInsert)
            }
            dao.touchListUpdatedAt(targetListId, now)
            triggerAutoBackupIfEnabled()
            return targetListId
        } else {
            val resolvedTitle = customNewListTitle?.trim()?.takeIf { it.isNotEmpty() }
                ?: recipeTitle.trim().takeIf { it.isNotEmpty() }
                ?: suggestUniqueDayTitle(now)
            val newId = dao.insertListWithItems(
                list = ShoppingListEntity(
                    title = resolvedTitle.take(160),
                    createdAt = now,
                    updatedAt = now
                ),
                items = scaledEntities
            )
            triggerAutoBackupIfEnabled()
            return newId
        }
    }

    suspend fun exportBackupToUri(uri: Uri): Result<Int> {
        val all = dao.getAllListsWithItemsOnce()
        val audits = dao.getAllAuditRecordsOnce()
        val notes = dao.getAllNotesOnce()
        val templates = dao.getAllTemplatesWithItemsOnce()
        val recipes = dao.getAllRecipesOnce()
        val customCategories = settingsRepository.settings.first().customCategories
        return backupManager.exportToUri(uri, all, audits, notes, customCategories, templates, recipes)
    }

    suspend fun importBackupFromUri(uri: Uri): Result<Int> {
        val parsed = backupManager.importBundleFromUri(uri)
        return parsed.map { bundle ->
            settingsRepository.mergeCustomCategories(bundle.customCategories)
            dao.replaceAllFromBackup(
                entries = bundle.lists,
                auditEntries = bundle.auditRecords,
                notes = bundle.notes,
                templates = bundle.templates,
                recipes = bundle.recipes
            )
            triggerAutoBackupIfEnabled()
            bundle.lists.size
        }
    }

    suspend fun restoreLatestLocalAutoBackup(): Result<Int> {
        val folderUri = settingsRepository.settings.first().autoBackupFolderUri
        val bundle = backupManager.readAutoBackupBundleIfAvailable(customFolderUri = folderUri)
            ?: return Result.failure(IllegalStateException("No automatic local backup found yet"))
        settingsRepository.mergeCustomCategories(bundle.customCategories)
        dao.replaceAllFromBackup(
            entries = bundle.lists,
            auditEntries = bundle.auditRecords,
            notes = bundle.notes,
            templates = bundle.templates,
            recipes = bundle.recipes
        )
        triggerAutoBackupIfEnabled()
        return Result.success(bundle.lists.size)
    }

    suspend fun runManualAutoBackupNow() {
        pendingBackupJob?.cancel()
        backupMutex.withLock {
            val currentSettings = settingsRepository.settings.first()
            val all = dao.getAllListsWithItemsOnce()
            val audits = dao.getAllAuditRecordsOnce()
            val notes = dao.getAllNotesOnce()
            val templates = dao.getAllTemplatesWithItemsOnce()
            val recipes = dao.getAllRecipesOnce()
            backupManager.writeAutoBackup(
                lists = all,
                auditRecords = audits,
                notes = notes,
                customCategories = currentSettings.customCategories,
                templates = templates,
                recipes = recipes,
                customFolderUri = currentSettings.autoBackupFolderUri
            )
        }
    }

    suspend fun runDailyAutoBackupIfDue() {
        backupMutex.withLock {
            val currentSettings = settingsRepository.settings.first()
            if (!currentSettings.autoBackupEnabled) return
            if (!backupManager.isDailyAutoBackupDue()) return
            val all = dao.getAllListsWithItemsOnce()
            val audits = dao.getAllAuditRecordsOnce()
            val notes = dao.getAllNotesOnce()
            val templates = dao.getAllTemplatesWithItemsOnce()
            val recipes = dao.getAllRecipesOnce()
            if (
                all.isEmpty() &&
                audits.isEmpty() &&
                notes.isEmpty() &&
                templates.isEmpty() &&
                recipes.isEmpty() &&
                backupManager.status.value.lastBackupTimestamp == null
            ) {
                return
            }
            backupManager.writeAutoBackup(
                lists = all,
                auditRecords = audits,
                notes = notes,
                customCategories = currentSettings.customCategories,
                templates = templates,
                recipes = recipes,
                customFolderUri = currentSettings.autoBackupFolderUri
            )
        }
    }

    private fun triggerAutoBackupIfEnabled() {
        if (!backupManager.isDailyAutoBackupDue()) return
        pendingBackupJob?.cancel()
        pendingBackupJob = backupScope.launch {
            delay(1200L)
            runDailyAutoBackupIfDue()
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: ShoppingRepository? = null

        fun getInstance(context: Context): ShoppingRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ShoppingRepository(
                    dao = AppDatabase.getInstance(context).shoppingDao(),
                    backupManager = LocalBackupManager.getInstance(context),
                    settingsRepository = SettingsRepository(context.applicationContext)
                ).also { INSTANCE = it }
            }
        }
    }
}

internal data class ListMergePlan(
    val itemsToUpdate: List<ShoppingItemEntity>,
    val itemsToInsert: List<ShoppingItemEntity>
) {
    val mergedItemCount: Int get() = itemsToUpdate.size + itemsToInsert.size
}

internal fun planListMerge(
    targetItems: List<ShoppingItemEntity>,
    sourceItems: List<ShoppingItemEntity>,
    targetListId: Long,
    startSortOrder: Int,
    nowMillis: Long
): ListMergePlan {
    val uncheckedTargetByKey = mutableMapOf<String, ShoppingItemEntity>()
    for (item in targetItems) {
        if (!item.isChecked) {
            val key = mergeItemKey(item.name, item.unit)
            if (!uncheckedTargetByKey.containsKey(key)) {
                uncheckedTargetByKey[key] = item
            }
        }
    }

    val updatedById = linkedMapOf<Long, ShoppingItemEntity>()
    val toInsert = mutableListOf<ShoppingItemEntity>()
    var nextOrder = startSortOrder

    val orderedSource = sourceItems.sortedWith(compareBy({ it.sortOrder }, { it.id }))
    for (src in orderedSource) {
        val key = mergeItemKey(src.name, src.unit)
        val matchingTarget = if (!src.isChecked) uncheckedTargetByKey[key] else null
        if (matchingTarget != null) {
            val currentTarget = updatedById[matchingTarget.id] ?: matchingTarget
            val combinedNote = when {
                src.note.isBlank() -> currentTarget.note
                currentTarget.note.isBlank() -> src.note
                currentTarget.note.contains(src.note, ignoreCase = true) -> currentTarget.note
                else -> "${currentTarget.note}; ${src.note}"
            }
            val combined = currentTarget.copy(
                quantity = currentTarget.quantity + src.quantity,
                note = combinedNote
            )
            updatedById[matchingTarget.id] = combined
            uncheckedTargetByKey[key] = combined
        } else {
            toInsert.add(
                ShoppingItemEntity(
                    listId = targetListId,
                    name = src.name,
                    note = src.note,
                    quantity = src.quantity,
                    unit = src.unit,
                    category = src.category,
                    isChecked = src.isChecked,
                    checkedAt = src.checkedAt,
                    sortOrder = nextOrder++,
                    createdAt = nowMillis
                )
            )
        }
    }

    return ListMergePlan(
        itemsToUpdate = updatedById.values.toList(),
        itemsToInsert = toInsert
    )
}

private fun mergeItemKey(name: String, unit: String): String {
    return "${name.trim().lowercase()}|${unit.trim().lowercase()}"
}
