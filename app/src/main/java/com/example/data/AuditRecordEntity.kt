package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "shopped_audit_log",
    indices = [
        Index(value = ["shoppedAt"]),
        Index(value = ["sourceItemId"]),
        Index(value = ["workspaceId"])
    ]
)
data class AuditRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceItemId: Long? = null,
    val listId: Long,
    val listTitle: String,
    val itemName: String,
    val quantity: Double,
    val unit: String,
    val category: String,
    val shoppedAt: Long,
    val unitPrice: Double? = null,
    val workspaceId: String = WORKSPACE_WORK_ID
) {
    val totalSpend: Double?
        get() = unitPrice?.let { it * quantity }
}
