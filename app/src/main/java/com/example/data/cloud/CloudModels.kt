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
data class CloudShoppingList(
    @DocumentId val id: String = "",
    val title: String = "",
    val pinned: Boolean = false,
    val deletedAtMs: Long? = null,
    val clientCreatedAt: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("title", title.trim().ifEmpty { "Untitled" }.take(160))
        put("pinned", pinned)
        if (deletedAtMs != null && deletedAtMs >= 0L) put("deletedAtMs", deletedAtMs)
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
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudNote(
    @DocumentId val id: String = "",
    val header: String = "",
    val body: String = "",
    val clientCreatedAt: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    val deletedAtMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("header", header.take(200))
        put("body", body.take(10_000))
        put("clientCreatedAt", clientCreatedAt.coerceAtLeast(0L))
        put("clientUpdatedAt", clientUpdatedAt.coerceAtLeast(0L))
        if (deletedAtMs != null && deletedAtMs >= 0L) put("deletedAtMs", deletedAtMs)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("header", header.take(200))
        put("body", body.take(10_000))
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

@Keep
@IgnoreExtraProperties
data class CloudSavedRecipe(
    @DocumentId val id: String = "",
    val title: String = "",
    val summary: String = "",
    val sourceUrl: String = "",
    val sourcePlatform: String = "WEB",
    val sourceCaption: String = "",
    val servings: Int = 2,
    val desiredServings: Int = 2,
    val prepTimeMinutes: Int = 0,
    val cookTimeMinutes: Int = 0,
    val mealPlanDay: String = "",
    val ingredientsJson: String = "[]",
    val stepsJson: String = "[]",
    val completedStepNumbersCsv: String = "",
    val clientCreatedAt: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        putAll(baseFields())
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        putAll(baseFields())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    private fun baseFields(): Map<String, Any> = mapOf(
        "title" to title.trim().ifEmpty { "Recipe" }.take(160),
        "summary" to summary.take(500),
        "sourceUrl" to sourceUrl.take(500),
        "sourcePlatform" to sourcePlatform.trim().ifEmpty { "WEB" }.take(32),
        "sourceCaption" to sourceCaption.take(2000),
        "servings" to servings.coerceIn(1, 100),
        "desiredServings" to desiredServings.coerceIn(1, 100),
        "prepTimeMinutes" to prepTimeMinutes.coerceIn(0, 1440),
        "cookTimeMinutes" to cookTimeMinutes.coerceIn(0, 1440),
        "mealPlanDay" to mealPlanDay.take(32),
        "ingredientsJson" to ingredientsJson.ifBlank { "[]" }.take(30_000),
        "stepsJson" to stepsJson.ifBlank { "[]" }.take(30_000),
        "completedStepNumbersCsv" to completedStepNumbersCsv.take(500),
        "clientCreatedAt" to clientCreatedAt.coerceAtLeast(0L),
        "clientUpdatedAt" to clientUpdatedAt.coerceAtLeast(0L)
    )
}
