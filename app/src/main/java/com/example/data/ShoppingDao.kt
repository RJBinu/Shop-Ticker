package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingDao {

    // Workspaces
    @Query("SELECT * FROM workspaces WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllWorkspaces(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllWorkspacesOnce(): List<WorkspaceEntity>

    @Query("SELECT * FROM workspaces ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllWorkspacesIncludingDeletedOnce(): List<WorkspaceEntity>

    @Query("SELECT * FROM workspaces WHERE id = :id LIMIT 1")
    suspend fun getWorkspaceById(id: String): WorkspaceEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM workspaces")
    suspend fun getMaxWorkspaceSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspace(workspace: WorkspaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspaces(workspaces: List<WorkspaceEntity>)

    @Query("UPDATE workspaces SET name = :name, iconKey = :iconKey, colorIndex = :colorIndex, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateWorkspaceDetails(id: String, name: String, iconKey: String, colorIndex: Int, updatedAt: Long)

    @Query("UPDATE workspaces SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteWorkspace(id: String, deletedAt: Long)

    @Query("DELETE FROM workspaces WHERE id = :id")
    suspend fun deleteWorkspaceById(id: String)

    @Query("SELECT COUNT(*) FROM shopping_lists")
    suspend fun countAnyLists(): Int

    @Query("SELECT COUNT(*) FROM shopped_audit_log")
    suspend fun countAnyAudits(): Int

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun countAnyNotes(): Int

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE deletedAt IS NULL ORDER BY isPinned DESC, createdAt DESC, id DESC")
    fun observeAllListsWithItems(): Flow<List<ShoppingListWithItems>>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE deletedAt IS NULL AND workspaceId = :workspaceId ORDER BY isPinned DESC, createdAt DESC, id DESC")
    fun observeListsWithItemsByWorkspace(workspaceId: String): Flow<List<ShoppingListWithItems>>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC")
    fun observeTrashedListsWithItems(): Flow<List<ShoppingListWithItems>>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE deletedAt IS NOT NULL AND workspaceId = :workspaceId ORDER BY deletedAt DESC, id DESC")
    fun observeTrashedListsWithItemsByWorkspace(workspaceId: String): Flow<List<ShoppingListWithItems>>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE id = :listId")
    fun observeListWithItems(listId: Long): Flow<ShoppingListWithItems?>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE id = :listId LIMIT 1")
    suspend fun getListWithItemsOnce(listId: Long): ShoppingListWithItems?

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE deletedAt IS NULL ORDER BY isPinned DESC, createdAt DESC, id DESC")
    suspend fun getAllListsWithItemsOnce(): List<ShoppingListWithItems>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE deletedAt IS NULL AND workspaceId = :workspaceId ORDER BY isPinned DESC, createdAt DESC, id DESC")
    suspend fun getListsWithItemsByWorkspaceOnce(workspaceId: String): List<ShoppingListWithItems>

    @Transaction
    @Query("SELECT * FROM shopping_lists ORDER BY isPinned DESC, createdAt DESC, id DESC")
    suspend fun getAllListsIncludingTrashOnce(): List<ShoppingListWithItems>

    @Query("SELECT title FROM shopping_lists WHERE deletedAt IS NULL AND workspaceId = :workspaceId AND title LIKE :prefix || '%'")
    suspend fun getTitlesStartingWith(prefix: String, workspaceId: String): List<String>

    @Query("SELECT title FROM shopping_lists WHERE deletedAt IS NULL AND title LIKE :prefix || '%'")
    suspend fun getTitlesStartingWith(prefix: String): List<String>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM shopping_items WHERE listId = :listId")
    suspend fun getMaxSortOrder(listId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: ShoppingListEntity): Long

    @Update
    suspend fun updateList(list: ShoppingListEntity)

    @Query("UPDATE shopping_lists SET title = :title, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updateListTitle(listId: Long, title: String, updatedAt: Long)

    @Query("UPDATE shopping_lists SET isPinned = :pinned WHERE id = :listId")
    suspend fun updateListPinned(listId: Long, pinned: Boolean)

    @Query("UPDATE shopping_lists SET budget = :budget, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updateListBudget(listId: Long, budget: Double?, updatedAt: Long)

    @Query("UPDATE shopping_lists SET deletedAt = :deletedAt, isPinned = 0 WHERE id = :listId")
    suspend fun moveListToTrash(listId: Long, deletedAt: Long)

    @Query("UPDATE shopping_lists SET deletedAt = NULL, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun restoreListFromTrash(listId: Long, updatedAt: Long)

    @Query("DELETE FROM shopping_lists WHERE deletedAt IS NOT NULL")
    suspend fun deleteAllTrashedLists()

    @Query("DELETE FROM shopping_lists WHERE deletedAt IS NOT NULL AND workspaceId = :workspaceId")
    suspend fun deleteAllTrashedListsByWorkspace(workspaceId: String)

    @Query("DELETE FROM shopping_lists WHERE workspaceId = :workspaceId")
    suspend fun deleteListsByWorkspace(workspaceId: String)

    @Query("UPDATE shopping_lists SET updatedAt = :updatedAt WHERE id = :listId")
    suspend fun touchListUpdatedAt(listId: Long, updatedAt: Long)

    @Query("DELETE FROM shopping_lists WHERE id = :listId")
    suspend fun deleteListById(listId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ShoppingItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ShoppingItemEntity>)

    @Update
    suspend fun updateItem(item: ShoppingItemEntity)

    @Query("UPDATE shopping_items SET sortOrder = :sortOrder WHERE id = :itemId")
    suspend fun updateItemSortOrder(itemId: Long, sortOrder: Int)

    @Query("UPDATE shopping_items SET unitPrice = :unitPrice WHERE id = :itemId")
    suspend fun updateItemUnitPrice(itemId: Long, unitPrice: Double?)

    @Transaction
    suspend fun reorderItems(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, itemId ->
            updateItemSortOrder(itemId, index)
        }
    }

    @Query("DELETE FROM shopping_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM shopping_items WHERE id IN (:itemIds)")
    suspend fun deleteItemsByIds(itemIds: List<Long>)

    @Query("UPDATE shopping_items SET category = :category WHERE id IN (:itemIds)")
    suspend fun updateCategoryForItems(itemIds: List<Long>, category: String)

    @Query("SELECT title FROM shopping_lists WHERE id = :listId LIMIT 1")
    suspend fun getListTitleById(listId: Long): String?

    @Query("SELECT * FROM shopping_items WHERE listId = :listId")
    suspend fun getItemsForList(listId: Long): List<ShoppingItemEntity>

    @Query(
        "UPDATE shopping_items SET isChecked = :checked, checkedAt = :checkedAt WHERE listId = :listId"
    )
    suspend fun setAllItemsCheckedWithTime(listId: Long, checked: Boolean, checkedAt: Long?)

    @Query("DELETE FROM shopping_items WHERE listId = :listId AND isChecked = 1")
    suspend fun deleteCheckedItems(listId: Long)

    @Query("DELETE FROM shopping_lists")
    suspend fun deleteAllLists()

    // Audit Log
    @Query("SELECT * FROM shopped_audit_log ORDER BY shoppedAt DESC, id DESC")
    fun observeAllAuditRecords(): Flow<List<AuditRecordEntity>>

    @Query("SELECT * FROM shopped_audit_log WHERE workspaceId = :workspaceId ORDER BY shoppedAt DESC, id DESC")
    fun observeAuditRecordsByWorkspace(workspaceId: String): Flow<List<AuditRecordEntity>>

    @Query("SELECT * FROM shopped_audit_log ORDER BY shoppedAt DESC, id DESC")
    suspend fun getAllAuditRecordsOnce(): List<AuditRecordEntity>

    @Query("SELECT * FROM shopped_audit_log WHERE workspaceId = :workspaceId ORDER BY shoppedAt DESC, id DESC")
    suspend fun getAuditRecordsByWorkspaceOnce(workspaceId: String): List<AuditRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditRecord(record: AuditRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditRecords(records: List<AuditRecordEntity>)

    @Query("DELETE FROM shopped_audit_log WHERE sourceItemId = :sourceItemId")
    suspend fun deleteAuditBySourceItemId(sourceItemId: Long)

    @Query("DELETE FROM shopped_audit_log WHERE sourceItemId IN (:sourceItemIds)")
    suspend fun deleteAuditBySourceItemIds(sourceItemIds: List<Long>)

    @Query(
        """
        UPDATE shopped_audit_log
        SET itemName = :name, quantity = :quantity, unit = :unit, category = :category, unitPrice = :unitPrice
        WHERE sourceItemId = :sourceItemId
        """
    )
    suspend fun updateAuditForSourceItem(
        sourceItemId: Long,
        name: String,
        quantity: Double,
        unit: String,
        category: String,
        unitPrice: Double? = null
    )

    @Query("SELECT * FROM shopped_audit_log WHERE id = :auditId LIMIT 1")
    suspend fun getAuditRecordById(auditId: Long): AuditRecordEntity?

    @Query("UPDATE shopped_audit_log SET unitPrice = :unitPrice WHERE sourceItemId = :sourceItemId")
    suspend fun updateAuditPriceForSourceItem(sourceItemId: Long, unitPrice: Double?)

    @Query(
        """
        UPDATE shopped_audit_log
        SET unitPrice = :unitPrice, quantity = :quantity, unit = :unit
        WHERE id = :auditId
        """
    )
    suspend fun updateAuditRecordFromReceipt(
        auditId: Long,
        unitPrice: Double?,
        quantity: Double,
        unit: String
    )

    @Query("DELETE FROM shopped_audit_log WHERE id = :auditId")
    suspend fun deleteAuditRecordById(auditId: Long)

    @Query("DELETE FROM shopped_audit_log")
    suspend fun clearAllAuditRecords()

    @Query("DELETE FROM shopped_audit_log WHERE workspaceId = :workspaceId")
    suspend fun clearAuditRecordsByWorkspace(workspaceId: String)

    // Notes
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY createdAt DESC, id DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND workspaceId = :workspaceId ORDER BY createdAt DESC, id DESC")
    fun observeNotesByWorkspace(workspaceId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC")
    fun observeTrashedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL AND workspaceId = :workspaceId ORDER BY deletedAt DESC, id DESC")
    fun observeTrashedNotesByWorkspace(workspaceId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY createdAt DESC, id DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id DESC")
    suspend fun getAllNotesIncludingTrashOnce(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
    suspend fun getNoteById(noteId: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(notes: List<NoteEntity>)

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("UPDATE notes SET deletedAt = :deletedAt WHERE id = :noteId")
    suspend fun moveNoteToTrash(noteId: Long, deletedAt: Long)

    @Query("UPDATE notes SET deletedAt = NULL, updatedAt = :updatedAt WHERE id = :noteId")
    suspend fun restoreNoteFromTrash(noteId: Long, updatedAt: Long)

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL")
    suspend fun deleteAllTrashedNotes()

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL AND workspaceId = :workspaceId")
    suspend fun deleteAllTrashedNotesByWorkspace(workspaceId: String)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)

    @Query("DELETE FROM notes")
    suspend fun clearAllNotes()

    @Query("DELETE FROM notes WHERE workspaceId = :workspaceId")
    suspend fun deleteNotesByWorkspace(workspaceId: String)

    // Autocomplete history
    @Query(
        "SELECT * FROM shopping_items " +
            "WHERE listId IN (SELECT id FROM shopping_lists WHERE deletedAt IS NULL) " +
            "ORDER BY createdAt DESC, id DESC"
    )
    fun observeAllShoppingItems(): Flow<List<ShoppingItemEntity>>

    @Query(
        "SELECT * FROM shopping_items " +
            "WHERE listId IN (SELECT id FROM shopping_lists WHERE deletedAt IS NULL AND workspaceId = :workspaceId) " +
            "ORDER BY createdAt DESC, id DESC"
    )
    fun observeShoppingItemsByWorkspace(workspaceId: String): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM staple_template_items ORDER BY sortOrder ASC, id ASC")
    fun observeAllTemplateItems(): Flow<List<StapleTemplateItemEntity>>

    // Staple Templates
    @Transaction
    @Query("SELECT * FROM staple_templates ORDER BY updatedAt DESC, id DESC")
    fun observeAllTemplatesWithItems(): Flow<List<StapleTemplateWithItems>>

    @Transaction
    @Query("SELECT * FROM staple_templates WHERE id = :templateId")
    fun observeTemplateWithItems(templateId: Long): Flow<StapleTemplateWithItems?>

    @Transaction
    @Query("SELECT * FROM staple_templates ORDER BY updatedAt DESC, id DESC")
    suspend fun getAllTemplatesWithItemsOnce(): List<StapleTemplateWithItems>

    @Transaction
    @Query("SELECT * FROM staple_templates WHERE id = :templateId")
    suspend fun getTemplateWithItemsOnce(templateId: Long): StapleTemplateWithItems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: StapleTemplateEntity): Long

    @Update
    suspend fun updateTemplate(template: StapleTemplateEntity)

    @Query("UPDATE staple_templates SET title = :title, updatedAt = :updatedAt WHERE id = :templateId")
    suspend fun updateTemplateTitle(templateId: Long, title: String, updatedAt: Long)

    @Query("UPDATE staple_templates SET updatedAt = :updatedAt WHERE id = :templateId")
    suspend fun touchTemplateUpdatedAt(templateId: Long, updatedAt: Long)

    @Query("DELETE FROM staple_templates WHERE id = :templateId")
    suspend fun deleteTemplateById(templateId: Long)

    @Query("DELETE FROM staple_templates")
    suspend fun deleteAllTemplates()

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM staple_template_items WHERE templateId = :templateId")
    suspend fun getMaxTemplateSortOrder(templateId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateItem(item: StapleTemplateItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateItems(items: List<StapleTemplateItemEntity>)

    @Update
    suspend fun updateTemplateItem(item: StapleTemplateItemEntity)

    @Query("DELETE FROM staple_template_items WHERE id = :itemId")
    suspend fun deleteTemplateItemById(itemId: Long)

    @Transaction
    suspend fun insertTemplateWithItems(
        template: StapleTemplateEntity,
        items: List<StapleTemplateItemEntity>
    ): Long {
        val newId = insertTemplate(template)
        if (items.isNotEmpty()) {
            insertTemplateItems(items.map { it.copy(id = 0L, templateId = newId) })
        }
        return newId
    }

    @Transaction
    suspend fun insertListWithItems(
        list: ShoppingListEntity,
        items: List<ShoppingItemEntity>
    ): Long {
        val newListId = insertList(list)
        if (items.isNotEmpty()) {
            insertItems(items.map { it.copy(listId = newListId) })
        }
        return newListId
    }

    @Transaction
    suspend fun replaceAllFromBackup(
        entries: List<Pair<ShoppingListEntity, List<ShoppingItemEntity>>>,
        auditEntries: List<AuditRecordEntity>? = null,
        notes: List<NoteEntity>? = null,
        templates: List<Pair<StapleTemplateEntity, List<StapleTemplateItemEntity>>>? = null,
        workspaces: List<WorkspaceEntity>? = null
    ) {
        if (!workspaces.isNullOrEmpty()) {
            upsertWorkspaces(workspaces)
        }
        deleteAllLists()
        val insertedAudit = mutableListOf<AuditRecordEntity>()
        for ((list, items) in entries) {
            val insertedId = insertList(list.copy(id = 0L))
            if (items.isNotEmpty()) {
                val mappedItems = items.map { it.copy(id = 0L, listId = insertedId) }
                insertItems(mappedItems)
                if (auditEntries == null) {
                    mappedItems.filter { it.isChecked }.forEach { checkedItem ->
                        insertedAudit.add(
                            AuditRecordEntity(
                                sourceItemId = null,
                                listId = insertedId,
                                listTitle = list.title,
                                itemName = checkedItem.name,
                                quantity = checkedItem.quantity,
                                unit = checkedItem.unit,
                                category = checkedItem.category,
                                shoppedAt = checkedItem.checkedAt ?: list.updatedAt,
                                unitPrice = checkedItem.unitPrice,
                                workspaceId = list.workspaceId
                            )
                        )
                    }
                }
            }
        }
        if (auditEntries != null) {
            clearAllAuditRecords()
            if (auditEntries.isNotEmpty()) {
                insertAuditRecords(auditEntries.map { it.copy(id = 0L) })
            }
        } else if (insertedAudit.isNotEmpty()) {
            insertAuditRecords(insertedAudit)
        }
        if (notes != null) {
            clearAllNotes()
            if (notes.isNotEmpty()) {
                insertNotes(notes.map { it.copy(id = 0L) })
            }
        }
        if (templates != null) {
            deleteAllTemplates()
            for ((template, templateItems) in templates) {
                val insertedTemplateId = insertTemplate(template.copy(id = 0L))
                if (templateItems.isNotEmpty()) {
                    insertTemplateItems(
                        templateItems.map { it.copy(id = 0L, templateId = insertedTemplateId) }
                    )
                }
            }
        }
    }

    @Transaction
    suspend fun upsertFromCloudSnapshot(
        listsToInsert: List<Triple<String, ShoppingListEntity, List<Pair<String, ShoppingItemEntity>>>>,
        listUpdates: List<Pair<Long, ShoppingListEntity>>,
        listIdsToDelete: List<Long>,
        itemUpsertsForExistingLists: List<Pair<String, ShoppingItemEntity>>,
        itemIdsToDelete: List<Long>,
        notesToInsert: List<Pair<String, NoteEntity>>,
        notesToUpdate: List<NoteEntity>,
        noteIdsToDelete: List<Long>,
        auditsToInsert: List<Triple<String, AuditRecordEntity, Pair<String?, String>>>,
        auditIdsToDelete: List<Long>,
        templatesToInsert: List<Triple<String, StapleTemplateEntity, List<Pair<String, StapleTemplateItemEntity>>>>,
        templatesToUpdate: List<Pair<Long, StapleTemplateEntity>>,
        templateIdsToDelete: List<Long>,
        templateItemUpsertsForExisting: List<Pair<String, StapleTemplateItemEntity>>,
        templateItemIdsToDelete: List<Long>,
        existingListSyncToLocal: Map<String, Long>,
        existingItemSyncToLocal: Map<String, Long>,
        existingTemplateSyncToLocal: Map<String, Long>,
        workspacesToUpsert: List<WorkspaceEntity> = emptyList(),
        workspaceIdsToDelete: List<String> = emptyList()
    ): CloudUpsertResult {
        val listSyncMap = existingListSyncToLocal.toMutableMap()
        val itemSyncMap = existingItemSyncToLocal.toMutableMap()
        val noteSyncMap = mutableMapOf<String, Long>()
        val auditSyncMap = mutableMapOf<String, Long>()
        val templateSyncMap = existingTemplateSyncToLocal.toMutableMap()
        val templateItemSyncMap = mutableMapOf<String, Long>()

        for (wsId in workspaceIdsToDelete) {
            deleteWorkspaceById(wsId)
        }
        if (workspacesToUpsert.isNotEmpty()) {
            upsertWorkspaces(workspacesToUpsert)
        }

        if (itemIdsToDelete.isNotEmpty()) {
            deleteItemsByIds(itemIdsToDelete)
        }
        for (listId in listIdsToDelete) {
            deleteListById(listId)
        }
        for ((_, listEntity) in listUpdates) {
            updateList(listEntity)
        }
        for ((listSyncId, listEntity, items) in listsToInsert) {
            val newListId = insertList(listEntity.copy(id = 0L))
            listSyncMap[listSyncId] = newListId
            for ((itemSyncId, itemEntity) in items) {
                val newItemId = insertItem(itemEntity.copy(id = 0L, listId = newListId))
                itemSyncMap[itemSyncId] = newItemId
            }
        }
        for ((itemSyncId, itemEntity) in itemUpsertsForExistingLists) {
            val savedId = if (itemEntity.id > 0L) {
                updateItem(itemEntity)
                itemEntity.id
            } else {
                insertItem(itemEntity)
            }
            itemSyncMap[itemSyncId] = savedId
        }

        for (noteId in noteIdsToDelete) {
            deleteNoteById(noteId)
        }
        for (note in notesToUpdate) {
            updateNote(note)
        }
        for ((noteSyncId, noteEntity) in notesToInsert) {
            val newNoteId = insertNote(noteEntity.copy(id = 0L))
            noteSyncMap[noteSyncId] = newNoteId
        }

        for (auditId in auditIdsToDelete) {
            deleteAuditRecordById(auditId)
        }
        for ((auditSyncId, auditEntity, refs) in auditsToInsert) {
            val (srcItemSyncId, listSyncId) = refs
            val resolvedItemId = srcItemSyncId?.let { itemSyncMap[it] }
            val resolvedListId = listSyncMap[listSyncId] ?: auditEntity.listId
            val newAuditId = insertAuditRecord(
                auditEntity.copy(
                    id = 0L,
                    sourceItemId = resolvedItemId,
                    listId = resolvedListId
                )
            )
            auditSyncMap[auditSyncId] = newAuditId
        }

        for (tiId in templateItemIdsToDelete) {
            deleteTemplateItemById(tiId)
        }
        for (tId in templateIdsToDelete) {
            deleteTemplateById(tId)
        }
        for ((_, templateEntity) in templatesToUpdate) {
            updateTemplate(templateEntity)
        }
        for ((tplSyncId, tplEntity, items) in templatesToInsert) {
            val newTplId = insertTemplate(tplEntity.copy(id = 0L))
            templateSyncMap[tplSyncId] = newTplId
            for ((tiSyncId, tiEntity) in items) {
                val newTiId = insertTemplateItem(tiEntity.copy(id = 0L, templateId = newTplId))
                templateItemSyncMap[tiSyncId] = newTiId
            }
        }
        for ((tiSyncId, tiEntity) in templateItemUpsertsForExisting) {
            val savedId = if (tiEntity.id > 0L) {
                updateTemplateItem(tiEntity)
                tiEntity.id
            } else {
                insertTemplateItem(tiEntity)
            }
            templateItemSyncMap[tiSyncId] = savedId
        }

        return CloudUpsertResult(
            newListIds = listSyncMap,
            newItemIds = itemSyncMap,
            newNoteIds = noteSyncMap,
            newAuditIds = auditSyncMap,
            newTemplateIds = templateSyncMap,
            newTemplateItemIds = templateItemSyncMap
        )
    }
}

data class CloudUpsertResult(
    val newListIds: Map<String, Long>,
    val newItemIds: Map<String, Long>,
    val newNoteIds: Map<String, Long>,
    val newAuditIds: Map<String, Long>,
    val newTemplateIds: Map<String, Long>,
    val newTemplateItemIds: Map<String, Long>
)
