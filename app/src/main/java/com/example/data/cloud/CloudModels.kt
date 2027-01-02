package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val CLOUD_SYNC_SCHEMA_VERSION = 1

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val displayName: String? = null,
    val email: String? = null,
    val schemaVersion: Int = CLOUD_SYNC_SCHEMA_VERSION,
    val lastSyncRevision: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        displayName?.trim()?.take(100)?.takeIf { it.isNotEmpty() }?.let { put("displayName", it) }
        email?.trim()?.take(160)?.takeIf { it.isNotEmpty() }?.let { put("email", it) }
        put("schemaVersion", schemaVersion.coerceIn(1, 100))
        put("lastSyncRevision", lastSyncRevision.coerceIn(0, 1_000_000_000))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        displayName?.trim()?.take(100)?.takeIf { it.isNotEmpty() }?.let { put("displayName", it) }
        email?.trim()?.take(160)?.takeIf { it.isNotEmpty() }?.let { put("email", it) }
        put("schemaVersion", schemaVersion.coerceIn(1, 100))
        put("lastSyncRevision", lastSyncRevision.coerceIn(0, 1_000_000_000))
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudWorkspace(
    @DocumentId val id: String = "",
    val name: String = "",
    val iconKey: String = "HOME",
    val colorIndex: Int = 0,
    val sortOrder: Int = 0,
    val deletedAtMs: Long? = null,
    val clientCreatedAt: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("name", name.trim().ifEmpty { "Account" }.take(60))
        put("iconKey", iconKey.trim().ifEmpty { "HOME" }.take(32))
        put("colorIndex", colorIndex.coerceIn(0, 100))
        put("sortOrder", sortOrder.coerceIn(0, 100_000))
        if (deletedAtMs != null && deletedAtMs >= 0L) put("deletedAtMs", deletedAtMs)
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        put("clientUpdatedAt", clientUpdatedAt.coerceAtLeast(0L))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("name", name.trim().ifEmpty { "Account" }.take(60))
        put("iconKey", iconKey.trim().ifEmpty { "HOME" }.take(32))
        put("colorIndex", colorIndex.coerceIn(0, 100))
        put("sortOrder", sortOrder.coerceIn(0, 100_000))
        if (deletedAtMs != null && deletedAtMs >= 0L) {
            put("deletedAtMs", deletedAtMs)
        } else {
            put("deletedAtMs", FieldValue.delete())
        }
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        put("clientUpdatedAt", clientUpdatedAt.coerceAtLeast(0L))
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudShoppingList(
    @DocumentId val id: String = "",
    val title: String = "",
    val pinned: Boolean = false,
    val deletedAtMs: Long? = null,
    val budget: Double? = null,
    val workspaceId: String? = null,
    val clientCreatedAt: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("title", title.trim().ifEmpty { "Untitled" }.take(160))
        put("pinned", pinned)
        if (deletedAtMs != null && deletedAtMs >= 0L) put("deletedAtMs", deletedAtMs)
        if (budget != null && budget.isFinite() && budget >= 0.0) put("budget", budget.coerceAtMost(1_000_000_000.0))
        sanitizeWorkspaceId(workspaceId)?.let { put("workspaceId", it) }
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        put("clientUpdatedAt", clientUpdatedAt.coerceAtLeast(0L))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("title", title.trim().ifEmpty { "Untitled" }.take(160))
        put("pinned", pinned)
        if (deletedAtMs != null && deletedAtMs >= 0L) {
            put("deletedAtMs", deletedAtMs)
        } else {
            put("deletedAtMs", FieldValue.delete())
        }
        if (budget != null && budget.isFinite() && budget >= 0.0) {
            put("budget", budget.coerceAtMost(1_000_000_000.0))
        } else {
            put("budget", FieldValue.delete())
        }
        sanitizeWorkspaceId(workspaceId)?.let { put("workspaceId", it) }
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        put("clientUpdatedAt", clientUpdatedAt.coerceAtLeast(0L))
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudShoppingItem(
    @DocumentId val id: String = "",
    val listSyncId: String = "",
    val name: String = "",
    val note: String = "",
    val quantity: Double = 1.0,
    val unit: String = "",
    val category: String = "OTHER",
    val checked: Boolean = false,
    val sortOrder: Int = 0,
    val clientCreatedAt: Long = 0L,
    val checkedAtMs: Long? = null,
    val unitPrice: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("listSyncId", listSyncId.take(128))
        put("name", name.trim().ifEmpty { "Item" }.take(200))
        put("note", note.take(500))
        put("quantity", quantity.coerceIn(0.0, 1_000_000.0))
        put("unit", unit.take(40))
        put("category", category.trim().ifEmpty { "OTHER" }.take(60))
        put("checked", checked)
        put("sortOrder", sortOrder.coerceIn(0, 100_000))
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        if (checkedAtMs != null && checkedAtMs >= 0L) put("checkedAtMs", checkedAtMs)
        if (unitPrice != null && unitPrice.isFinite() && unitPrice >= 0.0) {
            put("unitPrice", unitPrice.coerceAtMost(1_000_000.0))
        }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("listSyncId", listSyncId.take(128))
        put("name", name.trim().ifEmpty { "Item" }.take(200))
        put("note", note.take(500))
        put("quantity", quantity.coerceIn(0.0, 1_000_000.0))
        put("unit", unit.take(40))
        put("category", category.trim().ifEmpty { "OTHER" }.take(60))
        put("checked", checked)
        put("sortOrder", sortOrder.coerceIn(0, 100_000))
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        if (checkedAtMs != null && checkedAtMs >= 0L) {
            put("checkedAtMs", checkedAtMs)
        } else {
            put("checkedAtMs", FieldValue.delete())
        }
        if (unitPrice != null && unitPrice.isFinite() && unitPrice >= 0.0) {
            put("unitPrice", unitPrice.coerceAtMost(1_000_000.0))
        } else {
            put("unitPrice", FieldValue.delete())
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudNote(
    @DocumentId val id: String = "",
    val header: String = "",
    val body: String = "",
    val workspaceId: String? = null,
    val clientCreatedAt: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    val deletedAtMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("header", header.take(200))
        put("body", body.take(10_000))
        sanitizeWorkspaceId(workspaceId)?.let { put("workspaceId", it) }
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        put("clientUpdatedAt", clientUpdatedAt.coerceAtLeast(0L))
        if (deletedAtMs != null && deletedAtMs >= 0L) put("deletedAtMs", deletedAtMs)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("header", header.take(200))
        put("body", body.take(10_000))
        sanitizeWorkspaceId(workspaceId)?.let { put("workspaceId", it) }
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        put("clientUpdatedAt", clientUpdatedAt.coerceAtLeast(0L))
        if (deletedAtMs != null && deletedAtMs >= 0L) {
            put("deletedAtMs", deletedAtMs)
        } else {
            put("deletedAtMs", FieldValue.delete())
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudAuditRecord(
    @DocumentId val id: String = "",
    val sourceItemSyncId: String? = null,
    val listSyncId: String = "",
    val listTitle: String = "",
    val itemName: String = "",
    val quantity: Double = 1.0,
    val unit: String = "",
    val category: String = "OTHER",
    val shoppedAtMs: Long = 0L,
    val unitPrice: Double? = null,
    val workspaceId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        sourceItemSyncId?.take(128)?.takeIf { it.isNotEmpty() }?.let { put("sourceItemSyncId", it) }
        put("listSyncId", listSyncId.take(128))
        put("listTitle", listTitle.take(160))
        put("itemName", itemName.trim().ifEmpty { "Item" }.take(200))
        put("quantity", quantity.coerceIn(0.0, 1_000_000.0))
        put("unit", unit.take(40))
        put("category", category.trim().ifEmpty { "OTHER" }.take(60))
        put("shoppedAtMs", shoppedAtMs.coerceAtLeast(0L))
        if (unitPrice != null && unitPrice.isFinite() && unitPrice >= 0.0) {
            put("unitPrice", unitPrice.coerceAtMost(1_000_000.0))
        }
        sanitizeWorkspaceId(workspaceId)?.let { put("workspaceId", it) }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        if (!sourceItemSyncId.isNullOrEmpty()) {
            put("sourceItemSyncId", sourceItemSyncId.take(128))
        } else {
            put("sourceItemSyncId", FieldValue.delete())
        }
        put("listSyncId", listSyncId.take(128))
        put("listTitle", listTitle.take(160))
        put("itemName", itemName.trim().ifEmpty { "Item" }.take(200))
        put("quantity", quantity.coerceIn(0.0, 1_000_000.0))
        put("unit", unit.take(40))
        put("category", category.trim().ifEmpty { "OTHER" }.take(60))
        put("shoppedAtMs", shoppedAtMs.coerceAtLeast(0L))
        if (unitPrice != null && unitPrice.isFinite() && unitPrice >= 0.0) {
            put("unitPrice", unitPrice.coerceAtMost(1_000_000.0))
        } else {
            put("unitPrice", FieldValue.delete())
        }
        sanitizeWorkspaceId(workspaceId)?.let { put("workspaceId", it) }
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudTemplate(
    @DocumentId val id: String = "",
    val title: String = "",
    val clientCreatedAt: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("title", title.trim().ifEmpty { "Template" }.take(160))
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        put("clientUpdatedAt", clientUpdatedAt.coerceAtLeast(0L))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("title", title.trim().ifEmpty { "Template" }.take(160))
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        put("clientUpdatedAt", clientUpdatedAt.coerceAtLeast(0L))
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudTemplateItem(
    @DocumentId val id: String = "",
    val templateSyncId: String = "",
    val name: String = "",
    val note: String = "",
    val quantity: Double = 1.0,
    val unit: String = "",
    val category: String = "OTHER",
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("templateSyncId", templateSyncId.take(128))
        put("name", name.trim().ifEmpty { "Item" }.take(200))
        put("note", note.take(500))
        put("quantity", quantity.coerceIn(0.0, 1_000_000.0))
        put("unit", unit.take(40))
        put("category", category.trim().ifEmpty { "OTHER" }.take(60))
        put("sortOrder", sortOrder.coerceIn(0, 100_000))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("templateSyncId", templateSyncId.take(128))
        put("name", name.trim().ifEmpty { "Item" }.take(200))
        put("note", note.take(500))
        put("quantity", quantity.coerceIn(0.0, 1_000_000.0))
        put("unit", unit.take(40))
        put("category", category.trim().ifEmpty { "OTHER" }.take(60))
        put("sortOrder", sortOrder.coerceIn(0, 100_000))
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudCustomCategory(
    @DocumentId val id: String = "",
    val code: String = "",
    val label: String = "",
    val colorIndex: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("code", code.trim().ifEmpty { "CUSTOM_ITEM" }.take(60))
        put("label", label.trim().ifEmpty { "Custom" }.take(40))
        put("colorIndex", colorIndex.coerceIn(0, 100))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("code", code.trim().ifEmpty { "CUSTOM_ITEM" }.take(60))
        put("label", label.trim().ifEmpty { "Custom" }.take(40))
        put("colorIndex", colorIndex.coerceIn(0, 100))
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

private fun sanitizeWorkspaceId(raw: String?): String? {
    val clean = raw?.trim().orEmpty().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
    return clean.takeIf { it.isNotEmpty() }
}
