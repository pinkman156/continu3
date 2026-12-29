package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val format: String = FORMAT_ID,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val includesPhotos: Boolean = false,
    val note: String = BACKUP_NOTE,
    val gapThresholdDays: Int,
    val selectedSlotId: String?,
    val slots: List<BackupSlot>,
    val records: List<BackupRecord>
) {
    companion object {
        const val FORMAT_ID = "continue-backup"
        const val CURRENT_SCHEMA_VERSION = 1
        const val BACKUP_NOTE =
            "Text records only. Local reference photos stay on device and are excluded from this backup."
    }
}

data class BackupSlot(
    val id: String,
    val title: String,
    val iconKey: String,
    val lastDid: String,
    val nextMove: String,
    val easiestAction: String,
    val lastSavedAtEpochMs: Long?,
    val totalSessions: Int,
    val isArchived: Boolean,
    val sortOrder: Int,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

data class BackupRecord(
    val id: String,
    val slotId: String,
    val recordedAtEpochMs: Long,
    val durationSeconds: Long,
    val usedTimer: Boolean,
    val whatIDid: String,
    val nextMoveSet: String,
    val easiestActionAtSave: String,
    val wasReentryAfterGap: Boolean,
    val gapDaysBeforeSession: Int,
    val photoAttachedAtSave: Boolean
)

data class ImportSummary(
    val slotsAdded: Int,
    val slotsUpdated: Int,
    val slotsUnchanged: Int,
    val recordsAdded: Int,
    val recordsSkipped: Int,
    val sourceSchemaVersion: Int
) {
    fun toUserMessage(): String {
        val parts = mutableListOf<String>()
        if (slotsAdded > 0) parts += "$slotsAdded slot${if (slotsAdded == 1) "" else "s"} added"
        if (slotsUpdated > 0) parts += "$slotsUpdated slot${if (slotsUpdated == 1) "" else "s"} updated"
        if (recordsAdded > 0) parts += "$recordsAdded record${if (recordsAdded == 1) "" else "s"} added"
        if (recordsSkipped > 0) parts += "$recordsSkipped duplicate${if (recordsSkipped == 1) "" else "s"} skipped"
        if (parts.isEmpty()) return "Nothing new to import. All records are already here. Photos remain local."
        return parts.joinToString(" · ") + ". Photos remain local."
    }
}

sealed class BackupParseResult {
    data class Success(val payload: BackupPayload) : BackupParseResult()
    data class Error(val message: String) : BackupParseResult()
}

object BackupJsonCodec {

    fun encode(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("format", payload.format)
        root.put("schemaVersion", payload.schemaVersion)
        root.put("exportedAtEpochMs", payload.exportedAtEpochMs)
        root.put("includesPhotos", false)
        root.put("note", payload.note)

        val settingsObj = JSONObject()
        settingsObj.put("gapThresholdDays", payload.gapThresholdDays.coerceIn(1, 365))
        if (payload.selectedSlotId != null) {
            settingsObj.put("selectedSlotId", payload.selectedSlotId)
        } else {
            settingsObj.put("selectedSlotId", JSONObject.NULL)
        }
        root.put("settings", settingsObj)

        val slotsArray = JSONArray()
        payload.slots.forEach { s ->
            slotsArray.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("iconKey", s.iconKey)
                    put("lastDid", s.lastDid)
                    put("nextMove", s.nextMove)
                    put("easiestAction", s.easiestAction)
                    if (s.lastSavedAtEpochMs != null) {
                        put("lastSavedAtEpochMs", s.lastSavedAtEpochMs)
                    } else {
                        put("lastSavedAtEpochMs", JSONObject.NULL)
                    }
                    put("totalSessions", s.totalSessions)
                    put("isArchived", s.isArchived)
                    put("sortOrder", s.sortOrder)
                    put("createdAtEpochMs", s.createdAtEpochMs)
                    put("updatedAtEpochMs", s.updatedAtEpochMs)
                }
            )
        }
        root.put("slots", slotsArray)

        val recordsArray = JSONArray()
        payload.records.forEach { r ->
            recordsArray.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("slotId", r.slotId)
                    put("recordedAtEpochMs", r.recordedAtEpochMs)
                    put("durationSeconds", r.durationSeconds)
                    put("usedTimer", r.usedTimer)
                    put("whatIDid", r.whatIDid)
                    put("nextMoveSet", r.nextMoveSet)
                    put("easiestActionAtSave", r.easiestActionAtSave)
                    put("wasReentryAfterGap", r.wasReentryAfterGap)
                    put("gapDaysBeforeSession", r.gapDaysBeforeSession)
                    put("photoAttachedAtSave", r.photoAttachedAtSave)
                }
            )
        }
        root.put("records", recordsArray)

        return root.toString(2)
    }

    fun decode(rawJson: String): BackupParseResult {
        if (rawJson.isBlank()) {
            return BackupParseResult.Error("Backup file is empty.")
        }
        return try {
            val root = JSONObject(rawJson)
            val format = root.optString("format", "")
            if (format != BackupPayload.FORMAT_ID) {
                return BackupParseResult.Error("This file is not a Continue backup.")
            }
            val version = root.optInt("schemaVersion", -1)
            if (version != BackupPayload.CURRENT_SCHEMA_VERSION) {
                return BackupParseResult.Error(
                    "Unsupported backup version ($version). This build reads version ${BackupPayload.CURRENT_SCHEMA_VERSION}."
                )
            }

            val exportedAt = root.optLong("exportedAtEpochMs", 0L)
            val settingsObj = root.optJSONObject("settings")
            val gapThreshold = (settingsObj?.optInt("gapThresholdDays", 3) ?: 3).coerceIn(1, 365)
            val selectedSlotId = settingsObj?.let {
                if (it.isNull("selectedSlotId")) null else it.optString("selectedSlotId").ifBlank { null }
            }

            val slotsArray = root.optJSONArray("slots") ?: JSONArray()
            val slots = mutableListOf<BackupSlot>()
            for (i in 0 until slotsArray.length()) {
                val obj = slotsArray.getJSONObject(i)
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                if (id.isEmpty() || title.isEmpty()) continue
                val lastSaved = if (obj.isNull("lastSavedAtEpochMs")) null else obj.optLong("lastSavedAtEpochMs")
                slots += BackupSlot(
                    id = id,
                    title = title,
                    iconKey = obj.optString("iconKey", "box").ifBlank { "box" },
                    lastDid = obj.optString("lastDid", ""),
                    nextMove = obj.optString("nextMove", ""),
                    easiestAction = obj.optString("easiestAction", ""),
                    lastSavedAtEpochMs = lastSaved,
                    totalSessions = obj.optInt("totalSessions", 0).coerceAtLeast(0),
                    isArchived = obj.optBoolean("isArchived", false),
                    sortOrder = obj.optInt("sortOrder", i),
                    createdAtEpochMs = obj.optLong("createdAtEpochMs", exportedAt),
                    updatedAtEpochMs = obj.optLong("updatedAtEpochMs", exportedAt)
                )
            }

            val recordsArray = root.optJSONArray("records") ?: JSONArray()
            val records = mutableListOf<BackupRecord>()
            for (i in 0 until recordsArray.length()) {
                val obj = recordsArray.getJSONObject(i)
                val id = obj.optString("id").trim()
                val slotId = obj.optString("slotId").trim()
                if (id.isEmpty() || slotId.isEmpty()) continue
                records += BackupRecord(
                    id = id,
                    slotId = slotId,
                    recordedAtEpochMs = obj.optLong("recordedAtEpochMs", exportedAt),
                    durationSeconds = obj.optLong("durationSeconds", 0L).coerceAtLeast(0L),
                    usedTimer = obj.optBoolean("usedTimer", false),
                    whatIDid = obj.optString("whatIDid", ""),
                    nextMoveSet = obj.optString("nextMoveSet", ""),
                    easiestActionAtSave = obj.optString("easiestActionAtSave", ""),
                    wasReentryAfterGap = obj.optBoolean("wasReentryAfterGap", false),
                    gapDaysBeforeSession = obj.optInt("gapDaysBeforeSession", 0).coerceAtLeast(0),
                    photoAttachedAtSave = obj.optBoolean("photoAttachedAtSave", false)
                )
            }

            BackupParseResult.Success(
                BackupPayload(
                    format = format,
                    schemaVersion = version,
                    exportedAtEpochMs = exportedAt,
                    includesPhotos = false,
                    note = root.optString("note", BackupPayload.BACKUP_NOTE),
                    gapThresholdDays = gapThreshold,
                    selectedSlotId = selectedSlotId,
                    slots = slots,
                    records = records
                )
            )
        } catch (e: Exception) {
            BackupParseResult.Error("Could not read JSON backup: ${e.message ?: "invalid format"}")
        }
    }
}
