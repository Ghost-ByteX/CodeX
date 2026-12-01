package com.codex.offlineide.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val language: String,
    val rootPath: String,
    val entryFile: String,
    val templateId: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastOpenedAt: Long,
    val isPinned: Boolean = false,
)
