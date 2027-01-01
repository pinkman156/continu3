package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ContinueDao {
    @Query("SELECT * FROM slots ORDER BY isArchived, sortOrder, createdAtEpochMs")
    fun observeSlots(): Flow<List<SlotEntity>>

    @Query("SELECT * FROM slots ORDER BY isArchived, sortOrder, createdAtEpochMs")
    suspend fun slots(): List<SlotEntity>

    @Query("SELECT * FROM slots WHERE id = :id")
    suspend fun slot(id: String): SlotEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSlot(slot: SlotEntity): Long

    @Update
    suspend fun updateSlot(slot: SlotEntity)

    @Query("DELETE FROM slots WHERE id = :id")
    suspend fun deleteSlot(id: String)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM slots")
    suspend fun nextSortOrder(): Int

    @Query("SELECT * FROM session_records ORDER BY recordedAtEpochMs DESC")
    fun observeRecords(): Flow<List<SessionRecordEntity>>

    @Query("SELECT * FROM session_records ORDER BY recordedAtEpochMs DESC")
    suspend fun records(): List<SessionRecordEntity>

    @Query("SELECT * FROM session_records WHERE id = :id")
    suspend fun record(id: String): SessionRecordEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecord(record: SessionRecordEntity): Long

    @Update
    suspend fun updateRecord(record: SessionRecordEntity)

    @Query("DELETE FROM session_records WHERE id = :id")
    suspend fun deleteRecord(id: String)

    @Query("SELECT MAX(recordedAtEpochMs) FROM session_records WHERE slotId = :slotId")
    suspend fun latestRecordTime(slotId: String): Long?

    @Transaction
    @Query("SELECT * FROM future_sets ORDER BY createdAtEpochMs DESC, id")
    fun observeSets(): Flow<List<FutureSet>>

    @Transaction
    @Query("SELECT * FROM future_sets ORDER BY createdAtEpochMs DESC, id")
    suspend fun sets(): List<FutureSet>

    @Transaction
    @Query("SELECT * FROM future_sets WHERE slotId = :slotId")
    suspend fun setsFor(slotId: String): List<FutureSet>

    @Transaction
    @Query("SELECT * FROM future_sets WHERE id = :id")
    suspend fun set(id: String): FutureSet?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSet(set: FutureSetEntity): Long

    @Update
    suspend fun updateSet(set: FutureSetEntity)

    @Query("DELETE FROM future_sets WHERE id = :id")
    suspend fun deleteSet(id: String)

    @Query("SELECT * FROM future_parts WHERE id = :id")
    suspend fun part(id: String): FuturePartEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putPart(part: FuturePartEntity)

    @Query("DELETE FROM future_parts WHERE id = :id")
    suspend fun deletePart(id: String)

    @Query("DELETE FROM future_parts WHERE setId = :setId")
    suspend fun deleteParts(setId: String)

    @Query("SELECT * FROM reminders ORDER BY minuteOfDay")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY minuteOfDay")
    suspend fun reminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun reminder(id: String): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: String)

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun settings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettingsEntity)
}
