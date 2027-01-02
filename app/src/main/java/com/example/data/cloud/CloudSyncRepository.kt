package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.SettingsRepository
import com.example.data.ShoppingDao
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
    private fun workspacesCol(uid: String): CollectionReference = userDoc(uid).collection("workspaces")
    private fun listsCol(uid: String): CollectionReference = userDoc(uid).collection("shoppingLists")
    private fun itemsCol(uid: String): CollectionReference = userDoc(uid).collection("shoppingItems")
    private fun notesCol(uid: String): CollectionReference = userDoc(uid).collection("notes")
    private fun auditsCol(uid: String): CollectionReference = userDoc(uid).collection("auditRecords")
    private fun templatesCol(uid: String): CollectionReference = userDoc(uid).collection("templates")
    private fun templateItemsCol(uid: String): CollectionReference = userDoc(uid).collection("templateItems")
    private fun categoriesCol(uid: String): CollectionReference = userDoc(uid).collection("customCategories")

    private fun collectionRef(uid: String, collection: CloudCollection): CollectionReference = when (collection) {
        CloudCollection.WORKSPACES -> workspacesCol(uid)
        CloudCollection.LISTS -> listsCol(uid)
        CloudCollection.ITEMS -> itemsCol(uid)
        CloudCollection.NOTES -> notesCol(uid)
        CloudCollection.AUDITS -> auditsCol(uid)
        CloudCollection.TEMPLATES -> templatesCol(uid)
        CloudCollection.TEMPLATE_ITEMS -> templateItemsCol(uid)
        CloudCollection.CATEGORIES -> categoriesCol(uid)
    }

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
                shoppingDao.observeAllWorkspaces(),
                settingsRepository.settings.map { it.customCategories }
            ) { audits, templates, workspaces, categories ->
                var subHash = audits.hashCode()
                subHash = 31 * subHash + templates.hashCode()
                subHash = 31 * subHash + workspaces.hashCode()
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
        val remoteWorkspaces = fetchCollection(workspacesCol(uid), "users/$uid/workspaces", CloudWorkspace::class.java)
        val remoteLists = fetchCollection(listsCol(uid), "users/$uid/shoppingLists", CloudShoppingList::class.java)
        val remoteItems = fetchCollection(itemsCol(uid), "users/$uid/shoppingItems", CloudShoppingItem::class.java)
        val remoteNotes = fetchCollection(notesCol(uid), "users/$uid/notes", CloudNote::class.java)
        val remoteAudits = fetchCollection(auditsCol(uid), "users/$uid/auditRecords", CloudAuditRecord::class.java)
        val remoteTemplates = fetchCollection(templatesCol(uid), "users/$uid/templates", CloudTemplate::class.java)
        val remoteTemplateItems = fetchCollection(templateItemsCol(uid), "users/$uid/templateItems", CloudTemplateItem::class.java)
        val remoteCategories = fetchCollection(categoriesCol(uid), "users/$uid/customCategories", CloudCustomCategory::class.java)

        // Read current local snapshot
        val localWorkspaces = shoppingDao.getAllWorkspacesIncludingDeletedOnce()
        val localListsWithItems = shoppingDao.getAllListsIncludingTrashOnce()
        val localNotes = shoppingDao.getAllNotesIncludingTrashOnce()
        val localAudits = shoppingDao.getAllAuditRecordsOnce()
        val localTemplatesWithItems = shoppingDao.getAllTemplatesWithItemsOnce()
        val localCategories = settingsRepository.settings.first().customCategories

        // Load ID maps
        val listMap = store.loadMap(CloudSyncIdStore.BUCKET_LISTS)
        val itemMap = store.loadMap(CloudSyncIdStore.BUCKET_ITEMS)
        val noteMap = store.loadMap(CloudSyncIdStore.BUCKET_NOTES)
        val auditMap = store.loadMap(CloudSyncIdStore.BUCKET_AUDITS)
        val templateMap = store.loadMap(CloudSyncIdStore.BUCKET_TEMPLATES)
        val templateItemMap = store.loadMap(CloudSyncIdStore.BUCKET_TEMPLATE_ITEMS)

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

        val plan = CloudSyncReconciler.reconcile(
            CloudReconciliationInput(
                remoteRevision = remoteRevision,
                lastKnownRevision = store.lastKnownRevision,
                hasCompletedInitialSync = store.hasCompletedInitialSync,
                localWorkspaces = localWorkspaces,
                localListsWithItems = localListsWithItems,
                localNotes = localNotes,
                localAudits = localAudits,
                localTemplatesWithItems = localTemplatesWithItems,
                localCategories = localCategories,
                remoteWorkspaces = remoteWorkspaces,
                remoteLists = remoteLists,
                remoteItems = remoteItems,
                remoteNotes = remoteNotes,
                remoteAudits = remoteAudits,
                remoteTemplates = remoteTemplates,
                remoteTemplateItems = remoteTemplateItems,
                remoteCategories = remoteCategories,
                listMap = listMap,
                itemMap = itemMap,
                noteMap = noteMap,
                auditMap = auditMap,
                templateMap = templateMap,
                templateItemMap = templateItemMap,
                knownWorkspaces = store.loadKnownSet(CloudSyncIdStore.BUCKET_WORKSPACES),
                knownLists = store.loadKnownSet(CloudSyncIdStore.BUCKET_LISTS),
                knownItems = store.loadKnownSet(CloudSyncIdStore.BUCKET_ITEMS),
                knownNotes = store.loadKnownSet(CloudSyncIdStore.BUCKET_NOTES),
                knownAudits = store.loadKnownSet(CloudSyncIdStore.BUCKET_AUDITS),
                knownTemplates = store.loadKnownSet(CloudSyncIdStore.BUCKET_TEMPLATES),
                knownTemplateItems = store.loadKnownSet(CloudSyncIdStore.BUCKET_TEMPLATE_ITEMS),
                knownCategories = store.loadKnownSet(CloudSyncIdStore.BUCKET_CATEGORIES)
            )
        )

        // Apply remote changes locally in a single Room transaction
        if (plan.downloadedCount > 0) {
            isApplyingRemoteChanges = true
            try {
                val upsertResult = shoppingDao.upsertFromCloudSnapshot(
                    listsToInsert = plan.listsToInsert,
                    listUpdates = plan.listUpdates,
                    listIdsToDelete = plan.listIdsToDelete,
                    itemUpsertsForExistingLists = plan.itemUpsertsForExisting,
                    itemIdsToDelete = plan.itemIdsToDelete,
                    notesToInsert = plan.notesToInsert,
                    notesToUpdate = plan.notesToUpdate,
                    noteIdsToDelete = plan.noteIdsToDelete,
                    auditsToInsert = plan.auditsToInsert,
                    auditIdsToDelete = plan.auditIdsToDelete,
                    templatesToInsert = plan.templatesToInsert,
                    templatesToUpdate = plan.templatesToUpdate,
                    templateIdsToDelete = plan.templateIdsToDelete,
                    templateItemUpsertsForExisting = plan.tplItemUpsertsForExisting,
                    templateItemIdsToDelete = plan.tplItemIdsToDelete,
                    existingListSyncToLocal = plan.existingListSyncToLocal,
                    existingItemSyncToLocal = plan.existingItemSyncToLocal,
                    existingTemplateSyncToLocal = plan.existingTemplateSyncToLocal,
                    workspacesToUpsert = plan.workspacesToUpsert,
                    workspaceIdsToDelete = plan.workspaceIdsToDelete
                )
                upsertResult.newListIds.forEach { (s, l) -> listMap[l] = s }
                upsertResult.newItemIds.forEach { (s, l) -> itemMap[l] = s }
                upsertResult.newNoteIds.forEach { (s, l) -> noteMap[l] = s }
                upsertResult.newAuditIds.forEach { (s, l) -> auditMap[l] = s }
                upsertResult.newTemplateIds.forEach { (s, l) -> templateMap[l] = s }
                upsertResult.newTemplateItemIds.forEach { (s, l) -> templateItemMap[l] = s }

                plan.listIdsToDelete.forEach { listMap.remove(it) }
                plan.itemIdsToDelete.forEach { itemMap.remove(it) }
                plan.noteIdsToDelete.forEach { noteMap.remove(it) }
                plan.auditIdsToDelete.forEach { auditMap.remove(it) }
                plan.templateIdsToDelete.forEach { templateMap.remove(it) }
                plan.tplItemIdsToDelete.forEach { templateItemMap.remove(it) }

                if (plan.categoriesToMerge.isNotEmpty()) {
                    settingsRepository.mergeCustomCategories(plan.categoriesToMerge)
                }
            } finally {
                isApplyingRemoteChanges = false
            }
        }

        // Convert RemoteSyncOp to BatchOp targeting Firestore DocumentReferences
        val ops = plan.remoteOps.map { op ->
            val docRef = collectionRef(uid, op.collection).document(op.docId)
            when (op) {
                is RemoteSyncOp.Set -> BatchOp.Set(docRef, op.data)
                is RemoteSyncOp.Update -> BatchOp.Update(docRef, op.data)
                is RemoteSyncOp.Delete -> BatchOp.Delete(docRef)
            }
        }.toMutableList()

        // Commit Firestore write batches (<= 400 ops each)
        val nextRevision = if (plan.uploadedCount > 0 || !profileSnap.exists()) {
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
        } else if (plan.uploadedCount > 0) {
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

        store.saveKnownSet(CloudSyncIdStore.BUCKET_WORKSPACES, plan.finalWorkspaceIds)
        store.saveKnownSet(CloudSyncIdStore.BUCKET_LISTS, listMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_ITEMS, itemMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_NOTES, noteMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_AUDITS, auditMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_TEMPLATES, templateMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_TEMPLATE_ITEMS, templateItemMap.values.toSet())
        store.saveKnownSet(CloudSyncIdStore.BUCKET_CATEGORIES, plan.finalCategoryIds)

        val now = System.currentTimeMillis()
        store.lastKnownRevision = nextRevision
        store.lastSyncedAtMs = now
        store.hasCompletedInitialSync = true

        return CloudSyncSummary(
            uploadedCount = plan.uploadedCount,
            downloadedCount = plan.downloadedCount,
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
}
