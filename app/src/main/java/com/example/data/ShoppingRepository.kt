package com.example.data

import android.content.Context
import android.net.Uri
import com.example.domain.DayNameFormatter
import com.example.domain.ItemSuggestion
import com.example.domain.ItemSuggestionEngine
import com.example.domain.ListReceiptApplyResult
import com.example.domain.ListReconcileAction
import com.example.domain.ParsedShoppingItem
import com.example.domain.ParserOptions
import com.example.domain.ReceiptReconciliationResult
import com.example.domain.ReconcileAction
import com.example.domain.ReconciledListItem
import com.example.domain.ReconciledReceiptItem
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingTextParser
import com.example.domain.ShoppingUnit
import java.util.UUID
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class WorkspaceCounts(
    val listCount: Int = 0,
    val noteCount: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingRepository(
    private val dao: ShoppingDao,
    private val backupManager: LocalBackupManager,
    private val settingsRepository: SettingsRepository
) {
    private val backupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backupMutex = Mutex()
    private val workspaceInitMutex = Mutex()
    @Volatile
    private var pendingBackupJob: Job? = null

    val allWorkspaces: Flow<List<WorkspaceEntity>> = dao.observeAllWorkspaces()

    val activeWorkspaceId: Flow<String> = combine(
        settingsRepository.settings.map { it.activeWorkspaceId }.distinctUntilChanged(),
        allWorkspaces
    ) { savedId, workspaces ->
        when {
            workspaces.isEmpty() -> WORKSPACE_WORK_ID
            savedId.isNotBlank() && workspaces.any { it.id == savedId } -> savedId
            else -> workspaces.firstOrNull { it.id == WORKSPACE_HOME_ID }?.id
                ?: workspaces.first().id
        }
    }.distinctUntilChanged()

    val activeWorkspace: Flow<WorkspaceEntity?> = combine(
        activeWorkspaceId,
        allWorkspaces
    ) { id, workspaces ->
        workspaces.firstOrNull { it.id == id } ?: workspaces.firstOrNull()
    }

    val workspaceCounts: Flow<Map<String, WorkspaceCounts>> = combine(
        dao.observeAllListsWithItems(),
        dao.observeAllNotes()
    ) { lists, notes ->
        val listCounts = lists.groupingBy { it.list.workspaceId.ifBlank { WORKSPACE_WORK_ID } }.eachCount()
        val noteCounts = notes.groupingBy { it.workspaceId.ifBlank { WORKSPACE_WORK_ID } }.eachCount()
        val keys = listCounts.keys + noteCounts.keys
        keys.associateWith { id ->
            WorkspaceCounts(
                listCount = listCounts[id] ?: 0,
                noteCount = noteCounts[id] ?: 0
            )
        }
    }

    val allLists: Flow<List<ShoppingListWithItems>> = activeWorkspaceId.flatMapLatest { wsId ->
        dao.observeListsWithItemsByWorkspace(wsId)
    }
    val trashedLists: Flow<List<ShoppingListWithItems>> = activeWorkspaceId.flatMapLatest { wsId ->
        dao.observeTrashedListsWithItemsByWorkspace(wsId)
    }
    val allAuditRecords: Flow<List<AuditRecordEntity>> = activeWorkspaceId.flatMapLatest { wsId ->
        dao.observeAuditRecordsByWorkspace(wsId)
    }
    val allNotes: Flow<List<NoteEntity>> = activeWorkspaceId.flatMapLatest { wsId ->
        dao.observeNotesByWorkspace(wsId)
    }
    val trashedNotes: Flow<List<NoteEntity>> = activeWorkspaceId.flatMapLatest { wsId ->
        dao.observeTrashedNotesByWorkspace(wsId)
    }
    val allTemplates: Flow<List<StapleTemplateWithItems>> = dao.observeAllTemplatesWithItems()
    val itemSuggestions: Flow<List<ItemSuggestion>> = activeWorkspaceId.flatMapLatest { wsId ->
        combine(
            dao.observeShoppingItemsByWorkspace(wsId),
            dao.observeAuditRecordsByWorkspace(wsId),
            dao.observeAllTemplateItems()
        ) { items, audits, stapleItems ->
            ItemSuggestionEngine.buildSuggestions(
                listItems = items,
                auditRecords = audits,
                stapleItems = stapleItems
            )
        }
    }.flowOn(Dispatchers.Default)
    val backupStatus: StateFlow<BackupStatus> = backupManager.status

    suspend fun ensureWorkspacesInitialized(): String = workspaceInitMutex.withLock {
        val now = System.currentTimeMillis()
        var allStored = dao.getAllWorkspacesIncludingDeletedOnce()
        if (allStored.isEmpty()) {
            dao.upsertWorkspaces(
                listOf(
                    WorkspaceEntity(
                        id = WORKSPACE_WORK_ID,
                        name = "Work",
                        iconKey = WORKSPACE_ICON_WORK,
                        colorIndex = 1,
                        sortOrder = 0,
                        createdAt = now,
                        updatedAt = now
                    ),
                    WorkspaceEntity(
                        id = WORKSPACE_HOME_ID,
                        name = "Home",
                        iconKey = WORKSPACE_ICON_HOME,
                        colorIndex = 0,
                        sortOrder = 1,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            )
            allStored = dao.getAllWorkspacesIncludingDeletedOnce()
        }
        var active = allStored.filter { it.deletedAt == null }
        if (active.isEmpty()) {
            val fallback = WorkspaceEntity(
                id = WORKSPACE_HOME_ID,
                name = "Home",
                iconKey = WORKSPACE_ICON_HOME,
                colorIndex = 0,
                sortOrder = 0,
                createdAt = now,
                updatedAt = now,
                deletedAt = null
            )
            dao.upsertWorkspace(fallback)
            active = listOf(fallback)
        }
        val savedId = settingsRepository.settings.first().activeWorkspaceId
        if (savedId.isNotBlank() && active.any { it.id == savedId }) {
            return@withLock savedId
        }
        val hasExistingData = dao.countAnyLists() > 0 || dao.countAnyAudits() > 0 || dao.countAnyNotes() > 0
        val resolvedId = if (hasExistingData && active.any { it.id == WORKSPACE_WORK_ID }) {
            WORKSPACE_WORK_ID
        } else {
            active.firstOrNull { it.id == WORKSPACE_HOME_ID }?.id ?: active.first().id
        }
        settingsRepository.setActiveWorkspaceId(resolvedId)
        resolvedId
    }

    private suspend fun resolveActiveWorkspaceId(): String {
        return ensureWorkspacesInitialized()
    }

    suspend fun switchWorkspace(workspaceId: String) {
        ensureWorkspacesInitialized()
        val target = dao.getWorkspaceById(workspaceId)
        if (target != null && target.deletedAt == null) {
            settingsRepository.setActiveWorkspaceId(target.id)
        }
    }

    suspend fun createWorkspace(
        name: String,
        iconKey: String,
        colorIndex: Int,
        switchToCreated: Boolean = true
    ): WorkspaceEntity? {
        ensureWorkspacesInitialized()
        val cleanName = name.trim().take(32)
        if (cleanName.isEmpty()) return null
        val now = System.currentTimeMillis()
        val newId = "ws_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val entity = WorkspaceEntity(
            id = newId,
            name = cleanName,
            iconKey = iconKey.ifBlank { WORKSPACE_ICON_PERSONAL },
            colorIndex = colorIndex.coerceIn(0, 100),
            sortOrder = (dao.getMaxWorkspaceSortOrder() + 1).coerceAtLeast(0),
            createdAt = now,
            updatedAt = now,
            deletedAt = null
        )
        dao.upsertWorkspace(entity)
        settingsRepository.initializeFreshProfile(entity.id)
        if (switchToCreated) {
            settingsRepository.setActiveWorkspaceId(entity.id)
        }
        triggerAutoBackupIfEnabled()
        return entity
    }

    suspend fun updateWorkspace(
        workspaceId: String,
        name: String,
        iconKey: String,
        colorIndex: Int
    ) {
        val cleanName = name.trim().take(32)
        if (cleanName.isEmpty()) return
        dao.updateWorkspaceDetails(
            id = workspaceId,
            name = cleanName,
            iconKey = iconKey.ifBlank { WORKSPACE_ICON_HOME },
            colorIndex = colorIndex.coerceIn(0, 100),
            updatedAt = System.currentTimeMillis()
        )
        triggerAutoBackupIfEnabled()
    }

    suspend fun deleteWorkspace(workspaceId: String): Boolean {
        ensureWorkspacesInitialized()
        val active = dao.getAllWorkspacesOnce()
        if (active.size <= 1 || active.none { it.id == workspaceId }) {
            return false
        }
        val now = System.currentTimeMillis()
        dao.softDeleteWorkspace(workspaceId, now)
        dao.deleteListsByWorkspace(workspaceId)
        dao.clearAuditRecordsByWorkspace(workspaceId)
        dao.deleteNotesByWorkspace(workspaceId)
        settingsRepository.deleteProfileSettings(workspaceId)
        val currentActiveId = settingsRepository.settings.first().activeWorkspaceId
        if (currentActiveId == workspaceId) {
            val remaining = active.filter { it.id != workspaceId }
            val nextId = remaining.firstOrNull { it.id == WORKSPACE_HOME_ID }?.id
                ?: remaining.first().id
            settingsRepository.setActiveWorkspaceId(nextId)
        }
        triggerAutoBackupIfEnabled()
        return true
    }

    fun observeList(listId: Long): Flow<ShoppingListWithItems?> = dao.observeListWithItems(listId)
    fun observeTemplate(templateId: Long): Flow<StapleTemplateWithItems?> =
        dao.observeTemplateWithItems(templateId)

    suspend fun suggestUniqueDayTitle(timestampMillis: Long = System.currentTimeMillis()): String {
        val workspaceId = resolveActiveWorkspaceId()
        val currentSettings = settingsRepository.settings.first()
        val base = DayNameFormatter.baseNameForTimestamp(
            timestampMillis = timestampMillis,
            style = currentSettings.dayFormatStyle,
            prefix = currentSettings.listNamePrefix
        )
        val existing = dao.getTitlesStartingWith(base, workspaceId)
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
        val workspaceId = resolveActiveWorkspaceId()
        val currentSettings = settingsRepository.settings.first()
        val now = System.currentTimeMillis()
        val resolvedTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: suggestUniqueDayTitle(now)

        val listEntity = ShoppingListEntity(
            title = resolvedTitle,
            createdAt = now,
            updatedAt = now,
            workspaceId = workspaceId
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
                createdAt = now,
                unitPrice = parsed.unitPrice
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

    suspend fun updateListBudget(listId: Long, budget: Double?) {
        val sanitized = budget?.takeIf { it.isFinite() && it >= 0.0 }
        dao.updateListBudget(listId, sanitized, System.currentTimeMillis())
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
        triggerAutoBackupIfEnabled()
    }

    suspend fun emptyTrash() {
        val workspaceId = resolveActiveWorkspaceId()
        dao.deleteAllTrashedListsByWorkspace(workspaceId)
        triggerAutoBackupIfEnabled()
    }

    suspend fun duplicateList(sourceListId: Long): Long? {
        val source = dao.getListWithItemsOnce(sourceListId) ?: return null
        val workspaceId = source.list.workspaceId.ifBlank { resolveActiveWorkspaceId() }
        val now = System.currentTimeMillis()
        val baseTitle = "${source.list.title.trim().ifEmpty { "Shopping List" }} (Copy)"
        val uniqueTitle = resolveUniqueSuffixTitle(baseTitle, workspaceId)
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
                createdAt = now,
                unitPrice = item.unitPrice
            )
        }
        val newId = dao.insertListWithItems(
            list = ShoppingListEntity(
                title = uniqueTitle,
                createdAt = now,
                updatedAt = now,
                budget = source.list.budget,
                workspaceId = workspaceId
            ),
            items = copiedItems
        )
        triggerAutoBackupIfEnabled()
        return newId
    }

    suspend fun moveUncheckedItemsToNewList(sourceListId: Long): Long? {
        val source = dao.getListWithItemsOnce(sourceListId) ?: return null
        val workspaceId = source.list.workspaceId.ifBlank { resolveActiveWorkspaceId() }
        val unchecked = source.items
            .filter { !it.isChecked }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        if (unchecked.isEmpty()) return null
        val now = System.currentTimeMillis()
        val baseTitle = "${source.list.title.trim().ifEmpty { "Shopping List" }} (Remaining)"
        val uniqueTitle = resolveUniqueSuffixTitle(baseTitle, workspaceId)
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
                createdAt = now,
                unitPrice = item.unitPrice
            )
        }
        val newId = dao.insertListWithItems(
            list = ShoppingListEntity(
                title = uniqueTitle,
                createdAt = now,
                updatedAt = now,
                workspaceId = workspaceId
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

    private suspend fun resolveUniqueSuffixTitle(baseTitle: String, workspaceId: String): String {
        val existing = dao.getTitlesStartingWith(baseTitle, workspaceId)
        if (existing.none { it.equals(baseTitle, ignoreCase = true) }) return baseTitle
        var counter = 2
        while (existing.any { it.equals("$baseTitle $counter", ignoreCase = true) }) {
            counter++
        }
        return "$baseTitle $counter"
    }

    suspend fun deleteAllLists() {
        val workspaceId = resolveActiveWorkspaceId()
        dao.deleteListsByWorkspace(workspaceId)
        triggerAutoBackupIfEnabled()
    }

    private suspend fun buildPriceMemoryMap(workspaceId: String): Map<String, Double> {
        val latestByName = HashMap<String, Pair<Long, Double>>()
        fun consider(rawName: String, timestamp: Long, unitPrice: Double?) {
            val valid = unitPrice?.takeIf { it.isFinite() && it >= 0.0 } ?: return
            val key = rawName.trim().lowercase()
            if (key.isEmpty()) return
            val existing = latestByName[key]
            if (existing == null || timestamp >= existing.first) {
                latestByName[key] = timestamp to valid
            }
        }
        dao.getListsWithItemsByWorkspaceOnce(workspaceId).forEach { rel ->
            rel.items.forEach { item ->
                consider(item.name, item.checkedAt ?: item.createdAt, item.unitPrice)
            }
        }
        dao.getAuditRecordsByWorkspaceOnce(workspaceId).forEach { audit ->
            consider(audit.itemName, audit.shoppedAt, audit.unitPrice)
        }
        return latestByName.mapValues { it.value.second }
    }

    suspend fun addParsedItemsToList(listId: Long, items: List<ParsedShoppingItem>) {
        if (items.isEmpty()) return
        val currentSettings = settingsRepository.settings.first()
        val listWorkspaceId = dao.getListWithItemsOnce(listId)?.list?.workspaceId ?: resolveActiveWorkspaceId()
        val priceMemory = if (items.any { it.unitPrice == null }) buildPriceMemoryMap(listWorkspaceId) else emptyMap()
        val now = System.currentTimeMillis()
        val startOrder = dao.getMaxSortOrder(listId) + 1
        val entities = items.mapIndexed { index, parsed ->
            val categoryCode = if (currentSettings.autoInferCategory) {
                ShoppingCategory.inferFromName(parsed.name).code
            } else {
                ShoppingCategory.OTHER.code
            }
            val rememberedPrice = parsed.unitPrice ?: priceMemory[parsed.name.trim().lowercase()]
            ShoppingItemEntity(
                listId = listId,
                name = parsed.name,
                quantity = parsed.quantity,
                unit = parsed.unit,
                category = categoryCode,
                isChecked = false,
                sortOrder = startOrder + index,
                createdAt = now,
                unitPrice = rememberedPrice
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
        overrideNote: String = "",
        overrideUnitPrice: Double? = null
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
        val explicitOrParsedPrice = (overrideUnitPrice ?: parsed.unitPrice)?.takeIf { it.isFinite() && it >= 0.0 }
        val listWorkspaceId = dao.getListWithItemsOnce(listId)?.list?.workspaceId ?: resolveActiveWorkspaceId()
        val finalUnitPrice = explicitOrParsedPrice ?: buildPriceMemoryMap(listWorkspaceId)[parsed.name.trim().lowercase()]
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
                createdAt = now,
                unitPrice = finalUnitPrice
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
            val parentList = dao.getListWithItemsOnce(item.listId)?.list
            val listTitle = parentList?.title ?: dao.getListTitleById(item.listId) ?: "Shopping List"
            val workspaceId = parentList?.workspaceId?.ifBlank { resolveActiveWorkspaceId() }
                ?: resolveActiveWorkspaceId()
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
                    shoppedAt = now,
                    unitPrice = item.unitPrice,
                    workspaceId = workspaceId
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
        note: String = item.note,
        unitPrice: Double? = item.unitPrice
    ) {
        val customCategories = settingsRepository.settings.first().customCategories
        val cleanName = name.trim().ifEmpty { item.name }
        val cleanNote = note.trim()
        val safeQty = if (quantity > 0.0) quantity else item.quantity
        val cleanUnit = unit.trim().ifEmpty { "pcs" }
        val cleanCategory = ShoppingCategory.sanitizeCode(category, customCategories)
        val cleanPrice = unitPrice?.takeIf { it.isFinite() && it >= 0.0 }
        dao.updateItem(
            item.copy(
                name = cleanName,
                note = cleanNote,
                quantity = safeQty,
                unit = cleanUnit,
                category = cleanCategory,
                unitPrice = cleanPrice
            )
        )
        if (item.isChecked) {
            dao.updateAuditForSourceItem(
                sourceItemId = item.id,
                name = cleanName,
                quantity = safeQty,
                unit = cleanUnit,
                category = cleanCategory,
                unitPrice = cleanPrice
            )
        }
        dao.touchListUpdatedAt(item.listId, System.currentTimeMillis())
        triggerAutoBackupIfEnabled()
    }

    suspend fun updateItemUnitPrice(item: ShoppingItemEntity, unitPrice: Double?) {
        val cleanPrice = unitPrice?.takeIf { it.isFinite() && it >= 0.0 }
        dao.updateItemUnitPrice(item.id, cleanPrice)
        if (item.isChecked) {
            dao.updateAuditPriceForSourceItem(item.id, cleanPrice)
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
                category = item.category,
                unitPrice = item.unitPrice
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
                category = cleanCategory,
                unitPrice = item.unitPrice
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
        val sourceList = dao.getListWithItemsOnce(sourceListId)?.list
        val workspaceId = sourceList?.workspaceId?.ifBlank { resolveActiveWorkspaceId() }
            ?: resolveActiveWorkspaceId()
        val sourceTitle = sourceList?.title?.trim().orEmpty()
            .ifEmpty { "Shopping List" }
        val sourceItems = dao.getItemsForList(sourceListId)
            .filter { it.id in idSet }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        if (sourceItems.isEmpty()) return null
        val now = System.currentTimeMillis()
        val resolvedTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: resolveUniqueSuffixTitle("$sourceTitle (Moved)", workspaceId)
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
                createdAt = now,
                unitPrice = item.unitPrice
            )
        }
        val newListId = dao.insertListWithItems(
            list = ShoppingListEntity(
                title = resolvedTitle,
                createdAt = now,
                updatedAt = now,
                workspaceId = workspaceId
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
    ): Long = withContext(Dispatchers.IO) {
        val workspaceId = if (targetListId != null) {
            dao.getListWithItemsOnce(targetListId)?.list?.workspaceId ?: resolveActiveWorkspaceId()
        } else {
            resolveActiveWorkspaceId()
        }
        val customCategories = settingsRepository.settings.first().customCategories
        val cleanName = name.trim().ifEmpty { "Item" }
        val safeQty = if (quantity > 0.0) quantity else 1.0
        val cleanUnit = unit.trim().ifEmpty { "pcs" }
        val cleanCategory = ShoppingCategory.sanitizeCode(category, customCategories)
        val now = System.currentTimeMillis()
        val rememberedPrice = buildPriceMemoryMap(workspaceId)[cleanName.lowercase()]

        if (targetListId != null) {
            val existingItems = dao.getItemsForList(targetListId)
            val match = existingItems.firstOrNull {
                !it.isChecked &&
                    it.name.trim().equals(cleanName, ignoreCase = true) &&
                    it.unit.trim().equals(cleanUnit, ignoreCase = true)
            }
            if (match != null) {
                dao.updateItem(
                    match.copy(
                        quantity = match.quantity + safeQty,
                        unitPrice = match.unitPrice ?: rememberedPrice
                    )
                )
            } else {
                val nextOrder = dao.getMaxSortOrder(targetListId) + 1
                dao.insertItem(
                    ShoppingItemEntity(
                        listId = targetListId,
                        name = cleanName,
                        quantity = safeQty,
                        unit = cleanUnit,
                        category = cleanCategory,
                        unitPrice = rememberedPrice,
                        isChecked = false,
                        sortOrder = nextOrder,
                        createdAt = now
                    )
                )
            }
            dao.touchListUpdatedAt(targetListId, now)
            triggerAutoBackupIfEnabled()
            targetListId
        } else {
            val title = suggestUniqueDayTitle(now)
            val newId = dao.insertListWithItems(
                list = ShoppingListEntity(
                    title = title,
                    createdAt = now,
                    updatedAt = now,
                    workspaceId = workspaceId
                ),
                items = listOf(
                    ShoppingItemEntity(
                        listId = 0L,
                        name = cleanName,
                        quantity = safeQty,
                        unit = cleanUnit,
                        category = cleanCategory,
                        unitPrice = rememberedPrice,
                        isChecked = false,
                        sortOrder = 0,
                        createdAt = now
                    )
                )
            )
            triggerAutoBackupIfEnabled()
            newId
        }
    }

    suspend fun setAllChecked(listId: Long, checked: Boolean) {
        val now = System.currentTimeMillis()
        val currentItems = dao.getItemsForList(listId)
        dao.setAllItemsCheckedWithTime(listId, checked, if (checked) now else null)
        if (checked) {
            val parentList = dao.getListWithItemsOnce(listId)?.list
            val listTitle = parentList?.title ?: dao.getListTitleById(listId) ?: "Shopping List"
            val workspaceId = parentList?.workspaceId?.ifBlank { resolveActiveWorkspaceId() }
                ?: resolveActiveWorkspaceId()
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
                        shoppedAt = now,
                        unitPrice = item.unitPrice,
                        workspaceId = workspaceId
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
        val workspaceId = resolveActiveWorkspaceId()
        dao.clearAuditRecordsByWorkspace(workspaceId)
        triggerAutoBackupIfEnabled()
    }

    suspend fun getAuditRecordsForActiveWorkspaceOnce(): List<AuditRecordEntity> {
        val workspaceId = resolveActiveWorkspaceId()
        return dao.getAuditRecordsByWorkspaceOnce(workspaceId)
    }

    suspend fun reconcileReceipt(
        merchantName: String,
        receiptDateMs: Long,
        items: List<ReconciledReceiptItem>
    ): ReceiptReconciliationResult {
        val workspaceId = resolveActiveWorkspaceId()
        val cleanMerchant = merchantName.trim().ifEmpty { "Receipt Scan" }
        var updatedCount = 0
        var addedCount = 0
        var linkedItemsUpdated = 0
        val newRecords = mutableListOf<AuditRecordEntity>()
        val touchedListIds = mutableSetOf<Long>()
        val now = System.currentTimeMillis()

        for (entry in items) {
            val safePrice = entry.extracted.unitPrice.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val safeQty = entry.extracted.quantity.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            val cleanUnit = entry.extracted.unit.trim().take(24)
            when (entry.action) {
                ReconcileAction.SKIP -> Unit
                ReconcileAction.UPDATE_AUDIT -> {
                    val target = entry.matchedAudit ?: continue
                    val latest = dao.getAuditRecordById(target.id) ?: continue
                    dao.updateAuditRecordFromReceipt(
                        auditId = latest.id,
                        unitPrice = safePrice,
                        quantity = safeQty,
                        unit = cleanUnit.ifEmpty { latest.unit }
                    )
                    updatedCount++
                    val srcId = latest.sourceItemId
                    if (srcId != null) {
                        dao.updateItemUnitPrice(srcId, safePrice)
                        touchedListIds.add(latest.listId)
                        linkedItemsUpdated++
                    }
                }
                ReconcileAction.ADD_NEW -> {
                    val cleanName = entry.extracted.name.trim()
                    if (cleanName.isEmpty()) continue
                    newRecords.add(
                        AuditRecordEntity(
                            sourceItemId = null,
                            listId = 0L,
                            listTitle = cleanMerchant,
                            itemName = cleanName,
                            quantity = safeQty,
                            unit = cleanUnit,
                            category = entry.extracted.categoryCode.ifBlank { ShoppingCategory.OTHER.code },
                            shoppedAt = receiptDateMs.takeIf { it > 0L } ?: now,
                            unitPrice = safePrice,
                            workspaceId = workspaceId
                        )
                    )
                    addedCount++
                }
            }
        }

        if (newRecords.isNotEmpty()) {
            dao.insertAuditRecords(newRecords)
        }
        touchedListIds.forEach { listId ->
            if (listId > 0L) {
                dao.touchListUpdatedAt(listId, now)
            }
        }
        if (updatedCount > 0 || addedCount > 0) {
            triggerAutoBackupIfEnabled()
        }
        return ReceiptReconciliationResult(
            updatedCount = updatedCount,
            addedCount = addedCount,
            linkedItemsUpdated = linkedItemsUpdated
        )
    }

    suspend fun getListItemsOnce(listId: Long): List<ShoppingItemEntity> =
        dao.getItemsForList(listId).sortedWith(compareBy({ it.sortOrder }, { it.id }))

    suspend fun applyReceiptToList(
        listId: Long,
        receiptDateMs: Long,
        items: List<ReconciledListItem>,
        markMatchedAsChecked: Boolean
    ): ListReceiptApplyResult {
        val parentList = dao.getListWithItemsOnce(listId)?.list
            ?: return ListReceiptApplyResult(0, 0, 0)
        val workspaceId = parentList.workspaceId.ifBlank { resolveActiveWorkspaceId() }
        val existingById = dao.getItemsForList(listId).associateBy { it.id }
        var nextSortOrder = (existingById.values.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val now = System.currentTimeMillis()
        val auditShoppedAt = receiptDateMs.takeIf { it > 0L } ?: now
        val customCategories = settingsRepository.settings.first().customCategories

        var updatedCount = 0
        var addedCount = 0
        var checkedCount = 0

        for (entry in items) {
            val safePrice = entry.extracted.unitPrice.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            when (entry.action) {
                ListReconcileAction.SKIP -> Unit
                ListReconcileAction.UPDATE_ITEM -> {
                    val target = entry.matchedItem ?: continue
                    val latest = existingById[target.id] ?: continue
                    val willCheck = markMatchedAsChecked && !latest.isChecked
                    if (willCheck) {
                        dao.updateItem(
                            latest.copy(
                                isChecked = true,
                                checkedAt = now,
                                unitPrice = safePrice
                            )
                        )
                        dao.deleteAuditBySourceItemId(latest.id)
                        dao.insertAuditRecord(
                            AuditRecordEntity(
                                sourceItemId = latest.id,
                                listId = listId,
                                listTitle = parentList.title,
                                itemName = latest.name,
                                quantity = latest.quantity,
                                unit = latest.unit,
                                category = latest.category,
                                shoppedAt = auditShoppedAt,
                                unitPrice = safePrice,
                                workspaceId = workspaceId
                            )
                        )
                        checkedCount++
                    } else {
                        dao.updateItemUnitPrice(latest.id, safePrice)
                        if (latest.isChecked) {
                            dao.updateAuditPriceForSourceItem(latest.id, safePrice)
                        }
                    }
                    updatedCount++
                }
                ListReconcileAction.ADD_NEW -> {
                    val cleanName = entry.extracted.name.trim()
                    if (cleanName.isEmpty()) continue
                    val safeQty = entry.extracted.quantity.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
                    val cleanUnit = entry.extracted.unit.trim().take(24).ifEmpty { "pcs" }
                    val cleanCategory = ShoppingCategory.sanitizeCode(
                        entry.extracted.categoryCode,
                        customCategories
                    )
                    val newItemId = dao.insertItem(
                        ShoppingItemEntity(
                            listId = listId,
                            name = cleanName,
                            quantity = safeQty,
                            unit = cleanUnit,
                            category = cleanCategory,
                            isChecked = true,
                            sortOrder = nextSortOrder++,
                            checkedAt = now,
                            unitPrice = safePrice
                        )
                    )
                    dao.insertAuditRecord(
                        AuditRecordEntity(
                            sourceItemId = newItemId,
                            listId = listId,
                            listTitle = parentList.title,
                            itemName = cleanName,
                            quantity = safeQty,
                            unit = cleanUnit,
                            category = cleanCategory,
                            shoppedAt = auditShoppedAt,
                            unitPrice = safePrice,
                            workspaceId = workspaceId
                        )
                    )
                    addedCount++
                }
            }
        }

        if (updatedCount > 0 || addedCount > 0) {
            dao.touchListUpdatedAt(listId, now)
            triggerAutoBackupIfEnabled()
        }
        return ListReceiptApplyResult(
            updatedCount = updatedCount,
            addedCount = addedCount,
            checkedCount = checkedCount
        )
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
            val existingWorkspaceId = dao.getNoteById(noteId)?.workspaceId?.ifBlank { null }
                ?: resolveActiveWorkspaceId()
            dao.updateNote(
                NoteEntity(
                    id = noteId,
                    header = cleanHeader,
                    body = cleanBody,
                    createdAt = createdAt,
                    updatedAt = now,
                    workspaceId = existingWorkspaceId
                )
            )
            noteId
        } else {
            val workspaceId = resolveActiveWorkspaceId()
            dao.insertNote(
                NoteEntity(
                    header = cleanHeader,
                    body = cleanBody,
                    createdAt = createdAt,
                    updatedAt = now,
                    workspaceId = workspaceId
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
        triggerAutoBackupIfEnabled()
    }

    suspend fun emptyNotesTrash() {
        val workspaceId = resolveActiveWorkspaceId()
        dao.deleteAllTrashedNotesByWorkspace(workspaceId)
        triggerAutoBackupIfEnabled()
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
        val workspaceId = resolveActiveWorkspaceId()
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
                updatedAt = now,
                workspaceId = workspaceId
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

    suspend fun exportBackupToUri(uri: Uri): Result<Int> {
        val all = dao.getAllListsWithItemsOnce()
        val audits = dao.getAllAuditRecordsOnce()
        val notes = dao.getAllNotesOnce()
        val templates = dao.getAllTemplatesWithItemsOnce()
        val workspaces = dao.getAllWorkspacesIncludingDeletedOnce()
        val customCategories = settingsRepository.settings.first().customCategories
        val profileSettings = settingsRepository.exportAllProfileSettingsJson(
            workspaces.filter { it.deletedAt == null }.map { it.id }
        )
        return backupManager.exportToUri(
            uri = uri,
            lists = all,
            auditRecords = audits,
            notes = notes,
            customCategories = customCategories,
            templates = templates,
            workspaces = workspaces,
            profileSettings = profileSettings
        )
    }

    suspend fun importBackupFromUri(uri: Uri): Result<Int> {
        val parsed = backupManager.importBundleFromUri(uri)
        return parsed.map { bundle ->
            if (bundle.profileSettings.isNotEmpty()) {
                settingsRepository.importAllProfileSettingsJson(bundle.profileSettings)
            } else {
                settingsRepository.mergeCustomCategories(bundle.customCategories)
            }
            dao.replaceAllFromBackup(
                entries = bundle.lists,
                auditEntries = bundle.auditRecords,
                notes = bundle.notes,
                templates = bundle.templates,
                workspaces = bundle.workspaces
            )
            ensureWorkspacesInitialized()
            triggerAutoBackupIfEnabled()
            bundle.lists.size
        }
    }

    suspend fun restoreLatestLocalAutoBackup(): Result<Int> {
        val folderUri = settingsRepository.settings.first().autoBackupFolderUri
        val bundle = backupManager.readAutoBackupBundleIfAvailable(customFolderUri = folderUri)
            ?: return Result.failure(IllegalStateException("No automatic local backup found yet"))
        if (bundle.profileSettings.isNotEmpty()) {
            settingsRepository.importAllProfileSettingsJson(bundle.profileSettings)
        } else {
            settingsRepository.mergeCustomCategories(bundle.customCategories)
        }
        dao.replaceAllFromBackup(
            entries = bundle.lists,
            auditEntries = bundle.auditRecords,
            notes = bundle.notes,
            templates = bundle.templates,
            workspaces = bundle.workspaces
        )
        ensureWorkspacesInitialized()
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
            val workspaces = dao.getAllWorkspacesIncludingDeletedOnce()
            val profileSettings = settingsRepository.exportAllProfileSettingsJson(
                workspaces.filter { it.deletedAt == null }.map { it.id }
            )
            backupManager.writeAutoBackup(
                lists = all,
                auditRecords = audits,
                notes = notes,
                customCategories = currentSettings.customCategories,
                templates = templates,
                customFolderUri = currentSettings.autoBackupFolderUri,
                workspaces = workspaces,
                profileSettings = profileSettings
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
            val workspaces = dao.getAllWorkspacesIncludingDeletedOnce()
            if (
                all.isEmpty() &&
                audits.isEmpty() &&
                notes.isEmpty() &&
                templates.isEmpty() &&
                backupManager.status.value.lastBackupTimestamp == null
            ) {
                return
            }
            val profileSettings = settingsRepository.exportAllProfileSettingsJson(
                workspaces.filter { it.deletedAt == null }.map { it.id }
            )
            backupManager.writeAutoBackup(
                lists = all,
                auditRecords = audits,
                notes = notes,
                customCategories = currentSettings.customCategories,
                templates = templates,
                customFolderUri = currentSettings.autoBackupFolderUri,
                workspaces = workspaces,
                profileSettings = profileSettings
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
                note = combinedNote,
                unitPrice = currentTarget.unitPrice ?: src.unitPrice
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
                    createdAt = nowMillis,
                    unitPrice = src.unitPrice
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
