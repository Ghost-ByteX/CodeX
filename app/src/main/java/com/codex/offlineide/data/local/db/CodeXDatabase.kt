package com.codex.offlineide.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ProjectEntity::class, RecentFileEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class CodeXDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var instance: CodeXDatabase? = null

        fun getInstance(context: Context): CodeXDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CodeXDatabase::class.java,
                    "codex_offline_ide.db",
                ).build().also { instance = it }
            }
        }
    }
}
