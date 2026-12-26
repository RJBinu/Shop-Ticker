package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.AuditRecordEntity
import com.example.data.NoteEntity
import com.example.data.RecipeEntity
import com.example.data.SettingsRepository
import com.example.data.ShoppingDao
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.StapleTemplateEntity
import com.example.data.StapleTemplateItemEntity
import com.example.domain.CustomCategory
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CloudSyncSummary(
    val uploadedCount: Int,
    val downloadedCount: Int,
    val syncedAtMs: Long
)

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val shoppingDao: ShoppingDao,
    private val settingsRepository: SettingsRepository,
    context: Context,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val appContext = context.applicationContext
    private val syncMutex = Mutex()

    @Volatile
    var isApplyingRemoteChanges: Boolean = false
        private set

    constructor(
        shoppingDao: ShoppingDao,
        settingsRepository: SettingsRepository,
        context: Context
    ) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        shoppingDao = shoppingDao,
        settingsRepository = settingsRepository,
        context = context
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in to sync with Cloud.")
    }

    private fun userDoc(uid: String): DocumentReference = db.collection("users").document(uid)
    private fun listsCol(uid: String): CollectionReference = userDoc(uid).collection("shoppingLists")
    private fun itemsCol(uid: String): CollectionReference = userDoc(uid).collection("shoppingItems")
    private fun notesCol(uid: String): CollectionReference = userDoc(uid).collection("notes")
    private fun auditsCol(uid: String): CollectionReference = userDoc(uid).collection("auditRecords")
    private fun templatesCol(uid: String): CollectionReference = userDoc(uid).collection("templates")
    private fun templateItemsCol(uid: String): CollectionReference = userDoc(uid).collection("templateItems")
    private fun categoriesCol(uid: String): CollectionReference = userDoc(uid).collection("customCategories")
    private fun recipesCol(uid: String): CollectionReference = userDoc(uid).collection("recipes")

    fun getLastSyncedAtMs(uid: String): Long = CloudSyncIdStore(appContext, uid).lastSyncedAtMs

    fun observeRemoteRevision(uid: String): Flow<Int?> {
        return userDoc(uid).snapshots().map { snapshot ->
            if (!snapshot.exists()) {
                null
            } else {
                snapshot.getLong("lastSyncRevision")?.toInt()
            }
        }
    }

    fun observeLocalDataSignature(): Flow<Int> {
        return combine(
            shoppingDao.observeAllListsWithItems(),
            shoppingDao.observeTrashedListsWithItems(),
            shoppingDao.observeAllNotes(),
            shoppingDao.observeTrashedNotes(),
            combine(
                shoppingDao.observeAllAuditRecords(),
                shoppingDao.observeAllTemplatesWithItems(),
                shoppingDao.observeAllRecipes(),
                settingsRepository.settings.map { it.customCategories }
            ) { audits, templates, recipes, categories ->
                var subHash = audits.hashCode()
                subHash = 31 * subHash + templates.hashCode()
                subHash = 31 * subHash + recipes.hashCode()
                subHash = 31 * subHash + categories.hashCode()
                subHash
            }
        ) { activeLists, trashedLists, activeNotes, trashedNotes, restHash ->
            var hash = activeLists.hashCode()
            hash = 31 * hash + trashedLists.hashCode()
            hash = 31 * hash + activeNotes.hashCode()
            hash = 31 * hash + trashedNotes.hashCode()
            hash = 31 * hash + restHash
            hash
        }
    }

    suspend fun syncNow(uid: String = requireUserId()): Result<CloudSyncSummary> =
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                try {
                    val store = CloudSyncIdStore(appContext, uid)
                    val result = performBidirectionalSync(uid, store)
                    Result.success(result)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val logged = handleFirestoreError(
                        error = e,
                        operationType = OperationType.WRITE,
                        path = "users/$uid",
                        auth = auth
                    )
                    Result.failure(logged)
                }
            }
        }

    private suspend fun performBidirectionalSync(
        uid: String,
        store: CloudSyncIdStore
    ): CloudSyncSummary {
        val currentUser = auth.currentUser
        val profilePath = "users/$uid"
        val profileSnap = try {
            userDoc(uid).get().await()
        } catch (e: Exception) {
            throw handleFirestoreError(e, OperationType.GET, profilePath, auth)
        }
        val remoteRevision = profileSnap.getLong("lastSyncRevision")?.toInt() ?: 0

        // Fetch current remote collections
        val remoteLists = fetchCollection(listsCol(uid), "users/$uid/shoppingLists", CloudShoppingList::class.java)
        val remoteItems = fetchCollection(itemsCol(uid), "users/$uid/shoppingItems", CloudShoppingItem::class.java)
        val remoteNotes = fetchCollection(notesCol(uid), "users/$uid/notes", CloudNote::class.java)
        val remoteAudits = fetchCollection(auditsCol(uid), "users/$uid/auditRecords", CloudAuditRecord::class.java)
        val remoteTemplates = fetchCollection(templatesCol(uid), "users/$uid/templates", CloudTemplate::class.java)
        val remoteTemplateItems = fetchCollection(templateItemsCol(uid), "users/$uid/templateItems", CloudTemplateItem::class.java)
        val remoteCategories = fetchCollection(categoriesCol(uid), "users/$uid/customCategories", CloudCustomCategory::class.java)
        val remoteRecipes = fetchCollection(recipesCol(uid), "users/$uid/recipes", CloudSavedRecipe::class.java)

        // Read current local snapshot
        val localListsWithItems = shoppingDao.getAllListsIncludingTrashOnce()
        val localNotes = shoppingDao.getAllNotesIncludingTrashOnce()
        val localAudits = shoppingDao.getAllAuditRecordsOnce()
        val localTemplatesWithItems = shoppingDao.getAllTemplatesWithItemsOnce()
        val localCategories = settingsRepository.settings.first().customCategories
        val localRecipes = shoppingDao.getAllRecipesOnce()

        // Load ID maps
        val listMap = store.loadMap(CloudSyncIdStore.BUCKET_LISTS)
        val itemMap = store.loadMap(CloudSyncIdStore.BUCKET_ITEMS)
        val noteMap = store.loadMap(CloudSyncIdStore.BUCKET_NOTES)
        val auditMap = store.loadMap(CloudSyncIdStore.BUCKET_AUDITS)
        val templateMap = store.loadMap(CloudSyncIdStore.BUCKET_TEMPLATES)
        val templateItemMap = store.loadMap(CloudSyncIdStore.BUCKET_TEMPLATE_ITEMS)
        val recipeMap = store.loadMap(CloudSyncIdStore.BUCKET_RECIPES)

        // Clean stale local ID mappings that no longer exist locally
        val localListIds = localListsWithItems.map { it.list.id }.toSet()
        listMap.keys.retainAll(localListIds)
        val localItemsAll = localListsWithItems.flatMap { it.items }
        val localItemIds = localItemsAll.map { it.id }.toSet()
        itemMap.keys.retainAll(localItemIds)
        noteMap.keys.retainAll(localNotes.map { it.id }.toSet())
        auditMap.keys.retainAll(localAudits.map { it.id }.toSet())
        templateMap.keys.retainAll(localTemplatesWithItems.map { it.template.id }.toSet())
        val localTplItemsAll = localTemplatesWithItems.flatMap { it.items }
        templateItemMap.keys.retainAll(localTplItemsAll.map { it.id }.toSet())
        recipeMap.keys.retainAll(localRecipes.map { it.id }.toSet())

        // Assign sync IDs to any new local records
        for (lwi in localListsWithItems) {
            store.getOrAssign(CloudSyncIdStore.BUCKET_LISTS, "l", lwi.list.id, listMap)
            for (item in lwi.items) {
                store.getOrAssign(CloudSyncIdStore.BUCKET_ITEMS, "i", item.id, itemMap)
            }
        }
        for (note in localNotes) {
            store.getOrAssign(CloudSyncIdStore.BUCKET_NOTES, "n", note.id, noteMap)
        }
        for (audit in localAudits) {
            store.getOrAssign(CloudSyncIdStore.BUCKET_AUDITS, "a", audit.id, auditMap)
        }
        for (twi in localTemplatesWithItems) {
            store.getOrAssign(CloudSyncIdStore.BUCKET_TEMPLATES, "t", twi.template.id, templateMap)
            for (ti in twi.items) {
                store.getOrAssign(CloudSyncIdStore.BUCKET_TEMPLATE_ITEMS, "ti", ti.id, templateItemMap)
            }
        }
        for (recipe in localRecipes) {
            store.getOrAssign(CloudSyncIdStore.BUCKET_RECIPES, "r", recipe.id, recipeMap)
        }

        val knownLists = store.loadKnownSet(CloudSyncIdStore.BUCKET_LISTS)
        val knownItems = store.loadKnownSet(CloudSyncIdStore.BUCKET_ITEMS)
        val knownNotes = store.loadKnownSet(CloudSyncIdStore.BUCKET_NOTES)
        val knownAudits = store.loadKnownSet(CloudSyncIdStore.BUCKET_AUDITS)
        val knownTemplates = store.loadKnownSet(CloudSyncIdStore.BUCKET_TEMPLATES)
        val knownTemplateItems = store.loadKnownSet(CloudSyncIdStore.BUCKET_TEMPLATE_ITEMS)
        val knownCategories = store.loadKnownSet(CloudSyncIdStore.BUCKET_CATEGORIES)
        val knownRecipes = store.loadKnownSet(CloudSyncIdStore.BUCKET_RECIPES)

        val localListBySync = localListsWithItems.associateBy { listMap[it.list.id]!! }
        val localItemBySync = localItemsAll.associateBy { itemMap[it.id]!! }
        val localNoteBySync = localNotes.associateBy { noteMap[it.id]!! }
        val localAuditBySync = localAudits.associateBy { auditMap[it.id]!! }
        val localTemplateBySync = localTemplatesWithItems.associateBy { templateMap[it.template.id]!! }
        val localTplItemBySync = localTplItemsAll.associateBy { templateItemMap[it.id]!! }
        val localCatByCode = localCategories.associateBy { sanitizeDocId(it.code) }
        val localRecipeBySync = localRecipes.associateBy { recipeMap[it.id]!! }

        val ops = mutableListOf<BatchOp>()
        var uploaded = 0
        var downloaded = 0

        // Pull containers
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

        val recipesToInsert = mutableListOf<Pair<String, RecipeEntity>>()
        val recipesToUpdate = mutableListOf<RecipeEntity>()
        val recipeIdsToDelete = mutableListOf<Long>()

        val existingListSyncToLocal = store.reverseMap(listMap).toMutableMap()
        val existingItemSyncToLocal = store.reverseMap(itemMap).toMutableMap()
        val existingTemplateSyncToLocal = store.reverseMap(templateMap).toMutableMap()

        // 1. Reconcile Lists
        val allListSyncIds = (localListBySync.keys + remoteLists.keys)
        val remoteListIdsToKeep = mutableSetOf<String>()
        val newlyInsertedListSyncIds = mutableSetOf<String>()

        for (syncId in allListSyncIds) {
            val local = localListBySync[syncId]?.list
            val remote = remoteLists[syncId]
            when {
                local != null && remote == null -> {
                    if (syncId in knownLists && store.hasCompletedInitialSync && remoteRevision > store.lastKnownRevision) {
                        // Deleted on another device
                        listIdsToDelete.add(local.id)
                        downloaded++
                    } else {
                        val cloud = local.toCloudList()
                        ops.add(BatchOp.Set(listsCol(uid).document(syncId), cloud.toCreateMap()))
                        remoteListIdsToKeep.add(syncId)
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    val itemsForList = remoteItems.entries
                        .filter { it.value.listSyncId == syncId }
                        .map { (iSyncId, cItem) -> iSyncId to cItem.toEntity(listId = 0L) }
                    listsToInsert.add(Triple(syncId, remote.toEntity(), itemsForList))
                    newlyInsertedListSyncIds.add(syncId)
                    remoteListIdsToKeep.add(syncId)
                    downloaded += 1 + itemsForList.size
                }
                local != null && remote != null -> {
                    remoteListIdsToKeep.add(syncId)
                    if (remote.clientUpdatedAt > local.updatedAt) {
                        listUpdates.add(local.id to remote.toEntity(existingId = local.id))
                        downloaded++
                    } else if (local.updatedAt > remote.clientUpdatedAt || !remoteMatchesLocal(remote, local)) {
                        ops.add(BatchOp.Update(listsCol(uid).document(syncId), local.toCloudList().toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        // Delete cloud lists that were explicitly removed locally
        for (remoteId in remoteLists.keys) {
            if (remoteId !in localListBySync && remoteId in knownLists && remoteId !in remoteListIdsToKeep) {
                ops.add(BatchOp.Delete(listsCol(uid).document(remoteId)))
                uploaded++
            }
        }

        // 2. Reconcile Items (skip those already bundled with newly inserted lists)
        val allItemSyncIds = (localItemBySync.keys + remoteItems.keys)
        for (syncId in allItemSyncIds) {
            val local = localItemBySync[syncId]
            val remote = remoteItems[syncId]
            if (remote != null && remote.listSyncId in newlyInsertedListSyncIds) continue
            when {
                local != null && remote == null -> {
                    val parentSyncId = listMap[local.listId] ?: continue
                    if (syncId in knownItems && store.hasCompletedInitialSync && remoteRevision > store.lastKnownRevision) {
                        itemIdsToDelete.add(local.id)
                        downloaded++
                    } else if (parentSyncId in remoteListIdsToKeep) {
                        ops.add(BatchOp.Set(itemsCol(uid).document(syncId), local.toCloudItem(parentSyncId).toCreateMap()))
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    val localListId = existingListSyncToLocal[remote.listSyncId] ?: continue
                    itemUpsertsForExisting.add(syncId to remote.toEntity(listId = localListId))
                    downloaded++
                }
                local != null && remote != null -> {
                    val parentSyncId = listMap[local.listId] ?: remote.listSyncId
                    val localListUpdated = localListBySync[parentSyncId]?.list?.updatedAt ?: 0L
                    val remoteListUpdated = remoteLists[parentSyncId]?.clientUpdatedAt ?: 0L
                    val remoteWins = remoteListUpdated > localListUpdated
                    if (remoteWins && !remoteMatchesLocal(remote, local)) {
                        itemUpsertsForExisting.add(syncId to remote.toEntity(listId = local.listId, existingId = local.id))
                        downloaded++
                    } else if (!remoteMatchesLocal(remote, local)) {
                        ops.add(BatchOp.Update(itemsCol(uid).document(syncId), local.toCloudItem(parentSyncId).toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in remoteItems.keys) {
            if (remoteId !in localItemBySync && remoteId in knownItems && remoteItems[remoteId]?.listSyncId !in newlyInsertedListSyncIds) {
                ops.add(BatchOp.Delete(itemsCol(uid).document(remoteId)))
                uploaded++
            }
        }

        // 3. Reconcile Notes
        val allNoteSyncIds = (localNoteBySync.keys + remoteNotes.keys)
        for (syncId in allNoteSyncIds) {
            val local = localNoteBySync[syncId]
            val remote = remoteNotes[syncId]
            when {
                local != null && remote == null -> {
                    if (syncId in knownNotes && store.hasCompletedInitialSync && remoteRevision > store.lastKnownRevision) {
                        noteIdsToDelete.add(local.id)
                        downloaded++
                    } else {
                        ops.add(BatchOp.Set(notesCol(uid).document(syncId), local.toCloudNote().toCreateMap()))
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    notesToInsert.add(syncId to remote.toEntity())
                    downloaded++
                }
                local != null && remote != null -> {
                    if (remote.clientUpdatedAt > local.updatedAt) {
                        notesToUpdate.add(remote.toEntity(existingId = local.id))
                        downloaded++
                    } else if (local.updatedAt > remote.clientUpdatedAt || !remoteMatchesLocal(remote, local)) {
                        ops.add(BatchOp.Update(notesCol(uid).document(syncId), local.toCloudNote().toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in remoteNotes.keys) {
            if (remoteId !in localNoteBySync && remoteId in knownNotes) {
                ops.add(BatchOp.Delete(notesCol(uid).document(remoteId)))
                uploaded++
            }
        }

        // 4. Reconcile Audit Records
        val allAuditSyncIds = (localAuditBySync.keys + remoteAudits.keys)
        for (syncId in allAuditSyncIds) {
            val local = localAuditBySync[syncId]
            val remote = remoteAudits[syncId]
            when {
                local != null && remote == null -> {
                    if (syncId in knownAudits && store.hasCompletedInitialSync && remoteRevision > store.lastKnownRevision) {
                        auditIdsToDelete.add(local.id)
                        downloaded++
                    } else {
                        val listSync = listMap[local.listId].orEmpty()
                        val srcItemSync = local.sourceItemId?.let { itemMap[it] }
                        ops.add(BatchOp.Set(auditsCol(uid).document(syncId), local.toCloudAudit(srcItemSync, listSync).toCreateMap()))
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    auditsToInsert.add(
                        Triple(
                            syncId,
                            remote.toEntity(),
                            remote.sourceItemSyncId to remote.listSyncId
                        )
                    )
                    downloaded++
                }
                local != null && remote != null -> {
                    if (!remoteMatchesLocal(remote, local)) {
                        val listSync = listMap[local.listId] ?: remote.listSyncId
                        val srcItemSync = local.sourceItemId?.let { itemMap[it] } ?: remote.sourceItemSyncId
                        ops.add(BatchOp.Update(auditsCol(uid).document(syncId), local.toCloudAudit(srcItemSync, listSync).toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in remoteAudits.keys) {
            if (remoteId !in localAuditBySync && remoteId in knownAudits) {
                ops.add(BatchOp.Delete(auditsCol(uid).document(remoteId)))
                uploaded++
            }
        }

        // 5. Reconcile Staple Templates & Template Items
        val newlyInsertedTemplateSyncIds = mutableSetOf<String>()
        val remoteTemplateIdsToKeep = mutableSetOf<String>()
        for (syncId in (localTemplateBySync.keys + remoteTemplates.keys)) {
            val local = localTemplateBySync[syncId]?.template
            val remote = remoteTemplates[syncId]
            when {
                local != null && remote == null -> {
                    if (syncId in knownTemplates && store.hasCompletedInitialSync && remoteRevision > store.lastKnownRevision) {
                        templateIdsToDelete.add(local.id)
                        downloaded++
                    } else {
                        ops.add(BatchOp.Set(templatesCol(uid).document(syncId), local.toCloudTemplate().toCreateMap()))
                        remoteTemplateIdsToKeep.add(syncId)
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    val items = remoteTemplateItems.entries
                        .filter { it.value.templateSyncId == syncId }
                        .map { (tiSyncId, cItem) -> tiSyncId to cItem.toEntity(templateId = 0L) }
                    templatesToInsert.add(Triple(syncId, remote.toEntity(), items))
                    newlyInsertedTemplateSyncIds.add(syncId)
                    remoteTemplateIdsToKeep.add(syncId)
                    downloaded += 1 + items.size
                }
                local != null && remote != null -> {
                    remoteTemplateIdsToKeep.add(syncId)
                    if (remote.clientUpdatedAt > local.updatedAt) {
                        templatesToUpdate.add(local.id to remote.toEntity(existingId = local.id))
                        downloaded++
                    } else if (local.updatedAt > remote.clientUpdatedAt || remote.title != local.title) {
                        ops.add(BatchOp.Update(templatesCol(uid).document(syncId), local.toCloudTemplate().toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in remoteTemplates.keys) {
            if (remoteId !in localTemplateBySync && remoteId in knownTemplates && remoteId !in remoteTemplateIdsToKeep) {
                ops.add(BatchOp.Delete(templatesCol(uid).document(remoteId)))
                uploaded++
            }
        }

        for (syncId in (localTplItemBySync.keys + remoteTemplateItems.keys)) {
            val local = localTplItemBySync[syncId]
            val remote = remoteTemplateItems[syncId]
            if (remote != null && remote.templateSyncId in newlyInsertedTemplateSyncIds) continue
            when {
                local != null && remote == null -> {
                    val parentSyncId = templateMap[local.templateId] ?: continue
                    if (syncId in knownTemplateItems && store.hasCompletedInitialSync && remoteRevision > store.lastKnownRevision) {
                        tplItemIdsToDelete.add(local.id)
                        downloaded++
                    } else if (parentSyncId in remoteTemplateIdsToKeep) {
                        ops.add(BatchOp.Set(templateItemsCol(uid).document(syncId), local.toCloudTemplateItem(parentSyncId).toCreateMap()))
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    val localTplId = existingTemplateSyncToLocal[remote.templateSyncId] ?: continue
                    tplItemUpsertsForExisting.add(syncId to remote.toEntity(templateId = localTplId))
                    downloaded++
                }
                local != null && remote != null -> {
                    val parentSyncId = templateMap[local.templateId] ?: remote.templateSyncId
                    val localTplUpdated = localTemplateBySync[parentSyncId]?.template?.updatedAt ?: 0L
                    val remoteTplUpdated = remoteTemplates[parentSyncId]?.clientUpdatedAt ?: 0L
                    if (remoteTplUpdated > localTplUpdated && !remoteMatchesLocal(remote, local)) {
                        tplItemUpsertsForExisting.add(syncId to remote.toEntity(templateId = local.templateId, existingId = local.id))
                        downloaded++
                    } else if (!remoteMatchesLocal(remote, local)) {
                        ops.add(BatchOp.Update(templateItemsCol(uid).document(syncId), local.toCloudTemplateItem(parentSyncId).toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in remoteTemplateItems.keys) {
            if (remoteId !in localTplItemBySync && remoteId in knownTemplateItems &&
                remoteTemplateItems[remoteId]?.templateSyncId !in newlyInsertedTemplateSyncIds
            ) {
                ops.add(BatchOp.Delete(templateItemsCol(uid).document(remoteId)))
                uploaded++
            }
        }

        // 6. Reconcile Custom Categories
        val categoriesToMerge = mutableListOf<CustomCategory>()
        val finalCatKnown = mutableSetOf<String>()
        for (catDocId in (localCatByCode.keys + remoteCategories.keys)) {
            val local = localCatByCode[catDocId]
            val remote = remoteCategories[catDocId]
            when {
                local != null && remote == null -> {
                    val cloudCat = CloudCustomCategory(
                        code = local.code,
                        label = local.label,
                        colorIndex = local.colorIndex
                    )
                    ops.add(BatchOp.Set(categoriesCol(uid).document(catDocId), cloudCat.toCreateMap()))
                    finalCatKnown.add(catDocId)
                    uploaded++
                }
                local == null && remote != null -> {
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
                local != null && remote != null -> {
                    finalCatKnown.add(catDocId)
                    if (remote.label != local.label || remote.colorIndex != local.colorIndex) {
                        val cloudCat = CloudCustomCategory(
                            code = local.code,
                            label = local.label,
                            colorIndex = local.colorIndex
                        )
                        ops.add(BatchOp.Update(categoriesCol(uid).document(catDocId), cloudCat.toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }

        // 7. Reconcile Saved Recipes
        for (syncId in (localRecipeBySync.keys + remoteRecipes.keys)) {
            val local = localRecipeBySync[syncId]
            val remote = remoteRecipes[syncId]
            when {
                local != null && remote == null -> {
                    if (syncId in knownRecipes && store.hasCompletedInitialSync && remoteRevision > store.lastKnownRevision) {
                        recipeIdsToDelete.add(local.id)
                        downloaded++
                    } else {
                        ops.add(BatchOp.Set(recipesCol(uid).document(syncId), local.toCloudRecipe().toCreateMap()))
                        uploaded++
                    }
                }
                local == null && remote != null -> {
                    recipesToInsert.add(syncId to remote.toEntity())
                    downloaded++
                }
                local != null && remote != null -> {
                    if (remote.clientUpdatedAt > local.updatedAt) {
                        recipesToUpdate.add(remote.toEntity(existingId = local.id))
                        downloaded++
                    } else if (local.updatedAt > remote.clientUpdatedAt || !remoteMatchesLocal(remote, local)) {
                        ops.add(BatchOp.Update(recipesCol(uid).document(syncId), local.toCloudRecipe().toUpdateMap()))
                        uploaded++
                    }
                }
            }
        }
        for (remoteId in remoteRecipes.keys) {
            if (remoteId !in localRecipeBySync && remoteId in knownRecipes) {
                ops.add(BatchOp.Delete(recipesCol(uid).document(remoteId)))
                uploaded++
            }
        }

        // Apply remote changes locally in a single Room transaction
        if (downloaded > 0) {
            isApplyingRemoteChanges = true
            try {
                val upsertResult = shoppingDao.upsertFromCloudSnapshot(
                    listsToInsert = listsToInsert,
                    listUpdates = listUpdates,
                    listIdsToDelete = listIdsToDelete,
                    itemUpsertsForExistingLists = itemUpsertsForExisting,
                    itemIdsToDelete = itemIdsToDelete,
                    notesToInsert = notesToInsert,
                    notesToUpdate = notesToUpdate,
                    noteIdsToDelete = noteIdsToDelete,
                    auditsToInsert = auditsToInsert,
                    auditIdsToDelete = auditIdsToDelete,
                    templatesToInsert = templatesToInsert,
                    templatesToUpdate = templatesToUpdate,
                    templateIdsToDelete = templateIdsToDelete,
                    templateItemUpsertsForExisting = tplItemUpsertsForExisting,
                    templateItemIdsToDelete = tplItemIdsToDelete,
                    existingListSyncToLocal = existingListSyncToLocal,
                    existingItemSyncToLocal = existingItemSyncToLocal,
                    existingTemplateSyncToLocal = existingTemplateSyncToLocal,
                    recipesToInsert = recipesToInsert,
                    recipesToUpdate = recipesToUpdate,
                    recipeIdsToDelete = recipeIdsToDelete
                )
                upsertResult.newListIds.forEach { (s, l) -> listMap[l] = s }
                upsertResult.newItemIds.forEach { (s, l) -> itemMap[l] = s }
                upsertResult.newNoteIds.forEach { (s, l) -> noteMap[l] = s }
                upsertResult.newAuditIds.forEach { (s, l) -> auditMap[l] = s }
                upsertResult.newTemplateIds.forEach { (s, l) -> templateMap[l] = s }
                upsertResult.newTemplateItemIds.forEach { (s, l) -> templateItemMap[l] = s }
                upsertResult.newRecipeIds.forEach { (s, l) -> recipeMap[l] = s }

                listIdsToDelete.forEach { listMap.remove(it) }
                itemIdsToDelete.forEach { itemMap.remove(it) }
                noteIdsToDelete.forEach { noteMap.remove(it) }
                auditIdsToDelete.forEach { auditMap.remove(it) }
                templateIdsToDelete.forEach { templateMap.remove(it) }
                tplItemIdsToDelete.forEach { templateItemMap.remove(it) }
                recipeIdsToDelete.forEach { recipeMap.remove(it) }

                if (categoriesToMerge.isNotEmpty()) {
                    settingsRepository.mergeCustomCategories(categoriesToMerge)
                }
            } finally {
                isApplyingRemoteChanges = false
            }
        }

        // Commit Firestore write batches (<= 400 ops each)
        val nextRevision = if (uploaded > 0 || !profileSnap.exists()) {
            remoteRevision + 1
        } else {
            remoteRevision
        }
        val profileModel = CloudUserProfile(
            displayName = currentUser?.displayName,
            email = currentUser?.email,
            schemaVersion = CLOUD_SYNC_SCHEMA_VERSION,
            lastSyncRevision = nextRevision
        )
        if (!profileSnap.exists()) {
            ops.add(BatchOp.Set(userDoc(uid), profileModel.toCreateMap()))
        } else if (uploaded > 0) {
            ops.add(BatchOp.Update(userDoc(uid), profileModel.toUpdateMap()))
        }
        commitBatches(ops, "users/$uid")

        // Persist updated ID maps & known sets
        store.saveMap(CloudSyncIdStore.BUCKET_LISTS, listMap)
        store.saveMap(CloudSyncIdStore.BUCKET_ITEMS, itemMap)
        store.saveMap(CloudSyncIdStore.BUCKET_NOTES, noteMap)
        store.saveMap(CloudSyncIdStore.BUCKET_AUDITS, auditMap)
        store.saveMap(CloudSyncIdStore.BUCKET_TEMPLATES, templateMap)
        store.saveMap(CloudSyncIdStore.BUCKET_TEMPLATE_ITEMS, templateItemMap)
        store.saveMap(CloudSyncIdStore.BUCKET_RECIPES, recipeMap)

        store.saveKnownSet(CloudSyncIdStore.BUCKET_LISTS, listMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_ITEMS, itemMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_NOTES, noteMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_AUDITS, auditMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_TEMPLATES, templateMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_TEMPLATE_ITEMS, templateItemMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_CATEGORIES, finalCatKnown + knownCategories)
        store.saveKnownSet(CloudSyncIdStore.BUCKET_RECIPES, recipeMap.values.toSet())

        val now = System.currentTimeMillis()
        store.lastKnownRevision = nextRevision
        store.lastSyncedAtMs = now
        store.hasCompletedInitialSync = true

        return CloudSyncSummary(
            uploadedCount = uploaded,
            downloadedCount = downloaded,
            syncedAtMs = now
        )
    }

    private suspend fun <T : Any> fetchCollection(
        ref: CollectionReference,
        path: String,
        clazz: Class<T>
    ): Map<String, T> {
        return try {
            val snap = ref.get().await()
            val out = LinkedHashMap<String, T>(snap.documents.size)
            for (doc in snap.documents) {
                val obj = doc.toObject(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (obj != null) out[doc.id] = obj
            }
            out
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(e, OperationType.LIST, path, auth)
        }
    }

    private suspend fun commitBatches(ops: List<BatchOp>, path: String) {
        if (ops.isEmpty()) return
        for (chunk in ops.chunked(400)) {
            val batch: WriteBatch = db.batch()
            for (op in chunk) {
                when (op) {
                    is BatchOp.Set -> batch.set(op.ref, op.data)
                    is BatchOp.Update -> batch.update(op.ref, op.data)
                    is BatchOp.Delete -> batch.delete(op.ref)
                }
            }
            try {
                batch.commit().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw handleFirestoreError(e, OperationType.WRITE, path, auth)
            }
        }
    }

    private sealed interface BatchOp {
        data class Set(val ref: DocumentReference, val data: Map<String, Any>) : BatchOp
        data class Update(val ref: DocumentReference, val data: Map<String, Any>) : BatchOp
        data class Delete(val ref: DocumentReference) : BatchOp
    }

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120).ifEmpty { "custom" }

    // Mappers
    private fun ShoppingListEntity.toCloudList() = CloudShoppingList(
        title = title,
        pinned = isPinned,
        deletedAtMs = deletedAt,
        clientCreatedAt = createdAt,
        clientUpdatedAt = updatedAt
    )

    private fun CloudShoppingList.toEntity(existingId: Long = 0L) = ShoppingListEntity(
        id = existingId,
        title = title,
        isPinned = pinned,
        deletedAt = deletedAtMs,
        createdAt = clientCreatedAt,
        updatedAt = clientUpdatedAt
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
        checkedAtMs = checkedAt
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
        checkedAt = checkedAtMs
    )

    private fun NoteEntity.toCloudNote() = CloudNote(
        header = header,
        body = body,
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
        deletedAt = deletedAtMs
    )

    private fun AuditRecordEntity.toCloudAudit(srcItemSyncId: String?, listSyncId: String) = CloudAuditRecord(
        sourceItemSyncId = srcItemSyncId,
        listSyncId = listSyncId,
        listTitle = listTitle,
        itemName = itemName,
        quantity = quantity,
        unit = unit,
        category = category,
        shoppedAtMs = shoppedAt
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
        shoppedAt = shoppedAtMs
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

    private fun remoteMatchesLocal(r: CloudShoppingList, l: ShoppingListEntity): Boolean =
        r.title == l.title && r.pinned == l.isPinned && r.deletedAtMs == l.deletedAt

    private fun remoteMatchesLocal(r: CloudShoppingItem, l: ShoppingItemEntity): Boolean =
        r.name == l.name && r.note == l.note && r.quantity == l.quantity &&
            r.unit == l.unit && r.category == l.category && r.checked == l.isChecked &&
            r.sortOrder == l.sortOrder && r.checkedAtMs == l.checkedAt

    private fun remoteMatchesLocal(r: CloudNote, l: NoteEntity): Boolean =
        r.header == l.header && r.body == l.body && r.deletedAtMs == l.deletedAt

    private fun remoteMatchesLocal(r: CloudAuditRecord, l: AuditRecordEntity): Boolean =
        r.itemName == l.itemName && r.quantity == l.quantity && r.unit == l.unit &&
            r.category == l.category && r.listTitle == l.listTitle && r.shoppedAtMs == l.shoppedAt

    private fun remoteMatchesLocal(r: CloudTemplateItem, l: StapleTemplateItemEntity): Boolean =
        r.name == l.name && r.note == l.note && r.quantity == l.quantity &&
            r.unit == l.unit && r.category == l.category && r.sortOrder == l.sortOrder

    private fun RecipeEntity.toCloudRecipe() = CloudSavedRecipe(
        title = title,
        summary = summary,
        sourceUrl = sourceUrl,
        sourcePlatform = sourcePlatform,
        sourceCaption = sourceCaption,
        servings = servings,
        desiredServings = desiredServings,
        prepTimeMinutes = prepTimeMinutes,
        cookTimeMinutes = cookTimeMinutes,
        mealPlanDay = mealPlanDay,
        ingredientsJson = ingredientsJson,
        stepsJson = stepsJson,
        completedStepNumbersCsv = completedStepNumbersCsv,
        clientCreatedAt = createdAt,
        clientUpdatedAt = updatedAt
    )

    private fun CloudSavedRecipe.toEntity(existingId: Long = 0L) = RecipeEntity(
        id = existingId,
        title = title,
        summary = summary,
        sourceUrl = sourceUrl,
        sourcePlatform = sourcePlatform,
        sourceCaption = sourceCaption,
        servings = servings.coerceAtLeast(1),
        desiredServings = desiredServings.coerceAtLeast(1),
        prepTimeMinutes = prepTimeMinutes.coerceAtLeast(0),
        cookTimeMinutes = cookTimeMinutes.coerceAtLeast(0),
        mealPlanDay = mealPlanDay,
        ingredientsJson = ingredientsJson,
        stepsJson = stepsJson,
        completedStepNumbersCsv = completedStepNumbersCsv,
        createdAt = clientCreatedAt,
        updatedAt = clientUpdatedAt
    )

    private fun remoteMatchesLocal(r: CloudSavedRecipe, l: RecipeEntity): Boolean =
        r.title == l.title && r.summary == l.summary && r.sourceUrl == l.sourceUrl &&
            r.sourcePlatform == l.sourcePlatform && r.servings == l.servings &&
            r.desiredServings == l.desiredServings && r.mealPlanDay == l.mealPlanDay &&
            r.ingredientsJson == l.ingredientsJson && r.stepsJson == l.stepsJson &&
            r.completedStepNumbersCsv == l.completedStepNumbersCsv
}
