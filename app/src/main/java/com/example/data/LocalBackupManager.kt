package com.example.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import com.example.domain.CustomCategory
import com.example.domain.ShoppingCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

@Immutable
data class BackupStatus(
    val lastBackupTimestamp: Long? = null,
    val backupSizeBytes: Long = 0L,
    val listCount: Int = 0,
    val activeLocationLabel: String = "",
    val externalBackupActive: Boolean = false,
    val isBackingUp: Boolean = false,
    val lastError: String? = null
)

data class BackupBundle(
    val lists: List<Pair<ShoppingListEntity, List<ShoppingItemEntity>>>,
    val auditRecords: List<AuditRecordEntity>? = null,
    val notes: List<NoteEntity>? = null,
    val customCategories: List<CustomCategory> = emptyList(),
    val templates: List<Pair<StapleTemplateEntity, List<StapleTemplateItemEntity>>>? = null,
    val workspaces: List<WorkspaceEntity>? = null,
    val profileSettings: Map<String, String> = emptyMap()
)

class LocalBackupManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val backupDir: File get() = File(context.filesDir, "backups")
    private val autoBackupFile: File get() = File(backupDir, INTERNAL_BACKUP_FILENAME)

    private val _status = MutableStateFlow(loadInitialStatus())
    val status: StateFlow<BackupStatus> = _status.asStateFlow()

    private fun loadInitialStatus(): BackupStatus {
        val ts = prefs.getLong(KEY_LAST_BACKUP_TS, -1L).takeIf { it > 0L }
        val count = prefs.getInt(KEY_LAST_BACKUP_LIST_COUNT, 0)
        val size = prefs.getLong(KEY_LAST_BACKUP_SIZE, 0L)
        val lastLabel = prefs.getString(KEY_LAST_LOCATION_LABEL, "").orEmpty()
        val externalActive = prefs.getBoolean(KEY_EXTERNAL_ACTIVE, false)
        val lastError = prefs.getString(KEY_LAST_BACKUP_ERROR, null)?.takeIf { it.isNotBlank() }
        return BackupStatus(
            lastBackupTimestamp = ts,
            backupSizeBytes = size,
            listCount = count,
            activeLocationLabel = lastLabel.ifBlank { defaultLocationLabel() },
            externalBackupActive = externalActive,
            lastError = lastError
        )
    }

    fun isDailyAutoBackupDue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val lastTs = _status.value.lastBackupTimestamp
            ?: prefs.getLong(KEY_LAST_BACKUP_TS, -1L).takeIf { it > 0L }
            ?: return true
        return isNewBackupDay(lastTs, nowMillis)
    }

    suspend fun writeAutoBackup(
        lists: List<ShoppingListWithItems>,
        auditRecords: List<AuditRecordEntity> = emptyList(),
        notes: List<NoteEntity> = emptyList(),
        customCategories: List<CustomCategory> = emptyList(),
        templates: List<StapleTemplateWithItems> = emptyList(),
        customFolderUri: String = "",
        workspaces: List<WorkspaceEntity> = emptyList(),
        profileSettings: Map<String, String> = emptyMap()
    ) = withContext(Dispatchers.IO) {
        _status.value = _status.value.copy(isBackingUp = true)
        runCatching {
            val json = serializeToJson(
                lists = lists,
                auditRecords = auditRecords,
                notes = notes,
                customCategories = customCategories,
                templates = templates,
                workspaces = workspaces,
                profileSettings = profileSettings
            )

            // 1. Always update app-private snapshot as a fast fallback.
            if (!backupDir.exists()) {
                backupDir.mkdirs()
            }
            val tempFile = File(backupDir, "$INTERNAL_BACKUP_FILENAME.tmp")
            tempFile.writeText(json, Charsets.UTF_8)
            if (autoBackupFile.exists()) {
                autoBackupFile.delete()
            }
            check(tempFile.renameTo(autoBackupFile)) {
                "Could not save app backup file"
            }

            // 2. Write persistent external copy that survives app uninstall.
            var externalSuccess = false
            var externalFailureMessage: String? = null
            var locationLabel = defaultLocationLabel()

            if (customFolderUri.isNotBlank()) {
                val treeUri = Uri.parse(customFolderUri)
                val safResult = writeToSafTree(treeUri, json)
                if (safResult.isSuccess) {
                    externalSuccess = true
                    locationLabel = resolveFolderDisplayName(treeUri)
                } else {
                    externalFailureMessage = safResult.exceptionOrNull()?.message
                        ?.takeIf { it.isNotBlank() }
                        ?: "Could not write to selected backup folder"
                }
            }

            if (!externalSuccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val mediaResult = writeToDefaultDocumentsFolder(json)
                if (mediaResult.isSuccess) {
                    externalSuccess = true
                    locationLabel = DEFAULT_PUBLIC_FOLDER_LABEL
                } else if (externalFailureMessage == null) {
                    externalFailureMessage = mediaResult.exceptionOrNull()?.message
                        ?.takeIf { it.isNotBlank() }
                        ?: "Could not write to $DEFAULT_PUBLIC_FOLDER_LABEL"
                }
            }

            if (!externalSuccess && customFolderUri.isBlank() && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                locationLabel = "App storage (choose a folder to keep after uninstall)"
            }

            val now = System.currentTimeMillis()
            val sizeBytes = autoBackupFile.length()
            prefs.edit {
                putLong(KEY_LAST_BACKUP_TS, now)
                putInt(KEY_LAST_BACKUP_LIST_COUNT, lists.size)
                putLong(KEY_LAST_BACKUP_SIZE, sizeBytes)
                putString(KEY_LAST_LOCATION_LABEL, locationLabel)
                putBoolean(KEY_EXTERNAL_ACTIVE, externalSuccess)
                if (externalFailureMessage != null) {
                    putString(KEY_LAST_BACKUP_ERROR, externalFailureMessage)
                } else {
                    remove(KEY_LAST_BACKUP_ERROR)
                }
            }

            _status.value = BackupStatus(
                lastBackupTimestamp = now,
                backupSizeBytes = sizeBytes,
                listCount = lists.size,
                activeLocationLabel = locationLabel,
                externalBackupActive = externalSuccess,
                isBackingUp = false,
                lastError = externalFailureMessage
            )
        }.onFailure { error ->
            val message = error.message?.takeIf { it.isNotBlank() } ?: "Auto-backup failed"
            prefs.edit {
                putString(KEY_LAST_BACKUP_ERROR, message)
            }
            _status.value = _status.value.copy(
                isBackingUp = false,
                lastError = message
            )
        }
    }

    suspend fun exportToUri(
        uri: Uri,
        lists: List<ShoppingListWithItems>,
        auditRecords: List<AuditRecordEntity> = emptyList(),
        notes: List<NoteEntity> = emptyList(),
        customCategories: List<CustomCategory> = emptyList(),
        templates: List<StapleTemplateWithItems> = emptyList(),
        workspaces: List<WorkspaceEntity> = emptyList(),
        profileSettings: Map<String, String> = emptyMap()
    ): Result<Int> =
        withContext(Dispatchers.IO) {
            _status.value = _status.value.copy(isBackingUp = true)
            runCatching {
                val json = serializeToJson(
                    lists = lists,
                    auditRecords = auditRecords,
                    notes = notes,
                    customCategories = customCategories,
                    templates = templates,
                    workspaces = workspaces,
                    profileSettings = profileSettings
                )
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("Unable to open destination file")
                lists.size
            }.onSuccess {
                val now = System.currentTimeMillis()
                prefs.edit {
                    putLong(KEY_LAST_BACKUP_TS, now)
                    putInt(KEY_LAST_BACKUP_LIST_COUNT, lists.size)
                    remove(KEY_LAST_BACKUP_ERROR)
                }
                _status.value = _status.value.copy(
                    lastBackupTimestamp = now,
                    listCount = lists.size,
                    isBackingUp = false,
                    lastError = null
                )
            }.onFailure { error ->
                val message = error.message?.takeIf { it.isNotBlank() }
                    ?: "Could not export backup file"
                prefs.edit {
                    putString(KEY_LAST_BACKUP_ERROR, message)
                }
                _status.value = _status.value.copy(
                    isBackingUp = false,
                    lastError = message
                )
            }
        }

    suspend fun importBundleFromUri(uri: Uri): Result<BackupBundle> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Unable to read backup file")
                deserializeBundleFromJson(jsonText)
            }
        }

    suspend fun readAutoBackupBundleIfAvailable(
        customFolderUri: String = ""
    ): BackupBundle? =
        withContext(Dispatchers.IO) {
            // 1. Try user-selected persistent folder first.
            if (customFolderUri.isNotBlank()) {
                val fromSaf = readFromSafTree(Uri.parse(customFolderUri))
                if (fromSaf != null) return@withContext fromSaf
            }

            // 2. Try default MediaStore Documents/Shop ticker/backups folder.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val fromMediaStore = readFromDefaultDocumentsFolder()
                if (fromMediaStore != null) return@withContext fromMediaStore
            }

            // 3. Fall back to internal app-private snapshot.
            if (!autoBackupFile.exists()) return@withContext null
            runCatching {
                deserializeBundleFromJson(autoBackupFile.readText(Charsets.UTF_8))
            }.getOrNull()
        }

    private fun writeToSafTree(treeUri: Uri, json: String): Result<Unit> = runCatching {
        val resolver = context.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val targetDirUri = ensureSafBackupFolder(treeUri, rootDocId)
        val targetDirDocId = DocumentsContract.getDocumentId(targetDirUri)

        val existingFileUri = findChildDocument(
            treeUri = treeUri,
            parentDocId = targetDirDocId,
            displayName = EXTERNAL_BACKUP_FILENAME
        )

        val fileUri = existingFileUri ?: DocumentsContract.createDocument(
            resolver,
            targetDirUri,
            MIME_JSON,
            EXTERNAL_BACKUP_FILENAME
        ) ?: error("Could not create backup file in selected folder")

        resolver.openOutputStream(fileUri, "wt")?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Could not open backup file for writing")
    }

    private fun readFromSafTree(treeUri: Uri): BackupBundle? = runCatching {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val targetDirUri = findSafBackupFolder(treeUri, rootDocId) ?: return@runCatching null
        val targetDirDocId = DocumentsContract.getDocumentId(targetDirUri)
        val fileUri = findChildDocument(
            treeUri = treeUri,
            parentDocId = targetDirDocId,
            displayName = EXTERNAL_BACKUP_FILENAME
        ) ?: return@runCatching null

        val jsonText = context.contentResolver.openInputStream(fileUri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: return@runCatching null
        deserializeBundleFromJson(jsonText)
    }.getOrNull()

    private fun ensureSafBackupFolder(treeUri: Uri, rootDocId: String): Uri {
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val rootName = rootDocId.substringAfterLast('/').substringAfterLast(':')
        if (rootName.equals(BACKUP_SUBFOLDER_NAME, ignoreCase = true)) {
            return rootUri
        }

        val appFolderUri = if (rootName.equals(APP_FOLDER_NAME, ignoreCase = true)) {
            rootUri
        } else {
            findChildDirectory(treeUri, rootDocId, APP_FOLDER_NAME)
                ?: DocumentsContract.createDocument(
                    context.contentResolver,
                    rootUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    APP_FOLDER_NAME
                )
                ?: error("Could not create '$APP_FOLDER_NAME' folder")
        }

        val appFolderDocId = DocumentsContract.getDocumentId(appFolderUri)
        return findChildDirectory(treeUri, appFolderDocId, BACKUP_SUBFOLDER_NAME)
            ?: DocumentsContract.createDocument(
                context.contentResolver,
                appFolderUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                BACKUP_SUBFOLDER_NAME
            )
            ?: error("Could not create '$BACKUP_SUBFOLDER_NAME' folder")
    }

    private fun findSafBackupFolder(treeUri: Uri, rootDocId: String): Uri? {
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val rootName = rootDocId.substringAfterLast('/').substringAfterLast(':')
        if (rootName.equals(BACKUP_SUBFOLDER_NAME, ignoreCase = true)) {
            return rootUri
        }
        val appFolderUri = if (rootName.equals(APP_FOLDER_NAME, ignoreCase = true)) {
            rootUri
        } else {
            findChildDirectory(treeUri, rootDocId, APP_FOLDER_NAME) ?: return null
        }
        val appFolderDocId = DocumentsContract.getDocumentId(appFolderUri)
        return findChildDirectory(treeUri, appFolderDocId, BACKUP_SUBFOLDER_NAME)
    }

    private fun findChildDirectory(treeUri: Uri, parentDocId: String, name: String): Uri? =
        findChild(treeUri, parentDocId, name, wantDirectory = true)

    private fun findChildDocument(treeUri: Uri, parentDocId: String, displayName: String): Uri? =
        findChild(treeUri, parentDocId, displayName, wantDirectory = false)

    private fun findChild(
        treeUri: Uri,
        parentDocId: String,
        targetName: String,
        wantDirectory: Boolean
    ): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        return context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                val displayName = if (nameIdx >= 0) cursor.getString(nameIdx) else continue
                val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else ""
                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                if (isDir == wantDirectory && displayName.equals(targetName, ignoreCase = true)) {
                    return@use DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeToDefaultDocumentsFolder(json: String): Result<Unit> = runCatching {
        val resolver = context.contentResolver
        val savedUriString = prefs.getString(KEY_MEDIASTORE_URI, null)
        if (!savedUriString.isNullOrBlank()) {
            val savedUri = Uri.parse(savedUriString)
            val wroteExisting = runCatching {
                resolver.openOutputStream(savedUri, "wt")?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                    out.flush()
                    true
                } ?: false
            }.getOrDefault(false)
            if (wroteExisting) return@runCatching
        }

        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, EXTERNAL_BACKUP_FILENAME)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME_JSON)
            put(MediaStore.MediaColumns.RELATIVE_PATH, DEFAULT_RELATIVE_PATH)
        }
        val newUri = resolver.insert(collection, values)
            ?: error("Could not create backup in $DEFAULT_PUBLIC_FOLDER_LABEL")
        resolver.openOutputStream(newUri, "wt")?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Could not open backup stream in $DEFAULT_PUBLIC_FOLDER_LABEL")

        prefs.edit { putString(KEY_MEDIASTORE_URI, newUri.toString()) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun readFromDefaultDocumentsFolder(): BackupBundle? =
        runCatching {
            val savedUriString = prefs.getString(KEY_MEDIASTORE_URI, null) ?: return@runCatching null
            val savedUri = Uri.parse(savedUriString)
            val jsonText = context.contentResolver.openInputStream(savedUri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: return@runCatching null
            deserializeBundleFromJson(jsonText)
        }.getOrNull()

    fun serializeToJson(
        lists: List<ShoppingListWithItems>,
        auditRecords: List<AuditRecordEntity> = emptyList(),
        notes: List<NoteEntity> = emptyList(),
        customCategories: List<CustomCategory> = emptyList(),
        templates: List<StapleTemplateWithItems> = emptyList(),
        workspaces: List<WorkspaceEntity> = emptyList(),
        profileSettings: Map<String, String> = emptyMap()
    ): String {
        val root = JSONObject()
        root.put("version", 9)
        root.put("exportedAt", System.currentTimeMillis())

        if (workspaces.isNotEmpty()) {
            val wsArray = JSONArray()
            for (ws in workspaces) {
                val wsObj = JSONObject()
                wsObj.put("id", ws.id)
                wsObj.put("name", ws.name)
                wsObj.put("iconKey", ws.iconKey)
                wsObj.put("colorIndex", ws.colorIndex)
                wsObj.put("sortOrder", ws.sortOrder)
                wsObj.put("createdAt", ws.createdAt)
                wsObj.put("updatedAt", ws.updatedAt)
                if (ws.deletedAt != null) {
                    wsObj.put("deletedAt", ws.deletedAt)
                }
                wsArray.put(wsObj)
            }
            root.put("workspaces", wsArray)
        }

        val listsArray = JSONArray()
        for (entry in lists) {
            val listObj = JSONObject()
            listObj.put("title", entry.list.title)
            listObj.put("workspaceId", entry.list.workspaceId.ifBlank { WORKSPACE_WORK_ID })
            if (entry.list.isPinned) {
                listObj.put("isPinned", true)
            }
            entry.list.budget?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                listObj.put("budget", it)
            }
            listObj.put("createdAt", entry.list.createdAt)
            listObj.put("updatedAt", entry.list.updatedAt)

            val itemsArray = JSONArray()
            val sortedItems = entry.items.sortedWith(compareBy({ it.sortOrder }, { it.id }))
            for (item in sortedItems) {
                val itemObj = JSONObject()
                itemObj.put("name", item.name)
                if (item.note.isNotBlank()) {
                    itemObj.put("note", item.note)
                }
                itemObj.put("quantity", item.quantity)
                itemObj.put("unit", item.unit)
                itemObj.put("category", item.category)
                itemObj.put("isChecked", item.isChecked)
                itemObj.put("sortOrder", item.sortOrder)
                itemObj.put("createdAt", item.createdAt)
                if (item.checkedAt != null) {
                    itemObj.put("checkedAt", item.checkedAt)
                }
                item.unitPrice?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                    itemObj.put("unitPrice", it)
                }
                itemsArray.put(itemObj)
            }
            listObj.put("items", itemsArray)
            listsArray.put(listObj)
        }
        root.put("lists", listsArray)

        val auditArray = JSONArray()
        for (record in auditRecords) {
            val auditObj = JSONObject()
            auditObj.put("workspaceId", record.workspaceId.ifBlank { WORKSPACE_WORK_ID })
            auditObj.put("listTitle", record.listTitle)
            auditObj.put("itemName", record.itemName)
            auditObj.put("quantity", record.quantity)
            auditObj.put("unit", record.unit)
            auditObj.put("category", record.category)
            auditObj.put("shoppedAt", record.shoppedAt)
            record.unitPrice?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                auditObj.put("unitPrice", it)
            }
            auditArray.put(auditObj)
        }
        root.put("auditLog", auditArray)

        val notesArray = JSONArray()
        for (note in notes) {
            val noteObj = JSONObject()
            noteObj.put("workspaceId", note.workspaceId.ifBlank { WORKSPACE_WORK_ID })
            noteObj.put("header", note.header)
            noteObj.put("body", note.body)
            noteObj.put("createdAt", note.createdAt)
            noteObj.put("updatedAt", note.updatedAt)
            notesArray.put(noteObj)
        }
        root.put("notes", notesArray)

        val customCatsArray = JSONArray()
        for (cat in customCategories) {
            val catObj = JSONObject()
            catObj.put("code", cat.code)
            catObj.put("label", cat.label)
            catObj.put("colorIndex", cat.colorIndex)
            customCatsArray.put(catObj)
        }
        root.put("customCategories", customCatsArray)

        val templatesArray = JSONArray()
        for (entry in templates) {
            val templateObj = JSONObject()
            templateObj.put("title", entry.template.title)
            templateObj.put("createdAt", entry.template.createdAt)
            templateObj.put("updatedAt", entry.template.updatedAt)

            val tItemsArray = JSONArray()
            val sortedTItems = entry.items.sortedWith(compareBy({ it.sortOrder }, { it.id }))
            for (tItem in sortedTItems) {
                val itemObj = JSONObject()
                itemObj.put("name", tItem.name)
                if (tItem.note.isNotBlank()) {
                    itemObj.put("note", tItem.note)
                }
                itemObj.put("quantity", tItem.quantity)
                itemObj.put("unit", tItem.unit)
                itemObj.put("category", tItem.category)
                itemObj.put("sortOrder", tItem.sortOrder)
                tItemsArray.put(itemObj)
            }
            templateObj.put("items", tItemsArray)
            templatesArray.put(templateObj)
        }
        root.put("templates", templatesArray)

        if (profileSettings.isNotEmpty()) {
            val psObj = JSONObject()
            for ((wsId, jsonStr) in profileSettings) {
                runCatching { JSONObject(jsonStr) }.getOrNull()?.let { parsed ->
                    psObj.put(wsId, parsed)
                }
            }
            if (psObj.length() > 0) {
                root.put("profileSettings", psObj)
            }
        }

        return root.toString(2)
    }

    fun deserializeFromJson(jsonText: String): List<Pair<ShoppingListEntity, List<ShoppingItemEntity>>> {
        return deserializeBundleFromJson(jsonText).lists
    }

    fun deserializeBundleFromJson(jsonText: String): BackupBundle {
        val root = JSONObject(jsonText)
        val customCatsArray = root.optJSONArray("customCategories")
        val customCategories = if (customCatsArray != null) {
            buildList {
                for (c in 0 until customCatsArray.length()) {
                    val obj = customCatsArray.optJSONObject(c) ?: continue
                    val code = obj.optString("code", "").trim()
                    val label = obj.optString("label", "").trim()
                    if (code.isNotEmpty() && label.isNotEmpty()) {
                        add(
                            CustomCategory(
                                code = code,
                                label = label,
                                colorIndex = obj.optInt("colorIndex", 0)
                            )
                        )
                    }
                }
            }
        } else {
            emptyList()
        }

        val workspacesArray = root.optJSONArray("workspaces")
        val parsedWorkspaces = if (workspacesArray != null) {
            buildList<WorkspaceEntity> {
                for (w in 0 until workspacesArray.length()) {
                    val obj = workspacesArray.optJSONObject(w) ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim()
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        val created = obj.optLong("createdAt", System.currentTimeMillis())
                        val deleted = if (obj.has("deletedAt") && !obj.isNull("deletedAt")) {
                            obj.optLong("deletedAt").takeIf { it > 0L }
                        } else {
                            null
                        }
                        add(
                            WorkspaceEntity(
                                id = id,
                                name = name.take(40),
                                iconKey = obj.optString("iconKey", WORKSPACE_ICON_HOME).ifBlank { WORKSPACE_ICON_HOME },
                                colorIndex = obj.optInt("colorIndex", 0),
                                sortOrder = obj.optInt("sortOrder", w),
                                createdAt = created,
                                updatedAt = obj.optLong("updatedAt", created),
                                deletedAt = deleted
                            )
                        )
                    }
                }
            }
        } else {
            null
        }

        val listsArray = root.getJSONArray("lists")
        val result = mutableListOf<Pair<ShoppingListEntity, List<ShoppingItemEntity>>>()

        for (i in 0 until listsArray.length()) {
            val listObj = listsArray.getJSONObject(i)
            val budget = if (listObj.has("budget") && !listObj.isNull("budget")) {
                listObj.optDouble("budget").takeIf { it.isFinite() && it >= 0.0 }
            } else {
                null
            }
            val listWorkspaceId = listObj.optString("workspaceId", "").trim()
                .ifBlank { WORKSPACE_WORK_ID }
            val listEntity = ShoppingListEntity(
                title = listObj.getString("title"),
                isPinned = listObj.optBoolean("isPinned", false),
                createdAt = listObj.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = listObj.optLong("updatedAt", System.currentTimeMillis()),
                budget = budget,
                workspaceId = listWorkspaceId
            )
            val itemsArray = listObj.optJSONArray("items") ?: JSONArray()
            val items = mutableListOf<ShoppingItemEntity>()
            for (j in 0 until itemsArray.length()) {
                val itemObj = itemsArray.getJSONObject(j)
                val itemName = itemObj.getString("name")
                val rawCategory = itemObj.optString("category", "")
                val resolvedCategory = if (rawCategory.isNotBlank()) {
                    rawCategory.trim()
                } else {
                    ShoppingCategory.inferFromName(itemName).code
                }
                val checkedAt = if (itemObj.has("checkedAt") && !itemObj.isNull("checkedAt")) {
                    itemObj.optLong("checkedAt").takeIf { it > 0L }
                } else {
                    null
                }
                val unitPrice = if (itemObj.has("unitPrice") && !itemObj.isNull("unitPrice")) {
                    itemObj.optDouble("unitPrice").takeIf { it.isFinite() && it >= 0.0 }
                } else {
                    null
                }
                items.add(
                    ShoppingItemEntity(
                        listId = 0L,
                        name = itemName,
                        note = itemObj.optString("note", ""),
                        quantity = itemObj.optDouble("quantity", 1.0),
                        unit = itemObj.optString("unit", "pcs"),
                        category = resolvedCategory,
                        isChecked = itemObj.optBoolean("isChecked", false),
                        sortOrder = itemObj.optInt("sortOrder", j),
                        createdAt = itemObj.optLong("createdAt", System.currentTimeMillis()),
                        checkedAt = checkedAt,
                        unitPrice = unitPrice
                    )
                )
            }
            result.add(listEntity to items)
        }

        val auditArray = root.optJSONArray("auditLog")
        val auditRecords = if (auditArray != null) {
            buildList<AuditRecordEntity> {
                for (k in 0 until auditArray.length()) {
                    val obj = auditArray.getJSONObject(k)
                    val itemName = obj.getString("itemName")
                    val rawCategory = obj.optString("category", "")
                    val resolvedCategory = if (rawCategory.isNotBlank()) {
                        rawCategory.trim()
                    } else {
                        ShoppingCategory.inferFromName(itemName).code
                    }
                    val unitPrice = if (obj.has("unitPrice") && !obj.isNull("unitPrice")) {
                        obj.optDouble("unitPrice").takeIf { it.isFinite() && it >= 0.0 }
                    } else {
                        null
                    }
                    add(
                        AuditRecordEntity(
                            sourceItemId = null,
                            listId = 0L,
                            listTitle = obj.optString("listTitle", "Shopping List"),
                            itemName = itemName,
                            quantity = obj.optDouble("quantity", 1.0),
                            unit = obj.optString("unit", "pcs"),
                            category = resolvedCategory,
                            shoppedAt = obj.optLong("shoppedAt", System.currentTimeMillis()),
                            unitPrice = unitPrice,
                            workspaceId = obj.optString("workspaceId", "").trim()
                                .ifBlank { WORKSPACE_WORK_ID }
                        )
                    )
                }
            }
        } else {
            null
        }

        val notesArray = root.optJSONArray("notes")
        val notes = if (notesArray != null) {
            buildList<NoteEntity> {
                for (n in 0 until notesArray.length()) {
                    val obj = notesArray.getJSONObject(n)
                    val created = obj.optLong("createdAt", System.currentTimeMillis())
                    add(
                        NoteEntity(
                            header = obj.optString("header", ""),
                            body = obj.optString("body", ""),
                            createdAt = created,
                            updatedAt = obj.optLong("updatedAt", created),
                            workspaceId = obj.optString("workspaceId", "").trim()
                                .ifBlank { WORKSPACE_WORK_ID }
                        )
                    )
                }
            }
        } else {
            null
        }

        val templatesArray = root.optJSONArray("templates")
        val templates = if (templatesArray != null) {
            buildList<Pair<StapleTemplateEntity, List<StapleTemplateItemEntity>>> {
                for (t in 0 until templatesArray.length()) {
                    val obj = templatesArray.optJSONObject(t) ?: continue
                    val title = obj.optString("title", "").trim()
                    if (title.isEmpty()) continue
                    val created = obj.optLong("createdAt", System.currentTimeMillis())
                    val updated = obj.optLong("updatedAt", created)
                    val templateEntity = StapleTemplateEntity(
                        title = title,
                        createdAt = created,
                        updatedAt = updated
                    )
                    val tItemsArray = obj.optJSONArray("items") ?: JSONArray()
                    val tItems = mutableListOf<StapleTemplateItemEntity>()
                    for (j in 0 until tItemsArray.length()) {
                        val itemObj = tItemsArray.optJSONObject(j) ?: continue
                        val itemName = itemObj.optString("name", "").trim()
                        if (itemName.isEmpty()) continue
                        val rawCategory = itemObj.optString("category", "")
                        val resolvedCategory = if (rawCategory.isNotBlank()) {
                            rawCategory.trim()
                        } else {
                            ShoppingCategory.inferFromName(itemName).code
                        }
                        tItems.add(
                            StapleTemplateItemEntity(
                                templateId = 0L,
                                name = itemName,
                                note = itemObj.optString("note", ""),
                                quantity = itemObj.optDouble("quantity", 1.0),
                                unit = itemObj.optString("unit", "pcs"),
                                category = resolvedCategory,
                                sortOrder = itemObj.optInt("sortOrder", j)
                            )
                        )
                    }
                    add(templateEntity to tItems)
                }
            }
        } else {
            null
        }

        val profileSettingsObj = root.optJSONObject("profileSettings")
        val parsedProfileSettings = if (profileSettingsObj != null) {
            buildMap<String, String> {
                val keys = profileSettingsObj.keys()
                while (keys.hasNext()) {
                    val wsId = keys.next()
                    val obj = profileSettingsObj.optJSONObject(wsId)
                    if (wsId.isNotBlank() && obj != null) {
                        put(wsId, obj.toString())
                    }
                }
            }
        } else {
            emptyMap()
        }

        return BackupBundle(
            lists = result,
            auditRecords = auditRecords,
            notes = notes,
            customCategories = customCategories,
            templates = templates,
            workspaces = parsedWorkspaces,
            profileSettings = parsedProfileSettings
        )
    }

    companion object {
        const val APP_FOLDER_NAME = "Shop ticker"
        const val BACKUP_SUBFOLDER_NAME = "backups"
        const val DEFAULT_PUBLIC_FOLDER_LABEL = "Documents/Shop ticker/backups"
        private const val DEFAULT_RELATIVE_PATH = "Documents/Shop ticker/backups"

        private const val PREFS_NAME = "daycart_backup_prefs"
        private const val KEY_LAST_BACKUP_TS = "last_backup_ts"
        private const val KEY_LAST_BACKUP_LIST_COUNT = "last_backup_list_count"
        private const val KEY_LAST_BACKUP_SIZE = "last_backup_size"
        private const val KEY_LAST_LOCATION_LABEL = "last_location_label"
        private const val KEY_EXTERNAL_ACTIVE = "external_backup_active"
        private const val KEY_LAST_BACKUP_ERROR = "last_backup_error"
        private const val KEY_MEDIASTORE_URI = "mediastore_backup_uri"
        private const val INTERNAL_BACKUP_FILENAME = "daycart_auto_backup.json"
        private const val EXTERNAL_BACKUP_FILENAME = "shopticker_auto_backup.json"
        private const val MIME_JSON = "application/json"
        private const val ONE_DAY_MILLIS = 24L * 60L * 60L * 1000L

        // Always initialized with context.applicationContext in getInstance().
        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var INSTANCE: LocalBackupManager? = null

        fun getInstance(context: Context): LocalBackupManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalBackupManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        internal fun isNewBackupDay(lastBackupMillis: Long, nowMillis: Long): Boolean {
            if (lastBackupMillis <= 0L) return true
            if (nowMillis - lastBackupMillis >= ONE_DAY_MILLIS) return true
            val lastCal = Calendar.getInstance().apply { timeInMillis = lastBackupMillis }
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            return lastCal.get(Calendar.YEAR) != nowCal.get(Calendar.YEAR) ||
                lastCal.get(Calendar.DAY_OF_YEAR) != nowCal.get(Calendar.DAY_OF_YEAR)
        }

        fun defaultLocationLabel(): String {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                DEFAULT_PUBLIC_FOLDER_LABEL
            } else {
                "App storage"
            }
        }

        fun resolveFolderDisplayName(treeUri: Uri): String {
            val rawId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
                .getOrNull()
                .orEmpty()
            val cleanPath = rawId.substringAfter(':').trim('/')
            val lastSegment = cleanPath.substringAfterLast('/')
            return when {
                cleanPath.isBlank() -> "$APP_FOLDER_NAME/$BACKUP_SUBFOLDER_NAME"
                lastSegment.equals(BACKUP_SUBFOLDER_NAME, ignoreCase = true) -> cleanPath
                lastSegment.equals(APP_FOLDER_NAME, ignoreCase = true) -> "$cleanPath/$BACKUP_SUBFOLDER_NAME"
                else -> "$cleanPath/$APP_FOLDER_NAME/$BACKUP_SUBFOLDER_NAME"
            }
        }
    }
}
