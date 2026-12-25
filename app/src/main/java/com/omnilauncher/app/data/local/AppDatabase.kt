package com.omnilauncher.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.omnilauncher.app.data.local.dao.AppOverrideDao
import com.omnilauncher.app.data.local.dao.FocusDao
import com.omnilauncher.app.data.local.dao.FolderDao
import com.omnilauncher.app.data.local.dao.HomeItemDao
import com.omnilauncher.app.data.local.entity.AppOverrideEntity
import com.omnilauncher.app.data.local.entity.FocusSessionEntity
import com.omnilauncher.app.data.local.entity.FolderAppCrossRef
import com.omnilauncher.app.data.local.entity.FolderEntity
import com.omnilauncher.app.data.local.entity.HomeItemEntity
import com.omnilauncher.app.data.local.entity.QuickTaskEntity

@Database(
    entities = [
        AppOverrideEntity::class,
        FolderEntity::class,
        FolderAppCrossRef::class,
        HomeItemEntity::class,
        FocusSessionEntity::class,
        QuickTaskEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appOverrideDao(): AppOverrideDao
    abstract fun folderDao(): FolderDao
    abstract fun homeItemDao(): HomeItemDao
    abstract fun focusDao(): FocusDao

    companion object {
        const val DATABASE_NAME = "omnilauncher.db"

        /**
         * Explicit non-destructive migration from schema v2 to v3 adding persisted Focus sessions
         * and Quick Tasks tables without erasing user launcher layouts, folders, or overrides.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_sessions` (
                        `sessionId` TEXT NOT NULL,
                        `startedAtMs` INTEGER NOT NULL,
                        `plannedDurationMs` INTEGER NOT NULL,
                        `elapsedMs` INTEGER NOT NULL,
                        `pausedAtMs` INTEGER,
                        `endedAtMs` INTEGER,
                        `status` TEXT NOT NULL,
                        `dayKey` TEXT NOT NULL,
                        PRIMARY KEY(`sessionId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_focus_sessions_dayKey` ON `focus_sessions` (`dayKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_focus_sessions_status` ON `focus_sessions` (`status`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `quick_tasks` (
                        `taskId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`taskId`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
