package com.example

import com.example.data.AuditRecordEntity
import com.example.data.NoteEntity
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.ShoppingListWithItems
import com.example.data.StapleTemplateEntity
import com.example.data.StapleTemplateItemEntity
import com.example.data.StapleTemplateWithItems
import com.example.data.WORKSPACE_HOME_ID
import com.example.data.WORKSPACE_WORK_ID
import com.example.data.WorkspaceEntity
import com.example.data.cloud.CloudAuditRecord
import com.example.data.cloud.CloudCollection
import com.example.data.cloud.CloudCustomCategory
import com.example.data.cloud.CloudNote
import com.example.data.cloud.CloudReconciliationInput
import com.example.data.cloud.CloudShoppingItem
import com.example.data.cloud.CloudShoppingList
import com.example.data.cloud.CloudSyncReconciler
import com.example.data.cloud.CloudTemplate
import com.example.data.cloud.CloudTemplateItem
import com.example.data.cloud.CloudWorkspace
import com.example.data.cloud.RemoteSyncOp
import com.example.domain.CustomCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncTrashDeletionTest {

    private fun baseWorkspaces(): List<WorkspaceEntity> = listOf(
        WorkspaceEntity(
            id = WORKSPACE_WORK_ID,
            name = "Work",
            iconKey = "WORK",
            colorIndex = 0,
            sortOrder = 0,
            createdAt = 100L,
            updatedAt = 100L
        ),
        WorkspaceEntity(
            id = WORKSPACE_HOME_ID,
            name = "Home",
            iconKey = "HOME",
            colorIndex = 1,
            sortOrder = 1,
            createdAt = 100L,
            updatedAt = 100L
        )
    )

    private fun baseRemoteWorkspaces(): Map<String, CloudWorkspace> = mapOf(
        WORKSPACE_WORK_ID to CloudWorkspace(
            id = WORKSPACE_WORK_ID,
            name = "Work",
            iconKey = "WORK",
            colorIndex = 0,
            sortOrder = 0,
            clientCreatedAt = 100L,
            clientUpdatedAt = 100L
        ),
        WORKSPACE_HOME_ID to CloudWorkspace(
            id = WORKSPACE_HOME_ID,
            name = "Home",
            iconKey = "HOME",
            colorIndex = 1,
            sortOrder = 1,
            clientCreatedAt = 100L,
            clientUpdatedAt = 100L
        )
    )

    @Test
    fun emptiedTrashedListAndItemsDoNotReappearAndAreDeletedRemotely() {
        val plan = CloudSyncReconciler.reconcile(
            CloudReconciliationInput(
                remoteRevision = 5,
                lastKnownRevision = 5,
                hasCompletedInitialSync = true,
                localWorkspaces = baseWorkspaces(),
                localListsWithItems = emptyList(), // Emptied from trash locally
                localNotes = emptyList(),
                localAudits = emptyList(),
                localTemplatesWithItems = emptyList(),
                localCategories = emptyList(),
                remoteWorkspaces = baseRemoteWorkspaces(),
                remoteLists = mapOf(
                    "l_1" to CloudShoppingList(
                        id = "l_1",
                        title = "Old Trashed List",
                        deletedAtMs = 999L,
                        workspaceId = WORKSPACE_WORK_ID,
                        clientCreatedAt = 100L,
                        clientUpdatedAt = 999L
                    )
                ),
                remoteItems = mapOf(
                    "i_1" to CloudShoppingItem(
                        id = "i_1",
                        listSyncId = "l_1",
                        name = "Milk",
                        clientCreatedAt = 100L
                    ),
                    // Even an unrecorded child item belonging to the emptied list
                    "i_unseen" to CloudShoppingItem(
                        id = "i_unseen",
                        listSyncId = "l_1",
                        name = "Bread",
                        clientCreatedAt = 200L
                    )
                ),
                remoteNotes = emptyMap(),
                remoteAudits = emptyMap(),
                remoteTemplates = emptyMap(),
                remoteTemplateItems = emptyMap(),
                remoteCategories = emptyMap(),
                listMap = emptyMap(),
                itemMap = emptyMap(),
                noteMap = emptyMap(),
                auditMap = emptyMap(),
                templateMap = emptyMap(),
                templateItemMap = emptyMap(),
                knownWorkspaces = setOf(WORKSPACE_WORK_ID, WORKSPACE_HOME_ID),
                knownLists = setOf("l_1"),
                knownItems = setOf("i_1"),
                knownNotes = emptySet(),
                knownAudits = emptySet(),
                knownTemplates = emptySet(),
                knownTemplateItems = emptySet(),
                knownCategories = emptySet()
            )
        )

        assertTrue("Emptied trashed list must not be re-inserted", plan.listsToInsert.isEmpty())
        assertTrue("Emptied list items must not be re-inserted", plan.itemUpsertsForExisting.isEmpty())
        assertEquals(0, plan.downloadedCount)
        assertTrue(
            plan.remoteOps.contains(RemoteSyncOp.Delete(CloudCollection.LISTS, "l_1"))
        )
        assertTrue(
            plan.remoteOps.contains(RemoteSyncOp.Delete(CloudCollection.ITEMS, "i_1"))
        )
        assertTrue(
            plan.remoteOps.contains(RemoteSyncOp.Delete(CloudCollection.ITEMS, "i_unseen"))
        )
    }

    @Test
    fun emptiedTrashedNoteDoesNotReappearAndIsDeletedRemotely() {
        val plan = CloudSyncReconciler.reconcile(
            CloudReconciliationInput(
                remoteRevision = 3,
                lastKnownRevision = 3,
                hasCompletedInitialSync = true,
                localWorkspaces = baseWorkspaces(),
                localListsWithItems = emptyList(),
                localNotes = emptyList(), // Emptied from Notes Trash locally
                localAudits = emptyList(),
                localTemplatesWithItems = emptyList(),
                localCategories = emptyList(),
                remoteWorkspaces = baseRemoteWorkspaces(),
                remoteLists = emptyMap(),
                remoteItems = emptyMap(),
                remoteNotes = mapOf(
                    "n_7" to CloudNote(
                        id = "n_7",
                        header = "Old note",
                        body = "Should stay deleted",
                        workspaceId = WORKSPACE_HOME_ID,
                        clientCreatedAt = 100L,
                        clientUpdatedAt = 500L,
                        deletedAtMs = 500L
                    )
                ),
                remoteAudits = emptyMap(),
                remoteTemplates = emptyMap(),
                remoteTemplateItems = emptyMap(),
                remoteCategories = emptyMap(),
                listMap = emptyMap(),
                itemMap = emptyMap(),
                noteMap = emptyMap(),
                auditMap = emptyMap(),
                templateMap = emptyMap(),
                templateItemMap = emptyMap(),
                knownWorkspaces = setOf(WORKSPACE_WORK_ID, WORKSPACE_HOME_ID),
                knownLists = emptySet(),
                knownItems = emptySet(),
                knownNotes = setOf("n_7"),
                knownAudits = emptySet(),
                knownTemplates = emptySet(),
                knownTemplateItems = emptySet(),
                knownCategories = emptySet()
            )
        )

        assertTrue("Emptied trashed note must not be re-inserted", plan.notesToInsert.isEmpty())
        assertEquals(0, plan.downloadedCount)
        assertTrue(
            plan.remoteOps.contains(RemoteSyncOp.Delete(CloudCollection.NOTES, "n_7"))
        )
    }

    @Test
    fun newRemoteListAndNoteFromAnotherDeviceStillDownloadWhileDeletedOnesStayDeleted() {
        val plan = CloudSyncReconciler.reconcile(
            CloudReconciliationInput(
                remoteRevision = 9,
                lastKnownRevision = 7,
                hasCompletedInitialSync = true,
                localWorkspaces = baseWorkspaces(),
                localListsWithItems = emptyList(),
                localNotes = emptyList(),
                localAudits = emptyList(),
                localTemplatesWithItems = emptyList(),
                localCategories = emptyList(),
                remoteWorkspaces = baseRemoteWorkspaces(),
                remoteLists = mapOf(
                    "l_deleted" to CloudShoppingList(
                        id = "l_deleted",
                        title = "Deleted Locally",
                        deletedAtMs = 400L,
                        workspaceId = WORKSPACE_WORK_ID,
                        clientCreatedAt = 100L,
                        clientUpdatedAt = 400L
                    ),
                    "l_new_remote" to CloudShoppingList(
                        id = "l_new_remote",
                        title = "Created On Tablet",
                        workspaceId = WORKSPACE_HOME_ID,
                        clientCreatedAt = 800L,
                        clientUpdatedAt = 800L
                    )
                ),
                remoteItems = mapOf(
                    "i_deleted" to CloudShoppingItem(
                        id = "i_deleted",
                        listSyncId = "l_deleted",
                        name = "Old Item",
                        clientCreatedAt = 100L
                    ),
                    "i_new_remote" to CloudShoppingItem(
                        id = "i_new_remote",
                        listSyncId = "l_new_remote",
                        name = "Fresh Apples",
                        clientCreatedAt = 800L
                    )
                ),
                remoteNotes = mapOf(
                    "n_deleted" to CloudNote(
                        id = "n_deleted",
                        header = "Deleted Note",
                        body = "",
                        deletedAtMs = 400L,
                        workspaceId = WORKSPACE_WORK_ID
                    ),
                    "n_new_remote" to CloudNote(
                        id = "n_new_remote",
                        header = "Shared Note",
                        body = "Pick up tonight",
                        workspaceId = WORKSPACE_HOME_ID,
                        clientCreatedAt = 800L,
                        clientUpdatedAt = 800L
                    )
                ),
                remoteAudits = emptyMap(),
                remoteTemplates = emptyMap(),
                remoteTemplateItems = emptyMap(),
                remoteCategories = emptyMap(),
                listMap = emptyMap(),
                itemMap = emptyMap(),
                noteMap = emptyMap(),
                auditMap = emptyMap(),
                templateMap = emptyMap(),
                templateItemMap = emptyMap(),
                knownWorkspaces = setOf(WORKSPACE_WORK_ID, WORKSPACE_HOME_ID),
                knownLists = setOf("l_deleted"),
                knownItems = setOf("i_deleted"),
                knownNotes = setOf("n_deleted"),
                knownAudits = emptySet(),
                knownTemplates = emptySet(),
                knownTemplateItems = emptySet(),
                knownCategories = emptySet()
            )
        )

        assertEquals(listOf("l_new_remote"), plan.listsToInsert.map { it.first })
        assertEquals(listOf("i_new_remote"), plan.listsToInsert.first().third.map { it.first })
        assertEquals(listOf("n_new_remote"), plan.notesToInsert.map { it.first })

        assertTrue(plan.remoteOps.contains(RemoteSyncOp.Delete(CloudCollection.LISTS, "l_deleted")))
        assertTrue(plan.remoteOps.contains(RemoteSyncOp.Delete(CloudCollection.ITEMS, "i_deleted")))
        assertTrue(plan.remoteOps.contains(RemoteSyncOp.Delete(CloudCollection.NOTES, "n_deleted")))
    }

    @Test
    fun locallyRemovedCategoryIsDeletedRemotelyAndNotReadded() {
        val plan = CloudSyncReconciler.reconcile(
            CloudReconciliationInput(
                remoteRevision = 2,
                lastKnownRevision = 2,
                hasCompletedInitialSync = true,
                localWorkspaces = baseWorkspaces(),
                localListsWithItems = emptyList(),
                localNotes = emptyList(),
                localAudits = emptyList(),
                localTemplatesWithItems = emptyList(),
                localCategories = emptyList(),
                remoteWorkspaces = baseRemoteWorkspaces(),
                remoteLists = emptyMap(),
                remoteItems = emptyMap(),
                remoteNotes = emptyMap(),
                remoteAudits = emptyMap(),
                remoteTemplates = emptyMap(),
                remoteTemplateItems = emptyMap(),
                remoteCategories = mapOf(
                    "CUSTOM_PET" to CloudCustomCategory(
                        id = "CUSTOM_PET",
                        code = "CUSTOM_PET",
                        label = "Pets",
                        colorIndex = 2
                    )
                ),
                listMap = emptyMap(),
                itemMap = emptyMap(),
                noteMap = emptyMap(),
                auditMap = emptyMap(),
                templateMap = emptyMap(),
                templateItemMap = emptyMap(),
                knownWorkspaces = setOf(WORKSPACE_WORK_ID, WORKSPACE_HOME_ID),
                knownLists = emptySet(),
                knownItems = emptySet(),
                knownNotes = emptySet(),
                knownAudits = emptySet(),
                knownTemplates = emptySet(),
                knownTemplateItems = emptySet(),
                knownCategories = setOf("CUSTOM_PET")
            )
        )

        assertTrue(plan.categoriesToMerge.isEmpty())
        assertFalse(plan.finalCategoryIds.contains("CUSTOM_PET"))
        assertTrue(plan.remoteOps.contains(RemoteSyncOp.Delete(CloudCollection.CATEGORIES, "CUSTOM_PET")))
    }
}
