package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** 2.0 is a separate app from 1.1, so it starts at version 1. Any later change needs a migration. */
@Database(
    entities = [
        SlotEntity::class, SessionRecordEntity::class, FutureSetEntity::class,
        FuturePartEntity::class, ReminderEntity::class, AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ContinueDatabase : RoomDatabase() {
    abstract fun continueDao(): ContinueDao

    companion object {
        @Volatile private var instance: ContinueDatabase? = null

        fun getInstance(context: Context): ContinueDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, ContinueDatabase::class.java, "continue2.db"
            ).build().also { instance = it }
        }
    }
}
