package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object SessionPhase {
    const val ON_RAMP = "ON_RAMP"
    const val KEEP_GOING = "KEEP_GOING"
}

@Entity(tableName = "slots")
data class SlotEntity(
    @PrimaryKey val id: String,
    val title: String,
    val iconKey: String,
    val lastDid: String,
    val nextMove: String,
    val easiestAction: String,
    val photoFileName: String? = null,
    val lastSavedAtEpochMs: Long? = null,
    val totalSessions: Int = 0,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(
    tableName = "session_records",
    foreignKeys = [
        ForeignKey(
            entity = SlotEntity::class,
            parentColumns = ["id"],
            childColumns = ["slotId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["slotId"]), Index(value = ["recordedAtEpochMs"])]
)
data class SessionRecordEntity(
    @PrimaryKey val id: String,
    val slotId: String,
    val recordedAtEpochMs: Long,
    val durationSeconds: Long = 0L,
    val usedTimer: Boolean = false,
    val whatIDid: String = "",
    val nextMoveSet: String = "",
    val easiestActionAtSave: String = "",
    val wasReentryAfterGap: Boolean = false,
    val gapDaysBeforeSession: Int = 0,
    val photoAttachedAtSave: Boolean = false
)

@Entity(tableName = "active_session")
data class ActiveSessionEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val slotId: String,
    val phase: String = SessionPhase.ON_RAMP,
    val startedAtEpochMs: Long,
    val onRampStartedAtEpochMs: Long,
    val keepGoingStartedAtEpochMs: Long? = null,
    val pausedAtEpochMs: Long? = null,
    val accumulatedPausedMs: Long = 0L,
    val onRampDurationMs: Long = DEFAULT_ON_RAMP_MS
) {
    fun elapsedActiveMs(nowEpochMs: Long): Long {
        val effectiveNow = pausedAtEpochMs ?: nowEpochMs
        return (effectiveNow - startedAtEpochMs - accumulatedPausedMs).coerceAtLeast(0L)
    }

    fun onRampRemainingSeconds(nowEpochMs: Long): Long {
        val elapsedMs = elapsedActiveMs(nowEpochMs)
        val remainingMs = (onRampDurationMs - elapsedMs).coerceAtLeast(0L)
        return (remainingMs + 999L) / 1000L
    }

    fun isOnRampComplete(nowEpochMs: Long): Boolean {
        return elapsedActiveMs(nowEpochMs) >= onRampDurationMs
    }

    fun isPaused(): Boolean = pausedAtEpochMs != null

    companion object {
        const val SINGLETON_ID = 1
        const val DEFAULT_ON_RAMP_MS = 120_000L
    }
}

object OverviewSortMode {
    const val MANUAL = "MANUAL"
    const val RECENT = "RECENT"
    const val QUIET = "QUIET"
}

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val selectedSlotId: String? = null,
    val gapThresholdDays: Int = DEFAULT_GAP_THRESHOLD_DAYS,
    val nightAmberMode: Boolean = false,
    val onRampChimeEnabled: Boolean = true,
    val overviewSortMode: String = OverviewSortMode.MANUAL,
    val lastExportedAtEpochMs: Long? = null
) {
    companion object {
        const val SINGLETON_ID = 1
        const val DEFAULT_GAP_THRESHOLD_DAYS = 3
    }
}
