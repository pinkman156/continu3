package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SlotEntity::class,
        SessionRecordEntity::class,
        ActiveSessionEntity::class,
        AppSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ContinueDatabase : RoomDatabase() {
    abstract fun continueDao(): ContinueDao

    companion object {
        const val DATABASE_NAME = "continue_local.db"

        /**
         * Non-destructive v1 -> v2 migration: preserves all slots, session records,
         * active timers, and local photo references while adding new v1.1 preference columns.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN nightAmberMode INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN onRampChimeEnabled INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN overviewSortMode TEXT NOT NULL DEFAULT 'MANUAL'"
                )
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN lastExportedAtEpochMs INTEGER"
                )
            }
        }

        @Volatile
        private var INSTANCE: ContinueDatabase? = null

        fun getInstance(context: Context): ContinueDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ContinueDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
