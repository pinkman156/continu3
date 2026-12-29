package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SlotEntity::class,
        SessionRecordEntity::class,
        ActiveSessionEntity::class,
        AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ContinueDatabase : RoomDatabase() {
    abstract fun continueDao(): ContinueDao

    companion object {
        const val DATABASE_NAME = "continue_local.db"

        @Volatile
        private var INSTANCE: ContinueDatabase? = null

        fun getInstance(context: Context): ContinueDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ContinueDatabase::class.java,
                    DATABASE_NAME
                )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
