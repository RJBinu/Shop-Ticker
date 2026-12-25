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

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE deletedAt IS NULL ORDER BY isPinned DESC, createdAt DESC, id DESC")
    fun observeAllListsWithItems(): Flow<List<ShoppingListWithItems>>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC")
    fun observeTrashedListsWithItems(): Flow<List<ShoppingListWithItems>>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE id = :listId")
    fun observeListWithItems(listId: Long): Flow<ShoppingListWithItems?>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE id = :listId LIMIT 1")
    suspend fun getListWithItemsOnce(listId: Long): ShoppingListWithItems?

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE deletedAt IS NULL ORDER BY isPinned DESC, createdAt DESC, id DESC")
    suspend fun getAllListsWithItemsOnce(): List<ShoppingListWithItems>

    @Query("SELECT title FROM shopping_lists WHERE deletedAt IS NULL AND title LIKE :prefix || '%'")
    suspend fun getTitlesStartingWith(prefix: String): List<String>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM shopping_items WHERE listId = :listId")
    suspend fun getMaxSortOrder(listId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: ShoppingListEntity): Long

    @Query("UPDATE shopping_lists SET title = :title, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updateListTitle(listId: Long, title: String, updatedAt: Long)

    @Query("UPDATE shopping_lists SET isPinned = :pinned WHERE id = :listId")
    suspend fun updateListPinned(listId: Long, pinned: Boolean)

    @Query("UPDATE shopping_lists SET deletedAt = :deletedAt, isPinned = 0 WHERE id = :listId")
    suspend fun moveListToTrash(listId: Long, deletedAt: Long)

    @Query("UPDATE shopping_lists SET deletedAt = NULL, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun restoreListFromTrash(listId: Long, updatedAt: Long)

    @Query("DELETE FROM shopping_lists WHERE deletedAt IS NOT NULL")
    suspend fun deleteAllTrashedLists()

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

    @Query("SELECT * FROM shopped_audit_log ORDER BY shoppedAt DESC, id DESC")
    suspend fun getAllAuditRecordsOnce(): List<AuditRecordEntity>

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
        SET itemName = :name, quantity = :quantity, unit = :unit, category = :category
        WHERE sourceItemId = :sourceItemId
        """
    )
    suspend fun updateAuditForSourceItem(
        sourceItemId: Long,
        name: String,
        quantity: Double,
        unit: String,
        category: String
    )

    @Query("DELETE FROM shopped_audit_log WHERE id = :auditId")
    suspend fun deleteAuditRecordById(auditId: Long)

    @Query("DELETE FROM shopped_audit_log")
    suspend fun clearAllAuditRecords()

    // Notes
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY createdAt DESC, id DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC")
    fun observeTrashedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY createdAt DESC, id DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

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

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)

    @Query("DELETE FROM notes")
    suspend fun clearAllNotes()

    // Autocomplete history
    @Query(
        "SELECT * FROM shopping_items " +
            "WHERE listId IN (SELECT id FROM shopping_lists WHERE deletedAt IS NULL) " +
            "ORDER BY createdAt DESC, id DESC"
    )
    fun observeAllShoppingItems(): Flow<List<ShoppingItemEntity>>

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
        templates: List<Pair<StapleTemplateEntity, List<StapleTemplateItemEntity>>>? = null
    ) {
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
                                shoppedAt = checkedItem.checkedAt ?: list.updatedAt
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
}
