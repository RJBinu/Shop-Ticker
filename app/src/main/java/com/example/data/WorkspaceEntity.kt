package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

const val WORKSPACE_WORK_ID = "work"
const val WORKSPACE_HOME_ID = "home"

const val WORKSPACE_ICON_HOME = "HOME"
const val WORKSPACE_ICON_WORK = "WORK"
const val WORKSPACE_ICON_FAMILY = "FAMILY"
const val WORKSPACE_ICON_TRAVEL = "TRAVEL"
const val WORKSPACE_ICON_STORE = "STORE"
const val WORKSPACE_ICON_PERSONAL = "PERSONAL"

@Immutable
@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconKey: String = WORKSPACE_ICON_HOME,
    val colorIndex: Int = 0,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)
