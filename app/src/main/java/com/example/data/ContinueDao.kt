package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ContinueDao {

    @Query("SELECT * FROM slots ORDER BY isArchived ASC, sortOrder ASC, createdAtEpochMs ASC")
    fun observeAllSlots(): Flow<List<SlotEntity>>

    @Query("SELECT * FROM slots WHERE isArchived = 0 ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    fun observeActiveSlots(): Flow<List<SlotEntity>>

    @Query("SELECT * FROM slots ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    suspend fun getAllSlotsOnce(): List<SlotEntity>

    @Query("SELECT * FROM slots WHERE isArchived = 0 ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    suspend fun getActiveSlotsOnce(): List<SlotEntity>

    @Query("SELECT * FROM slots WHERE id = :id LIMIT 1")
    suspend fun getSlotById(id: String): SlotEntity?

    @Query("SELECT COUNT(*) FROM slots")
    suspend fun countSlots(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSlotIgnore(slot: SlotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlot(slot: SlotEntity)

    @Update
    suspend fun updateSlot(slot: SlotEntity)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM slots")
    suspend fun nextSortOrder(): Int

    @Query("SELECT * FROM session_records ORDER BY recordedAtEpochMs DESC")
    fun observeAllRecords(): Flow<List<SessionRecordEntity>>

    @Query("SELECT * FROM session_records WHERE slotId = :slotId ORDER BY recordedAtEpochMs DESC")
    fun observeRecordsForSlot(slotId: String): Flow<List<SessionRecordEntity>>

    @Query("SELECT * FROM session_records ORDER BY recordedAtEpochMs DESC")
    suspend fun getAllRecordsOnce(): List<SessionRecordEntity>

    @Query("SELECT * FROM session_records WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: String): SessionRecordEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecordIgnore(record: SessionRecordEntity): Long

    @Query("SELECT COUNT(*) FROM session_records WHERE slotId = :slotId")
    suspend fun countRecordsForSlot(slotId: String): Int

    @Query("SELECT MAX(recordedAtEpochMs) FROM session_records WHERE slotId = :slotId")
    suspend fun getLatestRecordTimestampForSlot(slotId: String): Long?

    @Query("SELECT * FROM active_session WHERE id = 1 LIMIT 1")
    fun observeActiveSession(): Flow<ActiveSessionEntity?>

    @Query("SELECT * FROM active_session WHERE id = 1 LIMIT 1")
    suspend fun getActiveSessionOnce(): ActiveSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveActiveSession(session: ActiveSessionEntity)

    @Query("DELETE FROM active_session WHERE id = 1")
    suspend fun clearActiveSession()

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettingsEntity)
}
