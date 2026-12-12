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
    @Query("SELECT * FROM shopping_lists ORDER BY createdAt DESC, id DESC")
    fun observeAllListsWithItems(): Flow<List<ShoppingListWithItems>>

    @Transaction
    @Query("SELECT * FROM shopping_lists WHERE id = :listId")
    fun observeListWithItems(listId: Long): Flow<ShoppingListWithItems?>

    @Transaction
    @Query("SELECT * FROM shopping_lists ORDER BY createdAt DESC, id DESC")
    suspend fun getAllListsWithItemsOnce(): List<ShoppingListWithItems>

    @Query("SELECT title FROM shopping_lists WHERE title LIKE :prefix || '%'")
    suspend fun getTitlesStartingWith(prefix: String): List<String>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM shopping_items WHERE listId = :listId")
    suspend fun getMaxSortOrder(listId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: ShoppingListEntity): Long

    @Query("UPDATE shopping_lists SET title = :title, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updateListTitle(listId: Long, title: String, updatedAt: Long)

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

    @Query("DELETE FROM shopping_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("UPDATE shopping_items SET isChecked = :checked WHERE listId = :listId")
    suspend fun setAllItemsChecked(listId: Long, checked: Boolean)

    @Query("DELETE FROM shopping_items WHERE listId = :listId AND isChecked = 1")
    suspend fun deleteCheckedItems(listId: Long)

    @Query("DELETE FROM shopping_lists")
    suspend fun deleteAllLists()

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
        entries: List<Pair<ShoppingListEntity, List<ShoppingItemEntity>>>
    ) {
        deleteAllLists()
        for ((list, items) in entries) {
            val insertedId = insertList(list.copy(id = 0L))
            if (items.isNotEmpty()) {
                insertItems(items.map { it.copy(id = 0L, listId = insertedId) })
            }
        }
    }
}
