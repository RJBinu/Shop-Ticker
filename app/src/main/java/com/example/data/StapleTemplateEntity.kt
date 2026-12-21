package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Immutable
@Entity(
    tableName = "staple_templates",
    indices = [Index(value = ["updatedAt"])]
)
data class StapleTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "staple_template_items",
    foreignKeys = [
        ForeignKey(
            entity = StapleTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["templateId"])]
)
data class StapleTemplateItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val templateId: Long,
    val name: String,
    val note: String = "",
    val quantity: Double = 1.0,
    val unit: String = "pcs",
    val category: String = "OTHER",
    val sortOrder: Int = 0
)

@Immutable
data class StapleTemplateWithItems(
    @Embedded val template: StapleTemplateEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "templateId"
    )
    val items: List<StapleTemplateItemEntity>
)
