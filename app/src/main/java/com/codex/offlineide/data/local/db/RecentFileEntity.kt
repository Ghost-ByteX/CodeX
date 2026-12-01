package com.codex.offlineide.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recent_files",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class RecentFileEntity(
    @PrimaryKey val key: String, // "$projectId::$relativePath"
    val projectId: String,
    val relativePath: String,
    val lastCursorLine: Int = 0,
    val lastCursorColumn: Int = 0,
    val openedAt: Long = System.currentTimeMillis(),
)
