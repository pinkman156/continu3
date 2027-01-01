package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** One thing worth getting back to, such as Gym. */
@Entity(tableName = "slots")
data class SlotEntity(
    @PrimaryKey val id: String,
    val title: String,
    val iconKey: String,
    val lastDid: String = "",
    val nextMove: String,
    val easiestAction: String = "",
    val photoFileName: String? = null,
    val lastSavedAtEpochMs: Long? = null,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    /** The set that was on screen when "Let's go" was tapped, until "I did it" or it goes stale. */
    val goSetId: String? = null,
    val goAtEpochMs: Long? = null
)

@Entity(
    tableName = "session_records",
    foreignKeys = [ForeignKey(SlotEntity::class, ["id"], ["slotId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("slotId"), Index("recordedAtEpochMs")]
)
data class SessionRecordEntity(
    @PrimaryKey val id: String,
    val slotId: String,
    val recordedAtEpochMs: Long,
    /** Only old backups from 1.1 have a length. */
    val durationSeconds: Long = 0L,
    val whatIDid: String = "",
    val nextMoveSet: String = ""
)

/** A card, or several parts in order. With two or more parts the last is locked until it's done. */
@Entity(
    tableName = "future_sets",
    foreignKeys = [ForeignKey(SlotEntity::class, ["id"], ["slotId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("slotId")]
)
data class FutureSetEntity(
    @PrimaryKey val id: String,
    val slotId: String,
    val starred: Boolean = false,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val lastShownAtEpochMs: Long? = null,
    val lastDoneAtEpochMs: Long? = null
)

@Entity(
    tableName = "future_parts",
    foreignKeys = [ForeignKey(FutureSetEntity::class, ["id"], ["setId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("setId")]
)
data class FuturePartEntity(
    @PrimaryKey val id: String,
    val setId: String,
    val position: Int,
    val text: String = "",
    val imageFile: String? = null
) {
    val isEmpty: Boolean get() = text.isBlank() && imageFile == null
}

data class FutureSet(
    @Embedded val set: FutureSetEntity,
    @Relation(parentColumn = "id", entityColumn = "setId") val rawParts: List<FuturePartEntity>
) {
    val id: String get() = set.id
    val parts: List<FuturePartEntity> get() = rawParts.sortedBy { it.position }
    val filled: List<FuturePartEntity> get() = parts.filter { !it.isEmpty }
    val hasEnding: Boolean get() = filled.size >= 2
    val open: List<FuturePartEntity> get() = if (hasEnding) filled.dropLast(1) else filled
    val ending: FuturePartEntity? get() = if (hasEnding) filled.last() else null
}

@Entity(
    tableName = "reminders",
    foreignKeys = [ForeignKey(SlotEntity::class, ["id"], ["slotId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("slotId")]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val slotId: String,
    val minuteOfDay: Int,
    /** Bit 0 is Monday, bit 6 is Sunday. */
    val daysMask: Int = ALL_DAYS,
    val enabled: Boolean = true
) {
    companion object { const val ALL_DAYS = 0b1111111 }
}

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val gapThresholdDays: Int = DEFAULT_GAP_THRESHOLD_DAYS,
    val nightAmberMode: Boolean = false,
    val seeded: Boolean = false,
    val lastExportedAtEpochMs: Long? = null
) {
    companion object {
        const val SINGLETON_ID = 1
        const val DEFAULT_GAP_THRESHOLD_DAYS = 3
    }
}
