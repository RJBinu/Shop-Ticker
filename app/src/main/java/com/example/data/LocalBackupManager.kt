package com.example.data

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.example.domain.ShoppingCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupStatus(
    val lastBackupTimestamp: Long? = null,
    val backupSizeBytes: Long = 0L,
    val listCount: Int = 0
)

class LocalBackupManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val backupDir: File get() = File(context.filesDir, "backups")
    private val autoBackupFile: File get() = File(backupDir, AUTO_BACKUP_FILENAME)

    private val _status = MutableStateFlow(loadInitialStatus())
    val status: StateFlow<BackupStatus> = _status.asStateFlow()

    private fun loadInitialStatus(): BackupStatus {
        val ts = prefs.getLong(KEY_LAST_BACKUP_TS, -1L).takeIf { it > 0L }
        val count = prefs.getInt(KEY_LAST_BACKUP_LIST_COUNT, 0)
        val size = if (autoBackupFile.exists()) autoBackupFile.length() else 0L
        return BackupStatus(
            lastBackupTimestamp = ts,
            backupSizeBytes = size,
            listCount = count
        )
    }

    suspend fun writeAutoBackup(lists: List<ShoppingListWithItems>) = withContext(Dispatchers.IO) {
        val json = serializeToJson(lists)
        if (!backupDir.exists()) {
            backupDir.mkdirs()
        }
        val tempFile = File(backupDir, "$AUTO_BACKUP_FILENAME.tmp")
        tempFile.writeText(json, Charsets.UTF_8)
        if (autoBackupFile.exists()) {
            autoBackupFile.delete()
        }
        tempFile.renameTo(autoBackupFile)

        val now = System.currentTimeMillis()
        prefs.edit {
            putLong(KEY_LAST_BACKUP_TS, now)
            putInt(KEY_LAST_BACKUP_LIST_COUNT, lists.size)
        }

        _status.value = BackupStatus(
            lastBackupTimestamp = now,
            backupSizeBytes = autoBackupFile.length(),
            listCount = lists.size
        )
    }

    suspend fun exportToUri(uri: Uri, lists: List<ShoppingListWithItems>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json = serializeToJson(lists)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("Unable to open destination file")
                lists.size
            }
        }

    suspend fun importFromUri(uri: Uri): Result<List<Pair<ShoppingListEntity, List<ShoppingItemEntity>>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Unable to read backup file")
                deserializeFromJson(jsonText)
            }
        }

    suspend fun readAutoBackupIfAvailable(): List<Pair<ShoppingListEntity, List<ShoppingItemEntity>>>? =
        withContext(Dispatchers.IO) {
            if (!autoBackupFile.exists()) return@withContext null
            runCatching {
                deserializeFromJson(autoBackupFile.readText(Charsets.UTF_8))
            }.getOrNull()
        }

    fun serializeToJson(lists: List<ShoppingListWithItems>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val listsArray = JSONArray()
        for (entry in lists) {
            val listObj = JSONObject()
            listObj.put("title", entry.list.title)
            listObj.put("createdAt", entry.list.createdAt)
            listObj.put("updatedAt", entry.list.updatedAt)

            val itemsArray = JSONArray()
            val sortedItems = entry.items.sortedWith(compareBy({ it.sortOrder }, { it.id }))
            for (item in sortedItems) {
                val itemObj = JSONObject()
                itemObj.put("name", item.name)
                itemObj.put("quantity", item.quantity)
                itemObj.put("unit", item.unit)
                itemObj.put("category", item.category)
                itemObj.put("isChecked", item.isChecked)
                itemObj.put("sortOrder", item.sortOrder)
                itemObj.put("createdAt", item.createdAt)
                itemsArray.put(itemObj)
            }
            listObj.put("items", itemsArray)
            listsArray.put(listObj)
        }
        root.put("lists", listsArray)
        return root.toString(2)
    }

    fun deserializeFromJson(jsonText: String): List<Pair<ShoppingListEntity, List<ShoppingItemEntity>>> {
        val root = JSONObject(jsonText)
        val listsArray = root.getJSONArray("lists")
        val result = mutableListOf<Pair<ShoppingListEntity, List<ShoppingItemEntity>>>()

        for (i in 0 until listsArray.length()) {
            val listObj = listsArray.getJSONObject(i)
            val listEntity = ShoppingListEntity(
                title = listObj.getString("title"),
                createdAt = listObj.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = listObj.optLong("updatedAt", System.currentTimeMillis())
            )
            val itemsArray = listObj.optJSONArray("items") ?: JSONArray()
            val items = mutableListOf<ShoppingItemEntity>()
            for (j in 0 until itemsArray.length()) {
                val itemObj = itemsArray.getJSONObject(j)
                val itemName = itemObj.getString("name")
                val rawCategory = itemObj.optString("category", "")
                val resolvedCategory = if (rawCategory.isNotBlank()) {
                    ShoppingCategory.fromCode(rawCategory).code
                } else {
                    ShoppingCategory.inferFromName(itemName).code
                }
                items.add(
                    ShoppingItemEntity(
                        listId = 0L,
                        name = itemName,
                        quantity = itemObj.optDouble("quantity", 1.0),
                        unit = itemObj.optString("unit", "pcs"),
                        category = resolvedCategory,
                        isChecked = itemObj.optBoolean("isChecked", false),
                        sortOrder = itemObj.optInt("sortOrder", j),
                        createdAt = itemObj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            result.add(listEntity to items)
        }
        return result
    }

    companion object {
        private const val PREFS_NAME = "daycart_backup_prefs"
        private const val KEY_LAST_BACKUP_TS = "last_backup_ts"
        private const val KEY_LAST_BACKUP_LIST_COUNT = "last_backup_list_count"
        private const val AUTO_BACKUP_FILENAME = "daycart_auto_backup.json"
    }
}
