package com.example.data.cloud

import com.example.data.AuditRecordEntity
import com.example.data.NoteEntity
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.ShoppingListWithItems
import com.example.data.StapleTemplateEntity
import com.example.data.StapleTemplateItemEntity
import com.example.data.StapleTemplateWithItems
import com.example.data.WORKSPACE_ICON_HOME
import com.example.data.WORKSPACE_WORK_ID
import com.example.data.WorkspaceEntity
import com.example.domain.CustomCategory

internal enum class CloudCollection {
    WORKSPACES,
    LISTS,
    ITEMS,
    NOTES,
    AUDITS,
    TEMPLATES,
    TEMPLATE_ITEMS,
    CATEGORIES
}

internal sealed interface RemoteSyncOp {
    val collection: CloudCollection
    val docId: String

    data class Set(
        override val collection: CloudCollection,
        override val docId: String,
        val data: Map<String, Any>
    ) : RemoteSyncOp

    data class Update(
        override val collection: CloudCollection,
        override val docId: String,
        val data: Map<String, Any>
    ) : RemoteSyncOp

    data class Delete(
        override val collection: CloudCollection,
        override val docId: String
    ) : RemoteSyncOp
}

internal data class CloudReconciliationInput(
    val remoteRevision: Int,
    val lastKnownRevision: Int,
    val hasCompletedInitialSync: Boolean,
    val localWorkspaces: List<WorkspaceEntity>,
    val localListsWithItems: List<ShoppingListWithItems>,
    val localNotes: List<NoteEntity>,
    val localAudits: List<AuditRecordEntity>,
    val localTemplatesWithItems: List<StapleTemplateWithItems>,
    val localCategories: List<CustomCategory>,
    val remoteWorkspaces: Map<String, CloudWorkspace>,
    val remoteLists: Map<String, CloudShoppingList>,
    val remoteItems: Map<String, CloudShoppingItem>,
    val remoteNotes: Map<String, CloudNote>,
    val remoteAudits: Map<String, CloudAuditRecord>,
    val remoteTemplates: Map<String, CloudTemplate>,
    val remoteTemplateItems: Map<String, CloudTemplateItem>,
    val remoteCategories: Map<String, CloudCustomCategory>,
    val listMap: Map<Long, String>,
    val itemMap: Map<Long, String>,
    val noteMap: Map<Long, String>,
    val auditMap: Map<Long, String>,
    val templateMap: Map<Long, String>,
    val templateItemMap: Map<Long, String>,
    val knownWorkspaces: Set<String>,
    val knownLists: Set<String>,
    val knownItems: Set<String>,
    val knownNotes: Set<String>,
    val knownAudits: Set<String>,
    val knownTemplates: Set<String>,
    val knownTemplateItems: Set<String>,
    val knownCategories: Set<String>
)

internal data class CloudReconciliationPlan(
    val workspacesToUpsert: List<WorkspaceEntity>,
    val workspaceIdsToDelete: List<String>,
    val finalWorkspaceIds: Set<String>,
    val listsToInsert: List<Triple<String, ShoppingListEntity, List<Pair<String, ShoppingItemEntity>>>>,
    val listUpdates: List<Pair<Long, ShoppingListEntity>>,
    val listIdsToDelete: List<Long>,
    val itemUpsertsForExisting: List<Pair<String, ShoppingItemEntity>>,
    val itemIdsToDelete: List<Long>,
    val notesToInsert: List<Pair<String, NoteEntity>>,
    val notesToUpdate: List<NoteEntity>,
    val noteIdsToDelete: List<Long>,
    val auditsToInsert: List<Triple<String, AuditRecordEntity, Pair<String?, String>>>,
    val auditIdsToDelete: List<Long>,
    val templatesToInsert: List<Triple<String, StapleTemplateEntity, List<Pair<String, StapleTemplateItemEntity>>>>,
    val templatesToUpdate: List<Pair<Long, StapleTemplateEntity>>,
    val templateIdsToDelete: List<Long>,
    val tplItemUpsertsForExisting: List<Pair<String, StapleTemplateItemEntity>>,
    val tplItemIdsToDelete: List<Long>,
    val categoriesToMerge: List<CustomCategory>,
    val finalCategoryIds: Set<String>,
    val existingListSyncToLocal: Map<String, Long>,
    val existingItemSyncToLocal: Map<String, Long>,
    val existingTemplateSyncToLocal: Map<String, Long>,
    val remoteOps: List<RemoteSyncOp>,
    val uploadedCount: Int,
    val downloadedCount: Int
)

internal object CloudSyncReconciler {

    fun reconcile(input: CloudReconciliationInput): CloudReconciliationPlan {
        val localItemsAll = input.localListsWithItems.flatMap { it.items }
        val localTplItemsAll = input.localTemplatesWithItems.flatMap { it.items }

        val localWorkspaceById = input.localWorkspaces.associateBy { it.id }
        val localListBySync = input.localListsWithItems.associateBy { input.listMap[it.list.id]!! }
        val localItemBySync = localItemsAll.associateBy { input.itemMap[it.id]!! }
        val localNoteBySync = input.localNotes.associateBy { input.noteMap[it.id]!! }
        val localAuditBySync = input.localAudits.associateBy { input.auditMap[it.id]!! }
        val localTemplateBySync = input.localTemplatesWithItems.associateBy { input.templateMap[it.template.id]!! }
        val localTplItemBySync = localTplItemsAll.associateBy { input.templateItemMap[it.id]!! }
        val localCatByCode = input.localCategories.associateBy { sanitizeDocId(it.code) }

        val ops = mutableListOf<RemoteSyncOp>()
        var uploaded = 0
        var downloaded = 0

        val workspacesToUpsert = mutableListOf<WorkspaceEntity>()
        val workspaceIdsToDelete = mutableListOf<String>()

        val listsToInsert = mutableListOf<Triple<String, ShoppingListEntity, List<Pair<String, ShoppingItemEntity>>>>()
        val listUpdates = mutableListOf<Pair<Long, ShoppingListEntity>>()
        val listIdsToDelete = mutableListOf<Long>()
        val itemUpsertsForExisting = mutableListOf<Pair<String, ShoppingItemEntity>>()
        val itemIdsToDelete = mutableListOf<Long>()

        val notesToInsert = mutableListOf<Pair<String, NoteEntity>>()
        val notesToUpdate = mutableListOf<NoteEntity>()
        val noteIdsToDelete = mutableListOf<Long>()

        val auditsToInsert = mutableListOf<Triple<String, AuditRecordEntity, Pair<String?, String>>>()
        val auditIdsToDelete = mutableListOf<Long>()

        val templatesToInsert = mutableListOf<Triple<String, StapleTemplateEntity, List<Pair<String, StapleTemplateItemEntity>>>>()
        val templatesToUpdate = mutableListOf<Pair<Long, StapleTemplateEntity>>()
        val templateIdsToDelete = mutableListOf<Long>()
        val tplItemUpsertsForExisting = mutableListOf<Pair<String, StapleTemplateItemEntity>>()
        val tplItemIdsToDelete = mutableListOf<Long>()

        val existingListSyncToLocal = input.listMap.entries.associate { (k, v) -> v to k }
        val existingItemSyncToLocal = input.itemMap.entries.associate { (k, v) -> v to k }
        val existingTemplateSyncToLocal = input.templateMap.entries.associate { (k, v) -> v to k }

        val remoteDeletedOnAnotherDevice =
            input.hasCompletedInitialSync && input.remoteRevision > input.lastKnownRevision

        // 0. Reconcile Workspaces
        val finalWorkspaceIds = mutableSetOf<String>()
        val locallyDeletedWorkspaceIds = mutableSetOf<String>()
        for (wsId in (localWorkspaceById.keys + input.remoteWorkspaces.keys)) {
            val local = localWorkspaceById[wsId]
            val remote = input.remoteWorkspaces[wsId]
            when {
                local != null && remote == null -> {
                    if (wsId in input.knownWorkspaces && remoteDeletedOnAnotherDevice) {
                        workspaceIdsToDelete.add(wsId)
                        downloaded++
                    } else {
                        ops.add(RemoteSyncOp.Set(CloudCollection.WORKSPACES, wsId, local.toCloudWorkspace().toCreateMap()))
                        finalWorkspaceIds.add(wsId)
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    if (wsId !in input.knownWorkspaces) {
                        workspacesToUpsert.add(remote.toEntity(wsId))
                        finalWorkspaceIds.add(wsId)
                        downloaded++
                    } else {
                        locallyDeletedWorkspaceIds.add(wsId)
                    }
                }
                local != null && remote != null -> {
                    finalWorkspaceIds.add(wsId)
                    if (remote.clientUpdatedAt > local.updatedAt) {
                        workspacesToUpsert.add(remote.toEntity(wsId))
                        downloaded++
                    } else if (local.updatedAt > remote.clientUpdatedAt || !remoteMatchesLocal(remote, local)) {
                        ops.add(RemoteSyncOp.Update(CloudCollection.WORKSPACES, wsId, local.toCloudWorkspace().toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in input.remoteWorkspaces.keys) {
            if (remoteId !in localWorkspaceById && remoteId in input.knownWorkspaces) {
                ops.add(RemoteSyncOp.Delete(CloudCollection.WORKSPACES, remoteId))
                uploaded++
            }
        }

        // 1. Reconcile Lists
        val remoteListIdsToKeep = mutableSetOf<String>()
        val newlyInsertedListSyncIds = mutableSetOf<String>()
        val locallyDeletedListSyncIds = mutableSetOf<String>()

        for (syncId in (localListBySync.keys + input.remoteLists.keys)) {
            val local = localListBySync[syncId]?.list
            val remote = input.remoteLists[syncId]
            when {
                local != null && remote == null -> {
                    if (syncId in input.knownLists && remoteDeletedOnAnotherDevice) {
                        listIdsToDelete.add(local.id)
                        downloaded++
                    } else {
                        ops.add(RemoteSyncOp.Set(CloudCollection.LISTS, syncId, local.toCloudList().toCreateMap()))
                        remoteListIdsToKeep.add(syncId)
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    val wsDeletedLocally = normalizedRemoteWsId(remote.workspaceId) in locallyDeletedWorkspaceIds
                    if (syncId !in input.knownLists && !wsDeletedLocally) {
                        val itemsForList = input.remoteItems.entries
                            .filter { it.value.listSyncId == syncId && it.key !in input.knownItems }
                            .map { (iSyncId, cItem) -> iSyncId to cItem.toEntity(listId = 0L) }
                        listsToInsert.add(Triple(syncId, remote.toEntity(), itemsForList))
                        newlyInsertedListSyncIds.add(syncId)
                        remoteListIdsToKeep.add(syncId)
                        downloaded += 1 + itemsForList.size
                    } else {
                        locallyDeletedListSyncIds.add(syncId)
                    }
                }
                local != null && remote != null -> {
                    remoteListIdsToKeep.add(syncId)
                    if (remote.clientUpdatedAt > local.updatedAt) {
                        listUpdates.add(local.id to remote.toEntity(existingId = local.id))
                        downloaded++
                    } else if (local.updatedAt > remote.clientUpdatedAt || !remoteMatchesLocal(remote, local)) {
                        ops.add(RemoteSyncOp.Update(CloudCollection.LISTS, syncId, local.toCloudList().toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in input.remoteLists.keys) {
            if (remoteId !in localListBySync &&
                (remoteId in input.knownLists || remoteId in locallyDeletedListSyncIds) &&
                remoteId !in remoteListIdsToKeep
            ) {
                ops.add(RemoteSyncOp.Delete(CloudCollection.LISTS, remoteId))
                uploaded++
            }
        }

        // 2. Reconcile Items (skip those already bundled with newly inserted lists)
        for (syncId in (localItemBySync.keys + input.remoteItems.keys)) {
            val local = localItemBySync[syncId]
            val remote = input.remoteItems[syncId]
            if (remote != null && remote.listSyncId in newlyInsertedListSyncIds) continue
            when {
                local != null && remote == null -> {
                    val parentSyncId = input.listMap[local.listId] ?: continue
                    if (syncId in input.knownItems && remoteDeletedOnAnotherDevice) {
                        itemIdsToDelete.add(local.id)
                        downloaded++
                    } else if (parentSyncId in remoteListIdsToKeep) {
                        ops.add(RemoteSyncOp.Set(CloudCollection.ITEMS, syncId, local.toCloudItem(parentSyncId).toCreateMap()))
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    if (syncId !in input.knownItems && remote.listSyncId !in locallyDeletedListSyncIds) {
                        val localListId = existingListSyncToLocal[remote.listSyncId] ?: continue
                        itemUpsertsForExisting.add(syncId to remote.toEntity(listId = localListId))
                        downloaded++
                    }
                }
                local != null && remote != null -> {
                    val parentSyncId = input.listMap[local.listId] ?: remote.listSyncId
                    val localListUpdated = localListBySync[parentSyncId]?.list?.updatedAt ?: 0L
                    val remoteListUpdated = input.remoteLists[parentSyncId]?.clientUpdatedAt ?: 0L
                    val remoteWins = remoteListUpdated > localListUpdated
                    if (remoteWins && !remoteMatchesLocal(remote, local)) {
                        itemUpsertsForExisting.add(syncId to remote.toEntity(listId = local.listId, existingId = local.id))
                        downloaded++
                    } else if (!remoteMatchesLocal(remote, local)) {
                        ops.add(RemoteSyncOp.Update(CloudCollection.ITEMS, syncId, local.toCloudItem(parentSyncId).toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in input.remoteItems.keys) {
            val listSyncId = input.remoteItems[remoteId]?.listSyncId
            if (remoteId !in localItemBySync &&
                (remoteId in input.knownItems || listSyncId in locallyDeletedListSyncIds) &&
                listSyncId !in newlyInsertedListSyncIds
            ) {
                ops.add(RemoteSyncOp.Delete(CloudCollection.ITEMS, remoteId))
                uploaded++
            }
        }

        // 3. Reconcile Notes
        for (syncId in (localNoteBySync.keys + input.remoteNotes.keys)) {
            val local = localNoteBySync[syncId]
            val remote = input.remoteNotes[syncId]
            when {
                local != null && remote == null -> {
                    if (syncId in input.knownNotes && remoteDeletedOnAnotherDevice) {
                        noteIdsToDelete.add(local.id)
                        downloaded++
                    } else {
                        ops.add(RemoteSyncOp.Set(CloudCollection.NOTES, syncId, local.toCloudNote().toCreateMap()))
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    val wsDeletedLocally = normalizedRemoteWsId(remote.workspaceId) in locallyDeletedWorkspaceIds
                    if (syncId !in input.knownNotes && !wsDeletedLocally) {
                        notesToInsert.add(syncId to remote.toEntity())
                        downloaded++
                    }
                }
                local != null && remote != null -> {
                    if (remote.clientUpdatedAt > local.updatedAt) {
                        notesToUpdate.add(remote.toEntity(existingId = local.id))
                        downloaded++
                    } else if (local.updatedAt > remote.clientUpdatedAt || !remoteMatchesLocal(remote, local)) {
                        ops.add(RemoteSyncOp.Update(CloudCollection.NOTES, syncId, local.toCloudNote().toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in input.remoteNotes.keys) {
            val wsDeletedLocally = normalizedRemoteWsId(input.remoteNotes[remoteId]?.workspaceId) in locallyDeletedWorkspaceIds
            if (remoteId !in localNoteBySync && (remoteId in input.knownNotes || wsDeletedLocally)) {
                ops.add(RemoteSyncOp.Delete(CloudCollection.NOTES, remoteId))
                uploaded++
            }
        }

        // 4. Reconcile Audit Records
        for (syncId in (localAuditBySync.keys + input.remoteAudits.keys)) {
            val local = localAuditBySync[syncId]
            val remote = input.remoteAudits[syncId]
            when {
                local != null && remote == null -> {
                    if (syncId in input.knownAudits && remoteDeletedOnAnotherDevice) {
                        auditIdsToDelete.add(local.id)
                        downloaded++
                    } else {
                        val listSync = input.listMap[local.listId].orEmpty()
                        val srcItemSync = local.sourceItemId?.let { input.itemMap[it] }
                        ops.add(
                            RemoteSyncOp.Set(
                                CloudCollection.AUDITS,
                                syncId,
                                local.toCloudAudit(srcItemSync, listSync).toCreateMap()
                            )
                        )
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    val wsDeletedLocally = normalizedRemoteWsId(remote.workspaceId) in locallyDeletedWorkspaceIds
                    if (syncId !in input.knownAudits && !wsDeletedLocally) {
                        auditsToInsert.add(
                            Triple(
                                syncId,
                                remote.toEntity(),
                                remote.sourceItemSyncId to remote.listSyncId
                            )
                        )
                        downloaded++
                    }
                }
                local != null && remote != null -> {
                    if (!remoteMatchesLocal(remote, local)) {
                        val listSync = input.listMap[local.listId] ?: remote.listSyncId
                        val srcItemSync = local.sourceItemId?.let { input.itemMap[it] } ?: remote.sourceItemSyncId
                        ops.add(
                            RemoteSyncOp.Update(
                                CloudCollection.AUDITS,
                                syncId,
                                local.toCloudAudit(srcItemSync, listSync).toUpdateMap()
                            )
                        )
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in input.remoteAudits.keys) {
            val wsDeletedLocally = normalizedRemoteWsId(input.remoteAudits[remoteId]?.workspaceId) in locallyDeletedWorkspaceIds
            if (remoteId !in localAuditBySync && (remoteId in input.knownAudits || wsDeletedLocally)) {
                ops.add(RemoteSyncOp.Delete(CloudCollection.AUDITS, remoteId))
                uploaded++
            }
        }

        // 5. Reconcile Staple Templates & Template Items
        val newlyInsertedTemplateSyncIds = mutableSetOf<String>()
        val remoteTemplateIdsToKeep = mutableSetOf<String>()
        val locallyDeletedTemplateSyncIds = mutableSetOf<String>()
        for (syncId in (localTemplateBySync.keys + input.remoteTemplates.keys)) {
            val local = localTemplateBySync[syncId]?.template
            val remote = input.remoteTemplates[syncId]
            when {
                local != null && remote == null -> {
                    if (syncId in input.knownTemplates && remoteDeletedOnAnotherDevice) {
                        templateIdsToDelete.add(local.id)
                        downloaded++
                    } else {
                        ops.add(RemoteSyncOp.Set(CloudCollection.TEMPLATES, syncId, local.toCloudTemplate().toCreateMap()))
                        remoteTemplateIdsToKeep.add(syncId)
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    if (syncId !in input.knownTemplates) {
                        val items = input.remoteTemplateItems.entries
                            .filter { it.value.templateSyncId == syncId && it.key !in input.knownTemplateItems }
                            .map { (tiSyncId, cItem) -> tiSyncId to cItem.toEntity(templateId = 0L) }
                        templatesToInsert.add(Triple(syncId, remote.toEntity(), items))
                        newlyInsertedTemplateSyncIds.add(syncId)
                        remoteTemplateIdsToKeep.add(syncId)
                        downloaded += 1 + items.size
                    } else {
                        locallyDeletedTemplateSyncIds.add(syncId)
                    }
                }
                local != null && remote != null -> {
                    remoteTemplateIdsToKeep.add(syncId)
                    if (remote.clientUpdatedAt > local.updatedAt) {
                        templatesToUpdate.add(local.id to remote.toEntity(existingId = local.id))
                        downloaded++
                    } else if (local.updatedAt > remote.clientUpdatedAt || remote.title != local.title) {
                        ops.add(RemoteSyncOp.Update(CloudCollection.TEMPLATES, syncId, local.toCloudTemplate().toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in input.remoteTemplates.keys) {
            if (remoteId !in localTemplateBySync &&
                (remoteId in input.knownTemplates || remoteId in locallyDeletedTemplateSyncIds) &&
                remoteId !in remoteTemplateIdsToKeep
            ) {
                ops.add(RemoteSyncOp.Delete(CloudCollection.TEMPLATES, remoteId))
                uploaded++
            }
        }

        for (syncId in (localTplItemBySync.keys + input.remoteTemplateItems.keys)) {
            val local = localTplItemBySync[syncId]
            val remote = input.remoteTemplateItems[syncId]
            if (remote != null && remote.templateSyncId in newlyInsertedTemplateSyncIds) continue
            when {
                local != null && remote == null -> {
                    val parentSyncId = input.templateMap[local.templateId] ?: continue
                    if (syncId in input.knownTemplateItems && remoteDeletedOnAnotherDevice) {
                        tplItemIdsToDelete.add(local.id)
                        downloaded++
                    } else if (parentSyncId in remoteTemplateIdsToKeep) {
                        ops.add(
                            RemoteSyncOp.Set(
                                CloudCollection.TEMPLATE_ITEMS,
                                syncId,
                                local.toCloudTemplateItem(parentSyncId).toCreateMap()
                            )
                        )
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    if (syncId !in input.knownTemplateItems &&
                        remote.templateSyncId !in locallyDeletedTemplateSyncIds
                    ) {
                        val localTplId = existingTemplateSyncToLocal[remote.templateSyncId] ?: continue
                        tplItemUpsertsForExisting.add(syncId to remote.toEntity(templateId = localTplId))
                        downloaded++
                    }
                }
                local != null && remote != null -> {
                    val parentSyncId = input.templateMap[local.templateId] ?: remote.templateSyncId
                    val localTplUpdated = localTemplateBySync[parentSyncId]?.template?.updatedAt ?: 0L
                    val remoteTplUpdated = input.remoteTemplates[parentSyncId]?.clientUpdatedAt ?: 0L
                    if (remoteTplUpdated > localTplUpdated && !remoteMatchesLocal(remote, local)) {
                        tplItemUpsertsForExisting.add(
                            syncId to remote.toEntity(templateId = local.templateId, existingId = local.id)
                        )
                        downloaded++
                    } else if (!remoteMatchesLocal(remote, local)) {
                        ops.add(
                            RemoteSyncOp.Update(
                                CloudCollection.TEMPLATE_ITEMS,
                                syncId,
                                local.toCloudTemplateItem(parentSyncId).toUpdateMap()
                            )
                        )
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in input.remoteTemplateItems.keys) {
            val templateSyncId = input.remoteTemplateItems[remoteId]?.templateSyncId
            if (remoteId !in localTplItemBySync &&
                (remoteId in input.knownTemplateItems || templateSyncId in locallyDeletedTemplateSyncIds) &&
                templateSyncId !in newlyInsertedTemplateSyncIds
            ) {
                ops.add(RemoteSyncOp.Delete(CloudCollection.TEMPLATE_ITEMS, remoteId))
                uploaded++
            }
        }

        // 6. Reconcile Custom Categories
        val categoriesToMerge = mutableListOf<CustomCategory>()
        val finalCatKnown = mutableSetOf<String>()
        for (catDocId in (localCatByCode.keys + input.remoteCategories.keys)) {
            val local = localCatByCode[catDocId]
            val remote = input.remoteCategories[catDocId]
            when {
                local != null && remote == null -> {
                    val cloudCat = CloudCustomCategory(
                        code = local.code,
                        label = local.label,
                        colorIndex = local.colorIndex
                    )
                    ops.add(RemoteSyncOp.Set(CloudCollection.CATEGORIES, catDocId, cloudCat.toCreateMap()))
                    finalCatKnown.add(catDocId)
                    uploaded++
                }
                local == null && remote != null -> {
                    if (catDocId !in input.knownCategories) {
                        categoriesToMerge.add(
                            CustomCategory(
                                code = remote.code,
                                label = remote.label,
                                colorIndex = remote.colorIndex
                            )
                        )
                        finalCatKnown.add(catDocId)
                        downloaded++
                    }
                }
                local != null && remote != null -> {
                    finalCatKnown.add(catDocId)
                    if (remote.label != local.label || remote.colorIndex != local.colorIndex) {
                        val cloudCat = CloudCustomCategory(
                            code = local.code,
                            label = local.label,
                            colorIndex = local.colorIndex
                        )
                        ops.add(RemoteSyncOp.Update(CloudCollection.CATEGORIES, catDocId, cloudCat.toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in input.remoteCategories.keys) {
            if (remoteId !in localCatByCode && remoteId in input.knownCategories) {
                ops.add(RemoteSyncOp.Delete(CloudCollection.CATEGORIES, remoteId))
                uploaded++
            }
        }

        return CloudReconciliationPlan(
            workspacesToUpsert = workspacesToUpsert,
            workspaceIdsToDelete = workspaceIdsToDelete,
            finalWorkspaceIds = finalWorkspaceIds,
            listsToInsert = listsToInsert,
            listUpdates = listUpdates,
            listIdsToDelete = listIdsToDelete,
            itemUpsertsForExisting = itemUpsertsForExisting,
            itemIdsToDelete = itemIdsToDelete,
            notesToInsert = notesToInsert,
            notesToUpdate = notesToUpdate,
            noteIdsToDelete = noteIdsToDelete,
            auditsToInsert = auditsToInsert,
            auditIdsToDelete = auditIdsToDelete,
            templatesToInsert = templatesToInsert,
            templatesToUpdate = templatesToUpdate,
            templateIdsToDelete = templateIdsToDelete,
            tplItemUpsertsForExisting = tplItemUpsertsForExisting,
            tplItemIdsToDelete = tplItemIdsToDelete,
            categoriesToMerge = categoriesToMerge,
            finalCategoryIds = finalCatKnown,
            existingListSyncToLocal = existingListSyncToLocal,
            existingItemSyncToLocal = existingItemSyncToLocal,
            existingTemplateSyncToLocal = existingTemplateSyncToLocal,
            remoteOps = ops,
            uploadedCount = uploaded,
            downloadedCount = downloaded
        )
    }

    fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120).ifEmpty { "custom" }

    private fun normalizedRemoteWsId(raw: String?): String =
        raw?.takeIf { it.isNotBlank() } ?: WORKSPACE_WORK_ID

    private fun WorkspaceEntity.toCloudWorkspace() = CloudWorkspace(
        name = name,
        iconKey = iconKey,
        colorIndex = colorIndex,
        sortOrder = sortOrder,
        deletedAtMs = deletedAt,
        clientCreatedAt = createdAt,
        clientUpdatedAt = updatedAt
    )

    private fun CloudWorkspace.toEntity(docId: String) = WorkspaceEntity(
        id = docId.ifBlank { id },
        name = name.ifBlank { "Account" },
        iconKey = iconKey.ifBlank { WORKSPACE_ICON_HOME },
        colorIndex = colorIndex,
        sortOrder = sortOrder,
        createdAt = clientCreatedAt,
        updatedAt = clientUpdatedAt,
        deletedAt = deletedAtMs
    )

    private fun ShoppingListEntity.toCloudList() = CloudShoppingList(
        title = title,
        pinned = isPinned,
        deletedAtMs = deletedAt,
        budget = budget,
        workspaceId = workspaceId.ifBlank { WORKSPACE_WORK_ID },
        clientCreatedAt = createdAt,
        clientUpdatedAt = updatedAt
    )

    private fun CloudShoppingList.toEntity(existingId: Long = 0L) = ShoppingListEntity(
        id = existingId,
        title = title,
        isPinned = pinned,
        deletedAt = deletedAtMs,
        createdAt = clientCreatedAt,
        updatedAt = clientUpdatedAt,
        budget = budget,
        workspaceId = workspaceId?.takeIf { it.isNotBlank() } ?: WORKSPACE_WORK_ID
    )

    private fun ShoppingItemEntity.toCloudItem(listSyncId: String) = CloudShoppingItem(
        listSyncId = listSyncId,
        name = name,
        note = note,
        quantity = quantity,
        unit = unit,
        category = category,
        checked = isChecked,
        sortOrder = sortOrder,
        clientCreatedAt = createdAt,
        checkedAtMs = checkedAt,
        unitPrice = unitPrice
    )

    private fun CloudShoppingItem.toEntity(listId: Long, existingId: Long = 0L) = ShoppingItemEntity(
        id = existingId,
        listId = listId,
        name = name,
        note = note,
        quantity = quantity,
        unit = unit,
        category = category,
        isChecked = checked,
        sortOrder = sortOrder,
        createdAt = clientCreatedAt,
        checkedAt = checkedAtMs,
        unitPrice = unitPrice
    )

    private fun NoteEntity.toCloudNote() = CloudNote(
        header = header,
        body = body,
        workspaceId = workspaceId.ifBlank { WORKSPACE_WORK_ID },
        clientCreatedAt = createdAt,
        clientUpdatedAt = updatedAt,
        deletedAtMs = deletedAt
    )

    private fun CloudNote.toEntity(existingId: Long = 0L) = NoteEntity(
        id = existingId,
        header = header,
        body = body,
        createdAt = clientCreatedAt,
        updatedAt = clientUpdatedAt,
        deletedAt = deletedAtMs,
        workspaceId = workspaceId?.takeIf { it.isNotBlank() } ?: WORKSPACE_WORK_ID
    )

    private fun AuditRecordEntity.toCloudAudit(srcItemSyncId: String?, listSyncId: String) = CloudAuditRecord(
        sourceItemSyncId = srcItemSyncId,
        listSyncId = listSyncId,
        listTitle = listTitle,
        itemName = itemName,
        quantity = quantity,
        unit = unit,
        category = category,
        shoppedAtMs = shoppedAt,
        unitPrice = unitPrice,
        workspaceId = workspaceId.ifBlank { WORKSPACE_WORK_ID }
    )

    private fun CloudAuditRecord.toEntity() = AuditRecordEntity(
        id = 0L,
        sourceItemId = null,
        listId = 0L,
        listTitle = listTitle,
        itemName = itemName,
        quantity = quantity,
        unit = unit,
        category = category,
        shoppedAt = shoppedAtMs,
        unitPrice = unitPrice,
        workspaceId = workspaceId?.takeIf { it.isNotBlank() } ?: WORKSPACE_WORK_ID
    )

    private fun StapleTemplateEntity.toCloudTemplate() = CloudTemplate(
        title = title,
        clientCreatedAt = createdAt,
        clientUpdatedAt = updatedAt
    )

    private fun CloudTemplate.toEntity(existingId: Long = 0L) = StapleTemplateEntity(
        id = existingId,
        title = title,
        createdAt = clientCreatedAt,
        updatedAt = clientUpdatedAt
    )

    private fun StapleTemplateItemEntity.toCloudTemplateItem(templateSyncId: String) = CloudTemplateItem(
        templateSyncId = templateSyncId,
        name = name,
        note = note,
        quantity = quantity,
        unit = unit,
        category = category,
        sortOrder = sortOrder
    )

    private fun CloudTemplateItem.toEntity(templateId: Long, existingId: Long = 0L) = StapleTemplateItemEntity(
        id = existingId,
        templateId = templateId,
        name = name,
        note = note,
        quantity = quantity,
        unit = unit,
        category = category,
        sortOrder = sortOrder
    )

    private fun remoteMatchesLocal(r: CloudWorkspace, l: WorkspaceEntity): Boolean =
        r.name == l.name && r.iconKey == l.iconKey && r.colorIndex == l.colorIndex &&
            r.sortOrder == l.sortOrder && r.deletedAtMs == l.deletedAt

    private fun remoteMatchesLocal(r: CloudShoppingList, l: ShoppingListEntity): Boolean =
        r.title == l.title && r.pinned == l.isPinned && r.deletedAtMs == l.deletedAt &&
            r.budget == l.budget && normalizedRemoteWsId(r.workspaceId) == l.workspaceId.ifBlank { WORKSPACE_WORK_ID }

    private fun remoteMatchesLocal(r: CloudShoppingItem, l: ShoppingItemEntity): Boolean =
        r.name == l.name && r.note == l.note && r.quantity == l.quantity &&
            r.unit == l.unit && r.category == l.category && r.checked == l.isChecked &&
            r.sortOrder == l.sortOrder && r.checkedAtMs == l.checkedAt && r.unitPrice == l.unitPrice

    private fun remoteMatchesLocal(r: CloudNote, l: NoteEntity): Boolean =
        r.header == l.header && r.body == l.body && r.deletedAtMs == l.deletedAt &&
            normalizedRemoteWsId(r.workspaceId) == l.workspaceId.ifBlank { WORKSPACE_WORK_ID }

    private fun remoteMatchesLocal(r: CloudAuditRecord, l: AuditRecordEntity): Boolean =
        r.itemName == l.itemName && r.quantity == l.quantity && r.unit == l.unit &&
            r.category == l.category && r.listTitle == l.listTitle && r.shoppedAtMs == l.shoppedAt &&
            r.unitPrice == l.unitPrice && normalizedRemoteWsId(r.workspaceId) == l.workspaceId.ifBlank { WORKSPACE_WORK_ID }

    private fun remoteMatchesLocal(r: CloudTemplateItem, l: StapleTemplateItemEntity): Boolean =
        r.name == l.name && r.note == l.note && r.quantity == l.quantity &&
            r.unit == l.unit && r.category == l.category && r.sortOrder == l.sortOrder
}
